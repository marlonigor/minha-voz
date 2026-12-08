package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia

/**
 * Orquestra a reproducao de audio priorizando a voz gravada (.ogg)
 * e acionando o sintetizador de voz (TTS) como reserva defensiva (RF-04 e ADR-003).
 *
 * Exemplo de uso:
 * ```kotlin
 * val orquestrador = OrquestradorAudioCartao(vozGravadaPlayer, sintetizadorVoz)
 * orquestrador.reproduzir(cartao)
 * ```
 */
class OrquestradorAudioCartao(
    private val vozGravadaPlayer: VozGravadaPlayer,
    private val sintetizadorVoz: SintetizadorVoz
) : CartaoAudioPlayer {

    private var sequencia: Long = 0L

    override fun reproduzir(cartao: Cartao, onComplete: () -> Unit): Unit {
        parar()
        val emissao: Long = sequencia
        if (cartao.urgencia != NivelUrgencia.URGENTE) {
            reproduzirFrase(cartao, emissao, onComplete)
            return
        }
        val continuar: () -> Unit = {
            if (emissao == sequencia) reproduzirFrase(cartao, emissao, onComplete)
        }
        val iniciou: Boolean = vozGravadaPlayer.reproduzirArquivo(
            AndroidVerificadorRecursosVoz.ARQUIVO_ALERTA_URGENTE,
            NivelUrgencia.URGENTE,
            aoConcluir = continuar,
            aoFalhar = continuar
        )
        if (!iniciou) continuar()
    }

    private fun reproduzirFrase(cartao: Cartao, emissao: Long, onComplete: () -> Unit): Unit {
        if (emissao != sequencia) return
        val sucessoGravado: Boolean = vozGravadaPlayer.reproduzirArquivo(
            nomeArquivo = cartao.arquivoVoz,
            urgencia = cartao.urgencia,
            aoConcluir = { if (emissao == sequencia) onComplete() },
            aoFalhar = { falarReserva(cartao, emissao, onComplete) }
        )
        if (sucessoGravado) {
            return
        }
        falarReserva(cartao, emissao, onComplete)
    }

    private fun falarReserva(cartao: Cartao, emissao: Long, onComplete: () -> Unit): Unit {
        if (emissao != sequencia) return
        sintetizadorVoz.falar(cartao.frase, cartao.urgencia) {
            if (emissao == sequencia) onComplete()
        }
    }

    override fun parar() {
        sequencia++
        vozGravadaPlayer.parar()
        sintetizadorVoz.parar()
    }

    override fun liberar() {
        sequencia++
        vozGravadaPlayer.liberar()
        sintetizadorVoz.liberar()
    }
}
