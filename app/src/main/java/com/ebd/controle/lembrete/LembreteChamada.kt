package com.ebd.controle.lembrete

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ebd.controle.MainActivity
import com.ebd.controle.data.Chamada
import com.ebd.controle.data.Classe
import com.ebd.controle.data.intervaloDoDiaUtc
import com.ebd.controle.data.toMillis
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Lembrete de domingo, às 10h20: "a chamada ainda não foi feita". O horário é aproximado de
 * propósito: um alarme exato exige uma permissão especial do Android, e uns minutos de diferença
 * não importam para um lembrete. O texto só aparece se ainda houver classe sem chamada no dia.
 */
object LembreteChamada {
    const val HORA = 10
    const val MINUTO = 20
    const val ACAO = "com.ebd.controle.LEMBRETE_CHAMADA"
    const val PREF = "lembrete_chamada"
    private const val CANAL = "lembrete_chamada"
    private const val ID_NOTIFICACAO = 2020

    /** O próximo domingo às 10h20 estritamente depois de [agora] (hoje, se ainda não passou). */
    fun proximoDisparo(agora: ZonedDateTime): ZonedDateTime {
        fun domingo(dia: LocalDate) = dia.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .atTime(HORA, MINUTO).atZone(agora.zone)
        val hoje = domingo(agora.toLocalDate())
        return if (hoje.isAfter(agora)) hoje else domingo(agora.toLocalDate().plusDays(1))
    }

    /** Nomes das classes que ainda não têm chamada (não excluída) no dia [hoje]. */
    fun classesSemChamada(classes: List<Classe>, chamadas: List<Chamada>, hoje: LocalDate): List<String> {
        val (ini, fim) = hoje.toMillis().intervaloDoDiaUtc()
        val feitas = chamadas.filter { it.deleted != true && it.data >= ini && it.data < fim }.map { it.classeId }.toSet()
        return classes.filter { it.deleted != true && it.id !in feitas }.map { it.nome }
    }

    fun ativo(ctx: Context): Boolean =
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean(PREF, true)

    private fun intentDoAlarme(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, LembreteReceiver::class.java).setAction(ACAO),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Agenda (ou reagenda) o próximo domingo. Sem efeito se o lembrete estiver desligado. */
    fun agendar(ctx: Context, agora: ZonedDateTime = ZonedDateTime.now()) {
        val alarmes = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!ativo(ctx)) { alarmes.cancel(intentDoAlarme(ctx)); return }
        val quando = proximoDisparo(agora).toInstant().toEpochMilli()
        // Inexato e sem permissão especial; ainda dispara com o celular em repouso.
        alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, intentDoAlarme(ctx))
    }

    fun cancelar(ctx: Context) {
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(intentDoAlarme(ctx))
    }

    fun notificar(ctx: Context, classesFaltando: List<String>) {
        if (classesFaltando.isEmpty()) return
        val gerente = NotificationManagerCompat.from(ctx)
        if (!gerente.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            gerente.createNotificationChannel(
                NotificationChannel(CANAL, "Lembrete da chamada", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val abrir = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val texto = "Ainda não foi feita a chamada de: " + classesFaltando.joinToString(", ")
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Chamada de hoje")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try { gerente.notify(ID_NOTIFICACAO, n) } catch (_: SecurityException) { /* sem permissão: nada a fazer */ }
    }
}
