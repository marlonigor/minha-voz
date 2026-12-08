package br.com.minhavoz.core.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.audio.recordings.AndroidVoiceAssetResolver
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/**
 * Implementacao nativa de [VerificadorRecursosVoz] que consulta os assets e o motor TTS (RF-09).
 *
 * Exemplo de uso:
 * ```kotlin
 * val verificador = AndroidVerificadorRecursosVoz(context, sintetizadorVoz)
 * val relatorio = verificador.verificar(cartoes)
 * ```
 */
class AndroidVerificadorRecursosVoz(
    private val context: Context,
    private val sintetizadorVoz: SintetizadorVoz
) : VerificadorRecursosVoz {

    private val voiceAssets: AndroidVoiceAssetResolver = AndroidVoiceAssetResolver(context)

    override val updates: Flow<Unit>
        get() = merge(sintetizadorVoz.estado.map { Unit }, observarVolume())

    override fun verificar(cartoes: List<Cartao>): RelatorioIntegridadeVoz {
        val ttsOk: Boolean = sintetizadorVoz.disponivel
        val alertaOk: Boolean = verificarAssetPresente(ARQUIVO_ALERTA_URGENTE)
        val listaStatus: List<StatusRecursoCartao> = cartoes.map { cartao ->
            StatusRecursoCartao(
                cartaoId = cartao.id,
                rotulo = cartao.rotulo,
                arquivoVoz = cartao.arquivoVoz,
                arquivoGravadoPresente = verificarAssetPresente(cartao.arquivoVoz),
                ttsDisponivel = ttsOk
            )
        }
        return RelatorioIntegridadeVoz(
            statusCartoes = listaStatus,
            alertaUrgentePresente = alertaOk,
            ttsDisponivel = ttsOk,
            speechState = sintetizadorVoz.estado.value,
            mediaMuted = verificarVolumeMidia()
        )
    }

    private fun verificarVolumeMidia(): Boolean? = try {
        val audioManager: AudioManager = context.getSystemService(AudioManager::class.java)
        audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ||
            audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
    } catch (_: RuntimeException) {
        null
    }

    private fun observarVolume(): Flow<Unit> = callbackFlow {
        val observador: ContentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean): Unit {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observador)
        awaitClose { context.contentResolver.unregisterContentObserver(observador) }
    }

    private fun verificarAssetPresente(nomeArquivo: String): Boolean {
        return voiceAssets.exists(nomeArquivo)
    }

    companion object {
        const val ARQUIVO_ALERTA_URGENTE: String = "alerta_urgente.ogg"
    }
}
