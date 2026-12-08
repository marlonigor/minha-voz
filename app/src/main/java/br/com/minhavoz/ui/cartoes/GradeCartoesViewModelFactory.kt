package br.com.minhavoz.ui.cartoes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import br.com.minhavoz.core.audio.CartaoAudioPlayer
import br.com.minhavoz.core.audio.GerenciadorChamadoUrgente
import br.com.minhavoz.core.data.CartaoRepository
import br.com.minhavoz.ui.cuidador.VoiceImportController

/**
 * Fabrica para instanciacao desacoplada de [GradeCartoesViewModel].
 */
class GradeCartoesViewModelFactory(
    private val cartaoRepository: CartaoRepository,
    private val audioPlayer: CartaoAudioPlayer,
    private val gerenciadorChamadoUrgente: GerenciadorChamadoUrgente,
    private val verificadorRecursosVoz: br.com.minhavoz.core.audio.VerificadorRecursosVoz? = null,
    private val voiceImports: VoiceImportController? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GradeCartoesViewModel::class.java)) {
            return GradeCartoesViewModel(
                cartaoRepository = cartaoRepository,
                audioPlayer = audioPlayer,
                gerenciadorChamadoUrgente = gerenciadorChamadoUrgente,
                verificadorRecursosVoz = verificadorRecursosVoz,
                voiceImports = voiceImports
            ) as T
        }
        throw IllegalArgumentException("Classe ViewModel desconhecida: ${modelClass.name}")
    }
}
