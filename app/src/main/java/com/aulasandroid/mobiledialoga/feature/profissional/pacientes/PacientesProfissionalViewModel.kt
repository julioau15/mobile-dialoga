package com.aulasandroid.mobiledialoga.feature.profissional.pacientes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aulasandroid.mobiledialoga.data.remote.RetrofitFactory
import com.aulasandroid.mobiledialoga.feature.paciente.home.DashboardMapper
import com.aulasandroid.mobiledialoga.feature.paciente.home.RegistroHumorApi
import com.aulasandroid.mobiledialoga.feature.paciente.tratamento.TratamentoMapper
import com.aulasandroid.mobiledialoga.feature.paciente.tratamento.TratamentoUi
import kotlinx.coroutines.Job
import com.aulasandroid.mobiledialoga.feature.profissional.tarefas.model.hojeIso
import com.aulasandroid.mobiledialoga.feature.profissional.tarefas.model.paraIso
import com.aulasandroid.mobiledialoga.feature.vinculos.components.listaEm
import com.aulasandroid.mobiledialoga.feature.vinculos.components.mensagemErroHttp
import com.aulasandroid.mobiledialoga.feature.vinculos.components.num
import com.aulasandroid.mobiledialoga.feature.vinculos.components.txt
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.awaitResponse

/** Status do vínculo no back: 0 = aguardando aceite, 1 = ativo, 2 = recusado. */
data class PacienteVinculadoUi(
    val id: Int,
    val idVinculo: Int,
    val nome: String,
    val ativo: Boolean, // status_atividade do paciente
    val statusVinculo: Int,
    val origemCadastro: Int, // 1 = profissional convidou, 2 = paciente convidou
    val desdeIso: String?,
    val email: String?, // o back só devolve contato depois que o vínculo é aceito
    val celular: String?,
    val foto: String?
) {
    val aguardandoAceite: Boolean get() = statusVinculo == 0
    val podeAprovar: Boolean get() = statusVinculo == 0 && origemCadastro == 2
}

data class ConsultaDoPacienteUi(
    val idPaciente: Int,
    val dataIso: String,
    val cancelada: Boolean
)

data class AnotacaoUi(
    val id: Int,
    val titulo: String,
    val conteudo: String,
    val criadaIso: String?
)

/** Uma dose registrada pelo paciente: dia previsto (yyyy-MM-dd) e se foi tomada. */
data class RegistroDoseUi(val dataIso: String, val tomada: Boolean)

data class PacienteBuscaUi(val id: Int, val nome: String, val email: String?)

data class PacientesProfissionalState(
    val isLoading: Boolean = false,
    val carregou: Boolean = false,
    val erro: String? = null,
    val pacientes: List<PacienteVinculadoUi> = emptyList(),
    val consultas: List<ConsultaDoPacienteUi> = emptyList(),
    // anotações do paciente aberto
    val anotacoes: List<AnotacaoUi> = emptyList(),
    val carregandoAnotacoes: Boolean = false,
    val erroAnotacoes: String? = null,
    // busca do modal "Novo paciente"
    val buscando: Boolean = false,
    val buscaFeita: Boolean = false,
    val resultadosBusca: List<PacienteBuscaUi> = emptyList(),
    // ações
    val salvando: Boolean = false,
    val acessoSolicitado: Set<Int> = emptySet(),
    val acessos: Map<Int, String> = emptyMap(),
    val idIndicadores: Int? = null,
    val carregandoIndicadores: Boolean = false,
    val erroIndicadores: String? = null,
    val categorias: Set<String> = emptySet(),
    val registrosCompartilhados: List<RegistroHumorApi> = emptyList(),
    val tratamentosCompartilhados: List<TratamentoUi> = emptyList(),
    // doses por id de horário de tratamento (base da aderência)
    val dosesPorHorario: Map<Int, List<RegistroDoseUi>> = emptyMap(),
    val carregandoDoses: Boolean = false,
    val toast: String? = null,
    val toastSucesso: Boolean = true
) {
    val pacientesAtivos: Int get() = pacientes.count { it.ativo }

    fun proximaConsulta(idPaciente: Int): String? {
        val hoje = hojeIso()
        return consultas.filter { it.idPaciente == idPaciente && it.dataIso >= hoje }.minOfOrNull { it.dataIso }
    }

    /** Consultas já realizadas (até hoje, sem as canceladas) */
    fun sessoes(idPaciente: Int): Int {
        val hoje = hojeIso()
        return consultas.count { it.idPaciente == idPaciente && it.dataIso <= hoje }
    }
}

private sealed interface Resposta<T> {
    data class Ok<T>(val dados: T) : Resposta<T>
    data class Erro<T>(val codigoHttp: Int, val erroConexao: Boolean) : Resposta<T>
}

// ---- campos de status que o back devolve ora como texto, ora como número ----

private fun com.google.gson.JsonElement?.textoNormalizado(): String? {
    if (this == null || isJsonNull || !isJsonPrimitive) return null
    return try { asString.trim().lowercase() } catch (_: Exception) { null }
}

/** 1 = ativo, 0 = pendente, 2 = recusado/encerrado. Sem valor: 1. */
private fun com.google.gson.JsonElement?.comoStatusVinculo(): Int = when (textoNormalizado()) {
    null, "" -> 1
    "1", "ativo", "aceito", "aprovado", "aprovada" -> 1
    "0", "pendente", "aguardando" -> 0
    else -> 2
}

/** 1 = o profissional convidou, 2 = o paciente convidou. */
private fun com.google.gson.JsonElement?.comoOrigemCadastro(): Int = when (textoNormalizado()) {
    "2", "paciente" -> 2
    else -> 1
}

/** status_atividade do paciente: só "0", "inativo" e "false" são inativos. */
private fun com.google.gson.JsonElement?.comoAtivo(): Boolean = when (textoNormalizado()) {
    "0", "inativo", "false" -> false
    else -> true
}

class PacientesProfissionalViewModel : ViewModel() {

    var state by mutableStateOf(PacientesProfissionalState())
        private set

    private var indicadoresJob: Job? = null

    fun limparToast() {
        state = state.copy(toast = null)
    }

    fun carregar(token: String) {
        if (token.isBlank()) return
        state = state.copy(isLoading = true, erro = null)

        viewModelScope.launch {
            val (respPacientes, respConsultas) = coroutineScope {
                val defPacientes = async { chamar { RetrofitFactory().getProfissionalService().listarPacientesVinculados(token) } }
                val defConsultas = async { chamar { RetrofitFactory().getProfissionalService().getMinhasConsultas(token) } }
                defPacientes.await() to defConsultas.await()
            }

            if (respPacientes.falhou) {
                state = state.copy(
                    isLoading = false,
                    carregou = true,
                    erro = mensagemErroHttp(respPacientes.codigo, !respPacientes.conectou, "carregar os pacientes")
                )
                return@launch
            }

            val listaPacientes = respPacientes.corpo.listaEm("paciente", "pacientes").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    if (id <= 0) return@mapNotNull null
                    // O banco mistura texto e número nestes campos ("ativo"/1, "pendente"/0, "paciente"/2).
                    // Antes, asInt em "ativo" lançava exceção e o paciente inteiro era descartado da lista.
                    val ativo = obj.get("status_atividade").comoAtivo()

                    // Vínculo: 0 = pendente, 1 = ativo (recusado/encerrado não aparece na lista)
                    val statusVin = obj.get("status_vinculo").comoStatusVinculo()
                    if (statusVin == 2) return@mapNotNull null

                    // Origem cadastro: 1 = profissional convidou, 2 = paciente convidou
                    val origemCad = obj.get("origem_cadastro").comoOrigemCadastro()

                    PacienteVinculadoUi(
                        id = id,
                        idVinculo = obj.num("id_vinculo"),
                        nome = obj.txt("nome_completo") ?: obj.txt("apelido") ?: "Paciente $id",
                        ativo = ativo,
                        statusVinculo = statusVin,
                        origemCadastro = origemCad,
                        desdeIso = (obj.txt("desde") ?: obj.txt("data_criacao")).paraIso(),
                        email = obj.txt("email"),
                        celular = obj.txt("celular"),
                        foto = obj.txt("foto_avatar") ?: obj.txt("foto")
                    )
                } catch (_: Exception) {
                    null
                }
            }

            val listaConsultas = if (respConsultas.ok) {
                respConsultas.corpo.listaEm("consulta", "consultas").mapNotNull { elem ->
                    try {
                        val obj = elem.asJsonObject
                        val idPac = obj.num("id_paciente")
                        val dataIso = obj.txt("data_consulta")?.paraIso() ?: return@mapNotNull null
                        val cancelada = obj.txt("status").orEmpty().lowercase() == "cancelada"
                        if (cancelada || idPac <= 0) null
                        else ConsultaDoPacienteUi(idPaciente = idPac, dataIso = dataIso, cancelada = false)
                    } catch (_: Exception) {
                        null
                    }
                }
            } else emptyList()

            state = state.copy(
                isLoading = false,
                carregou = true,
                pacientes = listaPacientes,
                consultas = listaConsultas
            )
        }
    }

    // ---------------------------------------------------------------------
    // Busca (modal "Novo paciente")
    // ---------------------------------------------------------------------

    fun limparBusca() {
        state = state.copy(buscando = false, buscaFeita = false, resultadosBusca = emptyList())
    }

    fun buscar(token: String, termo: String) {
        val t = termo.trim()
        if (t.length < 2) {
            limparBusca()
            return
        }
        state = state.copy(buscando = true)

        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getPacienteService().buscarPacientesPorTermo(token, t) }
            val jaVinculados = state.pacientes.map { it.id }.toSet()

            val resultados = resp.corpo.listaEm("paciente").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    if (id <= 0 || id in jaVinculados) return@mapNotNull null
                    PacienteBuscaUi(
                        id = id,
                        nome = obj.txt("nome_completo") ?: obj.txt("apelido") ?: "Paciente $id",
                        email = obj.txt("email")
                    )
                } catch (_: Exception) {
                    null
                }
            }
            state = state.copy(buscando = false, buscaFeita = true, resultadosBusca = resultados)
        }
    }

    /** Cria o vínculo (fica "aguardando aceite" até o paciente aceitar). [aoConcluir] fecha o modal. */
    fun adicionarPaciente(token: String, idPaciente: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar {
                RetrofitFactory().getProfissionalService().vincularPaciente(token, idPaciente.toString())
            }
            if (resp.ok) {
                state = state.copy(salvando = false, toast = "Solicitação enviada ao paciente.", toastSucesso = true)
                limparBusca()
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "adicionar o paciente"),
                    toastSucesso = false
                )
            }
        }
    }

    /** Remove o vínculo com o paciente (o back apaga a linha do vínculo). */
    fun remover(token: String, idPaciente: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar {
                RetrofitFactory().getProfissionalService().desvincularPaciente(token, idPaciente.toString())
            }
            if (resp.conectou && resp.codigo in 200..299) {
                state = state.copy(salvando = false, toast = "Paciente removido do acompanhamento.", toastSucesso = true)
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "remover o paciente"),
                    toastSucesso = false
                )
            }
        }
    }

    fun aceitarVinculo(token: String, idVinculo: Int, aoConcluir: () -> Unit) {
        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getAgendaService().aceitarVinculo(token, idVinculo) }
            if (resp.ok) {
                state = state.copy(toast = "Vínculo aceito com sucesso.", toastSucesso = true)
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(toast = mensagemErroHttp(resp.codigo, !resp.conectou, "aceitar o vínculo"), toastSucesso = false)
            }
        }
    }

    fun recusarVinculo(token: String, idVinculo: Int, aoConcluir: () -> Unit) {
        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getAgendaService().recusarVinculo(token, idVinculo) }
            if (resp.ok) {
                state = state.copy(toast = "Vínculo recusado.", toastSucesso = true)
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(toast = mensagemErroHttp(resp.codigo, !resp.conectou, "recusar o vínculo"), toastSucesso = false)
            }
        }
    }

    // ---------------------------------------------------------------------
    // Anotações privadas
    // ---------------------------------------------------------------------

    fun carregarAnotacoes(token: String, idPaciente: Int) {
        state = state.copy(carregandoAnotacoes = true, erroAnotacoes = null, anotacoes = emptyList())

        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getAnotacaoService().listarAnotacoesDoPaciente(token, idPaciente) }
            if (resp.falhou) {
                state = state.copy(
                    carregandoAnotacoes = false,
                    erroAnotacoes = mensagemErroHttp(resp.codigo, !resp.conectou, "carregar as anotações")
                )
                return@launch
            }
            val lista = resp.corpo.listaEm("anotacao").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    if (id <= 0) return@mapNotNull null
                    AnotacaoUi(
                        id = id,
                        titulo = obj.txt("titulo") ?: "Sem título",
                        conteudo = obj.txt("conteudo") ?: "",
                        criadaIso = obj.txt("data_criacao").paraIso()
                    )
                } catch (_: Exception) {
                    null
                }
            }.sortedWith(compareByDescending<AnotacaoUi> { it.criadaIso ?: "" }.thenByDescending { it.id })

            state = state.copy(carregandoAnotacoes = false, anotacoes = lista)
        }
    }

    /** [idNota] nulo cria uma nota nova; preenchido edita a existente. */
    fun salvarAnotacao(
        token: String,
        idPaciente: Int,
        idNota: Int?,
        titulo: String,
        conteudo: String,
        aoConcluir: () -> Unit
    ) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        val corpo = JsonObject().apply {
            addProperty("titulo", titulo.trim())
            addProperty("conteudo", conteudo.trim())
        }

        viewModelScope.launch {
            val service = RetrofitFactory().getAnotacaoService()
            val resp = chamar {
                if (idNota == null) service.criarAnotacaoDoPaciente(token, idPaciente, corpo)
                else service.atualizarAnotacao(token, idNota, corpo)
            }
            if (resp.ok) {
                state = state.copy(salvando = false, toast = "Anotação salva com sucesso.", toastSucesso = true)
                aoConcluir()
                carregarAnotacoes(token, idPaciente)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "salvar a anotação"),
                    toastSucesso = false
                )
            }
        }
    }

    fun excluirAnotacao(token: String, idPaciente: Int, idNota: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getAnotacaoService().excluirAnotacao(token, idNota) }
            if (resp.ok) {
                state = state.copy(salvando = false, toast = "Anotação excluída.", toastSucesso = true)
                aoConcluir()
                carregarAnotacoes(token, idPaciente)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "excluir a anotação"),
                    toastSucesso = false
                )
            }
        }
    }

    fun solicitarAcesso(token: String, idPaciente: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getSolicitacaoAcessoService().solicitarAcessoAoPaciente(token, idPaciente) }
            if (resp.ok) {
                state = state.copy(
                    salvando = false,
                    acessoSolicitado = state.acessoSolicitado + idPaciente,
                    toast = "Solicitação de acesso enviada ao paciente.",
                    toastSucesso = true
                )
                aoConcluir()
                carregar(token)
                carregarIndicadores(token, idPaciente)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "enviar a solicitação"),
                    toastSucesso = false
                )
            }
        }
    }

    fun carregarIndicadores(token: String, idPaciente: Int) {
        indicadoresJob?.cancel()
        state = state.copy(
            idIndicadores = idPaciente, carregandoIndicadores = true,
            erroIndicadores = null, categorias = emptySet(), registrosCompartilhados = emptyList(),
            tratamentosCompartilhados = emptyList(), dosesPorHorario = emptyMap(), carregandoDoses = false
        )
        indicadoresJob = viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getSolicitacaoAcessoService().indicadoresCompartilhados(token, idPaciente) }
            if (!resp.ok) {
                state = state.copy(
                    carregandoIndicadores = false,
                    acessos = state.acessos - idPaciente,
                    erroIndicadores = mensagemErroHttp(resp.codigo, !resp.conectou, "carregar os indicadores")
                )
                return@launch
            }
            val corpo = resp.corpo
            val dados = corpo?.getAsJsonObject("response") ?: corpo?.getAsJsonObject("dados") ?: corpo
            val rawStatus = dados?.txt("status") ?: corpo?.txt("status")
            val status = when {
                rawStatus.isNullOrBlank() -> "aprovada"
                rawStatus.lowercase() in listOf("aprovada", "aprovado", "ativo", "ativa", "autorizada", "aceita", "ok") -> "aprovada"
                else -> rawStatus
            }
            val catJson = dados?.getAsJsonArray("categorias") ?: corpo?.getAsJsonArray("categorias")
            val categorias = catJson?.mapNotNull { it.takeIf { v -> v.isJsonPrimitive }?.asString }?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: setOf("Sentimento", "Energia", "Humor", "Pensamentos", "Horas de sono", "Acontecimentos", "Tratamentos")

            val tratamentos = TratamentoMapper.lista(corpo)
            val registros = DashboardMapper.registrosHumor(corpo)

            state = state.copy(
                carregandoIndicadores = false,
                acessos = state.acessos + (idPaciente to status),
                acessoSolicitado = if (status == "pendente") state.acessoSolicitado + idPaciente else state.acessoSolicitado - idPaciente,
                categorias = categorias,
                registrosCompartilhados = registros,
                tratamentosCompartilhados = tratamentos,
                carregandoDoses = "Tratamentos" in categorias && tratamentos.any { it.doses.isNotEmpty() }
            )

            if (state.carregandoDoses) carregarDoses(token, idPaciente, tratamentos)
        }
    }

    /**
     * O endpoint de indicadores só traz os tratamentos e seus horários; as doses vêm de
     * GET /horarios-tratamento/{id}/registros-dose (404 = horário sem registros).
     */
    private suspend fun carregarDoses(token: String, idPaciente: Int, tratamentos: List<TratamentoUi>) {
        val idsHorarios = tratamentos.flatMap { t -> t.doses.map { it.horarioId } }.distinct()
        val mapa = coroutineScope {
            idsHorarios.map { id ->
                async {
                    val resp = chamar { RetrofitFactory().getSolicitacaoAcessoService().registrosDoseDoHorario(token, id) }
                    val lista = resp.corpo?.getAsJsonObject("response")?.getAsJsonArray("registroDose")
                        ?.mapNotNull { el ->
                            try {
                                val o = el.asJsonObject
                                val dia = o.txt("data_hora_prevista")?.take(10) ?: return@mapNotNull null
                                RegistroDoseUi(dia, o.txt("status").orEmpty().equals("tomada", ignoreCase = true))
                            } catch (_: Exception) { null }
                        }.orEmpty()
                    id to lista
                }
            }.map { it.await() }.toMap()
        }
        // o paciente aberto pode ter mudado enquanto as doses carregavam
        if (state.idIndicadores == idPaciente) state = state.copy(dosesPorHorario = mapa, carregandoDoses = false)
    }

    private suspend fun chamar(bloco: () -> Call<JsonObject>): Resp = try {
        val r = bloco().awaitResponse()
        Resp(r.isSuccessful, r.code(), if (r.isSuccessful) r.body() else null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resp(false, 0, null)
    }
}

private data class Resp(val ok: Boolean, val codigo: Int, val corpo: JsonObject?) {
    val conectou: Boolean get() = codigo > 0
    val falhou: Boolean get() = !ok
}