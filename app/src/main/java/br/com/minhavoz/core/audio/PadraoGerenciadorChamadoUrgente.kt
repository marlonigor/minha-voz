package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.Cartao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Implementacao padrao de [GerenciadorChamadoUrgente] para controle ciclico de alarmes (RF-05, ADR-003).
 *
 * Exemplo de uso:
 * ```kotlin
 * val gerenciador = PadraoGerenciadorChamadoUrgente(audioPlayer, controladorVolume)
 * gerenciador.iniciarCicloUrgente(cartao, viewModelScope)
 * ```
 */
class PadraoGerenciadorChamadoUrgente(
    private val audioPlayer: CartaoAudioPlayer,
    private val controladorVolume: ControladorVolumeAlarme,
    private val intervaloRepeticaoMs: Long = 20_000L,
    private val maximoEmissoes: Int = 3,
    private val percentualVolumeMinimo: Float = 0.8f
) : GerenciadorChamadoUrgente {

    private var repeticaoJob: Job? = null
    private var cycleId: Long = 0L
    private var cycleActive: Boolean = false

    override val emExecucao: Boolean
        get() = cycleActive

    override fun iniciarCicloUrgente(cartao: Cartao, scope: CoroutineScope) {
        interromperExecucaoInterna()
        cycleActive = true
        val currentCycle: Long = cycleId
        controladorVolume.elevarParaMinimo(percentualVolumeMinimo)
        emitCard(cartao, currentCycle, maximoEmissoes <= 1)
        repeticaoJob = scope.launch {
            executarRepeticoesSeguintes(cartao, currentCycle)
        }
    }

    override fun reiniciarCicloUrgente(cartao: Cartao, scope: CoroutineScope) {
        iniciarCicloUrgente(cartao, scope)
    }

    override fun cancelarCicloUrgente() {
        interromperExecucaoInterna()
        audioPlayer.parar()
        controladorVolume.restaurarVolumeOriginal()
    }

    private fun interromperExecucaoInterna() {
        cycleId++
        cycleActive = false
        repeticaoJob?.cancel()
        repeticaoJob = null
    }

    private suspend fun executarRepeticoesSeguintes(cartao: Cartao, currentCycle: Long): Unit {
        var repeticoesRestantes: Int = maximoEmissoes - 1
        while (repeticoesRestantes > 0) {
            delay(intervaloRepeticaoMs)
            repeticoesRestantes--
            emitCard(cartao, currentCycle, repeticoesRestantes == 0)
        }
        repeticaoJob = null
    }

    private fun emitCard(card: Cartao, currentCycle: Long, lastEmission: Boolean): Unit {
        audioPlayer.reproduzir(card) {
            if (lastEmission && currentCycle == cycleId) finishCycle()
        }
    }

    private fun finishCycle(): Unit {
        cycleActive = false
        controladorVolume.restaurarVolumeOriginal()
    }
}
