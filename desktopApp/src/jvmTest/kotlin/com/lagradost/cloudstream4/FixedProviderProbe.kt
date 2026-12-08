package com.lagradost.cloudstream4

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream4.core.AppPaths
import com.lagradost.cloudstream4.extensions.DesktopPluginManager
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Opt-in functional probe for the extensions that previously failed to load.
 *
 * Uses the archives already downloaded by RepoCatalogProbe (never the live
 * plugin folder), loads each one and exercises what a user actually does:
 * main page rails, a search, and opening the first result.
 *
 * Requires CLOUDSTREAM_FIXED_AUDIT=1 and CLOUDSTREAM_DATA_DIR pointing at a
 * copy of the app data folder. Report: D:/temp/plugin-audit/fixed-report.txt
 */
class FixedProviderProbe {

    private val targets = listOf(
        "CricifyProvider",
        "LivXowProvider",
        "PlayFyProvider",
        "PlayZTVProvider",
        "SKTechProvider",
        "SportzxProvider",
        "CineVoodProvider",
        "ClownIPTVProvider",
        "AniKoto",
        "StremioX"
    )

    private data class Probe(val mainPage: String, val search: String, val load: String)

    private fun label(t: Throwable?): String {
        if (t == null) return "unknown"
        val message = (t.message ?: "").replace('\n', ' ').take(160)
        return "${t::class.simpleName}: $message".trim().trimEnd(':')
    }

    private suspend fun probe(provider: MainAPI): Probe {
        val mainPageRequest = runCatching {
            provider.mainPage.firstOrNull()?.let { MainPageRequest(it.name, it.data, it.horizontalImages) }
        }.getOrNull()
        var firstMainUrl: String? = null
        val mainPage = when {
            !provider.hasMainPage || mainPageRequest == null -> "n/a"
            else -> {
                val result = withTimeoutOrNull(30_000L) {
                    runCatching { provider.getMainPage(1, mainPageRequest) }
                }
                when {
                    result == null -> "TIMEOUT"
                    result.isFailure -> if (result.exceptionOrNull() is NotImplementedError) "unsupported"
                        else "FAIL ${label(result.exceptionOrNull())}"
                    result.getOrNull() == null -> "null"
                    else -> {
                        val count = result.getOrNull()?.items?.sumOf { it.list.size } ?: 0
                        firstMainUrl = result.getOrNull()?.items
                            ?.firstOrNull { it.list.isNotEmpty() }?.list?.firstOrNull()?.url
                        if (count > 0) "ok($count)" else "empty"
                    }
                }
            }
        }

        var search = "n/a"
        var firstUrl: String? = null
        for (query in listOf("avatar", "naruto")) {
            val result = withTimeoutOrNull(30_000L) { runCatching { provider.search(query) } }
            when {
                result == null -> { search = "TIMEOUT"; break }
                result.isFailure -> {
                    val e = result.exceptionOrNull()
                    search = if (e is NotImplementedError) "unsupported" else "FAIL ${label(e)}"
                    break
                }
                else -> {
                    val items = result.getOrNull().orEmpty().filter { it.url.isNotBlank() }
                    if (items.isNotEmpty()) {
                        firstUrl = items.first().url
                        search = "ok(${items.size})"
                        break
                    }
                    search = "empty"
                }
            }
        }

        val loadUrl = firstUrl ?: firstMainUrl
        val load = when {
            loadUrl == null -> "n/a"
            else -> {
                val result = withTimeoutOrNull(30_000L) { runCatching { provider.load(loadUrl) } }
                when {
                    result == null -> "TIMEOUT"
                    result.isFailure -> "FAIL ${label(result.exceptionOrNull())}"
                    result.getOrNull() == null -> "null"
                    else -> "ok"
                }
            }
        }
        return Probe(mainPage, search, load)
    }

    @Test
    fun auditFixedProviders() {
        assumeTrue(System.getenv("CLOUDSTREAM_FIXED_AUDIT") == "1")
        val root = File("D:/temp/plugin-audit/repo")
        val archives = targets.mapNotNull { target ->
            root.walkTopDown()
                .filter { it.isFile && it.extension == "cs3" && it.nameWithoutExtension.startsWith(target, true) }
                .sortedBy { it.path }
                .firstOrNull()
        }
        val out = StringBuilder()
        out.appendLine("CloudStream Desktop - functional check of previously failing extensions")
        out.appendLine("data dir: ${AppPaths.appDataDir.absolutePath}")
        out.appendLine("archives: ${archives.size}/${targets.size}")
        out.appendLine()

        var working = 0
        var broken = 0
        for (archive in archives) {
            val name = archive.nameWithoutExtension
            val before = APIHolder.allProviders.toSet()
            val errorText = java.util.concurrent.atomic.AtomicReference("")
            val loaded = runCatching {
                DesktopPluginManager.loadPluginFromFile(archive, name) { detail -> errorText.set(detail) }
            }.getOrDefault(false)
            val providers = (APIHolder.allProviders.toSet() - before).ifEmpty {
                APIHolder.allProviders.filter {
                    it.sourcePlugin?.replace('\\', '/')?.endsWith("/${archive.name}") == true
                }.toSet()
            }
            if (!loaded || providers.isEmpty()) {
                broken++
                out.appendLine(
                    "[FAIL] $name :: ${if (loaded) "no provider registered" else errorText.get().ifBlank { "load failed" }.take(200)}"
                )
                out.appendLine()
                continue
            }
            for (provider in providers) {
                val result = runCatching { runBlocking { probe(provider) } }
                    .getOrElse { Probe("FAIL ${label(it)}", "FAIL", "n/a") }
                val usable = result.mainPage.startsWith("ok") ||
                    result.search.startsWith("ok") ||
                    result.load == "ok"
                if (usable) working++ else broken++
                out.appendLine(
                    "${if (usable) "[OK  ]" else "[FAIL]"} $name -> ${provider.name}: " +
                        "mainPage=${result.mainPage} search=${result.search} load=${result.load}"
                )
            }
            out.appendLine()
        }

        out.appendLine("summary: $working provider(s) responding, $broken failing, ${archives.size} archive(s) probed")
        val report = File("D:/temp/plugin-audit/fixed-report.txt").apply { parentFile?.mkdirs() }
        report.writeText(out.toString())
        println(out.toString())
    }
}
