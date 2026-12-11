package br.com.minhavoz.core.audio.recordings

import java.io.File
import java.io.InputStream

/** Abre apenas o documento escolhido. Exemplo: implementar com ContentResolver ou fake de teste. */
fun interface VoiceRecordingSource {
    /** Abre uma leitura descartavel. Exemplo: source.open().use para copiar o arquivo. */
    fun open(): InputStream
}

/** Metadados medidos no arquivo, sem confiar na extensao. Exemplo: RecordingMetadata(1200, "audio/mpeg"). */
data class RecordingMetadata(val durationMillis: Long, val codec: String)

/** Inspeciona o audio local. Exemplo: probe.inspect(file) antes de oferecer a previa. */
fun interface AudioRecordingProbe {
    /** Retorna duracao e codec ou rejeita arquivo invalido. Exemplo: inspect(importedFile). */
    fun inspect(file: File): RecordingMetadata
}

/** Copia ainda sem associacao ao cartao. Exemplo: ouvir reference e confirmar depois. */
data class StagedVoiceRecording(val reference: String, val durationMillis: Long, val byteCount: Long)

/** Separa os arquivos das regras de importacao. Exemplo: injetar um fake no teste de confirmacao. */
interface VoiceRecordingStore {
    /** Copia e valida com limites. Exemplo: stage(source) antes de reproduzir a previa. */
    fun stage(source: VoiceRecordingSource): StagedVoiceRecording
    /** Promove a copia temporaria. Exemplo: activate(staged.reference) ao confirmar. */
    fun activate(reference: String): String
    /** Verifica uma referencia controlada. Exemplo: exists(staged.reference) antes de salvar. */
    fun exists(reference: String): Boolean
    /** Remove apenas uma copia interna. Exemplo: discard(reference) ao cancelar. */
    fun discard(reference: String): Unit
}
