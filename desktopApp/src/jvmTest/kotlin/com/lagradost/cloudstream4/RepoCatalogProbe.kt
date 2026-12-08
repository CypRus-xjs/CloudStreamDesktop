package com.lagradost.cloudstream4

import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream4.core.AppPaths
import com.lagradost.cloudstream4.core.DesktopStorage
import com.lagradost.cloudstream4.extensions.DesktopPluginManager
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Opt-in sweep of every extension advertised by the configured repositories.
 *
 * Downloads each archive into D:/temp/plugin-audit/repo (never into the app's
 * plugin folder) and records whether it initializes and what providers it
 * registers. Functional network probes stay in PluginAuditProbe so this sweep
 * can cover a large catalog quickly.
 *
 * Requires CLOUDSTREAM_REPO_AUDIT=1 (and CLOUDSTREAM_DATA_DIR pointing at a
 * copy of the app data so the live install is untouched).
 */
class RepoCatalogProbe {

    private fun fetch(url: String, timeoutMs: Int = 30_000): String? = runCatching {
        val connection = java.net.URL(url).openConnection().apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "CloudStreamDesktop-Audit")
        }
        connection.getInputStream().buffered().use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()

    private fun download(url: String, target: File): Boolean = runCatching {
        target.parentFile?.mkdirs()
        val connection = java.net.URL(url).openConnection().apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", "CloudStreamDesktop-Audit")
        }
        connection.getInputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        target.length() > 0
    }.getOrDefault(false)

    @Test
    fun auditRepositoryCatalog() {
        assumeTrue(System.getenv("CLOUDSTREAM_REPO_AUDIT") == "1")
        val root = File("D:/temp/plugin-audit/repo").apply { mkdirs() }
        val report = StringBuilder()
        report.appendLine("CloudStream Desktop - repository catalog audit")
        report.appendLine("data dir: ${AppPaths.appDataDir.absolutePath}")

        val repos = DesktopStorage.getRepositories()
        val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "plugin-audit").apply { isDaemon = true } }
        var ok = 0
        var failed = 0
        var skipped = 0

        for (repo in repos) {
            val manifest = fetch(repo.url)
            if (manifest == null) {
                report.appendLine()
                report.appendLine("REPO ${repo.name}: manifest unreachable")
                continue
            }
            // Repo manifests are indexes: they point at one or more nested
            // pluginLists (plugins.json), which is where the .cs3 archives live.
            val texts = mutableListOf(manifest)
            Regex("""https://[^"\s\\]+\.json""")
                .findAll(manifest)
                .map { it.value }
                .distinct()
                .take(8)
                .forEach { nested -> fetch(nested)?.let(texts::add) }
            val urls = texts
                .flatMap { text ->
                    Regex("""https://[^"\s\\]+\.cs3""").findAll(text).map { it.value }.toList()
                }
                .distinct()
            report.appendLine()
            report.appendLine("REPO ${repo.name}: ${urls.size} plugin entries")
            if (urls.isEmpty()) continue

            for (url in urls) {
                val name = url.substringAfterLast('/').removeSuffix(".cs3")
                val target = File(root, "${repo.name.replace(Regex("[^A-Za-z0-9]+"), "_")}/$name.cs3")
                if (!target.isFile || target.length() == 0L) {
                    if (!download(url, target)) {
                        failed++
                        report.appendLine("[DL-FAIL] $name")
                        continue
                    }
                }
                val before = APIHolder.allProviders.toSet()
                val errorText = java.util.concurrent.atomic.AtomicReference("")
                val future = executor.submit<Boolean> {
                    runCatching {
                        DesktopPluginManager.loadPluginFromFile(target, name) { detail ->
                            errorText.set(detail)
                        }
                    }.getOrDefault(false)
                }
                val loaded = runCatching { future.get(40, TimeUnit.SECONDS) }.getOrElse {
                    future.cancel(true)
                    errorText.set("TIMEOUT after 40s")
                    false
                }
                if (!loaded) {
                    failed++
                    if (future.isCancelled) skipped++
                    report.appendLine("[FAIL] $name :: ${errorText.get().replace('\n', ' ').take(220)}")
                    continue
                }
                val added = (APIHolder.allProviders.toSet() - before).map { it.name }
                ok++
                report.appendLine(
                    "[OK  ] $name" + if (added.isEmpty()) " (no provider: plugin-only)" else " -> ${added.joinToString()}"
                )
            }
        }

        executor.shutdownNow()
        report.appendLine()
        report.appendLine("summary: $ok initialized, $failed failed")
        File("D:/temp/plugin-audit/catalog-report.txt").writeText(report.toString())
        println(report.toString())
    }
}
