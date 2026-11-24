package app.watchdeutsch

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

/** On-device Spanish <-> German translation. Models download once, then work offline. */
class PhraseTranslator {
    private var spanishToGerman: Translator? = null
    private var germanToSpanish: Translator? = null

    /** Loads the Spanish model while the user is still speaking. */
    fun warmUp() {
        get(fromGerman = true).downloadModelIfNeeded()
        val translator = get(fromGerman = false)
        translator.downloadModelIfNeeded().onSuccessTask { translator.translate("hola") }
    }

    fun translate(text: String, fromGerman: Boolean, onResult: (String?) -> Unit) {
        val translator = get(fromGerman)
        translator.downloadModelIfNeeded()
            .onSuccessTask { translator.translate(text) }
            .addOnSuccessListener { onResult(it) }
            .addOnFailureListener { onResult(null) }
    }

    /** Frees the loaded models (tens of MB on the watch); they reload on next use. */
    fun close() {
        spanishToGerman?.close()
        germanToSpanish?.close()
        spanishToGerman = null
        germanToSpanish = null
    }

    private fun get(fromGerman: Boolean): Translator =
        if (fromGerman) {
            germanToSpanish ?: client(TranslateLanguage.GERMAN, TranslateLanguage.SPANISH).also { germanToSpanish = it }
        } else {
            spanishToGerman ?: client(TranslateLanguage.SPANISH, TranslateLanguage.GERMAN).also { spanishToGerman = it }
        }

    private fun client(source: String, target: String) = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(target)
            .build(),
    )
}
