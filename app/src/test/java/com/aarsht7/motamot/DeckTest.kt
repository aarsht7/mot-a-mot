package com.aarsht7.motamot

import com.aarsht7.motamot.data.codec
import com.aarsht7.motamot.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import java.io.File

class DeckTest {
    private fun bundled() = codec.decodeFromString<Deck>(File("../content/deck.json").readText()).validated()
    @Test fun `bundled cards satisfy the on device contract`() {
        val deck = bundled()
        assertTrue(deck.words.isNotEmpty())
        assertTrue(deck.words.all { it.level != null })
        CefrLevel.entries.forEach { level ->
            val scoped = deck.words.filter { it.level == level }
            assertTrue("Enough cards at $level for a widget deck", scoped.size >= 15)
            assertTrue("Sentences at $level", scoped.any { it.kind == "phrase" && it.french.length > 25 })
            assertTrue("Informal entries at $level", scoped.any { it.informal && it.note.isNotBlank() })
            assertTrue("Other entries remain available at $level", scoped.any { !it.informal })
            assertTrue("Verbs at $level", scoped.any { it.kind == "verb" && it.conjugations.size == 6 })
        }
        assertTrue(deck.words.any { it.kind == "verb" })
        assertTrue(deck.words.filter { it.kind == "verb" }.all { it.gender == null && it.conjugations.size == 6 })
        assertEquals("f", deck.words.first { it.id == "eau" }.gender)
        assertEquals("apprenons", deck.words.first { it.id == "apprendre" }.conjugations["Présent"]?.get(3))
    }

    @Test fun `old decks and backups remain readable without level fields`() {
        val oldWord = """{"id":"legacy","french":"bonjour","english":"hello","kind":"phrase","topic":"Greetings","example":"Bonjour !","exampleEnglish":"Hello!"}"""
        val word = codec.decodeFromString<Word>(oldWord)
        assertNull(word.level)
        assertFalse(word.informal)
        assertTrue(word.matchesPractice(null, includeInformal = false))
        assertTrue(word.matchesLevel(null))
        assertFalse(word.matchesLevel(CefrLevel.A1))
        assertNull(codec.decodeFromString<LearningData>("""{"schemaVersion":1}""").validated().preferences.practiceLevel)
        assertTrue(codec.decodeFromString<LearningData>("""{"schemaVersion":1}""").validated().preferences.includeInformal)
        assertThrows(kotlinx.serialization.SerializationException::class.java) {
            codec.decodeFromString<Word>(oldWord.dropLast(1) + """, "level":"B3"}""")
        }
    }
    @Test fun `informal filters survive backups and reject invalid register metadata`() {
        val source = LearningData(preferences = Preferences(practiceLevel = CefrLevel.B2, includeInformal = false),
            reviews = mapOf("chelou" to Review(knowledge = Knowledge.LEARNING, reviews = 4)))
        val restored = codec.decodeFromString<LearningData>(codec.encodeToString(source)).validated()
        assertEquals(source, restored)
        val original = bundled().words.first { it.informal }
        val raw = codec.encodeToString(original).replace("\"informal\":true", "\"informal\":\"yes\"")
        assertThrows(kotlinx.serialization.SerializationException::class.java) { codec.decodeFromString<Word>(raw) }
    }
    @Test fun `invalid downloaded decks never replace offline data`() {
        val deck = bundled()
        assertThrows(IllegalArgumentException::class.java) { deck.copy(schemaVersion = 2).validated() }
        assertThrows(IllegalArgumentException::class.java) { deck.copy(words = deck.words + deck.words.first()).validated() }
        assertThrows(IllegalArgumentException::class.java) {
            deck.copy(words = listOf(deck.words.first().copy(gender = "m"))).validated()
        }
        assertThrows(IllegalArgumentException::class.java) {
            deck.copy(words = listOf(deck.words.first().copy(conjugations = mapOf("Présent" to listOf("x"))))).validated()
        }
        assertThrows(IllegalArgumentException::class.java) {
            val verb = deck.words.first { it.kind == "verb" }
            deck.copy(words = listOf(verb.copy(conjugations = verb.conjugations.filterKeys { it == "Présent" }))).validated()
        }
    }
    @Test fun `expanded vocabulary stays inside download limits and preserves legacy progress`() {
        val deck = bundled()
        assertTrue("At least 3000 additions to the original 230", deck.words.size >= 3230)
        assertTrue(File("../content/deck.json").length() <= 2 * 1024 * 1024)
        val legacy = LearningData(reviews = mapOf("apprendre" to Review(knowledge = Knowledge.KNOWN, reviews = 12)),
            preferences = Preferences(practiceLevel = CefrLevel.A1, includeInformal = false))
        val restored = codec.decodeFromString<LearningData>(codec.encodeToString(legacy)).validated()
        assertEquals(legacy, restored)
        assertTrue(deck.words.any { it.id == "apprendre" })
        assertTrue(deck.words.any { it.kind == "verb" && it.french == "savoir" && it.conjugations.size == 6 })
        assertTrue(deck.words.any { it.informal && it.french == "bosser" && it.note.isNotBlank() })
        assertTrue(deck.words.all { it.french.length <= 150 })
    }
    @Test fun `backups reject unsupported settings and invalid intervals`() {
        assertThrows(IllegalArgumentException::class.java) { LearningData(schemaVersion = 99).validated() }
        assertThrows(IllegalArgumentException::class.java) { LearningData(preferences = Preferences(recallSeconds = -1)).validated() }
        assertThrows(IllegalArgumentException::class.java) { LearningData(reviews = mapOf("word" to Review(dueAt = -1))).validated() }
    }
}
