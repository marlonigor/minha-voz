package br.com.minhavoz.ui.cartoes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.minhavoz.core.audio.CartaoAudioPlayer
import br.com.minhavoz.core.audio.GerenciadorChamadoUrgente
import br.com.minhavoz.core.data.CartaoRepository
import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import br.com.minhavoz.core.audio.recordings.VoiceRecordingSource
import br.com.minhavoz.ui.cuidador.VoiceImportController
import br.com.minhavoz.ui.cuidador.VoiceImportUiState

/**
 * Gerencia o estado e as interacoes de usuario da tela principal de cartoes.
 *
 * Implementa as regras de negocio do MVP:
 * - Catalogo reativo: observa o repositorio e separa grade (RF-01) e barra fixa
 *   a cada emissao, sem bloquear a main thread na abertura do app.
 * - Bloqueio temporario de repeticao por 1.5s apos ativacao de cartao (RF-06).
 * - Exibicao e fechamento de cartao em tela cheia (RF-03).
 * - Fechamento automatico de 60s para normais e 5min para urgentes (RF-03).
 * - Emissao sonora normal e ciclo ciclico com volume elevado para urgentes (RF-04, RF-05).
 */
class GradeCartoesViewModel(
    private val cartaoRepository: CartaoRepository,
    private val audioPlayer: CartaoAudioPlayer,
    private val gerenciadorChamadoUrgente: GerenciadorChamadoUrgente,
    private val verificadorRecursosVoz: br.com.minhavoz.core.audio.VerificadorRecursosVoz? = null,
    private val debounceMs: Long = 1500L,
    private val tempoFechamentoNormalMs: Long = 60_000L,
    private val limiteUrgenteMs: Long = 300_000L,
    private val voiceImports: VoiceImportController? = null
) : ViewModel() {

    private val _uiState: MutableStateFlow<GradeCartoesUiState> = MutableStateFlow(GradeCartoesUiState())
    val uiState: StateFlow<GradeCartoesUiState> = _uiState.asStateFlow()
    private var autoCloseJob: Job? = null
    val voiceImportState: StateFlow<VoiceImportUiState> = voiceImports?.state
        ?: MutableStateFlow(VoiceImportUiState()).asStateFlow()

    /** Abre a importacao no cuidador. Exemplo: manageFamilyVoice(cartaoAgua). */
    fun manageFamilyVoice(card: Cartao): Unit {
        audioPlayer.parar()
        voiceImports?.open(card, viewModelScope)
    }

    /** Prepara o documento escolhido. Exemplo: importFamilyVoice(source). */
    fun importFamilyVoice(source: VoiceRecordingSource): Unit { voiceImports?.prepare(source, viewModelScope) }

    /** Toca a previa sem alarme. Exemplo: previewFamilyVoice(). */
    fun previewFamilyVoice(): Unit { voiceImports?.preview() }

    /** Interrompe a previa sem perder a selecao. Exemplo: stopFamilyVoicePreview() ao sair do app. */
    fun stopFamilyVoicePreview(): Unit { voiceImports?.stopPreview() }

    /** Confirma a voz. A grade recebe o catalogo novo por observarTodos. Exemplo: confirmFamilyVoice(). */
    fun confirmFamilyVoice(): Unit { voiceImports?.confirm(viewModelScope) {} }

    /** Cancela sem alterar a voz salva. Exemplo: cancelFamilyVoice(). */
    fun cancelFamilyVoice(): Unit { voiceImports?.cancel(viewModelScope) }

    /** Remove a associacao de voz. A grade atualiza por observarTodos. Exemplo: useSyntheticVoice(). */
    fun useSyntheticVoice(): Unit { voiceImports?.useSynthetic(viewModelScope) {} }

    init {
        observarCatalogo()
        observeSpeechDiagnostics()
    }

    /** Renova a verificacao ao voltar das configuracoes. Exemplo: chamar no onResume da Activity. */
    fun refreshSpeechDiagnostics(): Unit {
        val estado: GradeCartoesUiState = _uiState.value
        val relatorio = verificadorRecursosVoz?.verificar(estado.cartoesGrade + estado.cartoesBarraFixa)
        _uiState.update { it.copy(relatorioIntegridadeVoz = relatorio) }
    }

    private fun observeSpeechDiagnostics(): Unit {
        val verificador = verificadorRecursosVoz ?: return
        viewModelScope.launch {
            verificador.updates.collect { refreshSpeechDiagnostics() }
        }
    }

    /**
     * Observa o catalogo de cartoes e reexecuta a checagem de recursos de voz a cada
     * alteracao (RF-01, RF-09). Uma edicao no modo cuidador chega aqui sozinha.
     */
    private fun observarCatalogo() {
        viewModelScope.launch {
            cartaoRepository.observarTodos()
                .catch { exception ->
                    _uiState.update { estado ->
                        estado.copy(erro = "Falha ao carregar catálogo: ${exception.message.orEmpty()}")
                    }
                }
                .collect { todos ->
                    val grade: List<Cartao> = todos.filter { !it.barraFixa }
                    val barraFixa: List<Cartao> = todos.filter { it.barraFixa }
                    val relatorio = verificadorRecursosVoz?.verificar(grade + barraFixa)
                    _uiState.update { estado ->
                        estado.copy(
                            cartoesGrade = grade,
                            cartoesBarraFixa = barraFixa,
                            relatorioIntegridadeVoz = relatorio,
                            erro = null
                        )
                    }
                }
        }
    }

    /**
     * Abre a visualizacao do modo cuidador protegido (RF-08).
     */
    fun abrirModoCuidador() {
        fecharDetalhe()
        refreshSpeechDiagnostics()
        _uiState.update { estado ->
            estado.copy(modoCuidadorAberto = true)
        }
    }

    /**
     * Fecha o modo cuidador e retorna para a grade inicial do paciente.
     */
    fun fecharModoCuidador() {
        cancelFamilyVoice()
        audioPlayer.parar()
        _uiState.update { estado ->
            estado.copy(modoCuidadorAberto = false)
        }
    }

    /**
     * Permite ao cuidador testar o som do cartao no painel de diagnostico (RF-08).
     */
    fun testarSomCartao(cartao: Cartao) {
        audioPlayer.reproduzir(cartao)
        refreshSpeechDiagnostics()
    }

    /**
     * Persiste a frase personalizada do cartao no Room em segundo plano (RF-08).
     *
     * Retorna false quando a entrada e invalida e true quando o pedido foi aceito.
     * A grade atualiza sozinha quando o Room emite o catalogo novo.
     */
    fun atualizarFraseCartao(id: String, novaFrase: String): Boolean {
        if (id.isBlank() || novaFrase.isBlank()) {
            return false
        }
        viewModelScope.launch {
            try {
                val oldReference: String = cartaoRepository.obterPorId(id)?.arquivoVoz.orEmpty()
                val sucesso: Boolean = cartaoRepository.atualizarFrase(id, novaFrase)
                if (sucesso) voiceImports?.discardUnused(oldReference, viewModelScope)
            } catch (exception: Exception) {
                _uiState.update { estado ->
                    estado.copy(erro = "Falha ao salvar frase: ${exception.message.orEmpty()}")
                }
            }
        }
        return true
    }

    /**
     * Processa a ativacao de um cartao, aplicando bloqueio temporario e agendamento de fechamento.
     */
    fun selecionarCartao(cartao: Cartao) {
        if (_uiState.value.bloqueadoPorRepeticao) {
            return
        }

        _uiState.update { estado ->
            estado.copy(
                cartaoEmDetalhe = cartao,
                bloqueadoPorRepeticao = true
            )
        }

        dispararAudioCartao(cartao)
        iniciarDesbloqueioTemporizado()
        agendarFechamentoAutomatico(cartao)
    }

    /**
     * Fecha a visualizacao em tela cheia do cartao selecionado.
     */
    fun fecharDetalhe() {
        autoCloseJob?.cancel()
        gerenciadorChamadoUrgente.cancelarCicloUrgente()
        audioPlayer.parar()
        _uiState.update { estado ->
            estado.copy(cartaoEmDetalhe = null)
        }
    }

    /**
     * Reinicia a apresentacao do cartao atualmente em tela cheia e seu tempo de fechamento.
     */
    fun repetirCartaoAtual() {
        val cartaoAtual: Cartao = _uiState.value.cartaoEmDetalhe ?: return
        if (cartaoAtual.urgencia == NivelUrgencia.URGENTE) {
            gerenciadorChamadoUrgente.reiniciarCicloUrgente(cartaoAtual, viewModelScope)
        } else {
            audioPlayer.reproduzir(cartaoAtual)
        }
        agendarFechamentoAutomatico(cartaoAtual)
        _uiState.update { estado ->
            estado.copy(cartaoEmDetalhe = cartaoAtual)
        }
    }

    override fun onCleared() {
        super.onCleared()
        gerenciadorChamadoUrgente.cancelarCicloUrgente()
        audioPlayer.liberar()
        voiceImports?.release()
    }

    private fun dispararAudioCartao(cartao: Cartao) {
        if (cartao.urgencia == NivelUrgencia.URGENTE) {
            gerenciadorChamadoUrgente.iniciarCicloUrgente(cartao, viewModelScope)
            return
        }
        gerenciadorChamadoUrgente.cancelarCicloUrgente()
        audioPlayer.reproduzir(cartao)
    }

    private fun agendarFechamentoAutomatico(cartao: Cartao) {
        autoCloseJob?.cancel()
        if (cartao.urgencia == NivelUrgencia.URGENTE) {
            // Conforme especificacao de seguranca: cartoes urgentes nao fecham sozinhos,
            // permanecendo em exibicao e ciclo sonoro ate fechamento manual explicito.
            return
        }

        autoCloseJob = viewModelScope.launch {
            delay(tempoFechamentoNormalMs)
            fecharDetalhe()
        }
    }

    private fun iniciarDesbloqueioTemporizado() {
        viewModelScope.launch {
            delay(debounceMs)
            _uiState.update { estado ->
                estado.copy(bloqueadoPorRepeticao = false)
            }
        }
    }
}
