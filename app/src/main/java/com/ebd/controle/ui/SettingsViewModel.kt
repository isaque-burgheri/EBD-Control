package com.ebd.controle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.ebd.controle.EBDApp
import com.ebd.controle.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth

/* ----------------------- Configurações ----------------------- */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo()
    private val sync = (app as EBDApp).syncManager
    private val backup = (app as EBDApp).backupAutomatico
    private val prefs = app.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)

    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("dark_mode", false))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    private val _syncUrl = MutableStateFlow(prefs.getString("sync_url", "") ?: "")
    val syncUrl: StateFlow<String> = _syncUrl.asStateFlow()

    private val _autoSync = MutableStateFlow(prefs.getBoolean("auto_sync", true))
    val autoSync: StateFlow<Boolean> = _autoSync.asStateFlow()

    private val _lembrete = MutableStateFlow(com.ebd.controle.lembrete.LembreteChamada.ativo(app))
    val lembrete: StateFlow<Boolean> = _lembrete.asStateFlow()

    fun setLembrete(ligado: Boolean) {
        prefs.edit().putBoolean(com.ebd.controle.lembrete.LembreteChamada.PREF, ligado).apply()
        _lembrete.value = ligado
        com.ebd.controle.lembrete.LembreteChamada.agendar(getApplication())   // religa ou cancela o alarme
    }

    /** Estado e horário da última sincronização vêm direto do SyncManager. */
    val syncStatus: StateFlow<SyncStatus> = sync.status
    val ultimaSync: StateFlow<Long> = sync.ultimaSync

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.edit().putBoolean("dark_mode", enabled).apply()
            _isDarkMode.value = enabled
        }
    }

    fun setSyncUrl(url: String) {
        val limpa = url.trim()
        prefs.edit().putString("sync_url", limpa).apply()
        _syncUrl.value = limpa
    }

    fun setAutoSync(enabled: Boolean) {
        prefs.edit().putBoolean("auto_sync", enabled).apply()
        _autoSync.value = enabled
        if (enabled) sync.aoAbrir()   // ligou: já sincroniza e religa o periódico
    }

    /** Botão "Sincronizar agora": força uma sincronização imediata de mão dupla. */
    fun sincronizar(onResult: (Boolean, String) -> Unit) {
        sync.disparar(manual = true, onResult = onResult)
    }

    /**
     * Apaga TODOS os dados do app (classes, membros, chamadas, finanças,
     * visitantes) deixando o aplicativo "do zero". NÃO mexe nas preferências:
     * a URL da planilha e o tema escolhido permanecem.
     */
    fun resetarApp(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                // Cópia ANTES de apagar. Se ela falhar, nada é apagado.
                val copia = sync.semSincronizar {
                    val c = backup.criar(BackupAutomatico.Tipo.SEGURANCA, "reset")
                    repo.limparTudo()
                    c
                }
                onResult(true, if (copia != null) "App resetado. Uma cópia do que havia foi guardada em Backup e dados."
                               else "App resetado. Não havia dados.")
            } catch (e: Exception) {
                onResult(false, "Nada foi apagado. Falha ao resetar: ${e.message}")
            }
        }
    }
}
