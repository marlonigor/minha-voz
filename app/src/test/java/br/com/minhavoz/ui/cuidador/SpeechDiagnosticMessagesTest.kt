package br.com.minhavoz.ui.cuidador

import br.com.minhavoz.core.audio.RelatorioIntegridadeVoz
import br.com.minhavoz.core.audio.SpeechEngineState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Valida orientacoes acionaveis. Exemplo: diferenciar volume mudo de voz ausente. */
class SpeechDiagnosticMessagesTest {
    @Test
    fun shouldExplainAllSpeechStates(): Unit {
        assertEquals("Preparando voz...", speechStatusMessage(null))
        assertEquals("Preparando voz...", speechStatusMessage(SpeechEngineState.INITIALIZING))
        assertTrue(speechStatusMessage(SpeechEngineState.READY).contains("offline"))
        assertTrue(speechStatusMessage(SpeechEngineState.UNAVAILABLE).contains("Instale"))
        assertTrue(speechStatusMessage(SpeechEngineState.FAILED).contains("OUVIR"))
        assertTrue(speechStatusMessage(SpeechEngineState.RELEASED).contains("Reabra"))
    }

    @Test
    fun shouldExplainMediaVolumeAndUnknownStatus(): Unit {
        assertTrue(mediaVolumeMessage(true).contains("Aumente o volume de midia"))
        assertEquals("Volume de midia ativo.", mediaVolumeMessage(false))
        assertTrue(mediaVolumeMessage(null).contains("Confira"))
    }

    @Test
    fun shouldAvoidSuccessMessageWhileInitializing(): Unit {
        val report: RelatorioIntegridadeVoz = RelatorioIntegridadeVoz(
            emptyList(), true, false, SpeechEngineState.INITIALIZING, false
        )
        assertTrue(diagnosticSummary(null).contains("Verificando"))
        assertTrue(diagnosticSummary(report).contains("Preparando"))
    }

    @Test
    fun shouldWarnAboutMuteAndConfirmReadyResources(): Unit {
        val report: RelatorioIntegridadeVoz = RelatorioIntegridadeVoz(
            emptyList(), true, true, SpeechEngineState.READY, false
        )
        assertTrue(diagnosticSummary(report).contains("prontos"))
        assertTrue(diagnosticSummary(report.copy(mediaMuted = true)).contains("ATENCAO"))
    }
}
