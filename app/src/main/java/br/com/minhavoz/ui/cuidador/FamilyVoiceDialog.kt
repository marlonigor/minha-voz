package br.com.minhavoz.ui.cuidador

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.minhavoz.core.audio.recordings.AndroidRecordingSource
import br.com.minhavoz.ui.cartoes.GradeCartoesViewModel

/** Liga o seletor Android ao fluxo de previa. Exemplo: FamilyVoiceDialogHost(viewModel) no cuidador. */
@Composable
fun FamilyVoiceDialogHost(viewModel: GradeCartoesViewModel): Unit {
    val state: VoiceImportUiState by viewModel.voiceImportState.collectAsState()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(LocalAudioDocumentContract()) { uri ->
        if (uri != null) viewModel.importFamilyVoice(AndroidRecordingSource(context.contentResolver, uri))
    }
    if (state.card == null) {
        VoiceImportConfirmation(state.message, viewModel::cancelFamilyVoice)
        return
    }
    FamilyVoiceDialog(state, { picker.launch(arrayOf("audio/*", "application/ogg")) },
        viewModel::previewFamilyVoice, viewModel::confirmFamilyVoice,
        viewModel::useSyntheticVoice, viewModel::cancelFamilyVoice)
}

/** Apresenta uma unica confirmacao primaria. Exemplo: escolher, ouvir e usar neste cartao. */
@Composable
internal fun FamilyVoiceDialog(
    state: VoiceImportUiState, onChoose: () -> Unit, onPreview: () -> Unit,
    onConfirm: () -> Unit, onSynthetic: () -> Unit, onCancel: () -> Unit
): Unit {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onCancel() },
        title = { Text("Voz da familia: ${state.card?.rotulo.orEmpty()}") },
        text = { VoiceImportBody(state, onChoose, onPreview, onSynthetic) },
        confirmButton = { VoiceImportSaveButton(state, onConfirm) },
        dismissButton = { TextButton(onClick = onCancel, enabled = !state.busy) { Text("Cancelar") } }
    )
}

@Composable
private fun VoiceImportBody(
    state: VoiceImportUiState, onChoose: () -> Unit, onPreview: () -> Unit, onSynthetic: () -> Unit
): Unit {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Frase do cartao: ${state.card?.frase.orEmpty()}")
        Text("MP3, M4A/AAC ou OGG, ate 15 segundos e 5 MB. Guarde o original: a copia sai ao desinstalar o app.")
        VoiceImportChooseButton(state, onChoose)
        if (state.pending != null) VoiceImportPreviewButton(state, onPreview)
        if (state.busy) CircularProgressIndicator()
        state.message?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        if (state.card?.arquivoVoz?.isNotBlank() == true) {
            TextButton(onClick = onSynthetic, enabled = !state.busy) { Text("Usar voz sintetica") }
        }
    }
}

@Composable
private fun VoiceImportChooseButton(state: VoiceImportUiState, onChoose: () -> Unit): Unit {
    OutlinedButton(onClick = onChoose, enabled = !state.busy && !state.previewing,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (state.pending == null) "Escolher audio" else "Escolher outro audio")
    }
}

@Composable
private fun VoiceImportPreviewButton(state: VoiceImportUiState, onPreview: () -> Unit): Unit {
    OutlinedButton(onClick = onPreview, enabled = !state.busy && !state.previewing,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(if (state.previewing) "Ouvindo previa..." else "Ouvir previa")
    }
}

@Composable
private fun VoiceImportSaveButton(state: VoiceImportUiState, onConfirm: () -> Unit): Unit {
    Button(onClick = onConfirm, enabled = state.previewed && !state.previewing && !state.busy,
        modifier = Modifier.heightIn(min = 48.dp)) { Text("Usar neste cartao") }
}

@Composable
private fun VoiceImportConfirmation(message: String?, onClose: () -> Unit): Unit {
    if (message == null) return
    Snackbar(action = { TextButton(onClick = onClose) { Text("OK") } }) {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
