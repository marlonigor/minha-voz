package br.com.minhavoz.core.data

import br.com.minhavoz.core.data.local.CartaoDao
import br.com.minhavoz.core.data.local.CartaoEntity
import br.com.minhavoz.core.model.Cartao
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Implementacao de [CartaoRepository] baseada em banco de dados local Room/SQLite.
 *
 * Realiza o pre-povoamento inicial a partir de [JsonDataSource] (conforme ADR-002)
 * e permite a personalizacao duravel de frases e novos cartoes mantendo
 * operacao 100% offline (RNF-01).
 *
 * O construtor nao faz I/O. O pre-povoamento roda uma unica vez, de forma
 * preguicosa, na primeira leitura ou escrita, sempre em [ioDispatcher].
 * Isso tira o acesso a disco da abertura do app (main thread).
 *
 * Exemplo de uso:
 * ```kotlin
 * val repository = RoomCartaoRepository(db.cartaoDao(), jsonDataSource)
 * repository.observarTodos().collect { cartoes -> render(cartoes) }
 * repository.atualizarFrase("agua", "Eu quero agua mineral com gas, por favor.")
 * ```
 */
class RoomCartaoRepository(
    private val cartaoDao: CartaoDao,
    private val jsonDataSource: JsonDataSource? = null,
    private val jsonSerializer: Json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CartaoRepository {

    private val mutexPovoamento: Mutex = Mutex()

    @Volatile
    private var povoado: Boolean = false

    override fun observarTodos(): Flow<List<Cartao>> = flow {
        garantirDadosIniciais()
        emitAll(cartaoDao.observarTodos().map { lista -> lista.map { it.toDomain() } })
    }.flowOn(ioDispatcher)

    override suspend fun obterTodos(): List<Cartao> = comBancoPronto {
        cartaoDao.obterTodos().map { it.toDomain() }
    }

    override suspend fun obterGrade(): List<Cartao> = comBancoPronto {
        cartaoDao.obterGrade().map { it.toDomain() }
    }

    override suspend fun obterBarraFixa(): List<Cartao> = comBancoPronto {
        cartaoDao.obterBarraFixa().map { it.toDomain() }
    }

    override suspend fun obterPorId(id: String): Cartao? {
        if (id.isBlank()) return null
        return comBancoPronto { cartaoDao.obterPorId(id)?.toDomain() }
    }

    override suspend fun salvar(cartao: Cartao) = comBancoPronto {
        val entidade = CartaoEntity.fromDomain(cartao, personalizado = true)
        cartaoDao.inserir(entidade)
    }

    override suspend fun atualizarFrase(id: String, novaFrase: String): Boolean {
        if (id.isBlank() || novaFrase.isBlank()) return false
        return comBancoPronto {
            val linhasAfetadas: Int = cartaoDao.atualizarFrase(id, novaFrase.trim())
            linhasAfetadas > 0
        }
    }

    override suspend fun updateVoiceReference(id: String, expectedPhrase: String, reference: String): Boolean {
        if (id.isBlank() || expectedPhrase.isBlank()) return false
        return comBancoPronto { cartaoDao.updateVoiceReference(id, expectedPhrase, reference) > 0 }
    }

    override suspend fun remover(id: String): Boolean {
        if (id.isBlank()) return false
        return comBancoPronto {
            val linhasRemovidas: Int = cartaoDao.remover(id)
            linhasRemovidas > 0
        }
    }

    private suspend fun <T> comBancoPronto(bloco: suspend () -> T): T = withContext(ioDispatcher) {
        garantirDadosIniciais()
        bloco()
    }

    private suspend fun garantirDadosIniciais() {
        if (povoado) return
        mutexPovoamento.withLock {
            if (povoado) return
            popularDadosIniciaisSeNecessario()
            povoado = true
        }
    }

    private suspend fun popularDadosIniciaisSeNecessario() {
        if (jsonDataSource == null) {
            return
        }

        val jsonString: String = jsonDataSource.readJsonString()
        if (jsonString.isBlank()) {
            return
        }

        val cartoesPadrao: List<Cartao> = jsonSerializer.decodeFromString(jsonString)
        val idsExistentes: Set<String> = cartaoDao.obterTodos().map { it.id }.toSet()
        val cartoesAusentes: List<Cartao> = cartoesPadrao.filter { it.id !in idsExistentes }

        if (cartoesAusentes.isNotEmpty()) {
            val entidades: List<CartaoEntity> = cartoesAusentes.map {
                CartaoEntity.fromDomain(it, personalizado = false)
            }
            cartaoDao.inserirLoteInicial(entidades)
        }
    }
}
