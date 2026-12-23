package com.ebd.controle.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

const val PEDIDO_PLANEJADO = "PLANEJADO"
const val PEDIDO_REALIZADO = "PEDIDO"
const val PEDIDO_RECEBIDO = "RECEBIDO"

/** Pedido e recebimento de revistas do programa Revista Presente. */
@Entity(tableName = "pedidos_revistas")
data class PedidoRevista(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ano: Int,
    val trimestre: Int,
    val faixaEtaria: String,
    val quantidade: Int,
    val valorUnitarioCentavos: Long,
    val fornecedor: String = "",
    val status: String = PEDIDO_PLANEJADO,
    val dataPedido: Long = 0L,
    val dataRecebimento: Long? = null,
    val observacao: String = "",
    val uid: String? = null,
    val updatedAt: Long? = null,
    val deleted: Boolean? = null
)

@Dao
interface PedidoRevistaDao {
    @Query("SELECT * FROM pedidos_revistas WHERE IFNULL(deleted,0)=0 ORDER BY ano DESC, trimestre DESC, id DESC")
    fun observarTodos(): Flow<List<PedidoRevista>>

    @Query("SELECT * FROM pedidos_revistas WHERE IFNULL(deleted,0)=0 ORDER BY ano DESC, trimestre DESC, id DESC")
    suspend fun listarTodos(): List<PedidoRevista>

    @Query("SELECT * FROM pedidos_revistas")
    suspend fun todosIncl(): List<PedidoRevista>

    @Query("SELECT * FROM pedidos_revistas WHERE uid = :uid LIMIT 1")
    suspend fun porUid(uid: String): PedidoRevista?

    @Insert
    suspend fun inserir(pedido: PedidoRevista): Long

    @Update
    suspend fun atualizar(pedido: PedidoRevista)

    @Query("DELETE FROM pedidos_revistas")
    suspend fun deletarTudo()
}
