package com.footballintelligence.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    MaterialTheme(colorScheme = darkColorScheme(primary = green, background = bg, surface = panel)) {
        Scaffold(containerColor = bg, bottomBar = {
            NavigationBar(containerColor = panel) {
                listOf("Início","Elenco","Base","Mercado","Tática","Dados").forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = {}, label = { Text(item) })
                }
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("FOOTBALL INTELLIGENCE", color = green, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Text("ALPHA ANDROID • CARREIRA OFFLINE", color = muted, fontSize = 10.sp)
                }
                when(tab) {
                    "Início" -> {
                        item { CardBlock {
                            Text(state.clubName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("${state.points} pontos • ${state.played} jogos • moral ${state.morale}%", color = muted)
                            Text("Caixa: ${money(state.cash)}", color = green)
                            Button(onClick = {
                                val result = MatchEngine.play(state, MatchEngine.MatchContext(opponent = "Fortaleza EC"))
                                state = result.first; notice = result.second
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
                        item { Text("Histórico", color = green, fontWeight = FontWeight.Bold) }
                        items(state.transferHistory) { Text("${it.playerName} • ${it.status} • ${money(it.offeredFee)}", color = muted) }
                    }
                    "Tática" -> {
                        item { CardBlock {
                            Text("CENTRAL TÁTICA", color = green, fontWeight = FontWeight.Bold)
                            Text("As escolhas abaixo alteram a simulação: produção ofensiva, proteção defensiva, faltas e desgaste físico.", color = muted)
                            Text("Formação: ${state.formation}", color = Color.White, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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