package com.ebd.controle.lembrete

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ebd.controle.EBDApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Recebe o alarme das 10h20 e também os eventos que apagam alarmes (reiniciar, mudar a hora ou o
 * fuso, atualizar o app): nesses, só reagenda. Em qualquer caso termina reagendando o próximo domingo.
 */
class LembreteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendente = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == LembreteChamada.ACAO && LembreteChamada.ativo(context) &&
                    LocalDate.now().dayOfWeek == DayOfWeek.SUNDAY
                ) {
                    val repo = (context.applicationContext as EBDApp).repository
                    val faltando = LembreteChamada.classesSemChamada(
                        repo.listarClasses(), repo.listarTodasChamadas(), LocalDate.now()
                    )
                    LembreteChamada.notificar(context, faltando)
                }
            } catch (_: Exception) {
                // Lembrete é só um aviso: falhar aqui nunca pode derrubar o app.
            } finally {
                LembreteChamada.agendar(context)
                pendente.finish()
            }
        }
    }
}
