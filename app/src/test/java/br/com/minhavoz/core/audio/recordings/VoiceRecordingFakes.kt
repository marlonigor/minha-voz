package br.com.minhavoz.core.audio.recordings

import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Fonte previsivel sem permissao ou arquivo externo. Exemplo: FakeRecordingSource(ByteArray(10)). */
class FakeRecordingSource(private val bytes: ByteArray = byteArrayOf(1, 2, 3)) : VoiceRecordingSource {
    override fun open(): InputStream = ByteArrayInputStream(bytes)
}

/** Simula metadados e arquivo ilegivel. Exemplo: definir durationMillis acima de 15000. */
class FakeAudioRecordingProbe : AudioRecordingProbe {
    var metadata: RecordingMetadata = RecordingMetadata(1200L, "audio/mpeg")
    var fail: Boolean = false
    override fun inspect(file: File): RecordingMetadata {
        if (fail) throw IOException("Audio simulado ilegivel")
        return metadata
    }
}

/** Armazena referencias em memoria para testar a confirmacao. Exemplo: injetar em FamilyVoiceImports. */
class FakeVoiceRecordingStore : VoiceRecordingStore {
    val references: MutableSet<String> = mutableSetOf()
    val discarded: MutableList<String> = mutableListOf()
    var failStage: Boolean = false
    private var sequence: Int = 0

    override fun stage(source: VoiceRecordingSource): StagedVoiceRecording {
        if (failStage) throw IOException("Falha simulada na importacao")
        val size: Long = source.open().use { it.readBytes().size.toLong() }
        val reference: String = "pending-voice:${++sequence}.audio"
        references.add(reference)
        return StagedVoiceRecording(reference, 1200L, size)
    }

    override fun activate(reference: String): String {
        if (!references.remove(reference)) throw IOException("Copia simulada ausente")
        val saved: String = reference.replaceFirst("pending-voice:", "local-voice:")
        references.add(saved)
        return saved
    }

    override fun exists(reference: String): Boolean = reference in references

    override fun discard(reference: String): Unit {
        discarded.add(reference)
        references.remove(reference)
    }
}

/** Cartao ficticio sem dados familiares. Exemplo: recordingTestCard("sim") para a barra fixa. */
fun recordingTestCard(id: String = "agua"): Cartao = Cartao(
    id = id, rotulo = id.uppercase(), frase = "Quero agua.", pictograma = "pictograma_agua",
    corFundoHex = "#1E88E5", corTextoHex = "#FFFFFF", urgencia = NivelUrgencia.NORMAL,
    arquivoVoz = "local-voice:previous.audio", posicao = 1, barraFixa = id == "sim"
)
