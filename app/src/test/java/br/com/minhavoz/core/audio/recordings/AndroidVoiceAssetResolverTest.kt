package br.com.minhavoz.core.audio.recordings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifica as duas fontes reais no Android simulado. Exemplo: abrir a previa e a copia salva. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidVoiceAssetResolverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val paths: LocalVoiceRecordingPaths = LocalVoiceRecordingPaths(context.noBackupFilesDir, context.cacheDir)
    private val files: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths, FakeAudioRecordingProbe())
    private val resolver: AndroidVoiceAssetResolver = AndroidVoiceAssetResolver(context)

    @Test
    fun shouldOpenStagedAndSavedFilesWithTheirMeasuredLength(): Unit {
        val staged: StagedVoiceRecording = files.stage(FakeRecordingSource())
        assertTrue(resolver.exists(staged.reference))
        val saved: String = files.activate(staged.reference)
        resolver.open(saved)?.use { assertEquals(3L, it.length) }
            ?: error("Copia salva deveria abrir")
        assertFalse(resolver.exists(staged.reference))
        files.discard(saved)
        assertFalse(resolver.exists(saved))
    }

    @Test
    fun shouldRetainAssetSupportAndRejectInvalidPrivatePaths(): Unit {
        assertTrue(resolver.exists("alerta_urgente.ogg"))
        assertFalse(resolver.exists(""))
        assertNull(resolver.open("local-voice:../../outside"))
        assertNull(resolver.open("pending-voice:bad.audio"))
    }
}
