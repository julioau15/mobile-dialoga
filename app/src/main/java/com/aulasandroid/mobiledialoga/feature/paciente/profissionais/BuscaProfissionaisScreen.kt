package com.aulasandroid.mobiledialoga.feature.paciente.profissionais

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aulasandroid.mobiledialoga.data.useAuth
import com.aulasandroid.mobiledialoga.feature.perfil.components.AvisoPerfil
import com.aulasandroid.mobiledialoga.feature.profissional.tarefas.model.formatarDataBr
import com.aulasandroid.mobiledialoga.feature.vinculos.components.AvatarIniciais
import com.aulasandroid.mobiledialoga.feature.vinculos.components.BotaoModalPrincipal
import com.aulasandroid.mobiledialoga.feature.vinculos.components.BotaoModalSecundario
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CampoBusca
import com.aulasandroid.mobiledialoga.feature.vinculos.components.ChipStatus
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorChipAmareloFundo
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorChipAmareloTexto
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorChipCinzaFundo
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorChipVerdeFundo
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorChipVerdeTexto
import com.aulasandroid.mobiledialoga.feature.vinculos.components.CorLinhaSuave
import com.aulasandroid.mobiledialoga.feature.vinculos.components.EspacoH
import com.aulasandroid.mobiledialoga.feature.vinculos.components.EspacoV
import com.aulasandroid.mobiledialoga.feature.vinculos.components.ModalDialoga
import com.aulasandroid.mobiledialoga.feature.vinculos.components.RotuloSecao
import com.aulasandroid.mobiledialoga.feature.vinculos.components.mesAnoExtenso
import com.aulasandroid.mobiledialoga.ui.theme.CorBordaCard
import com.aulasandroid.mobiledialoga.ui.theme.CorBranco
import com.aulasandroid.mobiledialoga.ui.theme.CorErro
import com.aulasandroid.mobiledialoga.ui.theme.CorPrimaria
import com.aulasandroid.mobiledialoga.ui.theme.CorSecundaria
import com.aulasandroid.mobiledialoga.ui.theme.CorTexto
import kotlinx.coroutines.delay
import com.aulasandroid.mobiledialoga.ui.theme.corTema
import com.aulasandroid.mobiledialoga.ui.theme.CorSuperficie
import com.aulasandroid.mobiledialoga.components.fundoDegrade
import com.aulasandroid.mobiledialoga.ui.theme.BrushBotao
import com.aulasandroid.mobiledialoga.components.DialogaSelectField

@Composable
fun BuscaProfissionaisScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfissionaisPacienteViewModel = viewModel()
) {
    val authState = useAuth()
    val token = authState.auth?.token
    val estado = viewModel.state

    var mostrarAdicionar by remember { mutableStateOf(false) }
    var profissionalParaRemover by remember { mutableStateOf<ProfissionalVinculadoUi?>(null) }

    LaunchedEffect(token) {
        if (!token.isNullOrBlank()) viewModel.carregar(token)
    }

    // O aviso some sozinho depois de 3 segundos
    LaunchedEffect(estado.toast) {
        if (estado.toast != null) {
            delay(3000)
            viewModel.limparToast()
        }
    }

    val atuais = estado.profissionais.filter { it.atual }
    val historico = estado.profissionais.filter { !it.atual }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Título + botão
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Profissionais", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = CorTexto)
                    EspacoV(4.dp)
                    Text("Seus acompanhantes de saúde", fontSize = 14.sp, color = CorSecundaria, lineHeight = 18.sp)
                }
                Button(
                    onClick = { mostrarAdicionar = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = CorBranco),
                    modifier = Modifier.fundoDegrade(BrushBotao, RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    EspacoH(6.dp)
                    Text("Novo profissional", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            when {
                !estado.carregou && estado.erro == null -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(40.dp)) {
                        CircularProgressIndicator(color = CorPrimaria, strokeWidth = 3.dp)
                    }
                }

                estado.erro != null && !estado.carregou -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                        Text(estado.erro, color = CorErro, fontSize = 14.sp)
                        TextButton(onClick = { token?.let { viewModel.carregar(it) } }) {
                            Text("Tentar novamente", color = CorPrimaria, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                else -> {
                    RotuloSecao("Acompanhamento atual")
                    if (atuais.isEmpty()) {
                        CartaoVazio("Você ainda não tem profissionais. Toque em \"Novo profissional\" para começar.")
                    } else {
                        atuais.forEach { p ->
                            CartaoProfissional(
                                p,
                                onRemover = { profissionalParaRemover = p },
                                onAceitar = { token?.let { viewModel.aceitarVinculo(it, p.idVinculo) {} } },
                                onRecusar = { token?.let { viewModel.recusarVinculo(it, p.idVinculo) {} } }
                            )
                        }
                    }

                    if (historico.isNotEmpty()) {
                        EspacoV(4.dp)
                        RotuloSecao("Histórico")
                        historico.forEach { p ->
                            CartaoProfissional(
                                p,
                                onRemover = null,
                                onAceitar = { token?.let { viewModel.aceitarVinculo(it, p.idVinculo) {} } },
                                onRecusar = { token?.let { viewModel.recusarVinculo(it, p.idVinculo) {} } }
                            )
                        }
                    }
                }
            }

            EspacoV(24.dp)
        }

        AvisoPerfil(
            mensagem = estado.toast,
            sucesso = estado.toastSucesso,
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp)
        )
    }

    if (mostrarAdicionar) {
        ModalNovoProfissional(
            estado = estado,
            onBuscar = { termo -> token?.let { viewModel.buscar(it, termo) } },
            onCarregarEspecialidades = { viewModel.carregarEspecialidades() },
            onEscolherEspecialidade = { id ->
                if (id == null) viewModel.limparArea()
                else token?.let { viewModel.buscarPorEspecialidade(it, id) }
            },
            onFechar = {
                viewModel.limparBusca()
                mostrarAdicionar = false
            },
            onAdicionar = { id ->
                token?.let { viewModel.adicionar(it, id) { mostrarAdicionar = false } }
            }
        )
    }

    profissionalParaRemover?.let { p ->
        ModalDialoga(
            titulo = "Excluir profissional",
            onFechar = { profissionalParaRemover = null },
            bloqueado = estado.salvando,
            rodape = {
                BotaoModalSecundario("Cancelar", onClick = { profissionalParaRemover = null }, habilitado = !estado.salvando)
                BotaoModalPrincipal(
                    texto = "Excluir",
                    perigo = true,
                    habilitado = !estado.salvando,
                    onClick = {
                        token?.let { t -> viewModel.remover(t, p.idProfissional) { profissionalParaRemover = null } }
                    }
                )
            }
        ) {
            Text(
                text = "Tem certeza que deseja remover ${p.nome} do acompanhamento atual? Ele deixará de acompanhar você.",
                color = CorSecundaria,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Cartões
// ---------------------------------------------------------------------------

@Composable
private fun CartaoVazio(texto: String) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CorSuperficie),
        border = BorderStroke(1.dp, CorBordaCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = texto,
            color = CorSecundaria,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(20.dp)
        )
    }
}

@Composable
private fun CartaoProfissional(
    p: ProfissionalVinculadoUi,
    onRemover: (() -> Unit)?,
    onAceitar: (() -> Unit)? = null,
    onRecusar: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CorSuperficie),
        border = BorderStroke(1.dp, CorBordaCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
            AvatarIniciais(p.nome, tamanho = 48.dp, fotoUrl = p.foto)
            EspacoH(14.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = p.nome,
                    color = CorTexto,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                EspacoV(4.dp)
                when (p.statusVinculo) {
                    1 -> ChipStatus("Ativo", CorChipVerdeFundo, CorChipVerdeTexto)
                    0 -> ChipStatus(
                        if (p.podeAprovar) "Solicitação recebida" else "Aguardando aceite do profissional",
                        CorChipAmareloFundo,
                        CorChipAmareloTexto
                    )
                    else -> ChipStatus("Recusado", CorChipCinzaFundo, CorSecundaria)
                }
                if (!p.especialidades.isNullOrBlank()) {
                    EspacoV(6.dp)
                    Text(p.especialidades, color = CorSecundaria, fontSize = 14.sp)
                }
                p.desdeIso.mesAnoExtenso()?.let {
                    EspacoV(4.dp)
                    Text("Desde $it", color = CorSecundaria, fontSize = 12.sp)
                }
                if (p.proximaIso != null && p.statusVinculo == 1) {
                    EspacoV(8.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CalendarToday, null, tint = CorPrimaria, modifier = Modifier.size(13.dp))
                        EspacoH(5.dp)
                        Text(
                            "Próx. ${p.proximaIso.formatarDataBr()}",
                            color = CorPrimaria,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (p.podeAprovar && onAceitar != null && onRecusar != null) {
                    EspacoV(12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onAceitar,
                            colors = ButtonDefaults.buttonColors(containerColor = corTema(0xFF15803D), contentColor = Color.White),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text("Aceitar", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onRecusar,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CorErro),
                            border = BorderStroke(1.dp, CorErro),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Text("Recusar", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (onRemover != null) {
                IconButton(onClick = onRemover, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remover", tint = CorSecundaria, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Modal "Novo profissional": busca na plataforma e escolhe quem adicionar
// ---------------------------------------------------------------------------

@Composable
private fun ModalNovoProfissional(
    estado: ProfissionaisPacienteState,
    onBuscar: (String) -> Unit,
    onCarregarEspecialidades: () -> Unit,
    onEscolherEspecialidade: (Int?) -> Unit,
    onFechar: () -> Unit,
    onAdicionar: (Int) -> Unit
) {
    var termo by remember { mutableStateOf("") }
    var especialidade by remember { mutableStateOf<EspecialidadeUi?>(null) }
    var selecionado by remember { mutableStateOf<Int?>(null) }

    // Carrega as especialidades que existem no app
    LaunchedEffect(Unit) { onCarregarEspecialidades() }

    // Espera a pessoa parar de digitar antes de consultar o back
    LaunchedEffect(termo) {
        delay(400)
        onBuscar(termo)
    }

    ModalDialoga(
        titulo = "Novo profissional",
        onFechar = onFechar,
        bloqueado = estado.salvando,
        rodape = {
            BotaoModalSecundario("Cancelar", onClick = onFechar, habilitado = !estado.salvando)
            BotaoModalPrincipal(
                texto = if (estado.salvando) "Enviando…" else "Adicionar",
                habilitado = selecionado != null && !estado.salvando,
                onClick = { selecionado?.let(onAdicionar) }
            )
        }
    ) {
        // 1) Só escolher a especialidade já mostra os profissionais da área
        DialogaSelectField(
            rotulo = "Especialidade",
            opcoes = estado.especialidades.map { it.nome },
            selecionada = especialidade?.nome,
            onSelecionar = { nome ->
                val escolhida = estado.especialidades.firstOrNull { it.nome == nome }
                especialidade = escolhida
                selecionado = null
                onEscolherEspecialidade(escolhida?.id)
            },
            placeholder = "Selecione uma especialidade"
        )
        EspacoV(4.dp)
        Text(
            "Escolha a especialidade para ver os profissionais da área.",
            color = CorSecundaria,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )

        if (especialidade != null) {
            EspacoV(10.dp)
            when {
                estado.buscandoArea -> Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    CircularProgressIndicator(color = CorPrimaria, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }

                estado.erroArea != null -> Text(estado.erroArea, color = CorErro, fontSize = 13.sp)

                estado.areaFeita && estado.resultadosArea.isEmpty() ->
                    Text("Nenhum profissional disponível nesta especialidade.", color = CorSecundaria, fontSize = 13.sp)

                else -> estado.resultadosArea.forEachIndexed { i, r ->
                    if (i > 0) androidx.compose.material3.HorizontalDivider(color = CorLinhaSuave)
                    LinhaProfissionalBusca(r, selecionado == r.id) { selecionado = r.id }
                }
            }
        }

        EspacoV(16.dp)
        androidx.compose.material3.HorizontalDivider(color = CorLinhaSuave)
        EspacoV(14.dp)

        // 2) Ou buscar por nome / e-mail
        Text("Ou buscar por nome ou e-mail", color = CorTexto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        EspacoV(8.dp)
        CampoBusca(
            valor = termo,
            onValorChange = {
                termo = it
                selecionado = null
            },
            placeholder = "Nome ou e-mail do profissional",
            modifier = Modifier.fillMaxWidth()
        )
        EspacoV(4.dp)
        Text(
            "Ele receberá uma solicitação e o acompanhamento começa quando aceitar.",
            color = CorSecundaria,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        EspacoV(12.dp)

        when {
            estado.buscando -> Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                CircularProgressIndicator(color = CorPrimaria, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            }

            termo.trim().length < 2 -> Unit

            estado.buscaFeita && estado.resultadosBusca.isEmpty() ->
                Text("Nenhum profissional encontrado.", color = CorSecundaria, fontSize = 13.sp)

            else -> estado.resultadosBusca.forEachIndexed { i, r ->
                if (i > 0) androidx.compose.material3.HorizontalDivider(color = CorLinhaSuave)
                LinhaProfissionalBusca(r, selecionado == r.id) { selecionado = r.id }
            }
        }
    }
}

// Linha com botão de rádio: um profissional da busca (por nome ou por especialidade)
@Composable
private fun LinhaProfissionalBusca(r: ProfissionalBuscaUi, marcado: Boolean, onSelecionar: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelecionar() }
            .padding(vertical = 8.dp)
    ) {
        RadioButton(
            selected = marcado,
            onClick = onSelecionar,
            colors = RadioButtonDefaults.colors(selectedColor = CorPrimaria)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(r.nome, color = CorTexto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val detalhe = listOfNotNull(r.especialidades, r.crp?.let { "CRP $it" }).joinToString(" · ")
            if (detalhe.isNotBlank()) Text(detalhe, color = CorSecundaria, fontSize = 12.sp)
        }
    }
}
