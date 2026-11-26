package com.aulasandroid.mobiledialoga.core.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.aulasandroid.mobiledialoga.feature.paciente.tratamento.TratamentoUi
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Lembretes locais das doses do tratamento. Para cada horário de um tratamento com "lembrete ativo"
 * são agendados dois avisos por dia, que funcionam mesmo com o app fechado e sem internet:
 *  - [MINUTOS_ANTES] minutos antes ("Daqui a pouco é hora de tomar ...")
 *  - na hora exata ("Hora de tomar ...")
 *
 * Se a dose de hoje já foi tomada, os avisos de hoje são pulados e o próximo fica para amanhã.
 * Cada alarme, ao disparar, agenda o do dia seguinte, então o ciclo se mantém sozinho.
 */
object LembreteDoseScheduler {

    private const val PREFS = "lembretes_dose"
    private const val KEY_LISTA = "lista"
    private const val KEY_TOMADA = "tomada_" // + horarioId -> "yyyy-MM-dd" do último dia em que foi tomada

    const val ACAO_ALARME = "com.aulasandroid.mobiledialoga.LEMBRETE_DOSE"
    const val EXTRA_HORARIO_ID = "horario_id"
    const val EXTRA_TIPO = "tipo"

    const val MINUTOS_ANTES = 10
    const val TIPO_ANTES = 0
    const val TIPO_NA_HORA = 1

    data class Item(val horarioId: Int, val nome: String, val dosagem: String, val hora: String)

    /**
     * Substitui todos os lembretes pelos da lista atual. Chame sempre que a lista de tratamentos
     * mudar (abrir a tela, criar/editar/excluir, tomar uma dose).
     */
    fun agendar(context: Context, tratamentos: List<TratamentoUi>) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        // cancela o que existia (horários podem ter mudado de id ao editar um tratamento)
        lerItens(prefs).forEach { cancelar(app, it.horarioId) }

        val hoje = LocalDate.now().toString()
        val itens = mutableListOf<Item>()
        val edit = prefs.edit()

        tratamentos.filter { it.lembreteAtivo }.forEach { t ->
            t.doses.forEach { d ->
                itens += Item(d.horarioId, t.nome, t.dosagem, d.hora)
                if (d.tomada) edit.putString(KEY_TOMADA + d.horarioId, hoje)
                else if (prefs.getString(KEY_TOMADA + d.horarioId, null) == hoje) edit.remove(KEY_TOMADA + d.horarioId)
            }
        }
        edit.putString(KEY_LISTA, paraJson(itens)).apply()

        itens.forEach { item ->
            val pularHoje = prefs.getString(KEY_TOMADA + item.horarioId, null) == hoje
            armar(app, item, TIPO_ANTES, pularHoje)
            armar(app, item, TIPO_NA_HORA, pularHoje)
        }
    }

    /** Recria os alarmes salvos (depois de reiniciar o aparelho, trocar o fuso ou atualizar o app). */
    fun reagendarSalvos(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hoje = LocalDate.now().toString()
        lerItens(prefs).forEach { item ->
            val pularHoje = prefs.getString(KEY_TOMADA + item.horarioId, null) == hoje
            armar(app, item, TIPO_ANTES, pularHoje)
            armar(app, item, TIPO_NA_HORA, pularHoje)
        }
    }

    /** Cancela tudo e esquece os dados (usado no logout). */
    fun cancelarTodos(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        lerItens(prefs).forEach { cancelar(app, it.horarioId) }
        prefs.edit().clear().apply()
    }

    internal fun buscar(context: Context, horarioId: Int): Item? =
        lerItens(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)).firstOrNull { it.horarioId == horarioId }

    internal fun tomadaEm(context: Context, horarioId: Int, data: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TOMADA + horarioId, null) == data

    /** Agenda a próxima ocorrência (sem pular hoje); usado pelo receiver depois de disparar. */
    internal fun armarProximo(context: Context, item: Item, tipo: Int) =
        armar(context.applicationContext, item, tipo, pularHoje = false)

    // ------------------------------------------------------------------ internos

    private fun offsetMin(tipo: Int) = if (tipo == TIPO_ANTES) MINUTOS_ANTES.toLong() else 0L

    private fun requestCode(horarioId: Int, tipo: Int) = horarioId * 2 + tipo

    private fun armar(context: Context, item: Item, tipo: Int, pularHoje: Boolean) {
        val partes = item.hora.split(":")
        val h = partes.getOrNull(0)?.toIntOrNull() ?: return
        val m = partes.getOrNull(1)?.toIntOrNull() ?: return

        val agora = LocalDateTime.now()
        var alvo = LocalDate.now().atTime(LocalTime.of(h, m)).minusMinutes(offsetMin(tipo))
        if (pularHoje || !alvo.isAfter(agora.plusSeconds(30))) alvo = alvo.plusDays(1)
        val millis = alvo.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, item.horarioId, tipo, criar = true) ?: return

        try {
            val podeExato = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            when {
                podeExato && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                podeExato -> alarmManager.setExact(AlarmManager.RTC_WAKEUP, millis, pi)
                // sem a permissão de alarme exato o Android pode atrasar alguns minutos, mas o aviso sai
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
                else -> alarmManager.set(AlarmManager.RTC_WAKEUP, millis, pi)
            }
        } catch (_: SecurityException) {
            // permissão de alarme exato revogada no meio do caminho: cai para o alarme aproximado
            try {
                alarmManager.set(AlarmManager.RTC_WAKEUP, millis, pi)
            } catch (_: Exception) {
            }
        }
    }

    private fun cancelar(context: Context, horarioId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(TIPO_ANTES, TIPO_NA_HORA).forEach { tipo ->
            pendingIntent(context, horarioId, tipo, criar = false)?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
    }

    private fun pendingIntent(context: Context, horarioId: Int, tipo: Int, criar: Boolean): PendingIntent? {
        val intent = Intent(context, LembreteDoseReceiver::class.java).apply {
            action = ACAO_ALARME
            putExtra(EXTRA_HORARIO_ID, horarioId)
            putExtra(EXTRA_TIPO, tipo)
        }
        val flags = (if (criar) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode(horarioId, tipo), intent, flags)
    }

    private fun paraJson(itens: List<Item>): String = JSONArray().apply {
        itens.forEach {
            put(JSONObject().put("id", it.horarioId).put("nome", it.nome).put("dosagem", it.dosagem).put("hora", it.hora))
        }
    }.toString()

    private fun lerItens(prefs: android.content.SharedPreferences): List<Item> {
        val bruto = prefs.getString(KEY_LISTA, null) ?: return emptyList()
        return try {
            val arr = JSONArray(bruto)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Item(o.getInt("id"), o.getString("nome"), o.optString("dosagem"), o.getString("hora"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

/** Dispara quando chega a hora do aviso: mostra a notificação (se a dose ainda não foi tomada) e agenda o dia seguinte. */
class LembreteDoseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LembreteDoseScheduler.ACAO_ALARME) return
        val horarioId = intent.getIntExtra(LembreteDoseScheduler.EXTRA_HORARIO_ID, -1)
        val tipo = intent.getIntExtra(LembreteDoseScheduler.EXTRA_TIPO, LembreteDoseScheduler.TIPO_NA_HORA)
        if (horarioId < 0) return

        // tratamento excluído ou lembrete desligado desde o último agendamento: não faz nada
        val item = LembreteDoseScheduler.buscar(context, horarioId) ?: return

        // a data da DOSE (o aviso "antes" de uma dose à 00:05 sai às 23:55 do dia anterior)
        val offset = if (tipo == LembreteDoseScheduler.TIPO_ANTES) LembreteDoseScheduler.MINUTOS_ANTES.toLong() else 0L
        val dataDose = LocalDateTime.now().plusMinutes(offset).toLocalDate().toString()

        if (!LembreteDoseScheduler.tomadaEm(context, horarioId, dataDose)) {
            val nomeDose = listOf(item.nome, item.dosagem).filter { it.isNotBlank() }.joinToString(" ")
            val (titulo, mensagem) = if (tipo == LembreteDoseScheduler.TIPO_ANTES) {
                "Já está quase na hora do remédio" to
                    "$nomeDose às ${item.hora} — faltam ${LembreteDoseScheduler.MINUTOS_ANTES} minutos."
            } else {
                "Hora de tomar seu remédio" to
                    "$nomeDose · ${item.hora}. Abra o Dialoga e toque em \"Tomar\" para registrar."
            }
            // id único por dose/dia/tipo (o NotificationHelper ignora ids já entregues)
            val id = "$dataDose|$horarioId|$tipo".hashCode() and 0x3FFFFFFF
            NotificationHelper.mostrarNotificacao(context, titulo, mensagem, id)
        }

        LembreteDoseScheduler.armarProximo(context, item, tipo)
    }
}

/** Recria os alarmes depois de reiniciar o aparelho, atualizar o app ou mudar a hora/fuso. */
class ReagendarLembretesReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> LembreteDoseScheduler.reagendarSalvos(context)
        }
    }
}
