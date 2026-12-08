package br.com.minhavoz.core.audio

import android.content.Context
import android.media.MediaPlayer
import androidx.test.core.app.ApplicationProvider
import br.com.minhavoz.core.model.NivelUrgencia
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

/** Simula preparacao atrasada sem tocar audio fisico. Exemplo: cancelar antes de onPrepared. */
class FakeDelayedRecordingPlayback : ShadowMediaPlayer.MediaInfoProvider, ShadowMediaPlayer.CreateListener {
    lateinit var player: MediaPlayer
    lateinit var shadow: ShadowMediaPlayer

    override fun get(dataSource: DataSource): ShadowMediaPlayer.MediaInfo = ShadowMediaPlayer.MediaInfo(1000, 500)

    override fun onCreate(player: MediaPlayer, shadow: ShadowMediaPlayer): Unit {
        this.player = player
        this.shadow = shadow
        shadow.invalidStateBehavior = ShadowMediaPlayer.InvalidStateBehavior.ASSERT
    }
}

/** Protege o cancelamento da preparacao assincrona. Exemplo: onPrepared antigo nao pode reiniciar a previa. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecordingPlayerCancellationTest {
    @Test
    fun shouldIgnoreLatePreparedCallbackAfterStopping(): Unit {
        val fake: FakeDelayedRecordingPlayback = FakeDelayedRecordingPlayback()
        ShadowMediaPlayer.setMediaInfoProvider(fake)
        ShadowMediaPlayer.setCreateListener(fake)
        val context: Context = ApplicationProvider.getApplicationContext()
        val playback: AndroidVozGravadaPlayer = AndroidVozGravadaPlayer(context)
        assertTrue(playback.reproduzirArquivo("alerta_urgente.ogg", NivelUrgencia.NORMAL))
        val oldPrepared: MediaPlayer.OnPreparedListener = fake.shadow.onPreparedListener
        playback.parar()
        assertEquals(ShadowMediaPlayer.State.END, fake.shadow.state)
        oldPrepared.onPrepared(fake.player)
        assertFalse(fake.shadow.isReallyPlaying)
        playback.liberar()
    }
}
