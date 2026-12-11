package br.com.minhavoz.core.audio

import android.content.Context
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import br.com.minhavoz.core.model.NivelUrgencia
import java.time.Duration
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** Valida o adaptador Android 34 e a voz offline. Exemplo: executar com bin/test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidSpeechEngineTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val speech: AndroidSintetizadorVoz = AndroidSintetizadorVoz(context)
    private val nativeEngine: TextToSpeech = ShadowTextToSpeech.getLastTextToSpeechInstance()

    @After
    fun releaseEngine(): Unit {
        speech.liberar()
    }

    @Test
    fun shouldRejectNetworkOnlyVoice(): Unit {
        addVoice(requiresNetwork = true)
        initialize()
        assertEquals(SpeechEngineState.UNAVAILABLE, speech.estado.value)
    }

    @Test
    fun shouldAcceptInstalledOfflineVoice(): Unit {
        addVoice(requiresNetwork = false)
        initialize()
        assertTrue(speech.disponivel)
        assertEquals(Locale("pt", "BR"), shadowOf(nativeEngine).currentLanguage)
    }

    @Test
    fun shouldReportInitializationFailure(): Unit {
        shadowOf(nativeEngine).onInitListener.onInit(TextToSpeech.ERROR)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(SpeechEngineState.UNAVAILABLE, speech.estado.value)
    }

    @Test
    fun shouldLimitInitializationWaitToTenSeconds(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10))
        assertEquals(SpeechEngineState.UNAVAILABLE, speech.estado.value)
        addVoice(requiresNetwork = false)
        initialize()
        assertFalse(speech.disponivel)
        assertTrue(shadowOf(nativeEngine).spokenTextList.isEmpty())
    }

    @Test
    fun shouldShutdownWithoutSpeakingAfterLateCallback(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        speech.liberar()
        initialize()
        assertEquals(SpeechEngineState.RELEASED, speech.estado.value)
        assertTrue(shadowOf(nativeEngine).isShutdown)
        assertTrue(shadowOf(nativeEngine).spokenTextList.isEmpty())
    }

    private fun addVoice(requiresNetwork: Boolean): Unit {
        val locale: Locale = Locale("pt", "BR")
        ShadowTextToSpeech.addLanguageAvailability(locale)
        ShadowTextToSpeech.addVoice(Voice("pt-br", locale, 300, 300, requiresNetwork, emptySet()))
    }

    private fun initialize(): Unit {
        shadowOf(nativeEngine).onInitListener.onInit(TextToSpeech.SUCCESS)
        shadowOf(Looper.getMainLooper()).idle()
    }
}
