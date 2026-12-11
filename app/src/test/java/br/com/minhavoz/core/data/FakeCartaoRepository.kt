package br.com.minhavoz.core.data

import br.com.minhavoz.core.model.Cartao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map

/**
 * Implementacao fake de [CartaoRepository] para testes unitarios previsiveis e isolados.
 */
class FakeCartaoRepository(
    cartoesIniciais: List<Cartao> = emptyList(),
    var deveLancarErro: Boolean = false
) : CartaoRepository {

    var failVoiceUpdate: Boolean = false
    private val cartoes: MutableStateFlow<List<Cartao>> = MutableStateFlow(cartoesIniciais)

    fun definirCartoes(novosCartoes: List<Cartao>) {
        cartoes.value = novosCartoes
    }

    override fun observarTodos(): Flow<List<Cartao>> = flow {
        verificarErro()
        emitAll(cartoes.map { lista -> lista.sortedBy { it.posicao } })
    }

    override suspend fun obterTodos(): List<Cartao> {
        verificarErro()
        return cartoes.value.sortedBy { it.posicao }
    }

    override suspend fun obterGrade(): List<Cartao> {
        verificarErro()
        return cartoes.value.filter { !it.barraFixa }.sortedBy { it.posicao }
    }

    override suspend fun obterBarraFixa(): List<Cartao> {
        verificarErro()
        return cartoes.value.filter { it.barraFixa }.sortedBy { it.posicao }
    }

    override suspend fun obterPorId(id: String): Cartao? {
        verificarErro()
        return cartoes.value.firstOrNull { it.id == id }
    }

    override suspend fun atualizarFrase(id: String, novaFrase: String): Boolean {
        verificarErro()
        if (id.isBlank() || novaFrase.isBlank()) return false
        val index = cartoes.value.indexOfFirst { it.id == id }
        if (index == -1) return false
        val atual: Cartao = cartoes.value[index]
        val voice: String = if (atual.frase == novaFrase.trim()) atual.arquivoVoz else ""
        val listaAtualizada = cartoes.value.toMutableList()
        listaAtualizada[index] = atual.copy(frase = novaFrase.trim(), arquivoVoz = voice)
        cartoes.value = listaAtualizada
        return true
    }

    override suspend fun updateVoiceReference(id: String, expectedPhrase: String, reference: String): Boolean {
        if (failVoiceUpdate) throw IllegalStateException("Falha simulada ao salvar referencia de voz")
        verificarErro()
        val current: Cartao = obterPorId(id) ?: return false
        if (current.frase != expectedPhrase) return false
        cartoes.value = cartoes.value.map { if (it.id == id) it.copy(arquivoVoz = reference) else it }
        return true
    }

    private fun verificarErro() {
        if (deveLancarErro) throw IllegalStateException("Erro simulado no repositorio")
    }
}
