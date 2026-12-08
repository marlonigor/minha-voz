package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.NivelUrgencia
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Implementacao fake de [SintetizadorVoz] para testes unitarios isolados.
 */
class FakeSintetizadorVoz(
    override var disponivel: Boolean = true
) : SintetizadorVoz {

    override val estado: MutableStateFlow<SpeechEngineState> = MutableStateFlow(
        if (disponivel) SpeechEngineState.READY else SpeechEngineState.UNAVAILABLE
    )

    val chamadasFalar: MutableList<Pair<String, NivelUrgencia>> = mutableListOf()
    var paradas: Int = 0
    var liberacoes: Int = 0

    override fun falar(texto: String, urgencia: NivelUrgencia, onComplete: () -> Unit): Unit {
        chamadasFalar.add(Pair(texto, urgencia))
        onComplete()
    }

    override fun parar() {
        paradas++
    }

    override fun liberar() {
        liberacoes++
    }
}
