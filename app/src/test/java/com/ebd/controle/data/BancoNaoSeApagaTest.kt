package com.ebd.controle.data

import android.database.sqlite.SQLiteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val ARQUIVO = "ebd-controle.db"

/**
 * Quando não há caminho de migração, o app pode falhar — o que não pode é apagar o banco.
 * Acontece com uma migração esquecida, um banco antigo demais ou um APK mais velho
 * instalado sobre um mais novo.
 */
class BancoNaoSeApagaTest : BaseBancoTest() {

    @Before fun limpar() { fecharSingleton(); contexto.deleteDatabase(ARQUIVO) }
    @After fun depois() { fecharSingleton() }

    private fun fecharSingleton() {
        val campo = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (campo.get(null) as AppDatabase?)?.close()
        campo.set(null, null)
    }

    private fun abrirBruto() = SQLiteDatabase.openOrCreateDatabase(
        contexto.getDatabasePath(ARQUIVO).apply { parentFile!!.mkdirs() }, null
    )

    private fun naoApaga(versao: Int) {
        abrirBruto().use {
            it.execSQL("CREATE TABLE classes (id INTEGER PRIMARY KEY, nome TEXT)")
            it.execSQL("INSERT INTO classes VALUES (1, 'Classe Teste')")
            it.version = versao
        }

        val falha = runCatching { AppDatabase.get(contexto).openHelper.writableDatabase }
        fecharSingleton()

        abrirBruto().use { db ->
            db.rawQuery("SELECT nome FROM classes", null).use { c ->
                assertEquals("os dados sumiram do banco na versão $versao", 1, c.count)
                c.moveToFirst()
                assertEquals("Classe Teste", c.getString(0))
            }
            assertEquals("a versão do banco foi alterada", versao, db.version)
        }
        assertEquals("abrir deveria falhar", true, falha.isFailure)
    }

    @Test fun bancoDeVersaoMaisNovaNaoEhApagado() { naoApaga(AppDatabase.VERSAO_ESQUEMA + 1) }

    @Test fun bancoSemCaminhoDeMigracaoNaoEhApagado() { naoApaga(3) }
}
