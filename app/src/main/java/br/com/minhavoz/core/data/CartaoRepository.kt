package br.com.minhavoz.core.data

import br.com.minhavoz.core.model.Cartao
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de acesso ao catalogo de cartoes de comunicacao.
 *
 * Isola as camadas superiores (ViewModels, UI) da fonte fisica de dados
 * (JSON em assets no MVP, Room/SQLite na V2 conforme ADR-002).
 *
 * Leituras e escritas sao `suspend` para nunca bloquear a main thread.
 * [observarTodos] emite o catalogo de novo a cada alteracao persistida,
 * o que deixa a UI reativa sem recarga manual.
 *
 * Exemplo de uso:
 * ```kotlin
 * repository.observarTodos().collect { cartoes -> render(cartoes) }
 * val cartaoAgua = repository.obterPorId("agua")
 * ```
 */
interface CartaoRepository {

    /**
     * Emite o catalogo completo ordenado por posicao e reemite a cada alteracao.
     */
    fun observarTodos(): Flow<List<Cartao>>

    /**
     * Retorna todos os cartoes cadastrados no catalogo ordenados por posicao.
     */
    suspend fun obterTodos(): List<Cartao>

    /**
     * Retorna apenas os cartoes pertencentes a grade principal (sem barra fixa).
     */
    suspend fun obterGrade(): List<Cartao>

    /**
     * Retorna apenas os cartoes pertencentes a barra fixa inferior (SIM e NAO).
     */
    suspend fun obterBarraFixa(): List<Cartao>

    /**
     * Busca um cartao pelo identificador unico.
     */
    suspend fun obterPorId(id: String): Cartao?

    /**
     * Salva ou atualiza um cartao no repositorio persistente.
     */
    suspend fun salvar(cartao: Cartao) {}

    /**
     * Atualiza a frase falada associada a um cartao.
     */
    suspend fun atualizarFrase(id: String, novaFrase: String): Boolean = false

    /** Associa voz apenas se a frase ainda corresponder. Exemplo: updateVoiceReference(id, frase, referencia). */
    suspend fun updateVoiceReference(id: String, expectedPhrase: String, reference: String): Boolean = false

    /**
     * Remove um cartao pelo identificador unico.
     */
    suspend fun remover(id: String): Boolean = false
}
