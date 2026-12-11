package br.com.minhavoz.core.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import br.com.minhavoz.core.model.NivelUrgencia
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Reproduz a perda do primeiro pedido antes do TTS inicializar. Exemplo: abrir e tocar AGUA. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InicializacaoSinteseVozTest {
    @Test
    fun deveFalarPedidoPendenteAoConcluirInicializacao(): Unit {
        ShadowTextToSpeech.addLanguageAvailability(Locale("pt", "BR"))
        ShadowTextToSpeech.addVoice(Voice("pt-br-local", Locale("pt", "BR"), 300, 300, false, emptySet()))
        val context: Context = ApplicationProvider.getApplicationContext()
        val sintetizador: AndroidSintetizadorVoz = AndroidSintetizadorVoz(context)
        val motor: TextToSpeech = ShadowTextToSpeech.getLastTextToSpeechInstance()
        sintetizador.falar("Quero agua.", NivelUrgencia.NORMAL)
        shadowOf(motor).onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Quero agua.", shadowOf(motor).lastSpokenText)
        sintetizador.liberar()
    }
}
