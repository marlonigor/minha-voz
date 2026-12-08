package br.com.minhavoz.ui.cuidador

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import br.com.minhavoz.core.audio.recordings.PendingCardVoice
import br.com.minhavoz.core.audio.recordings.StagedVoiceRecording
import br.com.minhavoz.core.audio.recordings.recordingTestCard
import br.com.minhavoz.testing.ComposeHostActivityRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifica ordem e bloqueios do dialogo. Exemplo: USAR fica desabilitado antes de ouvir. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FamilyVoiceDialogTest {
    @get:Rule(order = 0) val activity: ComposeHostActivityRule = ComposeHostActivityRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test
    fun shouldRequirePreviewAndAllowCancelling(): Unit {
        var cancellations: Int = 0
        compose.setContent {
            FamilyVoiceDialog(VoiceImportUiState(card = recordingTestCard()), {}, {}, {}, {}, { cancellations++ })
        }
        compose.onNodeWithText("Usar neste cartao").assertIsNotEnabled()
        compose.onNodeWithText("Escolher audio").assertIsEnabled()
        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(1, cancellations)
    }

    @Test
    fun shouldExplainVoiceInvalidationBeforeEditingPhrase(): Unit {
        compose.setContent {
            ModoCuidadorScreen(null, listOf(recordingTestCard()), {}, {})
        }
        compose.onNodeWithText("EDITAR").performClick()
        compose.onNodeWithText("Alterar a frase faz este cartao voltar a voz sintetica ate importar uma nova gravacao.")
            .assertExists()
    }

    @Test
    fun shouldEnableConfirmationAfterCompletedPreview(): Unit {
        val pending: PendingCardVoice = PendingCardVoice("agua", "Quero agua.",
            StagedVoiceRecording("pending-voice:test.audio", 1000L, 3L))
        val state: VoiceImportUiState = VoiceImportUiState(card = recordingTestCard(), pending = pending, previewed = true)
        var confirmations: Int = 0
        compose.setContent { FamilyVoiceDialog(state, {}, {}, { confirmations++ }, {}, {}) }
        compose.onNodeWithText("Ouvir previa").assertIsEnabled()
        compose.onNodeWithText("Usar neste cartao").assertIsEnabled().performClick()
        assertEquals(1, confirmations)
    }
}
