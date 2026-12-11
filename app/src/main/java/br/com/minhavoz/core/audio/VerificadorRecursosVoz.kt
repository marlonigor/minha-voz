package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.Cartao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Contrato para inspecao de recursos de audio e voz no inicio do app (RF-09).
 *
 * Exemplo de uso:
 * ```kotlin
 * val verificador: VerificadorRecursosVoz = ...
 * val relatorio = verificador.verificar(cartoes)
 * if (relatorio.possuiPendenciaCritica) {
 *     // Exibir aviso tecnico no modo cuidador
 * }
 * ```
 */
interface VerificadorRecursosVoz {

    /** Sinaliza mudancas sem consultar o banco. Exemplo: updates.collect para renovar o diagnostico. */
    val updates: Flow<Unit>
        get() = emptyFlow()

    /**
     * Executa a verificacao de presenca de arquivos de voz gravada, alerta urgente e TTS.
     */
    fun verificar(cartoes: List<Cartao>): RelatorioIntegridadeVoz
}
