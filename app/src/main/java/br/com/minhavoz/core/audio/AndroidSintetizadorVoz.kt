package br.com.minhavoz.core.audio

import android.content.Context
import br.com.minhavoz.core.model.NivelUrgencia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementacao nativa de [SintetizadorVoz] utilizando TextToSpeech do Android em pt-BR (ADR-003 item 2).
 *
 * Exemplo de uso:
 * ```kotlin
 * val sintetizador = AndroidSintetizadorVoz(context, audioFocusController)
 * sintetizador.falar("Eu quero água, por favor.", NivelUrgencia.NORMAL)
 * ```
 *
 * Sintese pt-BR que preserva somente o pedido mais recente durante a inicializacao (RF-04).
 * Exemplo: AndroidSintetizadorVoz(context).falar("Quero agua.", NivelUrgencia.NORMAL).
 */
class AndroidSintetizadorVoz(private val motor: SpeechEngine) : SintetizadorVoz {
    private val estadoMutavel: MutableStateFlow<SpeechEngineState> =
        MutableStateFlow(SpeechEngineState.INITIALIZING)
    override val estado: StateFlow<SpeechEngineState> = estadoMutavel.asStateFlow()
    private var pedidoPendente: SpeechRequest? = null
    private var activeCompletion: () -> Unit = {}
    private var identificadorAtivo: String? = null
    private var sequencia: Long = 0L
    private var motorPronto: Boolean = false

    /** Cria o adaptador nativo. Exemplo: AndroidSintetizadorVoz(context, controladorFoco). */
    constructor(context: Context, audioFocusController: AudioFocusController? = null) :
        this(AndroidSpeechEngine(context, audioFocusController))

    override val disponivel: Boolean
        get() = estado.value == SpeechEngineState.READY

    init {
        motor.initialize(::concluirInicializacao, ::concluirFala)
    }

    @Synchronized
    override fun falar(texto: String, urgencia: NivelUrgencia, onComplete: () -> Unit): Unit {
        if (texto.isBlank() || estado.value == SpeechEngineState.RELEASED) return
        if (estado.value == SpeechEngineState.INITIALIZING) {
            pedidoPendente = SpeechRequest(texto, urgencia, onComplete)
            return
        }
        if (!motorPronto) {
            onComplete()
            return
        }
        speakReadyRequest(texto, urgencia, onComplete)
    }

    private fun speakReadyRequest(text: String, urgency: NivelUrgencia, completion: () -> Unit): Unit {
        val identificador: String = "minhavoz_${++sequencia}"
        identificadorAtivo = identificador
        activeCompletion = completion
        estadoMutavel.value = SpeechEngineState.READY
        val accepted: Boolean = runCatching { motor.speak(text, urgency, identificador) }.getOrDefault(false)
        if (!accepted) concluirFala(identificador, false)
    }

    @Synchronized
    override fun parar(): Unit {
        pedidoPendente = null
        identificadorAtivo = null
        activeCompletion = {}
        motor.stop()
    }

    @Synchronized
    override fun liberar(): Unit {
        parar()
        motorPronto = false
        estadoMutavel.value = SpeechEngineState.RELEASED
        motor.release()
    }

    @Synchronized
    private fun concluirInicializacao(sucesso: Boolean): Unit {
        if (estado.value != SpeechEngineState.INITIALIZING) return
        motorPronto = sucesso
        estadoMutavel.value = if (sucesso) SpeechEngineState.READY else SpeechEngineState.UNAVAILABLE
        val pedido: SpeechRequest? = pedidoPendente
        pedidoPendente = null
        if (pedido == null) return
        if (sucesso) falar(pedido.text, pedido.urgency, pedido.onComplete) else pedido.onComplete()
    }

    @Synchronized
    private fun concluirFala(identificador: String, sucesso: Boolean): Unit {
        if (identificador != identificadorAtivo) return
        identificadorAtivo = null
        if (!sucesso) estadoMutavel.value = SpeechEngineState.FAILED
        val completion: () -> Unit = activeCompletion
        activeCompletion = {}
        completion()
    }
}

private data class SpeechRequest(
    val text: String,
    val urgency: NivelUrgencia,
    val onComplete: () -> Unit
)
