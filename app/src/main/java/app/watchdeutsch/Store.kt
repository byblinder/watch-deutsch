package app.watchdeutsch

import android.content.Context
import org.json.JSONArray

data class Card(
    val word: String,
    val article: String?,
    val translation: String,
    val example: String,
    val exampleTranslation: String,
    val category: String,
) {
    val german = listOfNotNull(article, word).joinToString(" ")
}

/** A browsable set of cards: one article (der/die/das) or one topic. */
data class Group(val title: String, val matches: (Card) -> Boolean)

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
                    category = item.getString("category"),
                )
            }
        }
    }

    val groups: List<Group> by lazy {
        val articles = listOf("der", "die", "das").map { article ->
            Group(article) { it.article == article }
        }
        val topics = cards.map { it.category }.distinct().map { category ->
            Group(category) { it.category == category }
        }
        articles + topics
    }

    /** Cards of one group, or every card when [group] is null. */
    fun cardsIn(group: Group?): List<Card> = if (group == null) cards else cards.filter(group.matches)

    fun isKnown(card: Card): Boolean = prefs.getBoolean(KEY_KNOWN + card.word, false)

    fun markKnown(card: Card, known: Boolean) {
        prefs.edit().putBoolean(KEY_KNOWN + card.word, known).apply()
    }

    private companion object {
        const val KEY_KNOWN = "known_"
    }
}
