package com.ebd.controle.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

const val FUNDO_RECEITA = "RECEITA"
const val FUNDO_DESPESA = "DESPESA"
const val FUNDO_DINHEIRO = "DINHEIRO"
const val FUNDO_PIX = "PIX"
const val FUNDO_TRANSFERENCIA = "TRANSFERENCIA"
const val FUNDO_OUTRO = "OUTRO"

/**
 * Movimento financeiro do Fundo EBD. Valor em centavos para evitar imprecisão.
 * Oferta de chamada e contribuição histórica de professor não são importadas automaticamente.
 */
@Entity(tableName = "lancamentos_fundo")
data class LancamentoFundo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: String,
    val categoria: String,
    val descricao: String,
    val valorCentavos: Long,
    val dataCompetencia: Long,
    val dataLancamento: Long,
    val forma: String = FUNDO_DINHEIRO,
    val origem: String = "",
    val observacao: String = "",
    val uid: String? = null,
    val updatedAt: Long? = null,
    val deleted: Boolean? = null
)

@Dao
interface LancamentoFundoDao {
    @Query("SELECT * FROM lancamentos_fundo WHERE IFNULL(deleted,0)=0 ORDER BY dataCompetencia DESC, id DESC")
    fun observarTodos(): Flow<List<LancamentoFundo>>

    @Query("SELECT * FROM lancamentos_fundo WHERE IFNULL(deleted,0)=0 ORDER BY dataCompetencia DESC, id DESC")
    suspend fun listarTodos(): List<LancamentoFundo>

    @Query("SELECT * FROM lancamentos_fundo")
    suspend fun todosIncl(): List<LancamentoFundo>

    @Query("SELECT * FROM lancamentos_fundo WHERE uid = :uid LIMIT 1")
    suspend fun porUid(uid: String): LancamentoFundo?

    @Insert
    suspend fun inserir(lancamento: LancamentoFundo): Long

    @Update
    suspend fun atualizar(lancamento: LancamentoFundo)

    @Query("DELETE FROM lancamentos_fundo")
    suspend fun deletarTudo()
}
