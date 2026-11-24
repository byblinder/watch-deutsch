package app.watchdeutsch

import android.content.Context
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

/** Offline Spanish speech recognition with the bundled Vosk small model. */
class OfflineSpanish(private val context: Context) {
    private var model: Model? = null
    private var service: SpeechService? = null
    private var recognizer: Recognizer? = null

    /** Copies the model out of the APK on first run, then loads it in the background. */
    fun load(onReady: () -> Unit) {
        StorageService.unpack(context, "model-es", "model-es", { loaded ->
            model = loaded
            onReady()
        }, { })
    }

    /** Listens until the first pause; [onDone] gets the phrase, or null if nothing was heard. */
    fun listen(onPartial: (String) -> Unit, onDone: (String?) -> Unit) {
        val loaded = model ?: return onDone(null)
        stop()
        var last = ""
        var finished = false
        fun finish(text: String?) {
            if (finished) return
            finished = true
            stop()
            onDone(text?.takeIf { it.isNotBlank() })
        }
        val rec = Recognizer(loaded, SAMPLE_RATE).also { recognizer = it }
        service = SpeechService(rec, SAMPLE_RATE).apply {
            startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String) {
                    val text = field(hypothesis, "partial")
                    if (text.isNotBlank() && text != last) {
                        last = text
                        onPartial(text)
                    }
                }

                override fun onResult(hypothesis: String) {
                    field(hypothesis, "text").ifBlank { null }?.let(::finish)
                }

                override fun onFinalResult(hypothesis: String) = finish(field(hypothesis, "text").ifBlank { last })
                override fun onError(exception: Exception) = finish(null)
                override fun onTimeout() = finish(last)
            }, TIMEOUT_MILLIS)
        }
    }

    fun stop() {
        service?.stop()
        service?.shutdown()
        service = null
        recognizer?.close()
        recognizer = null
    }

    /** Frees the model (~tens of MB); it reloads next time the search screen opens. */
    fun close() {
        stop()
        model?.close()
        model = null
    }

    private fun field(json: String, name: String) = JSONObject(json).optString(name)

    private companion object {
        const val SAMPLE_RATE = 16000f
        const val TIMEOUT_MILLIS = 8000
    }
}
