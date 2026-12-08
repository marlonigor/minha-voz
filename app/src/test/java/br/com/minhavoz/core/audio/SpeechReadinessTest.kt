package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.NivelUrgencia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valida a fila e o cancelamento sem motor Android. Exemplo: executar com bin/test. */
class SpeechReadinessTest {
    private val engine: FakeSpeechEngine = FakeSpeechEngine()
    private val speech: AndroidSintetizadorVoz = AndroidSintetizadorVoz(engine)

    @Test
    fun shouldKeepOnlyLatestPendingRequest(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        speech.falar("Ajuda", NivelUrgencia.URGENTE)
        assertTrue(engine.requests.isEmpty())
        engine.completeInitialization(true)
        assertEquals(listOf("Ajuda"), engine.requests.map { it.first })
        assertEquals(NivelUrgencia.URGENTE, engine.requests.single().second)
    }

    @Test
    fun shouldDiscardPendingSpeechWhenCardCloses(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        speech.parar()
        engine.completeInitialization(true)
        assertTrue(engine.requests.isEmpty())
        assertEquals(1, engine.stopCount)
    }

    @Test
    fun shouldIgnoreLateInitializationAfterRelease(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        speech.liberar()
        engine.completeInitialization(true)
        speech.falar("Ajuda", NivelUrgencia.URGENTE)
        assertTrue(engine.requests.isEmpty())
        assertEquals(SpeechEngineState.RELEASED, speech.estado.value)
        assertEquals(1, engine.releaseCount)
    }

    @Test
    fun shouldReportUnavailableEngineAndDiscardPendingRequest(): Unit {
        speech.falar("Agua", NivelUrgencia.NORMAL)
        engine.completeInitialization(false)
        speech.falar("Ajuda", NivelUrgencia.URGENTE)
        assertTrue(engine.requests.isEmpty())
        assertEquals(SpeechEngineState.UNAVAILABLE, speech.estado.value)
        assertFalse(speech.disponivel)
    }

    @Test
    fun shouldExposeRejectedSpeechAndAllowExplicitRetry(): Unit {
        engine.completeInitialization(true)
        engine.acceptsSpeech = false
        speech.falar("Agua", NivelUrgencia.NORMAL)
        assertEquals(SpeechEngineState.FAILED, speech.estado.value)
        engine.acceptsSpeech = true
        speech.falar("Agua", NivelUrgencia.NORMAL)
        assertTrue(speech.disponivel)
        assertEquals(2, engine.requests.size)
    }

    @Test
    fun shouldReportAsynchronousSpeechFailure(): Unit {
        engine.completeInitialization(true)
        speech.falar("Agua", NivelUrgencia.NORMAL)
        engine.completeSpeech(engine.requests.single().third, false)
        assertEquals(SpeechEngineState.FAILED, speech.estado.value)
    }

    @Test
    fun shouldIgnoreFailuresFromPreviousSpeech(): Unit {
        engine.completeInitialization(true)
        speech.falar("Agua", NivelUrgencia.NORMAL)
        val previous: String = engine.requests.single().third
        speech.falar("Ajuda", NivelUrgencia.URGENTE)
        engine.completeSpeech(previous, false)
        assertTrue(speech.disponivel)
        engine.completeSpeech(engine.requests.last().third, true)
        assertTrue(speech.disponivel)
    }

    @Test
    fun shouldIgnoreBlankTextAndCallbacksAfterStop(): Unit {
        engine.completeInitialization(true)
        speech.falar(" ", NivelUrgencia.NORMAL)
        assertTrue(engine.requests.isEmpty())
        speech.falar("Agua", NivelUrgencia.NORMAL)
        speech.parar()
        engine.completeSpeech(engine.requests.single().third, false)
        assertTrue(speech.disponivel)
    }
}
