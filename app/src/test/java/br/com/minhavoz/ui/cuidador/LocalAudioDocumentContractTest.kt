package br.com.minhavoz.ui.cuidador

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Confirma o seletor nativo e o pedido de arquivos locais. Exemplo: nao solicitar acesso amplo ao aparelho. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalAudioDocumentContractTest {
    @Test
    fun shouldRequestLocalAudioDocuments(): Unit {
        val context: Context = ApplicationProvider.getApplicationContext()
        val intent: Intent = LocalAudioDocumentContract().createIntent(context, arrayOf("audio/mpeg", "audio/ogg"))
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.action)
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY, false))
        assertTrue(intent.hasCategory(Intent.CATEGORY_OPENABLE))
        assertEquals(listOf("audio/mpeg", "audio/ogg"), intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList())
    }
}
