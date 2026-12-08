package br.com.minhavoz.ui.cartoes

import androidx.lifecycle.ViewModel
import br.com.minhavoz.core.audio.FakeCartaoAudioPlayer
import br.com.minhavoz.core.audio.FakeGerenciadorChamadoUrgente
import br.com.minhavoz.core.data.FakeCartaoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

/**
 * Testes unitarios para [GradeCartoesViewModelFactory].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GradeCartoesViewModelFactoryTest {

    private class OutraViewModel : ViewModel()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun deveCriarInstanciaDeGradeCartoesViewModel() {
        val fakeRepo = FakeCartaoRepository()
        val fakeAudio = FakeCartaoAudioPlayer()
        val fakeUrgente = FakeGerenciadorChamadoUrgente()
        val factory = GradeCartoesViewModelFactory(fakeRepo, fakeAudio, fakeUrgente)

        val vm: GradeCartoesViewModel = factory.create(GradeCartoesViewModel::class.java)
        assertNotNull(vm)
    }

    @Test
    fun deveLancarExcecaoParaViewModelDesconhecida() {
        val fakeRepo = FakeCartaoRepository()
        val fakeAudio = FakeCartaoAudioPlayer()
        val fakeUrgente = FakeGerenciadorChamadoUrgente()
        val factory = GradeCartoesViewModelFactory(fakeRepo, fakeAudio, fakeUrgente)

        assertThrows(IllegalArgumentException::class.java) {
            factory.create(OutraViewModel::class.java)
        }
    }
}
