package com.ebd.controle.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/*
 * Base dos testes de dados. Todos os nomes usados nos testes são fictícios.
 *
 * `application = Application` evita subir o EBDApp, que ligaria a sincronização.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
abstract class BaseBancoTest {

    protected val contexto: Context get() = ApplicationProvider.getApplicationContext()
    private val bancos = mutableListOf<AppDatabase>()

    /** Um "celular": banco em memória, vazio e independente dos outros. */
    protected inner class Celular {
        val db: AppDatabase = Room.inMemoryDatabaseBuilder(contexto, AppDatabase::class.java)
            .allowMainThreadQueries().build().also { bancos.add(it) }
        val repo = Repository(db)
    }

    @After
    fun fecharBancos() {
        bancos.forEach { it.close() }
        bancos.clear()
    }

    /** Resposta da planilha contendo só as listas informadas. */
    protected fun daNuvem(vararg tabelas: Pair<String, List<JSONObject>>) = JSONObject().apply {
        tabelas.forEach { (nome, linhas) -> put(nome, JSONArray(linhas)) }
    }

    protected fun json(vararg campos: Pair<String, Any?>) = JSONObject().apply {
        campos.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) }
    }

    protected fun classeNuvem(uid: String = "c1", nome: String = "Classe Teste", updatedAt: Long = 100) =
        json("uid" to uid, "nome" to nome, "faixaEtaria" to "", "professores" to "",
            "updatedAt" to updatedAt, "deleted" to 0)

    protected fun alunoNuvem(updatedAt: Long, vararg extras: Pair<String, Any?>) =
        json("uid" to "a1", "classeUid" to "c1", "nome" to "Pessoa Teste", "telefone" to "",
            "cargo" to "", "ativo" to 1, "especial" to 0, "updatedAt" to updatedAt, "deleted" to 0)
            .apply { extras.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }
}
