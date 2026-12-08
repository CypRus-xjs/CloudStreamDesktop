package com.lagradost.cloudstream4

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream4.core.AppPaths
import com.lagradost.cloudstream4.core.DesktopStorage
import com.lagradost.cloudstream4.extensions.DesktopPluginManager
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Opt-in live audit of the user's installed extensions.
 *
 * Disabled unless CLOUDSTREAM_PLUGIN_AUDIT=1 because it loads real plugin
 * archives and hits real provider sites. Point CLOUDSTREAM_DATA_DIR at a COPY
 * of the app data folder so a probe run can never disturb the live install.
 *
 * Writes a plain-text report to D:/temp/plugin-audit/report.txt and prints it.
 */
class PluginAuditProbe {

    private data class Probe(val mainPage: String, val search: String, val load: String)

    private fun errorLabel(t: Throwable?): String {
        if (t == null) return "unknown"
        val message = (t.message ?: "").replace('\n', ' ').take(180)
        return "${t::class.simpleName}: $message".trim().trimEnd(':')
    }

    private suspend fun probeProvider(provider: MainAPI): Probe {
        val mainPageRequest = runCatching {
            provider.mainPage.firstOrNull()?.let { MainPageRequest(it.name, it.data, it.horizontalImages) }
        }.getOrNull()
        var firstMainPageUrl: String? = null
        val mainPage = when {
            !provider.hasMainPage || mainPageRequest == null -> "n/a"
            else -> {
                val result = withTimeoutOrNull(30_000L) {
                    runCatching { provider.getMainPage(1, mainPageRequest) }
                }
                when {
                    result == null -> "TIMEOUT"
                    result.isFailure -> if (result.exceptionOrNull() is NotImplementedError) "unsupported"
                        else "FAIL ${errorLabel(result.exceptionOrNull())}"
                    result.getOrNull() == null -> "null"
                    else -> {
                        val count = result.getOrNull()?.items?.sumOf { it.list.size } ?: 0
                        firstMainPageUrl = result.getOrNull()?.items
                            ?.firstOrNull { it.list.isNotEmpty() }?.list?.firstOrNull()?.url
                        if (count > 0) "ok($count)" else "empty"
                    }
                }
            }
        }

        val searchResult = withTimeoutOrNull(30_000L) {
            runCatching { provider.search("avatar") }
        }
        var searchLabel: String
        var firstUrl: String? = null
        when {
            searchResult == null -> searchLabel = "TIMEOUT"
            searchResult.isFailure -> {
                val e = searchResult.exceptionOrNull()
                searchLabel = if (e is NotImplementedError) "unsupported" else "FAIL ${errorLabel(e)}"
            }
            else -> {
                val items = searchResult.getOrNull().orEmpty().filter { it.url.isNotBlank() }
                firstUrl = items.firstOrNull()?.url
                searchLabel = if (items.isEmpty()) "empty" else "ok(${items.size})"
            }
        }

        val loadUrl = firstUrl ?: firstMainPageUrl
        val loadLabel = when {
            loadUrl == null -> "n/a"
            else -> {
                val loadResult = withTimeoutOrNull(30_000L) { runCatching { provider.load(loadUrl) } }
                when {
                    loadResult == null -> "TIMEOUT"
                    loadResult.isFailure -> "FAIL ${errorLabel(loadResult.exceptionOrNull())}"
                    loadResult.getOrNull() == null -> "null"
                    else -> "ok"
                }
            }
        }
        return Probe(mainPage, searchLabel, loadLabel)
    }

    @Test
    fun auditInstalledPlugins() {
        assumeTrue(System.getenv("CLOUDSTREAM_PLUGIN_AUDIT") == "1")
        val installed = DesktopStorage.getInstalledPlugins()
        val out = StringBuilder()
        val reportFile = File("D:/temp/plugin-audit/report.txt").apply { parentFile?.mkdirs() }

        out.appendLine("CloudStream Desktop - installed extension audit")
        out.appendLine("data dir: ${AppPaths.appDataDir.absolutePath}")
        out.appendLine("plugins : ${AppPaths.pluginsDir.absolutePath}")
        out.appendLine("installed: ${installed.size}")
        out.appendLine()

        var okCount = 0
        var failCount = 0

        for (plugin in installed.sortedBy { it.internalName.lowercase() }) {
            val archive = File(plugin.filePath)
            val name = plugin.internalName
            val started = System.currentTimeMillis()
            if (!archive.isFile) {
                failCount++
                out.appendLine("[FAIL] $name v${plugin.version} | archive missing: ${archive.absolutePath}")
                continue
            }

            // Compare provider registrations before/after this plugin's load:
            // some plugins register providers without setting sourcePlugin.
            val before = APIHolder.allProviders.toSet()
            val loadOk = runCatching { DesktopPluginManager.testLoadPlugin(archive, name) }
                .getOrElse { false }
            val providers = (APIHolder.allProviders.toSet() - before)
                .plus(
                    APIHolder.allProviders.filter {
                        it.sourcePlugin == archive.absolutePath ||
                            (it.sourcePlugin?.replace('\\', '/')?.endsWith("/${archive.name}") == true)
                    }
                )
                .distinct()
            if (!loadOk || providers.isEmpty()) {
                failCount++
                out.appendLine(
                    "[FAIL] $name v${plugin.version} | init: ${if (loadOk) "loaded but registered no provider" else "class load / DEX translation failed"}"
                )
                continue
            }

            val details = mutableListOf<String>()
            var anyFunctional = false
            var anySuccess = false
            for (provider in providers) {
                val probe = runCatching { runBlocking { probeProvider(provider) } }
                    .getOrElse { Probe("FAIL ${errorLabel(it)}", "FAIL", "n/a") }
                val functional = probe.mainPage.startsWith("ok") ||
                    probe.search.startsWith("ok") ||
                    probe.load == "ok"
                if (functional) anyFunctional = true
                if (probe.load == "ok" || probe.search.startsWith("ok") || probe.mainPage.startsWith("ok")) anySuccess = true
                details += "${provider.name}: mainPage=${probe.mainPage} search=${probe.search} load=${probe.load}"
            }

            val elapsed = (System.currentTimeMillis() - started) / 1000
            if (anySuccess) okCount++ else failCount++
            val marker = if (anySuccess) "OK  " else "FAIL"
            out.appendLine("[$marker] $name v${plugin.version} | providers=${providers.size} | ${elapsed}s")
            details.forEach { out.appendLine("         $it") }
            if (!anyFunctional) out.appendLine("         note: loaded, but no page/search/load responded")
        }

        out.appendLine()
        out.appendLine("summary: $okCount working, $failCount not working, ${installed.size} installed")
        reportFile.writeText(out.toString())
        println(out.toString())
    }
}
