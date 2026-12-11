package br.com.minhavoz.core.audio.recordings

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Inspeciona dados reais com APIs Android 26+. Exemplo: inspect(copiaPrivada) antes da previa. */
class AndroidAudioRecordingProbe : AudioRecordingProbe {
    override fun inspect(file: File): RecordingMetadata {
        val codec: String = inspectAudioTrack(file)
        val retriever: MediaMetadataRetriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val duration: Long = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            return RecordingMetadata(duration, codec)
        } finally {
            retriever.release()
        }
    }

    private fun inspectAudioTrack(file: File): String {
        val extractor: MediaExtractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            if (extractor.trackCount != 1) throw IOException("Arquivo recebido invalido; esperado um unico audio.")
            val codec: String = extractor.getTrackFormat(0).getString(MediaFormat.KEY_MIME).orEmpty()
            extractor.selectTrack(0)
            if (extractor.readSampleData(ByteBuffer.allocate(262_144), 0) <= 0) {
                throw IOException("Arquivo recebido sem audio legivel; escolha outra gravacao.")
            }
            return codec
        } finally {
            extractor.release()
        }
    }
}
