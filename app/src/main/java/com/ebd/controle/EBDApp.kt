package com.ebd.controle

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.ebd.controle.data.AppDatabase
import com.ebd.controle.data.BackupAutomatico
import com.ebd.controle.data.Repository
import com.ebd.controle.data.SyncManager

class EBDApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var syncManager: SyncManager
        private set
    lateinit var backupAutomatico: BackupAutomatico
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.get(this)
        repository = Repository(db)
        // Carimbos novos precisam passar do maior que já está no banco (relógio atrasado/adiantado).
        CoroutineScope(Dispatchers.IO).launch { repository.semearCarimbo() }
        syncManager = SyncManager(this, repository, db)
        syncManager.iniciar()
        backupAutomatico = BackupAutomatico(this, repository)
        // Reagenda o lembrete de domingo toda vez que o app sobe (o Android apaga alarmes às vezes).
        com.ebd.controle.lembrete.LembreteChamada.agendar(this)
    }
}
