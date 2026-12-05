package uz.itcode.ogoh.core.audio

import java.io.File
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Every phrase has a male recording (09 §1) and a TTS text in uz and ru (09 §1.1). */
class PhraseResourcesTest {
    private val res = File("src/main/res")

    @Test
    fun `every phrase has a recording`() {
        val missing = Phrase.entries.filterNot { File(res, "raw/v_m_${it.key}.ogg").isFile }
        assertTrue(missing.isEmpty(), "no recording: $missing")
    }

    @Test
    fun `every phrase has a text in both languages`() {
        for (dir in listOf("values", "values-ru")) {
            val xml = File(res, "$dir/strings.xml").readText()
            val missing = Phrase.entries.filterNot { xml.contains("name=\"voice_${it.key}\"") }
            assertTrue(missing.isEmpty(), "$dir: $missing")
        }
    }

    @Test
    fun `no recording without a phrase`() {
        val keys = Phrase.entries.map { "v_m_${it.key}.ogg" }.toSet()
        val extra = File(res, "raw").list().orEmpty().filter { it.startsWith("v_m_") && it !in keys }
        assertTrue(extra.isEmpty(), "unused: $extra")
    }
}
