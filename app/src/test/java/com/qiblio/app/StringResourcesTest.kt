package com.qiblio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Guards the "no silent fallback to another language" rule: every language folder must contain
 * exactly the same string keys as the English default, with the same format placeholders.
 */
class StringResourcesTest {

    private val resDir: File = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    private val placeholder = Regex("%(\\d+\\$)?[sd]")

    private fun parse(file: File): Pair<Map<String, String>, Int> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = mutableMapOf<String, String>()
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            strings[element.getAttribute("name")] = element.textContent
        }
        var months = 0
        val arrays = doc.getElementsByTagName("string-array")
        for (i in 0 until arrays.length) {
            val element = arrays.item(i) as Element
            if (element.getAttribute("name") == "hijri_months") {
                months = element.getElementsByTagName("item").length
            }
        }
        return strings to months
    }

    private fun languageFolders(): List<File> =
        resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values-") && File(f, "strings.xml").exists() }
            .orEmpty()
            .sortedBy { it.name }

    @Test
    fun all_twelve_languages_are_present() {
        val names = languageFolders().map { it.name.removePrefix("values-") }.toSet()
        val expected = setOf("tr", "ar", "de", "fr", "es", "ru", "ur", "in", "id", "ms", "fa", "bn")
        assertTrue("missing language folders: ${expected - names}", names.containsAll(expected))
    }

    @Test
    fun every_language_has_the_same_keys_and_placeholders_as_english() {
        val (base, baseMonths) = parse(File(resDir, "values/strings.xml"))
        assertEquals(12, baseMonths)
        val translatable = base.keys - "app_name"
        for (folder in languageFolders()) {
            val (strings, months) = parse(File(folder, "strings.xml"))
            assertEquals("${folder.name}: hijri_months", 12, months)
            val missing = translatable - strings.keys
            val extra = strings.keys - base.keys
            assertTrue("${folder.name} is missing $missing", missing.isEmpty())
            assertTrue("${folder.name} has unknown keys $extra", extra.isEmpty())
            for ((key, value) in strings) {
                assertTrue("${folder.name}: '$key' is empty", value.isNotBlank())
                val expected = placeholder.findAll(base.getValue(key)).map { it.value }.sorted().toList()
                val actual = placeholder.findAll(value).map { it.value }.sorted().toList()
                assertEquals("${folder.name}: placeholders of '$key'", expected, actual)
            }
        }
    }
}
