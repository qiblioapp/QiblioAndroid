package com.qiblio.app

import com.qiblio.app.data.catalog.ContributorCatalog
import com.qiblio.app.data.catalog.ContributorGroup
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * API security rule: API keys, access/private tokens, passwords, private endpoints and server
 * details must never appear in the UI, in the contributors screen or in the app's own sources and
 * bundled assets (anything shipped in the APK can be extracted).
 */
class SecretsExposureTest {

    private val moduleDir: File = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }.absoluteFile.parentFile.parentFile

    private val urlPattern = Regex("https?://[^\\s\"'<>)]+")

    /** Shapes of credentials in plain text. */
    private val textPatterns = listOf(
        Regex("(?i)\\b(api[_-]?key|secret[_-]?key|client[_-]?secret|access[_-]?token|private[_-]?token|auth[_-]?token|passw(or)?d)\\s*[:=]\\s*\\S"),
        Regex("(?i)\\bbearer\\s+[A-Za-z0-9._~+/-]{12,}"),
        Regex("AIza[0-9A-Za-z_-]{30,}"),
        Regex("\\bAKIA[0-9A-Z]{16}\\b"),
        Regex("\\b[sr]k_(live|test)_[0-9A-Za-z]{10,}"),
        Regex("\\beyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\."),
        Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
        Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b"),
        Regex("(?i)\\blocalhost\\b"),
    )

    /** A long run mixing letters and digits, the usual look of a key or token. */
    private val tokenLike = Regex("\\b(?=[A-Za-z0-9_-]{32,}\\b)(?=[A-Za-z0-9_-]*\\d)(?=[A-Za-z0-9_-]*[A-Za-z])[A-Za-z0-9_-]+\\b")

    /** A public link: host and path only, no credentials, port, query or fragment. */
    private val publicUrl = Regex("^https?://[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(/[A-Za-z0-9._~%:/()-]*)?$")

    private fun problems(where: String, text: String): List<String> {
        val found = mutableListOf<String>()
        urlPattern.findAll(text).forEach { m ->
            val url = m.value.trimEnd('.', ',', ';')
            if (!publicUrl.matches(url)) found += "$where: non-public link $url"
            if (url.contains("/admin") || url.contains("/api/v")) found += "$where: private endpoint $url"
        }
        val withoutUrls = urlPattern.replace(text, " ")
        textPatterns.forEach { p -> p.find(withoutUrls)?.let { found += "$where: ${it.value}" } }
        tokenLike.find(withoutUrls)?.let { found += "$where: token-like ${it.value}" }
        return found
    }

    private fun configuredServerHost(): String? {
        val props = listOf(File(moduleDir, "gradle.properties"), File(moduleDir.parentFile, "gradle.properties"))
            .firstOrNull { it.isFile } ?: return null
        val url = props.readLines().firstOrNull { it.trim().startsWith("qiblio.serverUrl=") }
            ?.substringAfter('=')?.substringBefore('#')?.trim().orEmpty()
        return url.substringAfter("://", "").substringBefore('/').takeIf { it.isNotBlank() }
    }

    @Test
    fun contributorsShowOnlyPublicInformation() {
        val found = mutableListOf<String>()
        val serverHost = configuredServerHost()
        ContributorCatalog.all.forEach { c ->
            val fields = listOf(c.name, c.serviceTr, c.serviceEn, c.license, c.attribution, c.website.orEmpty())
            fields.forEach { found += problems(c.name, it) }
            if (serverHost != null && fields.any { it.contains(serverHost, ignoreCase = true) }) {
                found += "${c.name}: shows the configured Qıblio server"
            }
            c.website?.let { if (!publicUrl.matches(it)) found += "${c.name}: website $it" }
        }
        assertTrue(found.joinToString("\n"), found.isEmpty())
    }

    @Test
    fun everyContributorHasLicenseAndAttribution() {
        ContributorCatalog.all.forEach { c ->
            assertTrue("${c.name} has no licence", c.license.isNotBlank())
            assertTrue("${c.name} has no attribution", c.attribution.isNotBlank())
            assertTrue("${c.name} has no service text", c.serviceTr.isNotBlank() && c.serviceEn.isNotBlank())
        }
        ContributorGroup.entries.forEach { g ->
            assertTrue("no contributor in $g", ContributorCatalog.all.any { it.group == g })
        }
        assertTrue("built-in adhan recording must be credited (CC BY-SA)",
            ContributorCatalog.all.any { it.attribution.contains("Aaqib Azeez") && it.license.contains("CC BY-SA") })
    }

    @Test
    fun noSecretsInAnyTranslatedString() {
        val res = File(moduleDir, "src/main/res")
        val found = mutableListOf<String>()
        res.listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!.forEach { dir ->
            val file = File(dir, "strings.xml")
            if (file.isFile) {
                Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(file.readText()).forEach { m -> found += problems("${dir.name}/${m.groupValues[1]}", m.groupValues[2]) }
            }
        }
        assertTrue(found.joinToString("\n"), found.isEmpty())
    }

    @Test
    fun noCredentialsInAppSourcesOrBundledAssets() {
        val credentialShapes = listOf(
            Regex("AIza[0-9A-Za-z_-]{30,}"),
            Regex("\\bAKIA[0-9A-Z]{16}\\b"),
            Regex("\\b[sr]k_live_[0-9A-Za-z]{10,}"),
            Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            Regex("\\beyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"),
            // a literal value assigned to a secret-looking name in code
            Regex("(?i)(client_?secret|api_?key|secret_?key|access_?token|password)\\s*[:=]\\s*\"[^\"\\s]{8,}\""),
        )
        val found = mutableListOf<String>()
        File(moduleDir, "src/main").walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java", "xml", "json", "properties", "txt", "html") }
            .forEach { file ->
                val text = file.readText()
                credentialShapes.forEach { p -> p.find(text)?.let { found += "${file.path}: ${it.value.take(24)}…" } }
            }
        assertTrue(found.joinToString("\n"), found.isEmpty())
    }
}
