package br.com.minhavoz.core.audio.recordings

import java.io.File
import java.util.UUID

/** Restringe referencias a nomes gerados pelo app. Exemplo: usar noBackupFilesDir e cacheDir como raizes. */
class LocalVoiceRecordingPaths(private val privateRoot: File, private val cacheRoot: File) {
    /** Reserva um nome sem usar o nome pessoal do arquivo. Exemplo: newStagingReference(). */
    fun newStagingReference(): String = "pending-voice:${UUID.randomUUID()}.audio"

    /** Localiza apenas arquivos internos reconhecidos. Exemplo: resolve("local-voice:uuid.audio"). */
    fun resolve(reference: String): File? {
        val directory: File = when {
            reference.startsWith("pending-voice:") -> File(cacheRoot, "voice-imports")
            reference.startsWith("local-voice:") -> File(privateRoot, "voice-recordings")
            else -> return null
        }
        val name: String = reference.substringAfter(':')
        if (!VALID_NAME.matches(name)) return null
        val file: File = File(directory, name).canonicalFile
        return file.takeIf { it.parentFile == directory.canonicalFile }
    }

    /** Distingue uma importacao de um asset. Exemplo: isImported(card.arquivoVoz). */
    fun isImported(reference: String): Boolean = reference.startsWith("local-voice:")

    private companion object {
        val VALID_NAME: Regex = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.audio")
    }
}
