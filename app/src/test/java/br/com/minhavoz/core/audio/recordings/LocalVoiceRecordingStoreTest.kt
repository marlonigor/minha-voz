package br.com.minhavoz.core.audio.recordings

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Exercita limites e arquivos temporarios reais. Exemplo: executar com bin/test. */
class LocalVoiceRecordingStoreTest {
    @get:Rule val temporary: TemporaryFolder = TemporaryFolder()
    private val probe: FakeAudioRecordingProbe = FakeAudioRecordingProbe()

    @Test
    fun shouldCopyThenActivateWithoutDependingOnOriginal(): Unit {
        val paths: LocalVoiceRecordingPaths = paths()
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths, probe)
        val staged: StagedVoiceRecording = store.stage(FakeRecordingSource())
        assertEquals(3L, staged.byteCount)
        assertEquals(1200L, staged.durationMillis)
        assertTrue(store.exists(staged.reference))
        val saved: String = store.activate(staged.reference)
        assertFalse(store.exists(staged.reference))
        assertTrue(store.exists(saved))
        assertEquals(listOf<Byte>(1, 2, 3), paths.resolve(saved)?.readBytes()?.toList())
        store.discard(saved)
        assertFalse(store.exists(saved))
    }

    @Test
    fun shouldRejectOversizedInputAndCleanTemporaryCopy(): Unit {
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths(), probe)
        assertThrows(IOException::class.java) { store.stage(FakeRecordingSource(ByteArray(5 * 1024 * 1024 + 1))) }
        assertEquals(0, File(temporary.root, "cache/voice-imports").listFiles()?.size ?: 0)
    }

    @Test
    fun shouldRejectEmptyAndUnreadableFiles(): Unit {
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths(), probe)
        assertThrows(IOException::class.java) { store.stage(FakeRecordingSource(ByteArray(0))) }
        probe.fail = true
        assertThrows(IOException::class.java) { store.stage(FakeRecordingSource()) }
        assertEquals(0, File(temporary.root, "cache/voice-imports").listFiles()?.size ?: 0)
    }

    @Test
    fun shouldRejectInvalidDurationAndUnsupportedCodecs(): Unit {
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths(), probe)
        for (duration in listOf(0L, -1L, 15_001L)) {
            probe.metadata = RecordingMetadata(duration, "audio/mpeg")
            assertThrows(IOException::class.java) { store.stage(FakeRecordingSource()) }
        }
        probe.metadata = RecordingMetadata(1000L, "video/avc")
        assertThrows(IOException::class.java) { store.stage(FakeRecordingSource()) }
    }

    @Test
    fun shouldAcceptAllPlannedCodecsAtDurationLimit(): Unit {
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths(), probe)
        for (codec in listOf("audio/mpeg", "audio/mp4a-latm", "audio/vorbis", "audio/opus")) {
            probe.metadata = RecordingMetadata(15_000L, codec)
            assertTrue(store.exists(store.stage(FakeRecordingSource()).reference))
        }
    }

    @Test
    fun shouldRejectTraversalAndUnknownReferences(): Unit {
        val paths: LocalVoiceRecordingPaths = paths()
        val store: LocalVoiceRecordingStore = LocalVoiceRecordingStore(paths, probe)
        assertEquals(null, paths.resolve("local-voice:../../outside.audio"))
        assertEquals(null, paths.resolve("https://example.com/audio.mp3"))
        assertFalse(store.exists("local-voice:bad.audio"))
        assertNotNull(paths.resolve(paths.newStagingReference()))
        assertThrows(IllegalArgumentException::class.java) { store.activate("local-voice:bad.audio") }
    }

    private fun paths(): LocalVoiceRecordingPaths = LocalVoiceRecordingPaths(
        File(temporary.root, "no-backup"), File(temporary.root, "cache")
    )
}
