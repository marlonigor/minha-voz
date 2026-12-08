package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.NivelUrgencia

/** Isola o motor nativo para simular inicializacao e falhas. Exemplo: injetar em AndroidSintetizadorVoz. */
interface SpeechEngine {
    /** Informa prontidao e resultado por identificador. Exemplo: initialize(onReady, onResult). */
    fun initialize(onInitialized: (Boolean) -> Unit, onFinished: (String, Boolean) -> Unit): Unit

    /** Retorna se o motor aceitou a fala. Exemplo: speak("Agua", NORMAL, "1"). */
    fun speak(text: String, urgency: NivelUrgencia, identifier: String): Boolean

    /** Cancela a fala corrente. Exemplo: stop() ao fechar um cartao. */
    fun stop(): Unit

    /** Encerra o motor. Exemplo: release() ao destruir o ViewModel. */
    fun release(): Unit
}

/** Estado observavel da voz. Exemplo: INITIALIZING evita anunciar falha antes da resposta do motor. */
enum class SpeechEngineState {
    INITIALIZING, READY, UNAVAILABLE, FAILED, RELEASED
}
