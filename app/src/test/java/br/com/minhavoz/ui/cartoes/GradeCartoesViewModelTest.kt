package br.com.minhavoz.ui.cartoes

import br.com.minhavoz.core.audio.FakeCartaoAudioPlayer
import br.com.minhavoz.core.audio.FakeGerenciadorChamadoUrgente
import br.com.minhavoz.core.data.FakeCartaoRepository
import br.com.minhavoz.core.model.Cartao
import br.com.minhavoz.core.model.NivelUrgencia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Testes unitarios para [GradeCartoesViewModel].
 * Valida carregamento inicial, fluxo de selecao, protecao de repeticao, fechamento e audio.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GradeCartoesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeCartaoRepository()
    private val fakeAudioPlayer = FakeCartaoAudioPlayer()
    private val fakeGerenciadorUrgente = FakeGerenciadorChamadoUrgente()

    private val cartaoAgua = Cartao(
        id = "agua",
        rotulo = "ÁGUA",
        frase = "Eu quero água, por favor.",
        pictograma = "pictograma_agua",
        corFundoHex = "#1E88E5",
        corTextoHex = "#FFFFFF",
        urgencia = NivelUrgencia.NORMAL,
        arquivoVoz = "voz_agua.ogg",
        posicao = 1,
        barraFixa = false
    )

    private val cartaoSim = Cartao(
        id = "sim",
        rotulo = "SIM",
        frase = "Sim.",
        pictograma = "pictograma_sim",
        corFundoHex = "#43A047",
        corTextoHex = "#FFFFFF",
        urgencia = NivelUrgencia.NORMAL,
        arquivoVoz = "voz_sim.ogg",
        posicao = 7,
        barraFixa = true
    )

    private val cartaoDor = Cartao(
        id = "dor",
        rotulo = "DOR",
        frase = "Estou com dor. Preciso de ajuda.",
        pictograma = "pictograma_dor",
        corFundoHex = "#E53935",
        corTextoHex = "#FFFFFF",
        urgencia = NivelUrgencia.URGENTE,
        arquivoVoz = "voz_dor.ogg",
        posicao = 5,
        barraFixa = false
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository.definirCartoes(listOf(cartaoAgua, cartaoSim, cartaoDor))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun deveCarregarCartoesAoInicializar() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        testDispatcher.scheduler.runCurrent()
        val estado = viewModel.uiState.value

        assertEquals(2, estado.cartoesGrade.size)
        assertEquals(1, estado.cartoesBarraFixa.size)
        assertEquals("agua", estado.cartoesGrade.first().id)
        assertEquals("sim", estado.cartoesBarraFixa.first().id)
        assertNull(estado.erro)
    }

    @Test
    fun deveSelecionarCartaoNormalEAtivarBloqueio() = runTest {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.selecionarCartao(cartaoAgua)

        val estado = viewModel.uiState.value
        assertEquals("agua", estado.cartaoEmDetalhe?.id)
        assertTrue(estado.bloqueadoPorRepeticao)
        assertEquals(1, fakeAudioPlayer.chamadasReproduzir.size)
        assertEquals(cartaoAgua, fakeAudioPlayer.chamadasReproduzir.first())
    }

    @Test
    fun deveIniciarCicloUrgenteAoSelecionarCartaoUrgente() = runTest {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.selecionarCartao(cartaoDor)

        val estado = viewModel.uiState.value
        assertEquals("dor", estado.cartaoEmDetalhe?.id)
        assertEquals(1, fakeGerenciadorUrgente.chamadasIniciar.size)
        assertEquals(cartaoDor, fakeGerenciadorUrgente.chamadasIniciar.first())
    }

    @Test
    fun deveIgnorarNovoToqueDuranteBloqueioDeRepeticao() = runTest {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.selecionarCartao(cartaoAgua)
        viewModel.selecionarCartao(cartaoSim)

        val estado = viewModel.uiState.value
        assertEquals("agua", estado.cartaoEmDetalhe?.id)
        assertEquals(1, fakeAudioPlayer.chamadasReproduzir.size)
    }

    @Test
    fun deveLiberarBloqueioAposDebounce() = runTest {
        val viewModel = GradeCartoesViewModel(
            repository,
            fakeAudioPlayer,
            fakeGerenciadorUrgente,
            debounceMs = 1500L
        )
        viewModel.selecionarCartao(cartaoAgua)

        assertTrue(viewModel.uiState.value.bloqueadoPorRepeticao)
        testDispatcher.scheduler.advanceTimeBy(1501L)
        assertFalse(viewModel.uiState.value.bloqueadoPorRepeticao)
    }

    @Test
    fun deveFecharDetalheEPararAudioECancelarCicloUrgente() = runTest {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.selecionarCartao(cartaoDor)
        viewModel.fecharDetalhe()

        assertNull(viewModel.uiState.value.cartaoEmDetalhe)
        assertEquals(1, fakeAudioPlayer.paradas)
        assertEquals(1, fakeGerenciadorUrgente.cancelamentosContados)
    }

    @Test
    fun deveFecharCartaoNormalAutomaticamenteAposTimeout() = runTest {
        val viewModel = GradeCartoesViewModel(
            cartaoRepository = repository,
            audioPlayer = fakeAudioPlayer,
            gerenciadorChamadoUrgente = fakeGerenciadorUrgente,
            tempoFechamentoNormalMs = 1000L
        )
        viewModel.selecionarCartao(cartaoAgua)
        assertNotNull(viewModel.uiState.value.cartaoEmDetalhe)

        testDispatcher.scheduler.advanceTimeBy(1001L)
        assertNull(viewModel.uiState.value.cartaoEmDetalhe)
    }

    @Test
    fun naoDeveFecharCartaoUrgenteAutomaticamenteAposQualquerTempo() = runTest {
        val viewModel = GradeCartoesViewModel(
            cartaoRepository = repository,
            audioPlayer = fakeAudioPlayer,
            gerenciadorChamadoUrgente = fakeGerenciadorUrgente,
            tempoFechamentoNormalMs = 1000L,
            limiteUrgenteMs = 2000L
        )
        viewModel.selecionarCartao(cartaoDor)
        assertNotNull(viewModel.uiState.value.cartaoEmDetalhe)

        // Mesmo apos passar tempo superior a qualquer timeout, continua aberto
        testDispatcher.scheduler.advanceTimeBy(10_000L)
        assertNotNull(viewModel.uiState.value.cartaoEmDetalhe)
        assertEquals(cartaoDor, viewModel.uiState.value.cartaoEmDetalhe)

        // So fecha com acao explicita manual
        viewModel.fecharDetalhe()
        assertNull(viewModel.uiState.value.cartaoEmDetalhe)
    }

    @Test
    fun deveReiniciarTimeoutERepetirAudioAoRepetirCartaoNormal() = runTest {
        val viewModel = GradeCartoesViewModel(
            cartaoRepository = repository,
            audioPlayer = fakeAudioPlayer,
            gerenciadorChamadoUrgente = fakeGerenciadorUrgente,
            tempoFechamentoNormalMs = 1000L
        )
        viewModel.selecionarCartao(cartaoAgua)

        testDispatcher.scheduler.advanceTimeBy(600L)
        viewModel.repetirCartaoAtual()

        assertEquals(2, fakeAudioPlayer.chamadasReproduzir.size)
        testDispatcher.scheduler.advanceTimeBy(600L)
        assertNotNull(viewModel.uiState.value.cartaoEmDetalhe)

        testDispatcher.scheduler.advanceTimeBy(401L)
        assertNull(viewModel.uiState.value.cartaoEmDetalhe)
    }

    @Test
    fun deveReiniciarCicloUrgenteAoRepetirCartaoUrgente() = runTest {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.selecionarCartao(cartaoDor)
        viewModel.repetirCartaoAtual()

        assertEquals(1, fakeGerenciadorUrgente.chamadasReiniciar.size)
        assertEquals(cartaoDor, fakeGerenciadorUrgente.chamadasReiniciar.first())
    }

    @Test
    fun deveTratarErroDeCarregamento() {
        repository.deveLancarErro = true
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        testDispatcher.scheduler.runCurrent()

        val estado = viewModel.uiState.value
        assertTrue(estado.cartoesGrade.isEmpty())
        assertNotNull(estado.erro)
    }

    @Test
    fun deveExecutarVerificacaoDeRecursosDeVozAoInicializar() {
        val fakeVerificador = br.com.minhavoz.core.audio.FakeVerificadorRecursosVoz()
        val viewModel = GradeCartoesViewModel(
            cartaoRepository = repository,
            audioPlayer = fakeAudioPlayer,
            gerenciadorChamadoUrgente = fakeGerenciadorUrgente,
            verificadorRecursosVoz = fakeVerificador
        )
        testDispatcher.scheduler.runCurrent()

        val estado = viewModel.uiState.value
        assertEquals(1, fakeVerificador.chamadasVerificar)
        assertNotNull(estado.relatorioIntegridadeVoz)
        assertEquals(3, estado.relatorioIntegridadeVoz?.statusCartoes?.size)
    }

    @Test
    fun deveAbrirEFecharModoCuidador() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        assertFalse(viewModel.uiState.value.modoCuidadorAberto)

        viewModel.abrirModoCuidador()
        assertTrue(viewModel.uiState.value.modoCuidadorAberto)

        viewModel.fecharModoCuidador()
        assertFalse(viewModel.uiState.value.modoCuidadorAberto)
        assertEquals(2, fakeAudioPlayer.paradas)
    }

    @Test
    fun deveTestarSomDoCartaoNoModoCuidador() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        viewModel.testarSomCartao(cartaoAgua)

        assertEquals(1, fakeAudioPlayer.chamadasReproduzir.size)
        assertEquals(cartaoAgua, fakeAudioPlayer.chamadasReproduzir.first())
    }

    @Test
    fun deveAtualizarFraseDoCartaoERecarregarListaComSucesso() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        testDispatcher.scheduler.runCurrent()
        val sucesso = viewModel.atualizarFraseCartao("agua", "Agua bem gelada, por favor")
        testDispatcher.scheduler.runCurrent()

        assertTrue(sucesso)
        val cartaoAtualizado = viewModel.uiState.value.cartoesGrade.find { it.id == "agua" }
        assertEquals("Agua bem gelada, por favor", cartaoAtualizado?.frase)
    }

    @Test
    fun shouldRefreshDiagnosticsWhenSpeechResourcesChange(): Unit = runTest {
        val verifier: br.com.minhavoz.core.audio.FakeVerificadorRecursosVoz =
            br.com.minhavoz.core.audio.FakeVerificadorRecursosVoz(ttsDisponivel = false)
        val viewModel: GradeCartoesViewModel = GradeCartoesViewModel(
            repository, fakeAudioPlayer, fakeGerenciadorUrgente, verifier
        )
        testDispatcher.scheduler.runCurrent()
        assertFalse(viewModel.uiState.value.relatorioIntegridadeVoz?.ttsDisponivel == true)
        verifier.ttsDisponivel = true
        verifier.updates.emit(Unit)
        testDispatcher.scheduler.runCurrent()
        assertTrue(viewModel.uiState.value.relatorioIntegridadeVoz?.ttsDisponivel == true)
    }

    @Test
    fun deveRecusarAtualizacaoDeFraseEmBrancoOuIdInvalido() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        testDispatcher.scheduler.runCurrent()

        assertFalse(viewModel.atualizarFraseCartao("", "Nova frase"))
        assertFalse(viewModel.atualizarFraseCartao("agua", "   "))
        testDispatcher.scheduler.runCurrent()

        val cartaoOriginal = viewModel.uiState.value.cartoesGrade.find { it.id == "agua" }
        assertEquals("Eu quero água, por favor.", cartaoOriginal?.frase)
    }

    @Test
    fun naoDeveTocarNoRepositorioAntesDaPrimeiraColeta() {
        repository.deveLancarErro = true
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)

        // Construcao nao executa I/O: o erro so aparece quando a coroutine roda.
        assertNull(viewModel.uiState.value.erro)
        testDispatcher.scheduler.runCurrent()
        assertNotNull(viewModel.uiState.value.erro)
    }

    @Test
    fun deveAtualizarGradeQuandoRepositorioEmitirNovoCatalogo() {
        val viewModel = GradeCartoesViewModel(repository, fakeAudioPlayer, fakeGerenciadorUrgente)
        testDispatcher.scheduler.runCurrent()
        assertEquals(2, viewModel.uiState.value.cartoesGrade.size)

        repository.definirCartoes(listOf(cartaoAgua, cartaoSim))
        testDispatcher.scheduler.runCurrent()

        assertEquals(1, viewModel.uiState.value.cartoesGrade.size)
        assertEquals("agua", viewModel.uiState.value.cartoesGrade.first().id)
    }
}
