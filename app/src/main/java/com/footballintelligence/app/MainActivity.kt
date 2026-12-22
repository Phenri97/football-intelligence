package com.footballintelligence.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.footballintelligence.app.data.GameStateStore
import com.footballintelligence.app.data.OpenFootballRepository
import com.footballintelligence.app.domain.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val bg = Color(0xFF101713)
private val panel = Color(0xFF1A2520)
private val green = Color(0xFF22C55E)
private val muted = Color(0xFF9BAAA1)
private fun money(v: Long) = "R$ " + NumberFormat.getIntegerInstance(Locale("pt","BR")).format(v)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { FootballIntelligenceApp() } }
}

@Composable
fun FootballIntelligenceApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(GameStateStore.load(context)) }
    LaunchedEffect(state) { GameStateStore.save(context, state) }
    var tab by remember { mutableStateOf("Início") }
    var notice by remember { mutableStateOf("Carreira local carregada. Elenco demonstrativo.") }
    var syncing by remember { mutableStateOf(false) }
    var offer by remember { mutableStateOf("3200000") }
    var selectedCompetition by remember(state.importedCompetitions) { mutableStateOf(state.importedCompetitions.firstOrNull().orEmpty()) }
    var competitionMenu by remember { mutableStateOf(false) }
    val sound = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }
    DisposableEffect(Unit) { onDispose { sound.release() } }
    MaterialTheme(colorScheme = darkColorScheme(primary = green, background = bg, surface = panel)) {
        Scaffold(containerColor = bg, bottomBar = {
            NavigationBar(containerColor = panel) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Início","Elenco","Base","Mercado","Técnico","Tática","Liga","IA","Rivais","Bastidores","Imprensa","Mensagens","Dados").forEach { item ->
                        TextButton(onClick = { tab = item }) { Text(item, color = if (tab == item) green else muted, fontSize = 11.sp) }
                    }
                }
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ClubCrest(state.clubName, 46)
                        Column(Modifier.weight(1f)) {
                            Text("FOOTBALL INTELLIGENCE", color = green, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("GESTÃO • CARREIRA OFFLINE", color = muted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { state = state.copy(soundEnabled = !state.soundEnabled); if (!state.soundEnabled) sound.startTone(ToneGenerator.TONE_PROP_ACK, 100) }) {
                            Text(if (state.soundEnabled) "SOM ON" else "SOM OFF", color = muted, fontSize = 10.sp)
                        }
                    }
                }
                when(tab) {
                    "Início" -> {
                        item { CardBlock {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ClubCrest(state.clubName, 54)
                                Column { Text(state.clubName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text("Treinador: ${state.managerName}", color = muted, fontSize = 12.sp) }
                            }
                            Text("${state.points} pontos • ${state.played} jogos • moral ${state.morale}%", color = muted)
                            Text("Caixa: ${money(state.cash)}", color = green)
                            Button(onClick = {
                                val previousPoints = state.points
                                val result = MatchEngine.play(state, MatchEngine.MatchContext(opponent = "Fortaleza EC"))
                                state = result.first; notice = result.second
                                if (state.soundEnabled) sound.startTone(if (state.points > previousPoints) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP, 180)
                            }) { Text("SIMULAR PARTIDA") }
                            Text(state.lastMatchReport, color = Color.White)
                        } }
                        item { CardBlock {
                            Text("FINANÇAS", color = green, fontWeight = FontWeight.Bold)
                            Text("Receita acumulada: ${money(state.totalRevenue)}", color = Color.White)
                            Text("Despesas acumuladas: ${money(state.totalExpenses)}", color = Color.White)
                            Text("Estádio: ${state.stadiumCapacity} lugares • ingresso médio ${money(state.averageTicketPrice)}", color = muted)
                        } }
                        item { Text(notice, color = muted) }
                    }
                    "Elenco" -> {
                        item { Text("ELENCO PROFISSIONAL", color = green, fontWeight = FontWeight.Bold) }
                        item { Text("Jogadores demonstrativos, não elencos reais licenciados.", color = muted, fontSize = 12.sp) }
                        items(state.players) { PlayerCard(it) }
                        item { Text("CONTRATOS E SALÁRIOS", color = green, fontWeight = FontWeight.Bold) }
                        items(state.players) { player ->
                            CardBlock {
                                Text(player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Salário: ${money(player.monthlyWage)}/mês • Contrato: ${player.contractMonths} meses", color = muted, fontSize = 12.sp)
                                Button(onClick = {
                                    val offer = (player.monthlyWage * 1.10).toLong()
                                    val result = state.renewPlayerContract(player.name, offer, 24)
                                    state = result.first
                                    notice = result.second
                                }) { Text("OFERECER RENOVAÇÃO (+10%)") }
                            }
                        }
                    }
                    "Base" -> {
                        item { CardBlock {
                            Text("CENTRO DE FORMAÇÃO", color = green, fontWeight = FontWeight.Bold)
                            Text("Desenvolvimento juvenil com potencial variável.", color = muted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { state = state.createYouth(); notice = "Jovem gerado." }) { Text("GERAR JOVEM") }
                                OutlinedButton(onClick = { state = state.trainAcademy(); notice = "Treino concluído." }) { Text("TREINAR") }
                            }
                        } }
                        items(state.youth) { PlayerCard(it) }
                    }
                    "Mercado" -> {
                        item { CardBlock {
                            Text("MERCADO DE TRANSFERÊNCIAS", color = green, fontWeight = FontWeight.Bold)
                            Text("Jogadores de demonstração gerados pelo jogo.", color = muted)
                        } }
                        items(state.availableListings()) { listing ->
                            CardBlock {
                                Text(listing.player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("${listing.player.position} • ${listing.player.age} anos • OVR ${listing.player.rating} • potencial ${listing.player.potential}", color = muted)
                                Text("Clube: ${listing.sellingClub} • Pedido: ${money(listing.askingPrice)}", color = muted)
                                var value by remember(listing.id) { mutableStateOf(listing.askingPrice.toString()) }
                                OutlinedTextField(value=value,onValueChange={v->if(v.all{it.isDigit()})value=v},label={Text("Proposta em R$")})
                                Button(onClick={ val result=state.makeOffer(listing.id,value.toLongOrNull()?:0L); state=result.first; notice=result.second }) { Text("ENVIAR PROPOSTA") }
                            }
                        }
                        item { CardBlock {
                            Text("PROPOSTAS RECEBIDAS PELO ELENCO", color = green, fontWeight = FontWeight.Bold)
                            Text("Outros clubes podem tentar contratar seus jogadores. Avalie o valor esportivo e financeiro antes de aceitar.", color = muted, fontSize = 12.sp)
                            Button(onClick = { state = TransferMarketEngine.generateBids(state); notice = if (state.incomingBids.isEmpty()) "Nenhuma proposta recebida nesta janela." else "Novas propostas chegaram ao clube." }) { Text("CONSULTAR PROPOSTAS") }
                        } }
                        items(state.incomingBids) { bid ->
                            CardBlock {
                                Text(bid.playerName, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Interessado: ${bid.buyingClub} • Oferta: ${money(bid.fee)}", color = muted)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { val index = state.incomingBids.indexOf(bid); val r = TransferMarketEngine.resolveBid(state,index,true); state = r.first; notice = r.second }) { Text("ACEITAR") }
                                    OutlinedButton(onClick = { val index = state.incomingBids.indexOf(bid); val r = TransferMarketEngine.resolveBid(state,index,false); state = r.first; notice = r.second }) { Text("RECUSAR") }
                                }
                            }
                        }
                        item { Text("Histórico", color = green, fontWeight = FontWeight.Bold) }
                        items(state.transferHistory) { Text("${it.playerName} • ${it.status} • ${money(it.offeredFee)}", color = muted) }
                    }
                    "Técnico" -> {
                        item { CardBlock {
                            Text("CARREIRA DO TREINADOR", color = green, fontWeight = FontWeight.Bold)
                            Text("Técnico: ${state.managerName}", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Reputação: ${state.managerReputation}/100 • Salário: ${money(state.managerSalary)}/mês • Contrato: ${state.managerContractMonths} meses", color = muted)
                            Text("Confiança da diretoria: ${state.boardConfidence}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.managerDismissed) {
                                Text("Você está sem clube. Sua carreira continua.", color = Color.White)
                                Button(onClick = { state = ManagerCareerEngine.approachJobMarket(state); notice = "Mercado de treinadores consultado." }) { Text("BUSCAR NOVO CLUBE") }
                            } else {
                                Button(onClick = { state = ManagerCareerEngine.generateOffers(state); notice = if (state.managerOffers.isEmpty()) "Nenhuma proposta chegou desta vez." else "Você recebeu proposta(s) de trabalho." }) { Text("CONSULTAR MERCADO DE TREINADORES") }
                                OutlinedButton(onClick = { val r = ManagerCareerEngine.boardReview(state); state = r.first; notice = r.second }) { Text("REUNIÃO COM A DIRETORIA") }
                            }
                        } }
                        items(state.managerOffers) { job ->
                            CardBlock {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClubCrest(job.club, 42)
                                    Text(job.club, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Text("Força do clube: ${job.clubStrength} • Salário: ${money(job.monthlySalary)}/mês • Contrato: ${job.contractMonths} meses", color = muted)
                                Text("Objetivo: ${job.objective}", color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { val index = state.managerOffers.indexOf(job); val r = ManagerCareerEngine.acceptOffer(state,index); state = r.first; notice = r.second }) { Text("ACEITAR") }
                                    OutlinedButton(onClick = { val index = state.managerOffers.indexOf(job); val r = ManagerCareerEngine.rejectOffer(state,index); state = r.first; notice = r.second }) { Text("RECUSAR") }
                                }
                            }
                        }
                        item { CardBlock {
                            Text("MENSAGENS DA CARREIRA", color = green, fontWeight = FontWeight.Bold)
                            if (state.managerInbox.isEmpty()) Text("Nenhuma mensagem nova.", color = muted)
                            state.managerInbox.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Tática" -> {
                        item { CardBlock {
                            Text("CENTRAL TÁTICA", color = green, fontWeight = FontWeight.Bold)
                            Text("As escolhas abaixo alteram a simulação: produção ofensiva, proteção defensiva, faltas e desgaste físico.", color = muted)
                            Text("Formação: ${state.formation}", color = Color.White, fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("4-3-3","4-4-2","4-2-3-1","3-5-2","5-3-2").forEach { shape ->
                                    if (state.formation == shape) Button(onClick = { state = state.copy(formation = shape) }) { Text(shape) }
                                    else OutlinedButton(onClick = { state = state.copy(formation = shape) }) { Text(shape) }
                                }
                            }
                            Text("Abordagem: ${state.tacticalApproach}", color = Color.White, fontWeight = FontWeight.Bold)
                            listOf("Equilibrada","Ofensiva","Defensiva","Contra-ataque").forEach { style ->
                                if (state.tacticalApproach == style) Button(onClick = { state = state.copy(tacticalApproach = style) }, modifier = Modifier.fillMaxWidth()) { Text("$style • selecionada") }
                                else OutlinedButton(onClick = { state = state.copy(tacticalApproach = style) }, modifier = Modifier.fillMaxWidth()) { Text(style) }
                            }
                            Text("Intensidade de pressão: ${state.pressingIntensity}/100", color = Color.White, fontWeight = FontWeight.Bold)
                            Slider(value = state.pressingIntensity.toFloat(), onValueChange = { state = state.copy(pressingIntensity = it.toInt().coerceIn(0,100)) }, valueRange = 0f..100f)
                            Text("Pressão alta aumenta a intensidade defensiva, mas acelera o desgaste físico.", color = muted, fontSize = 12.sp)
                        } }
                    }
                    "Liga" -> {
                        item { CardBlock {
                            Text("COMPETIÇÕES E CLASSIFICAÇÃO", color = green, fontWeight = FontWeight.Bold)
                            Text("Calendários e resultados importados são dados públicos; partidas simuladas da carreira permanecem separadas.", color = muted, fontSize = 12.sp)
                            if (state.importedCompetitions.isEmpty()) Text("Sincronize os dados na aba Dados para carregar as competições.", color = Color.White)
                            else Box {
                                OutlinedButton(onClick = { competitionMenu = true }) { Text(if (selectedCompetition.isBlank()) "Selecionar competição" else selectedCompetition) }
                                DropdownMenu(expanded = competitionMenu, onDismissRequest = { competitionMenu = false }) {
                                    state.importedCompetitions.forEach { comp -> DropdownMenuItem(text = { Text(comp) }, onClick = { selectedCompetition = comp; competitionMenu = false }) }
                                }
                            }
                        } }
                        if (selectedCompetition.isNotBlank()) {
                            val table = StandingsCalculator.calculate(state.importedFixtures, selectedCompetition)
                            item { Text("CLASSIFICAÇÃO • $selectedCompetition", color = green, fontWeight = FontWeight.Bold) }
                            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Clube", color = muted); Text("J  V  E  D  SG  P", color = muted)
                            } }
                            items(table) { row -> CardBlock {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(row.team, color = Color.White, modifier = Modifier.weight(1f))
                                    Text("${row.played}  ${row.wins}  ${row.draws}  ${row.losses}  ${row.goalDifference}  ${row.points}", color = green)
                                }
                            } }
                            val matches = state.importedFixtures.filter { it.competition == selectedCompetition }.take(40)
                            item { Text("JOGOS E RESULTADOS", color = green, fontWeight = FontWeight.Bold) }
                            items(matches) { match ->
                                Text("${match.date} • ${match.home} ${match.homeGoals?.toString() ?: "—"} x ${match.awayGoals?.toString() ?: "—"} ${match.away}", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    "IA" -> {
                        val advice = FootballManagerAI.recommend(state)
                        item { CardBlock {
                            Text("CENTRAL DE INTELIGÊNCIA OFFLINE", color = green, fontWeight = FontWeight.Bold)
                            Text("Motor local de decisão: avalia força do elenco, setores, moral e condição física. Não usa internet, API ou assinatura.", color = muted)
                            Text(advice.headline, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Pressão sugerida: ${advice.pressing}/100", color = green)
                            advice.reasons.forEach { reason -> Text("• $reason", color = muted, fontSize = 12.sp) }
                            Button(onClick = {
                                state = state.copy(formation = advice.formation, tacticalApproach = advice.approach, pressingIntensity = advice.pressing)
                                notice = "Plano da IA aplicado: ${advice.formation}, ${advice.approach}."
                            }) { Text("APLICAR PLANO DA IA") }
                        } }
                        item { CardBlock {
                            Text("AVALIAÇÃO DE MERCADO", color = green, fontWeight = FontWeight.Bold)
                            state.availableListings().forEach { listing ->
                                val score = FootballManagerAI.evaluateTransfer(state, listing.player, listing.askingPrice)
                                Text("${listing.player.name}: ${score}/70 • ${if (score >= 48) "Prioridade alta" else if (score >= 30) "Monitorar" else "Baixa prioridade"}", color = Color.White, fontSize = 12.sp)
                            }
                        } }
                    }
                    "Rivais" -> {
                        item { CardBlock {
                            Text("INTELIGÊNCIA DOS CLUBES RIVAIS", color = green, fontWeight = FontWeight.Bold)
                            Text("Cada adversário possui orçamento, folha salarial, ambição, moral e perfil de gestão. As decisões são calculadas localmente.", color = muted, fontSize = 12.sp)
                            Button(onClick = {
                                val round = RivalClubAI.advanceWeek(state.rivalClubs, state.cash)
                                state = state.copy(rivalClubs = round.clubs, rivalNews = round.news)
                                notice = "A IA dos clubes processou uma semana de mercado."
                            }) { Text("PROCESSAR SEMANA DOS RIVAIS") }
                        } }
                        items(state.rivalClubs) { rival ->
                            CardBlock {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClubCrest(rival.name, 38)
                                    Column(Modifier.weight(1f)) { Text(rival.name, color = Color.White, fontWeight = FontWeight.Bold); Text("OVR ${rival.strength}", color = green) }
                                }
                                Text("Caixa: ${money(rival.cash)} • Folha/mês: ${money(rival.monthlyWages)}", color = muted, fontSize = 12.sp)
                                Text("Ambição ${rival.ambition}% • Moral ${rival.morale}% • Perfil: ${rival.style}", color = muted, fontSize = 12.sp)
                                Text(rival.lastDecision, color = Color.White, fontSize = 12.sp)
                                Text(RivalClubAI.strategicSummary(rival), color = muted, fontSize = 12.sp)
                            }
                        }
                        item { CardBlock {
                            Text("NOTÍCIAS DO MERCADO", color = green, fontWeight = FontWeight.Bold)
                            state.rivalNews.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Bastidores" -> {
                        item { CardBlock {
                            Text("INTEGRIDADE E FATORES EXTERNOS", color = green, fontWeight = FontWeight.Bold)
                            Text("Indicadores fictícios da carreira. Denúncias podem ser verdadeiras, inconclusivas ou sem sustentação; erros de arbitragem não significam corrupção.", color = muted, fontSize = 12.sp)
                            Text("Integridade institucional: ${state.integrityScore}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.integrityScore / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Pressão externa: ${state.externalPressure}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.externalPressure / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.pendingIntegrityEvent.isBlank()) {
                                Button(onClick = { state = IntegrityEventEngine.generate(state); notice = if (state.pendingIntegrityEvent.isBlank()) "Nenhuma ocorrência relevante nesta semana." else "Nova ocorrência nos bastidores." }) { Text("AVANÇAR SEMANA DOS BASTIDORES") }
                            } else {
                                Text("OCORRÊNCIA PENDENTE", color = green, fontWeight = FontWeight.Bold)
                                Text(state.pendingIntegrityEvent, color = Color.White)
                                Button(onClick = { val r = IntegrityEventEngine.resolve(state, "INVESTIGAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("ABRIR INVESTIGAÇÃO") }
                                OutlinedButton(onClick = { val r = IntegrityEventEngine.resolve(state, "DENUNCIAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("FORMALIZAR DENÚNCIA") }
                                OutlinedButton(onClick = { val r = IntegrityEventEngine.resolve(state, "RECUSAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("RECUSAR E NÃO SE ENVOLVER") }
                            }
                        } }
                        item { CardBlock {
                            Text("HISTÓRICO DE INTEGRIDADE", color = green, fontWeight = FontWeight.Bold)
                            if (state.integrityLog.isEmpty()) Text("Nenhuma ocorrência registrada.", color = muted)
                            state.integrityLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Imprensa" -> {
                        item { CardBlock {
                            Text("IMPRENSA, TORCIDA E DIRETORIA", color = green, fontWeight = FontWeight.Bold)
                            Text("A repercussão depende da fase esportiva e da pressão externa. As respostas alteram relações institucionais, sem garantir resultados em campo.", color = muted, fontSize = 12.sp)
                            Text("Reputação na imprensa: ${state.mediaReputation}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.mediaReputation / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Humor da torcida: ${state.supporterMood}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.supporterMood / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Confiança da diretoria: ${state.boardConfidence}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Atenção da imprensa: ${state.pressAttention}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.pressAttention / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.pendingMediaEvent.isBlank()) {
                                Button(onClick = { state = MediaSupporterEngine.generate(state); notice = if (state.pendingMediaEvent.isBlank()) "Semana sem pauta crítica na imprensa." else "Nova pauta exige posicionamento do clube." }) { Text("AVANÇAR SEMANA DA IMPRENSA") }
                            } else {
                                Text("PAUTA EM ABERTO", color = green, fontWeight = FontWeight.Bold)
                                Text(state.pendingMediaEvent, color = Color.White)
                                Button(onClick = { val r = MediaSupporterEngine.respond(state, "TRANSPARÊNCIA"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("RESPONDER COM TRANSPARÊNCIA") }
                                OutlinedButton(onClick = { val r = MediaSupporterEngine.respond(state, "COBRAR ELENCO"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("COBRAR O ELENCO") }
                                OutlinedButton(onClick = { val r = MediaSupporterEngine.respond(state, "EVASIVA"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("EVITAR COMENTÁRIOS") }
                            }
                        } }
                        item { CardBlock {
                            Text("HISTÓRICO DE REPERCUSSÃO", color = green, fontWeight = FontWeight.Bold)
                            if (state.mediaLog.isEmpty()) Text("Nenhuma repercussão registrada.", color = muted)
                            state.mediaLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Mensagens" -> {
                        item { CardBlock {
                            Text("CENTRAL DE MENSAGENS", color = green, fontWeight = FontWeight.Bold)
                            Text("Comunicados da torcida, imprensa, diretoria e bastidores da carreira.", color = muted, fontSize = 12.sp)
                        } }
                        item { CardBlock {
                            Text("TORCIDA E IMPRENSA", color = green, fontWeight = FontWeight.Bold)
                            if (state.mediaLog.isEmpty()) Text("Nenhuma mensagem nova.", color = muted)
                            state.mediaLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("DIRETORIA E CARREIRA", color = green, fontWeight = FontWeight.Bold)
                            if (state.managerInbox.isEmpty()) Text("Nenhum comunicado da diretoria.", color = muted)
                            state.managerInbox.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("INTEGRIDADE E BASTIDORES", color = green, fontWeight = FontWeight.Bold)
                            if (state.integrityLog.isEmpty()) Text("Nenhum registro.", color = muted)
                            state.integrityLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("MERCADO E RIVAIS", color = green, fontWeight = FontWeight.Bold)
                            state.rivalNews.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Dados" -> {
                        item { CardBlock {
                            Text("DADOS PÚBLICOS • OPENFOOTBALL", color = green, fontWeight = FontWeight.Bold)
                            Text("Importa calendário e resultados de nove competições. Dados comunitários; sem chave ou assinatura. Atletas da carreira são simulados.", color = muted)
                            Text(if(state.dataUpdatedAt.isBlank()) "Ainda não sincronizado" else "Última sincronização: ${state.dataUpdatedAt}", color = Color.White)
                            Button(enabled=!syncing,onClick={
                                scope.launch {
                                    syncing=true
                                    try {
                                        val result=OpenFootballRepository.sync()
                                        state=state.withImportedData(result.fixtures,result.competitions,result.updatedAt)
                                        notice="Importadas ${result.competitions.size} competições e ${result.fixtures.size} partidas."
                                    } catch(e:Exception) { notice=e.message ?: "Falha ao sincronizar." }
                                    finally { syncing=false }
                                }
                            }) { Text(if(syncing) "SINCRONIZANDO..." else "SINCRONIZAR DADOS") }
                        } }
                        items(state.importedCompetitions) { Text(it, color = Color.White) }
                        item { Text("${state.importedFixtures.size} partidas carregadas", color = muted) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClubCrest(name: String, size: Int) {
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase()
    Surface(color = Color(0xFF243B30), shape = MaterialTheme.shapes.medium, modifier = Modifier.size(size.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(initials.ifBlank { "FI" }, color = green, fontWeight = FontWeight.Black, fontSize = (size / 2.8).sp)
        }
    }
}

@Composable
private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Surface(color=panel, shape=MaterialTheme.shapes.large, modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp), content=content)
    }
}
@Composable
private fun PlayerCard(player: Player) {
    CardBlock {
        Text(player.name, color=Color.White, fontWeight=FontWeight.Bold)
        Text("${player.position} • ${player.age} anos • condição ${player.fitness}%", color=muted, fontSize=12.sp)
        Text("OVR ${player.rating} • Potencial ${player.potential}", color=green)
    }
}