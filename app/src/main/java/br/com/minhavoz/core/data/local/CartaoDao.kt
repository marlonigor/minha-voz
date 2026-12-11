package br.com.minhavoz.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Objeto de acesso a dados (DAO) para a tabela de cartoes.
 *
 * Centraliza operacoes atomicas de consulta, insercao, atualizacao
 * e remocao de cartoes no SQLite local (ADR-002).
 *
 * Exemplo de uso:
 * ```kotlin
 * val lista = dao.obterGrade()
 * dao.atualizarFrase("agua", "Agua bem gelada, por favor")
 * ```
 */
@Dao
interface CartaoDao {

    /**
     * Observa todos os cartoes ordenados por posicao. O Room reemite a cada escrita na tabela.
     */
    @Query("SELECT * FROM cartoes ORDER BY posicao ASC")
    fun observarTodos(): Flow<List<CartaoEntity>>

    /**
     * Retorna todos os cartoes ordenados pela ordem visual de posicao.
     */
    @Query("SELECT * FROM cartoes ORDER BY posicao ASC")
    suspend fun obterTodos(): List<CartaoEntity>

    /**
     * Retorna os cartoes que ocupam a grade central da tela.
     */
    @Query("SELECT * FROM cartoes WHERE barra_fixa = 0 ORDER BY posicao ASC")
    suspend fun obterGrade(): List<CartaoEntity>

    /**
     * Retorna os cartoes da barra fixa inferior (SIM e NAO).
     */
    @Query("SELECT * FROM cartoes WHERE barra_fixa = 1 ORDER BY posicao ASC")
    suspend fun obterBarraFixa(): List<CartaoEntity>

    /**
     * Busca um cartao pelo identificador unico.
     */
    @Query("SELECT * FROM cartoes WHERE id = :id LIMIT 1")
    suspend fun obterPorId(id: String): CartaoEntity?

    /**
     * Insere ou atualiza um cartao no banco.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserir(cartao: CartaoEntity)

    /**
     * Insere um lote de cartoes, ignorando duplicidades existentes.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserirLoteInicial(cartoes: List<CartaoEntity>)

    /**
     * Atualiza especificamente a frase vocal de um cartao existente.
     */
    @Query("UPDATE cartoes SET arquivo_voz = CASE WHEN frase = :novaFrase THEN arquivo_voz ELSE '' END, frase = :novaFrase WHERE id = :id")
    suspend fun atualizarFrase(id: String, novaFrase: String): Int

    /** Impede vincular uma voz a texto alterado durante a previa. Exemplo: updateVoiceReference(id, frase, ref). */
    @Query("UPDATE cartoes SET arquivo_voz = :reference WHERE id = :id AND frase = :expectedPhrase")
    suspend fun updateVoiceReference(id: String, expectedPhrase: String, reference: String): Int

    /**
     * Remove um cartao personalizado pelo id.
     */
    @Query("DELETE FROM cartoes WHERE id = :id")
    suspend fun remover(id: String): Int

    /**
     * Retorna a contagem total de cartoes cadastrados.
     */
    @Query("SELECT COUNT(*) FROM cartoes")
    suspend fun contar(): Int
}
