package com.aulasandroid.mobiledialoga.feature.paciente.profissionais

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aulasandroid.mobiledialoga.data.remote.RetrofitFactory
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
data class ProfissionalVinculadoUi(
    val idProfissional: Int,
    val idVinculo: Int,
    val nome: String,
    val especialidades: String?,
    val statusVinculo: Int,
    val origemCadastro: Int, // 1 = profissional convidou, 2 = paciente convidou
    val desdeIso: String?,
    val proximaIso: String?,
    val foto: String? = null
) {
    val atual: Boolean get() = statusVinculo != 2
    val aguardandoAceite: Boolean get() = statusVinculo == 0
    val podeAprovar: Boolean get() = aguardandoAceite && origemCadastro == 1
}

data class ProfissionalBuscaUi(
    val id: Int,
    val nome: String,
    val especialidades: String?,
    val crp: String?
)

data class EspecialidadeUi(val id: Int, val nome: String)

data class ProfissionaisPacienteState(
    val isLoading: Boolean = false,
    val carregou: Boolean = false,
    val erro: String? = null,
    val profissionais: List<ProfissionalVinculadoUi> = emptyList(),
    // busca do modal "Novo profissional"
    val buscando: Boolean = false,
    val buscaFeita: Boolean = false,
    val resultadosBusca: List<ProfissionalBuscaUi> = emptyList(),
    // filtro por especialidade do modal "Novo profissional"
    val especialidades: List<EspecialidadeUi> = emptyList(),
    val buscandoArea: Boolean = false,
    val areaFeita: Boolean = false,
    val erroArea: String? = null,
    val resultadosArea: List<ProfissionalBuscaUi> = emptyList(),
    // ações
    val salvando: Boolean = false,
    val toast: String? = null,
    val toastSucesso: Boolean = true
)

class ProfissionaisPacienteViewModel : ViewModel() {

    var state by mutableStateOf(ProfissionaisPacienteState())
        private set

    private class Resp(val conectou: Boolean, val codigo: Int, val corpo: JsonObject?) {
        val falhou: Boolean get() = !conectou || (codigo !in 200..299 && codigo != 404)
        val ok: Boolean get() = conectou && codigo in 200..299
    }

    fun limparToast() {
        state = state.copy(toast = null)
    }

    fun limparBusca() {
        state = state.copy(
            buscando = false, buscaFeita = false, resultadosBusca = emptyList(),
            buscandoArea = false, areaFeita = false, erroArea = null, resultadosArea = emptyList()
        )
    }

    fun limparArea() {
        state = state.copy(buscandoArea = false, areaFeita = false, erroArea = null, resultadosArea = emptyList())
    }

    // ---------------------------------------------------------------------
    // Lista
    // ---------------------------------------------------------------------

    fun carregar(token: String) {
        if (state.isLoading) return
        state = state.copy(isLoading = true, erro = null)

        viewModelScope.launch {
            val pacienteService = RetrofitFactory().getPacienteService()

            val (respProfissionais, respConsultas) = coroutineScope {
                val p = async { chamar { pacienteService.getMeusProfissionais(token) } }
                val c = async { chamar { pacienteService.getMinhasConsultas(token) } }
                p.await() to c.await()
            }

            if (respProfissionais.falhou) {
                state = state.copy(
                    isLoading = false,
                    erro = mensagemErroHttp(respProfissionais.codigo, !respProfissionais.conectou, "carregar os profissionais")
                )
                return@launch
            }

            val proximaPorProfissional = lerProximasConsultas(respConsultas.corpo)

            val lista = respProfissionais.corpo.listaEm("profissional").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    if (id <= 0) return@mapNotNull null
                    ProfissionalVinculadoUi(
                        idProfissional = id,
                        idVinculo = obj.num("id_vinculo"),
                        nome = obj.txt("nome_completo") ?: "Profissional $id",
                        especialidades = obj.txt("especialidades"),
                        statusVinculo = obj.num("status"),
                        origemCadastro = obj.num("origem_cadastro"),
                        desdeIso = obj.txt("desde").paraIso(),
                        proximaIso = proximaPorProfissional[id],
                        foto = obj.txt("foto_avatar")
                    )
                } catch (_: Exception) {
                    null
                }
            }

            state = state.copy(isLoading = false, carregou = true, erro = null, profissionais = lista)
        }
    }

    // Próxima consulta com cada profissional = a data mais próxima de hoje em diante (consultas canceladas não contam)
    private fun lerProximasConsultas(corpo: JsonObject?): Map<Int, String> {
        val hoje = hojeIso()
        val mapa = mutableMapOf<Int, String>()
        for (elem in corpo.listaEm("consulta")) {
            try {
                val obj = elem.asJsonObject
                if ((obj.txt("status") ?: "").lowercase().contains("cancel")) continue
                val idProf = obj.num("id_profissional")
                val data = obj.txt("data").paraIso() ?: continue
                if (idProf <= 0 || data < hoje) continue
                val atual = mapa[idProf]
                if (atual == null || data < atual) mapa[idProf] = data
            } catch (_: Exception) { }
        }
        return mapa
    }

    // ---------------------------------------------------------------------
    // Busca (modal "Novo profissional")
    // ---------------------------------------------------------------------

    fun buscar(token: String, termo: String) {
        val t = termo.trim()
        if (t.length < 2) {
            limparBusca()
            return
        }
        state = state.copy(buscando = true)

        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getProfissionalService().buscarProfissionais(token, t) }
            val jaVinculados = state.profissionais.filter { it.atual }.map { it.idProfissional }.toSet()

            val resultados = resp.corpo.listaEm("profissional").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    if (id <= 0 || id in jaVinculados) return@mapNotNull null
                    ProfissionalBuscaUi(
                        id = id,
                        nome = obj.txt("nome_completo") ?: "Profissional $id",
                        especialidades = obj.txt("especialidades"),
                        crp = obj.txt("crp")
                    )
                } catch (_: Exception) {
                    null
                }
            }
            state = state.copy(buscando = false, buscaFeita = true, resultadosBusca = resultados)
        }
    }

    // ---------------------------------------------------------------------
    // Filtro por especialidade (modal "Novo profissional")
    // ---------------------------------------------------------------------

    /** Carrega as especialidades que existem no app (GET /especialidades). */
    fun carregarEspecialidades() {
        if (state.especialidades.isNotEmpty()) return
        viewModelScope.launch {
            val resp = chamar { RetrofitFactory().getEspecialidadeService().listarEspecialidades() }
            val lista = resp.corpo.listaEm("especialidade", "especialidades").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    val nome = obj.txt("especialidade") ?: obj.txt("nome")
                    if (id > 0 && nome != null) EspecialidadeUi(id, nome) else null
                } catch (_: Exception) {
                    null
                }
            }.sortedBy { it.nome }
            state = state.copy(especialidades = lista)
        }
    }

    /**
     * Lista os profissionais APROVADOS de uma especialidade, só com rotas que já existem no back:
     *  1) GET /profissionais -> todos, com as especialidades de cada um (o filtro é feito aqui)
     *  2) GET /profissionais/busca?q=nome -> confirma quem é aprovado (a busca só devolve aprovados)
     */
    fun buscarPorEspecialidade(token: String, idEspecialidade: Int) {
        state = state.copy(buscandoArea = true, areaFeita = false, erroArea = null, resultadosArea = emptyList())

        viewModelScope.launch {
            val todos = chamar { RetrofitFactory().getProfissionalService().listarProfissionais(token) }
            // 404 = o back não achou nenhum profissional (lista vazia, não é erro)
            if (todos.falhou) {
                state = state.copy(
                    buscandoArea = false,
                    areaFeita = true,
                    erroArea = mensagemErroHttp(todos.codigo, !todos.conectou, "buscar os profissionais da especialidade")
                )
                return@launch
            }

            val jaVinculados = state.profissionais.filter { it.atual }.map { it.idProfissional }.toSet()

            val daArea = todos.corpo.listaEm("profissional").mapNotNull { elem ->
                try {
                    val obj = elem.asJsonObject
                    val id = obj.num("id")
                    val atendeNaArea = obj.getAsJsonArray("especialidade")?.any {
                        it.isJsonObject && it.asJsonObject.num("id") == idEspecialidade
                    } ?: false
                    val nome = obj.txt("nome_completo")
                    if (id <= 0 || id in jaVinculados || !atendeNaArea || nome == null) null else id to nome
                } catch (_: Exception) {
                    null
                }
            }.take(30)

            // só entram os aprovados: a busca por nome devolve apenas aprovados
            val confirmados = coroutineScope {
                daArea.map { (id, nome) ->
                    async {
                        val resp = chamar { RetrofitFactory().getProfissionalService().buscarProfissionais(token, nome.take(100)) }
                        resp.corpo.listaEm("profissional").firstNotNullOfOrNull { elem ->
                            try {
                                val obj = elem.asJsonObject
                                if (obj.num("id") != id) null
                                else ProfissionalBuscaUi(
                                    id = id,
                                    nome = obj.txt("nome_completo") ?: nome,
                                    especialidades = obj.txt("especialidades"),
                                    crp = obj.txt("crp")
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.map { it.await() }
            }.filterNotNull().sortedBy { it.nome }

            state = state.copy(buscandoArea = false, areaFeita = true, resultadosArea = confirmados)
        }
    }

    // ---------------------------------------------------------------------
    // Adicionar / remover / aceitar / recusar
    // ---------------------------------------------------------------------

    fun adicionar(token: String, idProfissional: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar {
                RetrofitFactory().getPacienteService().vincularProfissional(token, idProfissional.toString())
            }
            if (resp.conectou && resp.codigo in 200..299) {
                state = state.copy(
                    salvando = false,
                    toast = "Solicitação enviada ao profissional.",
                    toastSucesso = true
                )
                limparBusca()
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "adicionar o profissional"),
                    toastSucesso = false
                )
            }
        }
    }

    fun remover(token: String, idProfissional: Int, aoConcluir: () -> Unit) {
        if (state.salvando) return
        state = state.copy(salvando = true)

        viewModelScope.launch {
            val resp = chamar {
                RetrofitFactory().getPacienteService().desvincularProfissional(token, idProfissional.toString())
            }
            if (resp.conectou && resp.codigo in 200..299) {
                state = state.copy(
                    salvando = false,
                    toast = "Profissional removido do acompanhamento.",
                    toastSucesso = true
                )
                aoConcluir()
                carregar(token)
            } else {
                state = state.copy(
                    salvando = false,
                    toast = mensagemErroHttp(resp.codigo, !resp.conectou, "remover o profissional"),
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

    private suspend fun chamar(bloco: () -> Call<JsonObject>): Resp = try {
        val r = bloco().awaitResponse()
        Resp(true, r.code(), if (r.isSuccessful) r.body() else null)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resp(false, 0, null)
    }
}