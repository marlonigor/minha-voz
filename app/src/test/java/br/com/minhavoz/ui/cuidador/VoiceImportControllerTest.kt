package br.com.minhavoz.ui.cuidador

import br.com.minhavoz.core.audio.FakeVozGravadaPlayer
import br.com.minhavoz.core.audio.recordings.FakeRecordingSource
import br.com.minhavoz.core.audio.recordings.FakeVoiceRecordingStore
import br.com.minhavoz.core.audio.recordings.FamilyVoiceImports
import br.com.minhavoz.core.audio.recordings.recordingTestCard
import br.com.minhavoz.core.data.FakeCartaoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Exercita o fluxo sem seletor ou audio fisico. Exemplo: confirmar exige previa concluida. */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceImportControllerTest {
    private val dispatcher = StandardTestDispatcher()
    private val cards: FakeCartaoRepository = FakeCartaoRepository(listOf(recordingTestCard()))
    private val files: FakeVoiceRecordingStore = FakeVoiceRecordingStore()
    private val preview: FakeVozGravadaPlayer = FakeVozGravadaPlayer()
    private val controller: VoiceImportController = VoiceImportController(FamilyVoiceImports(cards, files), preview, dispatcher)

    @Before
    fun setUpDispatcher(): Unit { Dispatchers.setMain(dispatcher) }

    @After
    fun resetDispatcher(): Unit { Dispatchers.resetMain() }

    @Test
    fun shouldRequireCompletedPreviewBeforeSaving(): Unit = runTest {
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        assertTrue(controller.state.value.busy)
        runCurrent()
        var changes: Int = 0
        controller.confirm(this) { changes++ }
        assertEquals(0, changes)
        controller.preview()
        assertTrue(controller.state.value.previewed)
        controller.confirm(this) { changes++ }
        runCurrent()
        assertEquals(1, changes)
        assertNull(controller.state.value.card)
        assertEquals("local-voice:1.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldKeepPreviousVoiceWhenPreviewFails(): Unit = runTest {
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        runCurrent()
        preview.simularSucesso = false
        controller.preview()
        controller.confirm(this) { error("Confirmacao nao deveria ocorrer") }
        assertFalse(controller.state.value.previewed)
        assertTrue(controller.state.value.message.orEmpty().contains("ouvir"))
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldDiscardLateImportAfterCancellation(): Unit = runTest {
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        controller.cancel(this)
        runCurrent()
        assertNull(controller.state.value.card)
        assertTrue(files.references.isEmpty())
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldIgnoreStalePreviewAfterCancellation(): Unit = runTest {
        preview.concluirAutomaticamente = false
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        runCurrent()
        controller.preview()
        val oldCallback: () -> Unit = preview.aoConcluirPendente
        controller.cancel(this)
        oldCallback()
        runCurrent()
        assertFalse(controller.state.value.previewed)
        assertNull(controller.state.value.pending)
        assertTrue(files.references.isEmpty())
    }

    @Test
    fun shouldKeepSavedVoiceWhenFileCannotBeImported(): Unit = runTest {
        files.failStage = true
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        runCurrent()
        assertFalse(controller.state.value.busy)
        assertNull(controller.state.value.pending)
        assertTrue(controller.state.value.message.orEmpty().contains("15 segundos"))
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldIgnoreStoppedPreviewCompletionEvenAfterRestart(): Unit = runTest {
        preview.concluirAutomaticamente = false
        controller.open(recordingTestCard(), this)
        controller.prepare(FakeRecordingSource(), this)
        runCurrent()
        controller.preview()
        val oldCallback: () -> Unit = preview.aoConcluirPendente
        controller.stopPreview()
        controller.preview()
        oldCallback()
        assertFalse(controller.state.value.previewed)
        assertTrue(controller.state.value.previewing)
        preview.aoConcluirPendente()
        assertTrue(controller.state.value.previewed)
    }

    @Test
    fun shouldRemoveVoiceAndStopPreviewWhenRequested(): Unit = runTest {
        controller.open(recordingTestCard(), this)
        var changes: Int = 0
        controller.useSynthetic(this) { changes++ }
        runCurrent()
        assertEquals("", cards.obterPorId("agua")?.arquivoVoz)
        assertEquals(1, changes)
        controller.stopPreview()
        controller.release()
        assertEquals(1, preview.liberacoes)
    }
}
