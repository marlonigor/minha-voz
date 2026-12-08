package br.com.minhavoz.core.audio

import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifica o asset real e o volume Android. Exemplo: volume zero deve gerar aviso ao cuidador. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidSpeechDiagnosticsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val audio: AudioManager = context.getSystemService(AudioManager::class.java)
    private val verifier: AndroidVerificadorRecursosVoz =
        AndroidVerificadorRecursosVoz(context, FakeSintetizadorVoz())

    @Test
    fun shouldDetectZeroMediaVolume(): Unit {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        val report: RelatorioIntegridadeVoz = verifier.verificar(emptyList())
        assertTrue(report.mediaMuted == true)
        assertTrue(report.possuiPendenciaCritica)
    }

    @Test
    fun shouldFindBundledUrgentAlertAndActiveVolume(): Unit {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)
        val report: RelatorioIntegridadeVoz = verifier.verificar(emptyList())
        assertTrue(report.alertaUrgentePresente)
        assertFalse(report.mediaMuted == true)
        assertFalse(report.possuiPendenciaCritica)
    }

    @Test
    fun shouldDetectMuteEvenWhenVolumeIsNonzero(): Unit {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        assertTrue(verifier.verificar(emptyList()).mediaMuted == true)
    }
}
