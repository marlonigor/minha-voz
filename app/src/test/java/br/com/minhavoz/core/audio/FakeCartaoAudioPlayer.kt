package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.Cartao

/**
 * Implementacao fake de [CartaoAudioPlayer] para testes unitarios de UI e ViewModel.
 */
class FakeCartaoAudioPlayer : CartaoAudioPlayer {

    val chamadasReproduzir: MutableList<Cartao> = mutableListOf()
    var paradas: Int = 0
    var liberacoes: Int = 0
    var autoComplete: Boolean = true
    var pendingCompletion: () -> Unit = {}

    override fun reproduzir(cartao: Cartao, onComplete: () -> Unit): Unit {
        chamadasReproduzir.add(cartao)
        pendingCompletion = onComplete
        if (autoComplete) onComplete()
    }

    override fun parar() {
        paradas++
    }

    override fun liberar() {
        liberacoes++
    }
}
