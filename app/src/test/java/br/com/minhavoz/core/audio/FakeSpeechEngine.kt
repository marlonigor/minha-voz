package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.NivelUrgencia

/** Simula o motor sem I/O. Exemplo: completeInitialization(true) para liberar a fala pendente. */
class FakeSpeechEngine : SpeechEngine {
    val requests: MutableList<Triple<String, NivelUrgencia, String>> = mutableListOf()
    var acceptsSpeech: Boolean = true
    var stopCount: Int = 0
    var releaseCount: Int = 0
    private var initialization: (Boolean) -> Unit = {}
    private var completion: (String, Boolean) -> Unit = { _, _ -> }

    override fun initialize(onInitialized: (Boolean) -> Unit, onFinished: (String, Boolean) -> Unit): Unit {
        initialization = onInitialized
        completion = onFinished
    }

    override fun speak(text: String, urgency: NivelUrgencia, identifier: String): Boolean {
        requests.add(Triple(text, urgency, identifier))
        return acceptsSpeech
    }

    override fun stop(): Unit {
        stopCount++
    }

    override fun release(): Unit {
        releaseCount++
    }

    /** Entrega a resposta de prontidao. Exemplo: completeInitialization(false) simula idioma ausente. */
    fun completeInitialization(success: Boolean): Unit {
        initialization(success)
    }

    /** Finaliza uma solicitacao. Exemplo: completeSpeech(id, false) simula erro assincrono. */
    fun completeSpeech(identifier: String, success: Boolean): Unit {
        completion(identifier, success)
    }
}
