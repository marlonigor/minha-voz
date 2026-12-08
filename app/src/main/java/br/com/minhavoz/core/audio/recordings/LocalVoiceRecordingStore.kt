package br.com.minhavoz.core.audio.recordings

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Valida antes de substituir qualquer gravacao. Exemplo: stage, previa e activate apos confirmacao. */
class LocalVoiceRecordingStore(
    private val paths: LocalVoiceRecordingPaths,
    private val probe: AudioRecordingProbe
) : VoiceRecordingStore {
    override fun stage(source: VoiceRecordingSource): StagedVoiceRecording {
        val reference: String = paths.newStagingReference()
        val file: File = requireFile(reference)
        try {
            ensureDirectory(file.parentFile)
            val bytes: Long = source.open().use { input -> file.outputStream().use { copyBounded(input, it) } }
            val metadata: RecordingMetadata = probe.inspect(file)
            validateMetadata(metadata)
            return StagedVoiceRecording(reference, metadata.durationMillis, bytes)
        } catch (failure: Exception) {
            file.delete()
            throw failure
        }
    }

    override fun activate(reference: String): String {
        require(reference.startsWith("pending-voice:")) { "Referencia recebida invalida; esperado audio temporario." }
        val source: File = requireFile(reference)
        val destination: String = reference.replaceFirst("pending-voice:", "local-voice:")
        val target: File = requireFile(destination)
        ensureDirectory(target.parentFile)
        if (!source.isFile || target.exists() || !source.renameTo(target)) {
            throw IOException("Nao foi possivel salvar o audio escolhido. A gravacao anterior foi mantida.")
        }
        return destination
    }

    override fun exists(reference: String): Boolean = paths.resolve(reference)?.isFile == true

    override fun discard(reference: String): Unit {
        paths.resolve(reference)?.delete()
    }

    private fun copyBounded(input: InputStream, output: OutputStream): Long {
        val buffer: ByteArray = ByteArray(8192)
        var total: Long = 0L
        var count: Int = input.read(buffer)
        while (count >= 0) {
            total += count
            if (total > MAX_BYTES) throw IOException("Audio recebido com mais de 5 MB; escolha um arquivo de ate 5 MB.")
            output.write(buffer, 0, count)
            count = input.read(buffer)
        }
        if (total == 0L) throw IOException("Arquivo recebido vazio; escolha um audio MP3, M4A/AAC ou OGG.")
        return total
    }

    private fun validateMetadata(metadata: RecordingMetadata): Unit {
        if (metadata.codec !in SUPPORTED_CODECS) {
            throw IOException("Formato recebido nao aceito; escolha MP3, M4A/AAC ou OGG reproduzivel.")
        }
        if (metadata.durationMillis !in 1L..MAX_DURATION_MILLIS) {
            throw IOException("Duracao recebida: ${metadata.durationMillis} ms; esperado audio de ate 15 segundos.")
        }
    }

    private fun requireFile(reference: String): File = paths.resolve(reference)
        ?: throw IOException("Referencia recebida invalida; esperado arquivo interno gerado pelo aplicativo.")

    private fun ensureDirectory(directory: File?): Unit {
        if (directory == null || (!directory.isDirectory && !directory.mkdirs())) {
            throw IOException("Armazenamento indisponivel; esperado espaco para uma copia do audio.")
        }
    }

    private companion object {
        const val MAX_BYTES: Long = 5_000_000L
        const val MAX_DURATION_MILLIS: Long = 15_000L
        val SUPPORTED_CODECS: Set<String> = setOf("audio/mpeg", "audio/mp4a-latm", "audio/vorbis", "audio/opus")
    }
}
