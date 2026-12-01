package com.ebd.controle

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ebd.controle.ui.SettingsViewModel
import com.ebd.controle.ui.nav.AppRoot
import com.ebd.controle.ui.theme.EBDTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Sincronização automática atrelada ao ciclo de vida do app:
        // sincroniza ao abrir/voltar e mantém um backstop periódico enquanto aberto.
        val app = application as EBDApp
        val sync = app.syncManager
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                sync.aoAbrir()
                // Cópia diária: roda antes de qualquer edição da sessão e falha em silêncio.
                owner.lifecycleScope.launch(Dispatchers.IO) { app.backupAutomatico.diarioSeNecessario() }
            }
            override fun onStop(owner: LifecycleOwner) = sync.aoFechar()
        })

        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val isDark by settingsVm.isDarkMode.collectAsStateWithLifecycle()

            EBDTheme(useDark = isDark) {
                AppRoot()
            }
        }
    }
}
