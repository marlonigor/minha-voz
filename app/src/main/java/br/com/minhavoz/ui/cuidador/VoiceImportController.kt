package br.com.minhavoz.ui.cuidador

import br.com.minhavoz.core.audio.VozGravadaPlayer
import br.com.minhavoz.core.audio.recordings.FamilyVoiceImports
import br.com.minhavoz.core.audio.recordings.PendingCardVoice
import br.com.minhavoz.core.audio.recordings.VoiceRecordingSource
import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estado da importacao e da previa. Exemplo: bloquear confirmacao enquanto previewed for falso. */
data class VoiceImportUiState(
    val card: Cartao? = null,
    val pending: PendingCardVoice? = null,
    val busy: Boolean = false,
    val previewing: Boolean = false,
    val previewed: Boolean = false,
    val message: String? = null
)

/** Controla previa, confirmacao e cancelamento sem alterar a voz antes de salvar. Exemplo: open(card, scope). */
class VoiceImportController(
    private val imports: FamilyVoiceImports,
    private val previewPlayer: VozGravadaPlayer,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    private val mutableState: MutableStateFlow<VoiceImportUiState> = MutableStateFlow(VoiceImportUiState())
    val state: StateFlow<VoiceImportUiState> = mutableState.asStateFlow()
    private var generation: Long = 0L

    /** Inicia a configuracao do cartao escolhido. Exemplo: open(agua, viewModelScope). */
    fun open(card: Cartao, scope: CoroutineScope): Unit {
        cancel(scope)
        mutableState.value = VoiceImportUiState(card = card)
    }

    /** Copia fora da interface e preserva o cartao. Exemplo: prepare(source, viewModelScope). */
    fun prepare(source: VoiceRecordingSource, scope: CoroutineScope): Unit {
        val current: VoiceImportUiState = state.value
        val card: Cartao = current.card ?: return
        if (current.busy) return
        previewPlayer.parar()
        val operation: Long = ++generation
        mutableState.value = current.copy(busy = true, previewing = false, previewed = false, message = null)
        scope.launch { stageRecording(card, source, operation, current.pending) }
    }

    /** Reproduz sem acionar urgencia nem alterar volume. Exemplo: preview() antes de confirmar. */
    fun preview(): Unit {
        val pending: PendingCardVoice = state.value.pending ?: return
        if (state.value.busy) return
        val operation: Long = ++generation
        mutableState.value = state.value.copy(previewing = true, previewed = false, message = null)
        val started: Boolean = previewPlayer.reproduzirArquivo(
            pending.recording.reference, NivelUrgencia.NORMAL,
            aoConcluir = { finishPreview(operation, true) },
            aoFalhar = { finishPreview(operation, false) }
        )
        if (!started) finishPreview(operation, false)
    }

    /** Salva somente apos ouvir a previa inteira. Exemplo: confirm(scope) { recarregarCartoes() }. */
    fun confirm(scope: CoroutineScope, onChanged: () -> Unit): Unit {
        val current: VoiceImportUiState = state.value
        val pending: PendingCardVoice = current.pending ?: return
        if (current.busy || !current.previewed) return
        runChange(scope, onChanged, "Voz da familia salva neste cartao.") { imports.confirm(pending) }
    }

    /** Retorna ao TTS sem trocar a frase. Exemplo: useSynthetic(scope) { recarregarCartoes() }. */
    fun useSynthetic(scope: CoroutineScope, onChanged: () -> Unit): Unit {
        val card: Cartao = state.value.card ?: return
        if (state.value.busy) return
        runChange(scope, onChanged, "Este cartao agora usa a voz sintetica.") {
            imports.useSyntheticVoice(card.id)
        }
    }

    /** Fecha e invalida respostas antigas. Exemplo: cancel(viewModelScope) ao sair do cuidador. */
    fun cancel(scope: CoroutineScope): Unit {
        val pending: PendingCardVoice? = state.value.pending
        generation++
        previewPlayer.parar()
        mutableState.value = VoiceImportUiState()
        if (pending != null) scope.launch(io) { imports.discard(pending) }
    }

    /** Limpa a copia antiga apos editar texto. Exemplo: discardUnused(reference, viewModelScope). */
    fun discardUnused(reference: String, scope: CoroutineScope): Unit {
        scope.launch(io) { imports.discardUnused(reference) }
    }

    /** Libera o reprodutor ao destruir o dono do fluxo. Exemplo: release() no onCleared. */
    fun release(): Unit {
        generation++
        previewPlayer.liberar()
    }

    /** Interrompe a previa ao sair do app. Exemplo: stopPreview() no onStop da Activity. */
    fun stopPreview(): Unit {
        if (state.value.previewing) generation++
        previewPlayer.parar()
        mutableState.value = state.value.copy(previewing = false)
    }

    private suspend fun stageRecording(
        card: Cartao, source: VoiceRecordingSource, operation: Long, previous: PendingCardVoice?
    ): Unit {
        var prepared: PendingCardVoice? = null
        try {
            withContext(io) { prepared = imports.prepare(card.id, source) }
            publishRecording(operation, prepared, previous)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable + io) { prepared?.let { imports.discard(it) } }
            throw cancelled
        } catch (_: Exception) {
            if (operation == generation) mutableState.value = state.value.copy(
                busy = false, message = "Nao foi possivel importar. Escolha MP3, M4A/AAC ou OGG de ate 15 segundos e 5 MB. A voz anterior foi mantida."
            )
        }
    }

    private suspend fun publishRecording(
        operation: Long, prepared: PendingCardVoice?, previous: PendingCardVoice?
    ): Unit {
        if (prepared == null) return
        if (operation != generation) {
            withContext(io) { imports.discard(prepared) }
            return
        }
        if (previous != null) withContext(io) { imports.discard(previous) }
        val card: Cartao? = state.value.card?.copy(frase = prepared.phrase)
        mutableState.value = state.value.copy(card = card, pending = prepared, busy = false,
            message = "Audio preparado. Ouca a previa antes de usar neste cartao.")
    }

    private fun finishPreview(operation: Long, success: Boolean): Unit {
        if (operation != generation) return
        mutableState.value = state.value.copy(previewing = false, previewed = success,
            message = if (success) "Previa concluida. Confirme se a fala corresponde a frase do cartao."
                else "Nao foi possivel ouvir o audio. Escolha outra gravacao; a voz anterior foi mantida.")
    }

    private fun runChange(
        scope: CoroutineScope, onChanged: () -> Unit, message: String, change: suspend () -> Unit
    ): Unit {
        val operation: Long = generation
        val pending: PendingCardVoice? = state.value.pending
        previewPlayer.parar()
        mutableState.value = state.value.copy(busy = true, previewing = false, message = null)
        scope.launch {
            try {
                applyChange(operation, pending, message, change, onChanged)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (operation == generation) mutableState.value = state.value.copy(busy = false,
                    message = "Nao foi possivel salvar. Confira a frase do cartao e tente novamente.")
            }
        }
    }

    private suspend fun applyChange(
        operation: Long, pending: PendingCardVoice?, message: String, change: suspend () -> Unit, onChanged: () -> Unit
    ): Unit {
        withContext(io) { change() }
        if (pending != null) withContext(io) { runCatching { imports.discard(pending) } }
        if (operation == generation) {
            generation++
            mutableState.value = VoiceImportUiState(message = message)
        }
        onChanged()
    }
}
