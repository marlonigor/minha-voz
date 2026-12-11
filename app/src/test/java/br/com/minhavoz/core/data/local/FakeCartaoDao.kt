package br.com.minhavoz.core.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Implementacao em memoria de [CartaoDao] para testes unitarios isolados e deterministicos.
 *
 * Evita I/O real e emuladores nos testes unitarios da camada de dados.
 * [observarTodos] reemite a cada escrita, como o Room faz com Flow.
 *
 * Exemplo de uso:
 * ```kotlin
 * val fakeDao = FakeCartaoDao()
 * val repository = RoomCartaoRepository(fakeDao, jsonDataSource)
 * ```
 */
class FakeCartaoDao : CartaoDao {

    private val tabela: MutableStateFlow<Map<String, CartaoEntity>> = MutableStateFlow(emptyMap())

    override fun observarTodos(): Flow<List<CartaoEntity>> {
        return tabela.map { linhas -> linhas.values.sortedBy { it.posicao } }
    }

    override suspend fun obterTodos(): List<CartaoEntity> {
        return tabela.value.values.sortedBy { it.posicao }
    }

    override suspend fun obterGrade(): List<CartaoEntity> {
        return tabela.value.values.filter { !it.barraFixa }.sortedBy { it.posicao }
    }

    override suspend fun obterBarraFixa(): List<CartaoEntity> {
        return tabela.value.values.filter { it.barraFixa }.sortedBy { it.posicao }
    }

    override suspend fun obterPorId(id: String): CartaoEntity? {
        return tabela.value[id]
    }

    override suspend fun inserir(cartao: CartaoEntity) {
        tabela.update { it + (cartao.id to cartao) }
    }

    override suspend fun inserirLoteInicial(cartoes: List<CartaoEntity>) {
        tabela.update { atual ->
            atual + cartoes.filter { it.id !in atual }.associateBy { it.id }
        }
    }

    override suspend fun atualizarFrase(id: String, novaFrase: String): Int {
        val existente = tabela.value[id] ?: return 0
        val voice: String = if (existente.frase == novaFrase) existente.arquivoVoz else ""
        tabela.update { it + (id to existente.copy(frase = novaFrase, arquivoVoz = voice)) }
        return 1
    }

    override suspend fun remover(id: String): Int {
        if (id !in tabela.value) return 0
        tabela.update { it - id }
        return 1
    }

    override suspend fun contar(): Int {
        return tabela.value.size
    }

    override suspend fun updateVoiceReference(id: String, expectedPhrase: String, reference: String): Int {
        val current: CartaoEntity = tabela.value[id] ?: return 0
        if (current.frase != expectedPhrase) return 0
        tabela.update { it + (id to current.copy(arquivoVoz = reference)) }
        return 1
    }
}
