package br.com.minhavoz.ui.cuidador

import br.com.minhavoz.core.audio.RelatorioIntegridadeVoz
import br.com.minhavoz.core.audio.SpeechEngineState

/** Explica a prontidao e como recuperar a voz. Exemplo: speechStatusMessage(UNAVAILABLE). */
internal fun speechStatusMessage(state: SpeechEngineState?): String = when (state) {
    null, SpeechEngineState.INITIALIZING -> "Preparando voz..."
    SpeechEngineState.READY -> "Ativo (pt-BR offline)"
    SpeechEngineState.FAILED -> "Falha na fala. Toque OUVIR para tentar novamente."
    SpeechEngineState.UNAVAILABLE -> "Instale uma voz pt-BR offline nas configuracoes do Android."
    SpeechEngineState.RELEASED -> "Voz encerrada. Reabra o aplicativo."
}

/** Orienta sobre o canal correto de volume. Exemplo: mediaVolumeMessage(true). */
internal fun mediaVolumeMessage(muted: Boolean?): String = when (muted) {
    true -> "Sem som de midia. Aumente o volume de midia do aparelho."
    false -> "Volume de midia ativo."
    null -> "Confira o volume de midia do aparelho."
}

/** Evita anunciar prontidao antes da verificacao. Exemplo: diagnosticSummary(null). */
internal fun diagnosticSummary(report: RelatorioIntegridadeVoz?): String = when {
    report == null -> "Verificando os recursos de audio..."
    report.speechState == SpeechEngineState.INITIALIZING -> "Preparando os recursos de voz..."
    report.possuiPendenciaCritica -> "ATENCAO: Existem recursos de audio pendentes (RF-09)."
    else -> "SISTEMA OPERACIONAL: Recursos sonoros prontos para uso."
}
