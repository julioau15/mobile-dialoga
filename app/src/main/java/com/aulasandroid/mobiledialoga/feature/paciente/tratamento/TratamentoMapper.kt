package com.aulasandroid.mobiledialoga.feature.paciente.tratamento

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject

object TratamentoMapper {

    /** O back devolve { response: { tratamento: [ { ..., horarios: [ { id, horario: "08:00:00" } ] } ] } }. */
    private fun achaLista(no: JsonElement?): JsonArray {
        if (no == null || no.isJsonNull) return JsonArray()
        if (no.isJsonArray) return no.asJsonArray
        if (!no.isJsonObject) return JsonArray()
        val obj = no.asJsonObject
        for (k in listOf("tratamento", "tratamentos", "medicamentos", "medicacao", "tratamento_paciente", "tratamentos_compartilhados", "response", "dados")) {
            val e = obj.get(k) ?: continue
            if (e.isJsonArray) return e.asJsonArray
            if (e.isJsonObject) achaLista(e).takeIf { it.size() > 0 }?.let { return it }
        }
        return JsonArray()
    }

    private fun JsonObject.texto(vararg chaves: String): String? =
        chaves.firstNotNullOfOrNull { c ->
            get(c)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
        }

    private fun JsonObject.ativo(chave: String): Boolean {
        val p = get(chave)?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive ?: return false
        return when {
            p.isBoolean -> p.asBoolean
            p.isNumber -> p.asInt != 0
            else -> p.asString.let { it == "1" || it.equals("true", ignoreCase = true) }
        }
    }

    /** "08:00:00" (ou qualquer texto com hh:mm) -> "08:00". */
    fun horaCurta(bruto: String): String? {
        val m = Regex("(\\d{1,2}):(\\d{2})").find(bruto) ?: return null
        return "%02d:%s".format(m.groupValues[1].toInt(), m.groupValues[2])
    }

    fun lista(json: JsonObject?): List<TratamentoUi> =
        achaLista(json).mapNotNull { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val id = o.get("id")?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
                ?: return@mapNotNull null
            val nome = o.texto("nome_medicamento", "nome") ?: return@mapNotNull null

            val horarios = (o.get("horarios")?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()).mapNotNull { h ->
                when {
                    h.isJsonPrimitive -> h.asString
                    h.isJsonObject -> h.asJsonObject.texto("horario", "hora")
                    else -> null
                }?.let(::horaCurta)
            }.sorted()

            val doses = (o.get("horarios")?.takeIf { it.isJsonArray }?.asJsonArray ?: JsonArray()).mapNotNull { h ->
                val ho = h.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val horarioId = ho.get("id")?.takeIf { it.isJsonPrimitive }?.let { runCatching { it.asInt }.getOrNull() }
                    ?: return@mapNotNull null
                val hora = ho.texto("horario", "hora")?.let(::horaCurta) ?: return@mapNotNull null
                val dose = ho.get("dose_hoje")?.takeIf { it.isJsonObject }?.asJsonObject
                DoseUi(
                    horarioId = horarioId,
                    hora = hora,
                    tomada = dose?.texto("status")?.equals("tomada", ignoreCase = true) == true,
                    horaConfirmacao = dose?.texto("hora_confirmacao")?.let(::horaCurta)
                )
            }.sortedBy { it.hora }

            TratamentoUi(
                id = id,
                nome = nome,
                dosagem = o.texto("dosagem", "dose").orEmpty(),
                frequencia = o.texto("frequencia").orEmpty(),
                lembreteAtivo = o.ativo("lembrete_ativo"),
                horarios = horarios,
                doses = doses
            )
        }

    /**
     * Resposta do GET /pacientes/me/doses:
     * { response: { doses: [ { id_horario_tratamento, status, data_hora_confirmacao: "2026-11-23 09:30:00" } ] } }.
     * Devolve a situação de hoje por id do horário.
     */
    fun dosesHoje(json: JsonObject?): Map<Int, DoseHoje> {
        val resp = json?.get("response")?.takeIf { it.isJsonObject }?.asJsonObject ?: return emptyMap()
        val doses = resp.get("doses")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyMap()
        val mapa = mutableMapOf<Int, DoseHoje>()
        doses.forEach { el ->
            val o = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val id = o.get("id_horario_tratamento")?.takeIf { it.isJsonPrimitive }
                ?.let { runCatching { it.asInt }.getOrNull() } ?: return@forEach
            mapa[id] = DoseHoje(
                tomada = o.texto("status")?.equals("tomada", ignoreCase = true) == true,
                horaConfirmacao = o.texto("data_hora_confirmacao")?.let(::horaCurta)
            )
        }
        return mapa
    }

    /** Aplica a situação de hoje (GET /pacientes/me/doses) nas doses de cada tratamento. */
    fun comDosesHoje(tratamentos: List<TratamentoUi>, hoje: Map<Int, DoseHoje>): List<TratamentoUi> =
        if (hoje.isEmpty()) tratamentos
        else tratamentos.map { t ->
            t.copy(doses = t.doses.map { d ->
                val h = hoje[d.horarioId]
                if (h != null && h.tomada) d.copy(tomada = true, horaConfirmacao = h.horaConfirmacao) else d
            })
        }

    /** Texto do campo "message" de uma resposta de erro do back (ex.: dose ainda não liberada). */
    fun mensagemErro(corpo: String?): String? = runCatching {
        com.google.gson.Gson().fromJson(corpo, JsonObject::class.java)
            ?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Corpo do POST /pacientes/me/tratamentos e do PUT /tratamentos/{id} (o PUT exige "horarios"). */
    fun corpo(form: FormTratamento): JsonObject = JsonObject().apply {
        addProperty("nome_medicamento", form.nome.trim())
        addProperty("dosagem", form.dosagem.trim())
        addProperty("frequencia", form.frequencia.rotulo)
        addProperty("lembrete_ativo", if (form.lembreteAtivo) 1 else 0)
        add("horarios", JsonArray().apply {
            form.horarios.filterNotNull().forEach { h ->
                add(JsonObject().apply { addProperty("horario", "$h:00") })
            }
        })
    }
}

/** Situação de hoje de um horário, como o back devolve em GET /pacientes/me/doses. */
data class DoseHoje(val tomada: Boolean, val horaConfirmacao: String?)
