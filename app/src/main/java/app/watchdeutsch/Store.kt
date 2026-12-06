package app.watchdeutsch

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer

private val MARKS = Regex("\\p{M}+")
private val PUNCTUATION = Regex("[^\\p{L}\\p{N} ]")
private val SPACES = Regex("\\s+")

data class Card(
    val word: String,
    val article: String?,
    val translation: String,
    val example: String,
    val exampleTranslation: String,
) {
    val german = listOfNotNull(article, word).joinToString(" ")
}

enum class Section(val title: String) {
    Der("der"),
    Die("die"),
    Das("das"),
    Verbs("Verbos"),
    Pronouns("Pronombres"),
    Useful("Útiles"),
}

private val PRONOUNS = setOf(
    "ich", "du", "er", "sie", "es", "wir", "ihr", "sie (Plural)", "Sie (Höflichkeitsform)",
    "mein / meine", "dein / deine",
)
private val NOT_VERBS = setOf("einverstanden", "morgen", "insofern")

fun sectionOf(card: Card): Section = when {
    card.article == "der" -> Section.Der
    card.article == "die" -> Section.Die
    card.article == "das" -> Section.Das
    card.word in PRONOUNS -> Section.Pronouns
    card.word == "sein" -> Section.Verbs
    card.word !in NOT_VERBS && listOf("en", "ln", "rn").any { card.word.endsWith(it) } -> Section.Verbs
    else -> Section.Useful
}

data class Phrase(val spanish: String, val german: String)

data class Situation(val title: String, val phrases: List<Phrase>)

class Store(private val context: Context) {
    private val prefs by lazy { context.getSharedPreferences("srs", Context.MODE_PRIVATE) }

    val cards: List<Card> by lazy {
        context.assets.open("cards.json").bufferedReader().use { reader ->
            val json = JSONArray(reader.readText())
            List(json.length()) { i ->
                val item = json.getJSONObject(i)
                Card(
                    word = item.getString("word"),
                    article = if (item.isNull("article")) null else item.getString("article"),
                    translation = item.getString("translation"),
                    example = item.getString("example_sentence"),
                    exampleTranslation = item.getString("example_translation"),
                )
            }
        }
    }

    val situations: List<Situation> by lazy {
        context.assets.open("situations.json").bufferedReader().use { reader ->
            val json = JSONArray(reader.readText())
            List(json.length()) { i ->
                val item = json.getJSONObject(i)
                val phrases = item.getJSONArray("phrases")
                Situation(
                    title = item.getString("title"),
                    phrases = List(phrases.length()) { p ->
                        val phrase = phrases.getJSONObject(p)
                        Phrase(phrase.getString("es"), phrase.getString("de"))
                    },
                )
            }
        }
    }

    fun cardsIn(section: Section?): List<Card> =
        if (section == null) cards else cards.filter { sectionOf(it) == section }

    fun isKnown(card: Card): Boolean = prefs.getBoolean(KEY_KNOWN + card.word, false)

    fun markKnown(card: Card, known: Boolean) {
        prefs.edit().putBoolean(KEY_KNOWN + card.word, known).apply()
    }

    fun search(query: String): List<Card> {
        val q = normalize(query)
        if (q.isEmpty()) return emptyList()
        return cards
            .mapNotNull { card -> rank(card, q)?.let { card to it } }
            .sortedBy { it.second }
            .take(12)
            .map { it.first }
    }

    /** Reviewed phrases win over machine translation. */
    fun reviewedTranslation(text: String, fromGerman: Boolean): String? {
        val key = phraseKey(text)
        return situations.asSequence()
            .flatMap { it.phrases }
            .firstOrNull { phraseKey(if (fromGerman) it.german else it.spanish) == key }
            ?.let { if (fromGerman) it.spanish else it.german }
    }

    private fun phraseKey(text: String): String =
        normalize(text).replace(PUNCTUATION, "").replace(SPACES, " ").trim()

    private fun rank(card: Card, q: String): Int? {
        val terms = listOf(card.word, card.german) + card.translation.split(",", "/", ";")
        val normalized = terms.map { normalize(it) }
        return when {
            normalized.any { it == q } -> 0
            normalized.any { it.startsWith(q) } -> 1
            normalized.any { q in it } -> 2
            else -> null
        }
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.trim().lowercase().replace("ß", "ss"), Normalizer.Form.NFD)
            .replace(MARKS, "")

    private companion object {
        const val KEY_KNOWN = "known_"
    }
}
