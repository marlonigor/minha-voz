package br.com.minhavoz.core.audio.recordings

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.os.ParcelFileDescriptor
import java.io.File

/** Resolve assets e copias privadas sem aceitar caminhos externos. Exemplo: open(card.arquivoVoz). */
class AndroidVoiceAssetResolver(private val context: Context) {
    private val paths: LocalVoiceRecordingPaths = LocalVoiceRecordingPaths(context.noBackupFilesDir, context.cacheDir)

    /** Abre um descritor descartavel. Exemplo: open(reference)?.use para reproduzir. */
    fun open(reference: String): AssetFileDescriptor? = runCatching {
        if (reference.isBlank()) return null
        if (!reference.startsWith("local-voice:") && !reference.startsWith("pending-voice:")) {
            return context.assets.openFd(reference)
        }
        val file: File = paths.resolve(reference)?.takeIf { it.isFile } ?: return null
        AssetFileDescriptor(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), 0, file.length())
    }.getOrNull()

    /** Verifica ambas as fontes para o diagnostico. Exemplo: exists(card.arquivoVoz). */
    fun exists(reference: String): Boolean = open(reference)?.use { true } ?: false
}
