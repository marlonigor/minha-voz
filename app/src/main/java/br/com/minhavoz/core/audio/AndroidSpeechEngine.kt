package br.com.minhavoz.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import br.com.minhavoz.core.model.NivelUrgencia
import java.util.Locale

/** Adapta o TTS offline e limita a espera inicial. Exemplo: AndroidSpeechEngine(context). */
class AndroidSpeechEngine(
    private val context: Context,
    private val audioFocusController: AudioFocusController? = null
) : SpeechEngine {
    private val handler: Handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var released: Boolean = false
    private var initializationFinished: Boolean = false
    private var activeIdentifier: String? = null
    private var initializationCallback: (Boolean) -> Unit = {}
    private var speechCallback: (String, Boolean) -> Unit = { _, _ -> }
    private val initializationDeadline: Runnable = Runnable { finishInitialization(false) }
    private val speechDeadline: Runnable = Runnable {
        val identifier: String? = activeIdentifier
        runCatching { tts?.stop() }
        if (identifier != null) finishSpeech(identifier, false)
    }

    override fun initialize(onInitialized: (Boolean) -> Unit, onFinished: (String, Boolean) -> Unit): Unit {
        initializationCallback = onInitialized
        speechCallback = onFinished
        handler.postDelayed(initializationDeadline, 10_000L)
        // A fila principal evita o callback antes da atribuicao do construtor do TTS.
        runCatching {
            tts = TextToSpeech(context) { status -> handler.post { configureEngine(status) } }
        }.onFailure { finishInitialization(false) }
    }

    override fun speak(text: String, urgency: NivelUrgencia, identifier: String): Boolean {
        val engine: TextToSpeech = tts ?: return false
        if (released) return false
        activeIdentifier = identifier
        handler.removeCallbacks(speechDeadline)
        val accepted: Boolean = runCatching { submitSpeech(engine, text, urgency, identifier) }
            .getOrDefault(false)
        if (accepted) handler.postDelayed(speechDeadline, 30_000L) else finishSpeech(identifier, false)
        return accepted
    }

    private fun submitSpeech(
        engine: TextToSpeech,
        text: String,
        urgency: NivelUrgencia,
        identifier: String
    ): Boolean {
        val attributes: AudioAttributes = audioAttributes(urgency)
        engine.setAudioAttributes(attributes)
        audioFocusController?.solicitarFoco(attributes)
        val parameters: Bundle = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, audioStream(urgency))
        }
        return engine.speak(text, TextToSpeech.QUEUE_FLUSH, parameters, identifier) ==
            TextToSpeech.SUCCESS
    }

    override fun stop(): Unit {
        activeIdentifier = null
        handler.removeCallbacks(speechDeadline)
        runCatching { tts?.stop() }
        audioFocusController?.abandonarFoco()
    }

    override fun release(): Unit {
        released = true
        handler.removeCallbacksAndMessages(null)
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun configureEngine(status: Int): Unit {
        if (released || initializationFinished) return
        val ready: Boolean = runCatching {
            status == TextToSpeech.SUCCESS && configureOfflineVoice()
        }.getOrDefault(false)
        if (ready) registerCompletionListener()
        finishInitialization(ready)
    }

    private fun configureOfflineVoice(): Boolean {
        val engine: TextToSpeech = tts ?: return false
        val locale: Locale = Locale("pt", "BR")
        if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) return false
        val voice: Voice = engine.voices?.firstOrNull {
            it.locale == locale && !it.isNetworkConnectionRequired
        } ?: return false
        return engine.setVoice(voice) == TextToSpeech.SUCCESS
    }

    private fun finishInitialization(success: Boolean): Unit {
        if (released || initializationFinished) return
        initializationFinished = true
        handler.removeCallbacks(initializationDeadline)
        initializationCallback(success)
    }

    private fun registerCompletionListener(): Unit {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?): Unit = Unit
            override fun onDone(utteranceId: String?): Unit = publishResult(utteranceId, true)
            @Deprecated("Callback legado exigido pelo Android")
            override fun onError(utteranceId: String?): Unit = publishResult(utteranceId, false)
            override fun onError(utteranceId: String?, errorCode: Int): Unit =
                publishResult(utteranceId, false)
        })
    }

    private fun publishResult(identifier: String?, success: Boolean): Unit {
        if (identifier == null) return
        handler.post { finishSpeech(identifier, success) }
    }

    private fun finishSpeech(identifier: String, success: Boolean): Unit {
        if (released || activeIdentifier != identifier) return
        activeIdentifier = null
        handler.removeCallbacks(speechDeadline)
        audioFocusController?.abandonarFoco()
        speechCallback(identifier, success)
    }

    private fun audioAttributes(urgency: NivelUrgencia): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (urgency == NivelUrgencia.URGENTE) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private fun audioStream(urgency: NivelUrgencia): Int =
        if (urgency == NivelUrgencia.URGENTE) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC
}
