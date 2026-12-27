package at.gabl.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourcesCompletenessTest {

    private val allowedIdenticalInGermanAndEnglish = setOf(
        "next_pickup_date",
        "theme_system",
        "lang_de",
        "lang_en",
        "lang_sk",
        "lang_hu"
    )

    private fun parseStringsXml(relativeDir: String): Map<String, String> {
        val candidates = listOf(
            File("src/main/res/$relativeDir/strings.xml"),
            File("app/src/main/res/$relativeDir/strings.xml")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Missing strings.xml for $relativeDir")

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes.getNamedItem("name").nodeValue
            val value = el.textContent
            map[name] = value
        }
        return map
    }

    @Test
    fun `all locales define every string key and German has zero untranslated English fallbacks`() {
        val en = parseStringsXml("values")
        val de = parseStringsXml("values-de")
        val sk = parseStringsXml("values-sk")
        val hu = parseStringsXml("values-hu")

        assertTrue(en.isNotEmpty())
        assertEquals("German keys must match default keys 1:1", en.keys, de.keys)
        assertEquals("Slovak keys must match default keys 1:1", en.keys, sk.keys)
        assertEquals("Hungarian keys must match default keys 1:1", en.keys, hu.keys)

        for ((key, deText) in de) {
            assertFalse("German translation for '$key' must not be blank", deText.isBlank())
            if (key !in allowedIdenticalInGermanAndEnglish) {
                assertNotEquals(
                    "German string '$key' appears untranslated (identical to English): $deText",
                    en[key],
                    deText
                )
            }
        }
    }

    @Test
    fun `all JSON i18n entries have non-blank German primary text`() = kotlinx.coroutines.test.runTest {
        val dataset = TestAssetLoader.createRepository().getDataset()
        for (cal in dataset.calendars) {
            for (note in cal.general.notes) {
                assertFalse("Blank DE general note in ${cal.id}", note.de.isBlank())
                assertEquals(note.de, note.resolve("de"))
            }
            for (cat in cal.categories) {
                assertFalse("Blank DE category name in ${cal.id}/${cat.id}", cat.name.de.isBlank())
                assertEquals(cat.name.de, cat.name.resolve("de"))
                for (opt in cat.serviceOptions) {
                    assertFalse("Blank DE option label in ${cal.id}/${opt.id}", opt.label.de.isBlank())
                    assertEquals(opt.label.de, opt.label.resolve("de"))
                }
                for (grp in cat.groups) {
                    grp.intervalNote?.let {
                        assertFalse(it.de.isBlank())
                        assertEquals(it.de, it.resolve("de"))
                    }
                }
            }
        }
    }
}
