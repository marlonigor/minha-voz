package br.com.minhavoz.core.audio.recordings

import br.com.minhavoz.core.data.CartaoRepository
import br.com.minhavoz.core.model.Cartao
import java.io.IOException

/** Mantem a frase correspondente durante a previa. Exemplo: prepare seguido de confirm. */
data class PendingCardVoice(val cardId: String, val phrase: String, val recording: StagedVoiceRecording)

/** Confirma somente uma copia validada, preservando a anterior em erros. Exemplo: confirm(pending). */
class FamilyVoiceImports(private val cards: CartaoRepository, private val files: VoiceRecordingStore) {
    /** Prepara sem alterar o cartao. Exemplo: prepare("agua", source) antes de ouvir. */
    suspend fun prepare(cardId: String, source: VoiceRecordingSource): PendingCardVoice {
        val card: Cartao = requireCard(cardId)
        return PendingCardVoice(card.id, card.frase, files.stage(source))
    }

    /** Associa apos a confirmacao. Exemplo: confirm(pending) ao tocar USAR NESTE CARTAO. */
    suspend fun confirm(pending: PendingCardVoice): Unit {
        val card: Cartao = requireCard(pending.cardId)
        if (card.frase != pending.phrase) throw IOException("A frase mudou. Escolha uma gravacao para o texto atual.")
        val reference: String = files.activate(pending.recording.reference)
        var saved: Boolean = false
        try {
            saved = cards.updateVoiceReference(card.id, pending.phrase, reference)
            if (!saved) throw IOException("O cartao mudou. A gravacao anterior foi mantida; tente novamente.")
        } finally {
            if (!saved) files.discard(reference)
        }
        discardUnused(card.arquivoVoz)
    }

    /** Volta ao TTS sem alterar a frase. Exemplo: useSyntheticVoice("agua"). */
    suspend fun useSyntheticVoice(cardId: String): Unit {
        val card: Cartao = requireCard(cardId)
        if (!cards.updateVoiceReference(card.id, card.frase, "")) {
            throw IOException("O cartao mudou. Tente novamente para usar a voz sintetica.")
        }
        discardUnused(card.arquivoVoz)
    }

    /** Descarta somente a previa. Exemplo: discard(pending) quando o cuidador cancela. */
    fun discard(pending: PendingCardVoice): Unit = files.discard(pending.recording.reference)

    /** Limpa uma copia que nenhum cartao usa. Exemplo: discardUnused(vozAnterior) depois de editar a frase. */
    suspend fun discardUnused(reference: String): Unit {
        if (!reference.startsWith("local-voice:")) return
        runCatching {
            if (cards.obterTodos().none { it.arquivoVoz == reference }) files.discard(reference)
        }
    }

    private suspend fun requireCard(id: String): Cartao = cards.obterPorId(id)
        ?: throw IOException("Cartao recebido inexistente; selecione um dos cartoes disponiveis.")
}
