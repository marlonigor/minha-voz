package br.com.minhavoz.core.audio.recordings

import android.content.ContentResolver
import android.net.Uri
import java.io.IOException
import java.io.InputStream

/** Le somente uma URI concedida pelo seletor Android. Exemplo: AndroidRecordingSource(resolver, uri). */
class AndroidRecordingSource(private val resolver: ContentResolver, private val uri: Uri) : VoiceRecordingSource {
    override fun open(): InputStream {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            throw IOException("Origem recebida invalida; escolha um audio pelo seletor do Android.")
        }
        return resolver.openInputStream(uri)
            ?: throw IOException("Arquivo recebido inacessivel; escolha um audio disponivel no aparelho.")
    }
}
