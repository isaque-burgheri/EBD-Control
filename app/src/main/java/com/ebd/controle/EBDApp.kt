package com.ebd.controle

import android.app.Application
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
        syncManager = SyncManager(this, repository, db)
        syncManager.iniciar()
        backupAutomatico = BackupAutomatico(this, repository)
    }
}
