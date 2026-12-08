package br.com.minhavoz.core.audio

import br.com.minhavoz.core.model.NivelUrgencia

/**
 * Implementacao fake de [VozGravadaPlayer] para testes unitarios isolados.
 */
class FakeVozGravadaPlayer(
    var simularSucesso: Boolean = true
) : VozGravadaPlayer {

    val chamadasReproduzir: MutableList<Pair<String, NivelUrgencia>> = mutableListOf()
    var paradas: Int = 0
    var liberacoes: Int = 0
    var concluirAutomaticamente: Boolean = true
    var aoConcluirPendente: () -> Unit = {}
    var aoFalharPendente: () -> Unit = {}
    val arquivosComFalha: MutableSet<String> = mutableSetOf()

    override fun reproduzirArquivo(
        nomeArquivo: String,
        urgencia: NivelUrgencia,
        aoConcluir: () -> Unit,
        aoFalhar: () -> Unit
    ): Boolean {
        chamadasReproduzir.add(Pair(nomeArquivo, urgencia))
        aoConcluirPendente = aoConcluir
        aoFalharPendente = aoFalhar
        if (!simularSucesso || nomeArquivo in arquivosComFalha) return false
        if (concluirAutomaticamente) aoConcluir()
        return true
    }

    override fun parar() {
        paradas++
    }

    override fun liberar() {
        liberacoes++
    }
}
