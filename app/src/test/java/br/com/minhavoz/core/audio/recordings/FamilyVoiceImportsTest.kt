package br.com.minhavoz.core.audio.recordings

import br.com.minhavoz.core.data.FakeCartaoRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

/** Valida persistencia e preservacao da voz anterior. Exemplo: confirmar apenas depois da previa. */
class FamilyVoiceImportsTest {
    private val cards: FakeCartaoRepository = FakeCartaoRepository(listOf(recordingTestCard()))
    private val files: FakeVoiceRecordingStore = FakeVoiceRecordingStore()
    private val imports: FamilyVoiceImports = FamilyVoiceImports(cards, files)

    @Test
    fun shouldLeaveSavedRecordingUntouchedUntilConfirmation(): Unit = runTest {
        val pending: PendingCardVoice = imports.prepare("agua", FakeRecordingSource())
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
        imports.confirm(pending)
        assertEquals("local-voice:1.audio", cards.obterPorId("agua")?.arquivoVoz)
        assertTrue(files.exists("local-voice:1.audio"))
        assertTrue("local-voice:previous.audio" in files.discarded)
    }

    @Test
    fun shouldPreserveSavedRecordingWhenImportFailsOrIsCancelled(): Unit = runTest {
        files.failStage = true
        assertSuspendThrows(IOException::class.java) { imports.prepare("agua", FakeRecordingSource()) }
        files.failStage = false
        val pending: PendingCardVoice = imports.prepare("agua", FakeRecordingSource())
        imports.discard(pending)
        assertFalse(files.exists(pending.recording.reference))
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldRejectStalePhraseWithoutInstallingRecording(): Unit = runTest {
        val pending: PendingCardVoice = imports.prepare("agua", FakeRecordingSource())
        cards.atualizarFrase("agua", "Outra frase.")
        assertSuspendThrows(IOException::class.java) { imports.confirm(pending) }
        assertEquals("", cards.obterPorId("agua")?.arquivoVoz)
        assertTrue(files.exists(pending.recording.reference))
    }

    @Test
    fun shouldRollBackPromotedCopyWhenDatabaseWriteFails(): Unit = runTest {
        val pending: PendingCardVoice = imports.prepare("agua", FakeRecordingSource())
        cards.failVoiceUpdate = true
        assertSuspendThrows(IllegalStateException::class.java) { imports.confirm(pending) }
        assertFalse(files.exists("local-voice:1.audio"))
        cards.failVoiceUpdate = false
        assertEquals("local-voice:previous.audio", cards.obterPorId("agua")?.arquivoVoz)
    }

    @Test
    fun shouldReturnToSyntheticWithoutChangingPhrase(): Unit = runTest {
        imports.useSyntheticVoice("agua")
        assertEquals("", cards.obterPorId("agua")?.arquivoVoz)
        assertEquals("Quero agua.", cards.obterPorId("agua")?.frase)
        assertTrue("local-voice:previous.audio" in files.discarded)
    }

    @Test
    fun shouldSupportEveryExistingCardAndNeverDeleteSharedVoice(): Unit = runTest {
        val ids: List<String> = listOf("agua", "comida", "remedio", "banheiro", "dor", "ajuda", "sim", "nao")
        cards.definirCartoes(ids.map { recordingTestCard(it) })
        imports.useSyntheticVoice("agua")
        assertTrue(files.discarded.isEmpty())
        for (id in ids) imports.confirm(imports.prepare(id, FakeRecordingSource()))
        assertTrue(cards.obterTodos().all { it.arquivoVoz.startsWith("local-voice:") })
    }

    /** assertThrows do JUnit nao aceita funcao suspend. Exemplo: assertSuspendThrows(IOException::class.java) { confirm(p) }. */
    private suspend fun <T : Throwable> assertSuspendThrows(expected: Class<T>, block: suspend () -> Unit): Unit {
        val erro: Throwable? = runCatching { block() }.exceptionOrNull()
        assertTrue("Esperava ${expected.simpleName}, veio $erro", expected.isInstance(erro))
    }
}
