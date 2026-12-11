package br.com.minhavoz.ui.cartoes

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.minhavoz.core.feedback.ControladorFeedbackTatil
import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia
import br.com.minhavoz.ui.feedback.LocalControladorFeedbackTatil

/** Duracao padrao do toque longo exigido pelos cartoes urgentes (RF-02). */
const val DURACAO_TOQUE_LONGO_PADRAO_MS: Long = 800L

/** Faixa aceita para a duracao do toque longo, ajustavel no modo cuidador (RF-02, RF-08). */
val FAIXA_DURACAO_TOQUE_LONGO_MS: LongRange = 500L..1500L

/**
 * Componente visual para exibicao e interacao de um cartao com resposta visual e tatil imediata (RF-02, RF-07).
 *
 * Cartoes normais ativam ao soltar o dedo dentro do cartao. Cartoes urgentes ativam somente
 * apos o dedo ficar [duracaoToqueLongoMs] sobre o cartao. A contagem e feita aqui, e nao pelo
 * tempo de toque longo do sistema (cerca de 400 a 500 ms), para evitar alarme por toque acidental.
 */
@Composable
fun CartaoItemView(
    cartao: Cartao,
    onAtivar: (Cartao) -> Unit,
    modifier: Modifier = Modifier,
    duracaoToqueLongoMs: Long = DURACAO_TOQUE_LONGO_PADRAO_MS
) {
    val duracaoEfetivaMs: Long = duracaoToqueLongoMs.coerceIn(FAIXA_DURACAO_TOQUE_LONGO_MS)
    val feedbackTatil: ControladorFeedbackTatil = LocalControladorFeedbackTatil.current
    val fundo: Color = parseHexColor(cartao.corFundoHex)
    val textoCor: Color = parseHexColor(cartao.corTextoHex, Color.White)
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val isPressed: Boolean by interactionSource.collectIsPressedAsState()
    val isUrgente: Boolean = cartao.urgencia == NivelUrgencia.URGENTE
    // Estado estavel: a recomposicao durante a pressao (escala, anel) nao reinicia o gesto.
    val ativacaoUrgente: State<() -> Unit> = rememberUpdatedState {
        feedbackTatil.vibrarChamadoUrgente()
        onAtivar(cartao)
    }

    val escala: Float by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "escalaToque"
    )

    val progressoAnimado: Float by animateFloatAsState(
        targetValue = if (isPressed && isUrgente) 1f else 0f,
        animationSpec = tween(durationMillis = duracaoEfetivaMs.toInt(), easing = LinearEasing),
        label = "progressoToqueLongo"
    )

    Box(
        modifier = modifier
            .testTag("cartao_${cartao.id}")
            .defaultMinSize(minHeight = 96.dp)
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
            .clip(RoundedCornerShape(16.dp))
            .background(fundo)
            .border(
                width = if (isPressed) 3.dp else 0.dp,
                color = textoCor.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp)
            )
            .configurarClique(cartao, duracaoEfetivaMs, feedbackTatil, interactionSource, onAtivar, ativacaoUrgente)
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        CartaoConteudo(
            cartao = cartao,
            corTexto = textoCor,
            progresso = progressoAnimado
        )
    }
}

private fun Modifier.configurarClique(
    cartao: Cartao,
    duracaoToqueLongoMs: Long,
    feedbackTatil: ControladorFeedbackTatil,
    interactionSource: MutableInteractionSource,
    onAtivar: (Cartao) -> Unit,
    ativacaoUrgente: State<() -> Unit>
): Modifier {
    if (cartao.urgencia != NivelUrgencia.URGENTE) {
        return this.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                feedbackTatil.vibrarToqueNormal()
                onAtivar(cartao)
            }
        )
    }
    return this.toqueLongoUrgente(
        duracaoMs = duracaoToqueLongoMs,
        interactionSource = interactionSource,
        onCompletar = ativacaoUrgente
    )
}

/**
 * Dispara o valor atual de [onCompletar] quando o dedo permanece [duracaoMs] sobre o elemento.
 *
 * Soltar antes do prazo ou arrastar o dedo para fora cancela o gesto sem efeito.
 * Depois de completar, o restante do gesto e consumido ate o dedo sair da tela.
 */
private fun Modifier.toqueLongoUrgente(
    duracaoMs: Long,
    interactionSource: MutableInteractionSource,
    onCompletar: State<() -> Unit>
): Modifier = this.pointerInput(duracaoMs, interactionSource) {
    awaitEachGesture {
        val toque = awaitFirstDown()
        val pressao = PressInteraction.Press(toque.position)
        interactionSource.tryEmit(pressao)

        var encerrouAntesDoPrazo = false
        withTimeoutOrNull(duracaoMs) {
            waitForUpOrCancellation()
            encerrouAntesDoPrazo = true
        }

        if (encerrouAntesDoPrazo) {
            interactionSource.tryEmit(PressInteraction.Cancel(pressao))
            return@awaitEachGesture
        }

        onCompletar.value()
        waitForUpOrCancellation()?.consume()
        interactionSource.tryEmit(PressInteraction.Release(pressao))
    }
}

@Composable
private fun CartaoConteudo(
    cartao: Cartao,
    corTexto: Color,
    progresso: Float
) {
    val tamanhoFonte = if (cartao.rotulo.length > 7) 24.sp else 30.sp
    val iconeRes = resolverRecursoPictograma(cartao.pictograma)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(id = iconeRes),
            contentDescription = cartao.rotulo,
            tint = corTexto,
            modifier = Modifier
                .size(40.dp)
                .padding(bottom = 4.dp)
        )
        Text(
            text = cartao.rotulo.uppercase(),
            color = corTexto,
            fontSize = tamanhoFonte,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
        if (cartao.urgencia == NivelUrgencia.URGENTE) {
            SubtituloUrgencia(corTexto = corTexto, progresso = progresso)
        }
    }
}

@Composable
private fun SubtituloUrgencia(corTexto: Color, progresso: Float) {
    Text(
        text = "TOQUE LONGO",
        color = corTexto.copy(alpha = 0.85f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 2.dp)
    )
    if (progresso > 0f) {
        LinearProgressIndicator(
            progress = { progresso },
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(4.dp)
                .padding(top = 2.dp),
            color = corTexto,
            trackColor = corTexto.copy(alpha = 0.25f)
        )
    }
}
