package br.com.minhavoz.core.audio

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import br.com.minhavoz.core.model.NivelUrgencia
import br.com.minhavoz.core.audio.recordings.AndroidVoiceAssetResolver

/**
 * Implementacao nativa de [VozGravadaPlayer] utilizando o MediaPlayer do Android e assets (ADR-003 item 1).
 *
 * Exemplo de uso:
 * ```kotlin
 * val player = AndroidVozGravadaPlayer(context, audioFocusController)
 * player.reproduzirArquivo("voz_agua.ogg", NivelUrgencia.NORMAL)
 * ```
 */
class AndroidVozGravadaPlayer(
    private val context: Context,
    private val audioFocusController: AudioFocusController? = null
) : VozGravadaPlayer {

    private var mediaPlayer: MediaPlayer? = null
    private val voiceAssets: AndroidVoiceAssetResolver = AndroidVoiceAssetResolver(context)

    override fun reproduzirArquivo(
        nomeArquivo: String,
        urgencia: NivelUrgencia,
        aoConcluir: () -> Unit,
        aoFalhar: () -> Unit
    ): Boolean {
        liberar()
        val afd: AssetFileDescriptor = abrirAsset(nomeArquivo) ?: return false
        val attributes: AudioAttributes = criarAtributosAudio(urgencia)

        return try {
            afd.use { iniciarMediaPlayer(it, attributes, aoConcluir, aoFalhar) }
            true
        } catch (_: Exception) {
            liberar()
            false
        }
    }

    override fun parar() {
        val player: MediaPlayer? = mediaPlayer
        mediaPlayer = null
        try {
            player?.reset()
        } catch (_: IllegalStateException) {
            // MediaPlayer em estado inconsistente sera liberado a seguir
        }
        player?.release()
        audioFocusController?.abandonarFoco()
    }

    override fun liberar() {
        parar()
    }

    private fun abrirAsset(nomeArquivo: String): AssetFileDescriptor? {
        return voiceAssets.open(nomeArquivo)
    }

    private fun criarAtributosAudio(urgencia: NivelUrgencia): AudioAttributes {
        val usage: Int = if (urgencia == NivelUrgencia.URGENTE) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_MEDIA
        }
        return AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private fun iniciarMediaPlayer(
        afd: AssetFileDescriptor,
        attributes: AudioAttributes,
        aoConcluir: () -> Unit,
        aoFalhar: () -> Unit
    ): Unit {
        val player: MediaPlayer = MediaPlayer()
        mediaPlayer = player
        player.setAudioAttributes(attributes)
        player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        player.setOnCompletionListener { finalizarArquivo(player, aoConcluir) }
        player.setOnErrorListener { _, _, _ ->
            finalizarArquivo(player, aoFalhar)
            true
        }
        startWhenPrepared(player, attributes)
        player.prepareAsync()
    }

    private fun startWhenPrepared(player: MediaPlayer, attributes: AudioAttributes): Unit {
        player.setOnPreparedListener {
            if (mediaPlayer === player) {
                audioFocusController?.solicitarFoco(attributes)
                player.start()
            }
        }
    }

    private fun finalizarArquivo(player: MediaPlayer, resposta: () -> Unit): Unit {
        if (mediaPlayer !== player) return
        mediaPlayer = null
        player.release()
        audioFocusController?.abandonarFoco()
        resposta()
    }
}
