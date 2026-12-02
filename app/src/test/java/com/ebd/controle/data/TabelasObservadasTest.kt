package com.ebd.controle.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A sincronização automática só dispara para as tabelas que o SyncManager observa.
 * Uma tabela esquecida ali não dá erro: ela simplesmente demora a subir.
 */
class TabelasObservadasTest : BaseBancoTest() {

    @Test
    fun todaTabelaDoBancoDisparaASincronizacao() {
        val db = Celular().db
        val doBanco = mutableSetOf<String>()
        db.openHelper.writableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
            while (c.moveToNext()) doBanco.add(c.getString(0))
        }
        // Tabelas internas do SQLite, do Android e do próprio Room.
        doBanco.removeAll { it.startsWith("sqlite_") || it.startsWith("android_") || it.startsWith("room_") }

        assertEquals(doBanco.sorted(), SyncManager.TABELAS.sorted())
    }
}
