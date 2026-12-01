package app.watchdeutsch

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer
import java.time.LocalDate
import kotlin.math.roundToInt

private const val NEW_CARDS_PER_DAY = 10
private const val RETRY_MILLIS = 10 * 60 * 1000L
private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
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

data class Phrase(val spanish: String, val german: String)

data class Situation(val title: String, val phrases: List<Phrase>)

private data class Srs(val ease: Double, val interval: Int, val reps: Int, val dueAt: Long)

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

    /** Due cards first, then today's remaining new cards. */
    fun queue(now: Long = System.currentTimeMillis()): List<Card> {
        val due = cards
            .mapNotNull { card -> load(card)?.takeIf { it.dueAt <= now }?.let { card to it.dueAt } }
            .sortedBy { it.second }
            .map { it.first }
        val fresh = cards.filter { load(it) == null }.take(NEW_CARDS_PER_DAY - newCardsToday())
        return due + fresh
    }

    /** SM-2, same as the web app, with "Otra vez" = 0 and "Bien" = 4. */
    fun review(card: Card, knewIt: Boolean, now: Long = System.currentTimeMillis()) {
        val previous = load(card)
        if (previous == null) countNewCard()
        val state = previous ?: Srs(ease = 2.5, interval = 0, reps = 0, dueAt = now)

        val next = if (!knewIt) {
            state.copy(interval = 0, reps = 0, dueAt = now + RETRY_MILLIS)
        } else {
            val reps = state.reps + 1
            val interval = when (reps) {
                1 -> 1
                2 -> 6
                else -> (state.interval * state.ease).roundToInt()
            }
            state.copy(interval = interval, reps = reps, dueAt = now + interval * DAY_MILLIS)
        }
        prefs.edit()
            .putString(card.word, "${next.ease}|${next.interval}|${next.reps}|${next.dueAt}")
            .apply()
    }

    /** Cards already seen at least once; the exam draws from these. */
    fun learned(): List<Card> = cards.filter { load(it) != null }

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

    private fun load(card: Card): Srs? {
        val parts = prefs.getString(card.word, null)?.split("|") ?: return null
        return Srs(parts[0].toDouble(), parts[1].toInt(), parts[2].toInt(), parts[3].toLong())
    }

    private fun newCardsToday(): Int =
        if (prefs.getLong(KEY_NEW_DAY, -1) == LocalDate.now().toEpochDay()) {
            prefs.getInt(KEY_NEW_COUNT, 0)
        } else {
            0
        }

    private fun countNewCard() {
        prefs.edit()
            .putLong(KEY_NEW_DAY, LocalDate.now().toEpochDay())
            .putInt(KEY_NEW_COUNT, newCardsToday() + 1)
            .apply()
    }

    private companion object {
        // Card words never start with an underscore, so these cannot collide.
        const val KEY_NEW_DAY = "_new_day"
        const val KEY_NEW_COUNT = "_new_count"
    }
}
