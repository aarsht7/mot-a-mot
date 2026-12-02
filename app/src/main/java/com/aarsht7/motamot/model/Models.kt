package com.aarsht7.motamot.model

import kotlinx.serialization.Serializable

@Serializable
data class Word(
    val id: String,
    val french: String,
    val english: String,
    val kind: String,
    val gender: String? = null,
    val topic: String,
    val example: String,
    val exampleEnglish: String,
    val note: String = "",
    val conjugations: Map<String, List<String>> = emptyMap(),
    val level: CefrLevel? = null,
    val informal: Boolean = false,
)

/** Suggested difficulty for the displayed meaning, not a proficiency assessment. */
@Serializable enum class CefrLevel(val description: String) {
    A1("Beginner"), A2("Elementary"), B1("Intermediate"),
    B2("Upper intermediate"), C1("Advanced"), C2("Proficient")
}

fun Word.matchesLevel(selected: CefrLevel?): Boolean = selected == null || level == selected

fun Word.matchesPractice(level: CefrLevel?, includeInformal: Boolean = true): Boolean =
    matchesLevel(level) && (includeInformal || !informal)

@Serializable
data class Deck(val schemaVersion: Int, val version: Int, val language: String, val words: List<Word>) {
    fun validated(): Deck = apply {
        require(schemaVersion == 1 && version > 0 && language == "fr-FR") { "Unsupported word deck" }
        require(words.isNotEmpty() && words.size <= 5000) { "Invalid deck size" }
        require(words.map { it.id }.toSet().size == words.size) { "Duplicate word IDs" }
        words.forEach { word ->
            require(word.id.matches(Regex("[a-z0-9-]{1,80}"))) { "Invalid word ID" }
            require(listOf(word.french, word.english, word.topic, word.example, word.exampleEnglish)
                .all { it.isNotBlank() && it.length <= 500 }) { "Incomplete word" }
            require(word.note.length <= 1000)
            require(word.kind in setOf("noun", "verb", "adjective", "adverb", "phrase"))
            require(if (word.kind == "noun") word.gender in setOf("m", "f", "m/f") else word.gender == null)
            require(word.conjugations.isEmpty() || word.kind == "verb")
            if (word.kind == "verb") require(word.conjugations.keys == TENSES.toSet()) { "Missing conjugation tenses" }
            word.conjugations.forEach { (tense, forms) ->
                require(tense in TENSES && forms.size == 6 && forms.all { it.isNotBlank() && it.length <= 160 })
            }
        }
    }
}

val TENSES = listOf("Présent", "Passé composé", "Imparfait", "Futur simple", "Conditionnel", "Subjonctif")

@Serializable enum class Knowledge { NEW, AGAIN, LEARNING, KNOWN }
@Serializable enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class StudyMode(val title: String) { DAILY("Daily mix"), LEARNING("Learning"), ALL("All words") }
enum class Destination(val title: String) { STUDY("Study"), WORDS("Words"), PROGRESS("Progress"), SETTINGS("Settings") }

@Serializable
data class Review(
    val knowledge: Knowledge = Knowledge.NEW,
    val successes: Int = 0,
    val dueAt: Long = 0,
    val reviews: Int = 0,
    val lastEventId: String = "",
)

@Serializable
data class Preferences(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val recallSeconds: Int = 12,
    val goal: Int = 15,
    val haptics: Boolean = true,
    val reducedMotion: Boolean = false,
    val showRatingButtons: Boolean = false,
    val reverse: Boolean = false,
    val practiceLevel: CefrLevel? = null,
    val includeInformal: Boolean = true,
)

@Serializable
data class LearningData(
    val schemaVersion: Int = 1,
    val reviews: Map<String, Review> = emptyMap(),
    val dailyCounts: Map<String, Int> = emptyMap(),
    val preferences: Preferences = Preferences(),
    val welcomed: Boolean = false,
    val widgetSessions: Map<Int, WidgetSession> = emptyMap(),
    val widgetRevision: Long = 0,
) {
    fun validated(): LearningData = apply {
        require(schemaVersion == 1 && reviews.size <= 10000 && dailyCounts.size <= 40000)
        require(widgetSessions.size <= 16 && widgetRevision >= 0)
        widgetSessions.forEach { (id, session) -> require(id > 0); session.validated() }
        require(preferences.recallSeconds in listOf(8, 12, 20, 30))
        require(preferences.goal in listOf(5, 15, 30))
        reviews.forEach { (id, r) ->
            require(id.matches(Regex("[a-z0-9-]{1,80}")))
            require(r.successes in 0..100000 && r.reviews in 0..1000000 && r.dueAt >= 0)
            require(r.lastEventId.length <= 80)
        }
        dailyCounts.forEach { (day, count) ->
            java.time.LocalDate.parse(day)
            require(count in 0..1000000)
        }
    }
}
