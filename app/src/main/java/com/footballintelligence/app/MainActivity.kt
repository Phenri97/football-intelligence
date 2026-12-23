package com.footballintelligence.app

import android.os.Bundle
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stadium
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.footballintelligence.app.data.GameStateStore
import com.footballintelligence.app.data.OpenFootballRepository
import com.footballintelligence.app.data.FootballDatabaseRepository
import com.footballintelligence.app.data.FootballDatabaseSnapshot
import com.footballintelligence.app.data.DatabaseTeam
import com.footballintelligence.app.data.DatabasePlayer
import com.footballintelligence.app.domain.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.absoluteValue

private fun parseClubColor(value: String, fallback: Color): Color =
    runCatching { Color(AndroidColor.parseColor(value)) }.getOrDefault(fallback)
private fun money(v: Long) = "R$ " + NumberFormat.getIntegerInstance(Locale("pt","BR")).format(v)
private fun positionGroup(position: String): String = PlayerPositionClassifier.group(position)

private fun canonicalClubKey(value: String): String {
    val clean = java.text.Normalizer.normalize(value.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace(Regex("[^a-z0-9]"), "")
    return when (clean) {
        "sportclubdorecife", "sportrecife" -> "sport"
        "athleticoparanaense", "clubathleticoparanaense", "athleticopr" -> "athleticopr"
        "atleticogoianiense", "atleticogo" -> "atleticogo"
        "americamineiro", "americamg" -> "americamg"
        "bragantino", "redbullbragantino" -> "redbullbragantino"
        "barra", "barrasc" -> "barrasc"
        "nacional", "nacionalam" -> "nacionalam"
        "ypiranga", "ypirangars" -> "ypirangars"
        "atleticomineiro", "atleticomg" -> "atleticomg"
        "esporteclubebahia" -> "bahia"
        "clubedoregatasdoflamengo" -> "flamengo"
        "abcfc", "abcfutebolclube" -> "abc"
        "nautico", "nauticocapibaribe" -> "nautico"
        else -> clean.replace("futebolclube", "").replace("esporteclube", "").replace("club", "").replace("saf", "")
    }
}

private fun databasePlayersForClub(team: DatabaseTeam, clubStrength: Int): List<Player> =
    team.players.filter { it.name.isNotBlank() }.mapNotNull { player ->
        val position = PlayerPositionClassifier.fromBrasfoot(
            player.position, player.side, player.trait1, player.trait2
        ) ?: return@mapNotNull null
        val rating = (clubStrength + (player.potential.coerceIn(0, 10) - 5) * 2 +
            (if (player.starter) 1 else 0) + (if (player.star) 2 else 0) +
            (if (player.worldClass) 3 else 0)).coerceIn(40, 90)
        val age = player.age.takeIf { it in 16..48 } ?: 35
        Player(player.name, position, rating, age,
            potential = (rating + player.potential.coerceIn(0, 10) * 2 +
                (if (player.worldClass) 3 else 0)).coerceAtMost(93),
            marketValue = (rating.toLong() * rating * 2_100L).coerceAtLeast(100_000L),
            monthlyWage = (rating * 1_550L).coerceAtLeast(10_000L),
            generated = false, sourceLabel = if (player.worldClass)
                "BASE COMUNITÁRIA • DADOS IMPORTADOS • ELITE • OVR ESTIMADO"
            else "BASE COMUNITÁRIA • DADOS IMPORTADOS • OVR ESTIMADO")
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FootballIntelligenceApp() }
    }
}

@Composable
fun FootballIntelligenceApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(GameStateStore.load(context)) }
    val saveMutex = remember { Mutex() }
    LaunchedEffect(state) {
        val snapshot = state
        // Keep JSON encoding and preference writes off the UI thread. Serialize snapshots
        // so an older, slower save can never overwrite a newer career state.
        withContext(Dispatchers.IO) {
            saveMutex.withLock { GameStateStore.save(context, snapshot) }
        }
    }
    var tab by rememberSaveable { mutableStateOf(if (state.activeMatch != null) "Partida" else if (state.careerStarted) "Início" else "Novo Jogo") }
    var navigationHistory by rememberSaveable { mutableStateOf(listOf(tab)) }
    fun navigateTo(destination: String) {
        if (destination == tab) return
        navigationHistory = navigationHistory + destination
        tab = destination
    }
    fun replaceCurrentRoute(destination: String) {
        navigationHistory = if (navigationHistory.size > 1) navigationHistory.dropLast(1) + destination else listOf("Início", destination)
        tab = destination
    }
    fun navigateBack() {
        if (navigationHistory.size > 1) {
            navigationHistory = navigationHistory.dropLast(1)
            tab = navigationHistory.last()
        }
    }
    var confirmNewCareer by remember { mutableStateOf(false) }
    var showRoundDetails by rememberSaveable { mutableStateOf(false) }
    var selectedPlayer by remember { mutableStateOf<Player?>(null) }
    var selectedTacticalSlot by rememberSaveable { mutableIntStateOf(-1) }
    var retirementCandidate by remember { mutableStateOf<Player?>(null) }
    var dismissedBidKey by rememberSaveable { mutableStateOf("") }
    var loanCandidate by remember { mutableStateOf<Player?>(null) }
    var loanDestination by remember { mutableStateOf("") }
    var loanMonths by remember { mutableIntStateOf(6) }
    var loanMonthlyFee by remember { mutableStateOf("") }
    var squadPositionFilter by remember { mutableStateOf("TODOS") }
    var squadSort by remember { mutableStateOf("OVR") }
    var marketSection by remember { mutableStateOf("COMPRAR") }
    var scoutingClubName by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("Carreira local carregada.") }
    var syncing by remember { mutableStateOf(false) }
    var footballDatabase by remember { mutableStateOf<FootballDatabaseSnapshot?>(null) }
    val currentDatabaseClub = remember(footballDatabase, state.clubName) {
        footballDatabase?.teams?.firstOrNull {
            canonicalClubKey(it.name) == canonicalClubKey(state.clubName)
        }
    }
    val clubThemePrimary = parseClubColor(currentDatabaseClub?.primaryColor.orEmpty(), FiDesign.primary)
    val clubThemeSecondary = parseClubColor(currentDatabaseClub?.secondaryColor.orEmpty(), FiDesign.accent)
    var databaseLoading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { footballDatabase = withContext(Dispatchers.IO) { FootballDatabaseRepository.loadOrInstallBundled(context) }; databaseLoading = false }
    LaunchedEffect(footballDatabase) {
        val database = footballDatabase ?: return@LaunchedEffect
        if (database.identityVersion < 3) {
            notice = "Atualize para a base v27 para carregar divisão nacional, ranking CBF 2027, status dos elencos e identidade visual."
        }
        if (!state.careerStarted) return@LaunchedEffect
        val hydratedRivals = state.rivalClubs.map { rival ->
            if (rival.roster.isNotEmpty()) rival
            else database.teams.firstOrNull { canonicalClubKey(it.name) == canonicalClubKey(rival.name) }
                ?.let { team -> rival.copy(roster = databasePlayersForClub(team, rival.strength)) } ?: rival
        }
        if (hydratedRivals != state.rivalClubs) state = state.copy(rivalClubs = hydratedRivals)
    }
    var databaseSection by remember { mutableStateOf("CLUBES") }
    var databaseSearch by remember { mutableStateOf("") }
    var databaseCountry by remember { mutableStateOf("TODOS") }
    var databaseLevel by remember { mutableStateOf("TODOS") }
    var countryMenu by remember { mutableStateOf(false) }
    var levelMenu by remember { mutableStateOf(false) }
    var selectedDatabaseTeam by remember { mutableStateOf<DatabaseTeam?>(null) }
    val allDatabasePlayers = remember(footballDatabase) { footballDatabase?.teams?.flatMap { team -> team.players.map { player -> team to player } } ?: emptyList() }
    var importingDatabase by remember { mutableStateOf(false) }
    val databasePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            importingDatabase = true
            try {
                val imported = withContext(Dispatchers.IO) { FootballDatabaseRepository.importZip(context, uri) }
                footballDatabase = imported
                notice = "Base importada: ${imported.teams.size} clubes, ${imported.playerCount} jogadores e ${imported.leagues.size} ligas."
            } catch (error: Exception) { notice = error.message ?: "Não foi possível importar a base." }
            finally { importingDatabase = false }
        }
    }
    var managerDraft by remember { mutableStateOf("Treinador da casa") }
    var selectedClub by remember { mutableStateOf(CareerSeasonEngine.clubs.first()) }
    var careerClubSearch by remember { mutableStateOf("") }
    var careerCountryFilter by rememberSaveable { mutableStateOf("BRA") }
    var careerDivisionFilter by rememberSaveable { mutableStateOf("TODOS") }
    var careerCountryMenu by remember { mutableStateOf(false) }
    var careerDivisionMenu by remember { mutableStateOf(false) }
    val careerClubOptions = remember(footballDatabase) {
        val imported = footballDatabase?.teams.orEmpty().map { team ->
            val brazilian = CareerSeasonEngine.clubs.firstOrNull {
                canonicalClubKey(it.name) == canonicalClubKey(team.name)
            }
            val strength = brazilian?.strength ?: (42 + team.reputation * 7 +
                (26 - team.level).coerceIn(1, 25) / 4).coerceIn(40, 88)
            ClubOption(team.name, strength,
                brazilian?.budget ?: (strength.toLong() * strength * 4_000L).coerceAtLeast(750_000L),
                team.capacity.takeIf { it > 0 } ?: brazilian?.stadium ?: 8_000)
        }
        (CareerSeasonEngine.clubs + imported).distinctBy { canonicalClubKey(it.name) }
            .sortedBy { it.name.lowercase() }
    }
    fun divisionLabelFor(team: DatabaseTeam): String {
        val brazilian = if (team.country.equals("BRA", true)) Brazil2027Data.club(team.name) else null
        if (team.country.equals("BRA", true)) return team.nationalDivision.takeIf { it.isNotBlank() }?.let { "Série $it" }
            ?: brazilian?.let { "Série ${it.division}" } ?: "Divisão nacional não vinculada"
        return team.divisionName.ifBlank { if (team.level > 0) "Nível ${team.level} • simulada" else "Divisão não cadastrada" }
    }
    fun countryLabel(code: String): String = when (code.uppercase()) {
        "BRA" -> "BRASIL"; "ENG" -> "INGLATERRA"; "ESP" -> "ESPANHA"; "ITA" -> "ITÁLIA"
        "GER" -> "ALEMANHA"; "FRA" -> "FRANÇA"; "POR" -> "PORTUGAL"; "NED" -> "PAÍSES BAIXOS"; "SUI" -> "SUÍÇA"; "GRE" -> "GRÉCIA"
        "ARG" -> "ARGENTINA"; "USA" -> "ESTADOS UNIDOS"; "MEX" -> "MÉXICO"; "RSA" -> "ÁFRICA DO SUL"; "CIV" -> "COSTA DO MARFIM"; "KSA" -> "ARÁBIA SAUDITA"
        "SCO" -> "ESCÓCIA"; "WAL" -> "PAÍS DE GALES"; "NIR" -> "IRLANDA DO NORTE"
        else -> java.util.Locale.getISOCountries().firstNotNullOfOrNull { iso ->
            runCatching {
                val locale = java.util.Locale("", iso)
                locale.takeIf { it.getISO3Country().equals(code, true) }
                    ?.getDisplayCountry(java.util.Locale("pt", "BR"))
            }.getOrNull()
        }?.uppercase() ?: code.uppercase()
    }
    fun databaseClubForRanking(club: ClubOption): BrazilClubRankingRecord? {
        val team = footballDatabase?.teams?.firstOrNull { canonicalClubKey(it.name) == canonicalClubKey(club.name) }
        if (team != null && team.rncRank > 0) return BrazilClubRankingRecord(team.name, team.rncRank, team.rncPoints)
        return Brazil2027Data.ranking(club.name)
    }
    fun databaseTeamFor(club: ClubOption): DatabaseTeam? = footballDatabase?.teams?.firstOrNull {
        canonicalClubKey(it.name) == canonicalClubKey(club.name)
    }
    fun careerCountryFor(club: ClubOption): String = databaseTeamFor(club)?.country
        ?: if (Brazil2027Data.club(club.name) != null) "BRA" else "—"
    fun careerDivisionFor(club: ClubOption): String = databaseTeamFor(club)?.let(::divisionLabelFor)
        ?: Brazil2027Data.club(club.name)?.let { "Série ${it.division}" } ?: "Divisão não informada"
    val careerCountryOptions = remember(careerClubOptions, footballDatabase) {
        careerClubOptions.map { careerCountryFor(it) }.filter { it != "—" }.distinct().sortedBy(::countryLabel)
    }
    val careerDivisionOptions = remember(careerClubOptions, careerCountryFilter, footballDatabase) {
        careerClubOptions.filter { careerCountryFilter == "TODOS" || careerCountryFor(it) == careerCountryFilter }
            .map { careerDivisionFor(it) }.distinct().sorted()
    }
    val visibleCareerClubs = remember(careerClubOptions, careerClubSearch, careerCountryFilter, careerDivisionFilter, footballDatabase) {
        careerClubOptions.filter { club ->
            val country = careerCountryFor(club)
            val division = careerDivisionFor(club)
            (careerCountryFilter == "TODOS" || country == careerCountryFilter) &&
                (careerDivisionFilter == "TODOS" || division == careerDivisionFilter) &&
                (careerClubSearch.isBlank() || club.name.contains(careerClubSearch, true) ||
                    country.contains(careerClubSearch, true) || countryLabel(country).contains(careerClubSearch, true) ||
                    division.contains(careerClubSearch, true))
        }.sortedWith(compareBy<ClubOption> { countryLabel(careerCountryFor(it)) }.thenBy { careerDivisionFor(it) }.thenBy { it.name })
    }
    val restoredActiveMatch = remember {
        state.activeMatch?.let { saved ->
            if (saved.periodMinute == 0 && saved.minute > 0 && saved.phase == "FIRST_HALF") {
                if (saved.minute <= 45) saved.copy(periodMinute = saved.minute)
                else saved.copy(phase = "SECOND_HALF", periodMinute = (saved.minute - 45).coerceAtMost(49))
            } else saved
        }
    }
    var pendingMatchState by remember { mutableStateOf<AlphaGameState?>(state.takeIf { it.activeMatch != null }?.copy(activeMatch = restoredActiveMatch)) }
    var liveMatch by remember { mutableStateOf<LiveMatchState?>(restoredActiveMatch) }
    var matchMinute by remember { mutableIntStateOf(restoredActiveMatch?.minute ?: 0) }
    var matchRunning by remember { mutableStateOf(restoredActiveMatch?.finished == true) }
    var fastMatch by remember { mutableStateOf(false) }
    var tacticalPause by remember { mutableStateOf(false) }
    var pauseReason by remember { mutableStateOf("") }
    var matchEventAlert by rememberSaveable { mutableStateOf("") }
    var lastSeenMatchEventCount by rememberSaveable { mutableIntStateOf(restoredActiveMatch?.events?.size ?: 0) }
    var substitutionCount by remember { mutableIntStateOf(state.activeMatch?.substitutionsUsed ?: 0) }
    var selectedOutgoingName by remember { mutableStateOf("") }
    var selectedIncomingName by remember { mutableStateOf("") }
    var outgoingMenuOpen by remember { mutableStateOf(false) }
    var incomingMenuOpen by remember { mutableStateOf(false) }
    var selectedCompetition by remember(state.importedCompetitions) { mutableStateOf(state.importedCompetitions.firstOrNull().orEmpty()) }
    var competitionMenu by remember { mutableStateOf(false) }
    fun startSelectedCareer() {
        val importedTeam = footballDatabase?.teams?.firstOrNull { canonicalClubKey(it.name) == canonicalClubKey(selectedClub.name) }
        val importedRoster = importedTeam?.let { databasePlayersForClub(it, selectedClub.strength) }.orEmpty()
        val allImportedTeams = footballDatabase?.teams.orEmpty()
        val selectedBrazilDivision = Brazil2027Data.club(selectedClub.name)?.division
        val sameCompetitionTeams = importedTeam?.let { selected ->
            allImportedTeams.filter { candidate ->
                canonicalClubKey(candidate.name) != canonicalClubKey(selected.name) &&
                    candidate.country.equals(selected.country, true) &&
                    if (selected.country.equals("BRA", true) && selectedBrazilDivision != null) {
                        Brazil2027Data.club(candidate.name)?.division == selectedBrazilDivision
                    } else candidate.level == selected.level
            }.sortedWith(compareByDescending<DatabaseTeam> { it.reputation }.thenBy { it.name })
        }.orEmpty()
        val prioritizedSameCountry = sameCompetitionTeams.take(79)
        val prioritizedKeys = prioritizedSameCountry.map { canonicalClubKey(it.name) }.toSet()
        val otherRivals = allImportedTeams
            .filterNot {
                canonicalClubKey(it.name) == canonicalClubKey(selectedClub.name) ||
                    canonicalClubKey(it.name) in prioritizedKeys
            }
            .groupBy { it.country }
            .flatMap { (country, teams) ->
                teams.sortedWith(compareByDescending<DatabaseTeam> { it.reputation }.thenBy { it.name })
                    .take(if (country.equals("BRA", true)) 8 else 2)
            }
        val importedRivals = (prioritizedSameCountry + otherRivals)
            .distinctBy { canonicalClubKey(it.name) }
            .take(80)
            .map { team ->
                val strength = (42 + team.reputation * 7 + (26 - team.level).coerceIn(1, 25) / 4)
                    .coerceIn(40, 88)
                val roster = databasePlayersForClub(team, strength)
                RivalClub(team.name, strength, strength * 250_000L, strength * 18_000L,
                    (45 + team.reputation * 8).coerceIn(35, 95), 65, "Equilibrado", roster = roster)
            }
        val careerClub = selectedClub.copy(
            stadium = importedTeam?.capacity?.takeIf { it > 0 } ?: selectedClub.stadium
        )
        val importedDivisionCareer = importedTeam?.takeIf {
            !it.country.equals("BRA", true) || selectedBrazilDivision == null
        }
        val globalCohort = importedDivisionCareer?.let { selected ->
            val sameDivision = footballDatabase?.teams.orEmpty().filter {
                it.country.equals(selected.country, true) && it.level == selected.level
            }
            val cohort = sameDivision
            val targetSize = selected.competitionTeamCount.takeIf { it >= 2 } ?: 20
            cohort.sortedWith(compareByDescending<DatabaseTeam> { it.reputation }.thenBy { it.name })
                .let { ranked -> listOf(selected) + ranked.filterNot {
                    canonicalClubKey(it.name) == canonicalClubKey(selected.name)
                } }
                .distinctBy { canonicalClubKey(it.name) }
                .take(targetSize.coerceIn(2, 48))
        }.orEmpty()
        val globalLeagueTeams = globalCohort.map { it.name }.distinct()
        if (importedDivisionCareer != null && globalLeagueTeams.size < 2) {
            notice = "A base possui apenas um clube nesta divisão/categoria de ${countryLabel(importedDivisionCareer.country)}. Não vou criar uma liga falsa com equipes de outras divisões. Escolha outro clube ou atualize a base."
            return
        }
        val divisionLabel = importedDivisionCareer?.let {
            "GLOBAL-${it.country}-${it.level}"
        }
        val competitionName = when {
            importedDivisionCareer != null && importedTeam?.competitionConfigured == true ->
                "${importedDivisionCareer.leagueName} • ${importedDivisionCareer.divisionName}" +
                    if (importedDivisionCareer.advancedCompetitionFormat) " • formato avançado simplificado" else ""
            importedDivisionCareer != null ->
                "Liga nacional simulada • ${countryLabel(importedTeam?.country.orEmpty())} • Nível ${importedTeam?.level ?: 0}"
            selectedBrazilDivision != null ->
                "Campeonato Brasileiro • Série $selectedBrazilDivision" +
                    if (selectedBrazilDivision == "D") " • grupo regional simulado" else ""
            else -> "Liga nacional simulada • Brasil • divisão não vinculada"
        }
        val competitionConfigured = when {
            importedDivisionCareer != null -> importedDivisionCareer.competitionConfigured &&
                !importedDivisionCareer.advancedCompetitionFormat
            selectedBrazilDivision != null -> selectedBrazilDivision != "D"
            else -> false
        }
        val leagueTwoRounds = when {
            importedDivisionCareer != null -> importedDivisionCareer.competitionTwoRounds
            selectedBrazilDivision == "C" -> false
            else -> true
        }
        val promotionPlaces = importedDivisionCareer?.promotionPlaces ?: when (selectedBrazilDivision) {
            "B", "C", "D" -> 4
            else -> 0
        }
        val relegationPlaces = importedDivisionCareer?.relegatedPlaces ?: when (selectedBrazilDivision) {
            "A", "B", "C" -> 4
            else -> 0
        }
        state = state.startNewCareer(careerClub, managerDraft, importedRoster, importedRivals,
            importedLeagueTeams = globalLeagueTeams, careerDivisionOverride = divisionLabel,
            importedLeagueTwoRounds = leagueTwoRounds,
            careerCompetitionNameOverride = competitionName,
            careerCompetitionConfiguredOverride = competitionConfigured,
            careerPromotionPlacesOverride = promotionPlaces,
            careerRelegationPlacesOverride = relegationPlaces)
        navigationHistory = listOf("Início")
        tab = "Início"
        confirmNewCareer = false
        notice = if (importedRoster.size >= 18) "Carreira iniciada com ${selectedClub.name}; ${importedRoster.size} atletas da base comunitária, ratings estimados."
            else "Carreira iniciada com ${selectedClub.name}; elenco pronto para a temporada."
    }
    BackHandler(enabled = selectedPlayer != null || selectedDatabaseTeam != null || countryMenu || levelMenu || careerCountryMenu || careerDivisionMenu || competitionMenu || navigationHistory.size > 1 || (tab == "Partida" && liveMatch?.finished != true)) {
        when {
            selectedPlayer != null -> selectedPlayer = null
            selectedDatabaseTeam != null -> selectedDatabaseTeam = null
            countryMenu -> countryMenu = false
            levelMenu -> levelMenu = false
            careerCountryMenu -> careerCountryMenu = false
            careerDivisionMenu -> careerDivisionMenu = false
            competitionMenu -> competitionMenu = false
            tab == "Partida" && liveMatch?.finished != true -> {
                matchRunning = false
                tacticalPause = true
                pauseReason = "PARTIDA PAUSADA • retome quando estiver pronto."
                notice = "Partida pausada. Seu progresso foi preservado."
            }
            else -> navigateBack()
        }
    }
    val sound = remember { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }
    DisposableEffect(Unit) { onDispose { sound.release() } }
    fun finalizeLiveMatch(advanced: LiveMatchState) {
        val fixture = CareerSeasonEngine.nextFixture(state)
        val matchId = advanced.typedFixtureId.ifBlank {
            "legacy-live:${state.seasonYear}:${state.clubName}:${advanced.opponent}:${advanced.seed}"
        }
        if (state.lastFinalizedMatchId == matchId) {
            val alreadyFinalized = state.copy(activeMatch = null)
            pendingMatchState = alreadyFinalized
            state = alreadyFinalized
            matchRunning = false
            tacticalPause = false
            replaceCurrentRoute("Pós-jogo")
            return
        }
        if (advanced.abandonmentPending) {
            val updated = state.recordMatchPlayerStats(
                advanced.participants.ifEmpty { state.startingLineup },
                advanced.events, matchId, advanced.playerMinutes,
                fixture?.competitionId ?: state.activeCompetitionId
            ).copy(
                activeMatch = null,
                lastMatchReport = buildString {
                    append("PARTIDA ABANDONADA • ${advanced.abandonedTeam} ficou abaixo do mínimo de jogadores.\n")
                    append("Placar no momento da interrupção: ${state.clubName} ${advanced.homeGoals} x ${advanced.awayGoals} ${advanced.opponent}.\n")
                    append("A partida não foi lançada na classificação. O regulamento da competição precisa determinar o resultado administrativo ou a repetição.\n")
                    append(advanced.events.joinToString("\n") { it.description })
                }
            )
            pendingMatchState = updated
            state = updated
            matchRunning = false
            tacticalPause = false
            replaceCurrentRoute("Pós-jogo")
            notice = "Partida interrompida por insuficiência de jogadores. Resultado não contabilizado."
            return
        }
        var matchdayState = state
        val completedParallel = state.parallelMatches.map { live ->
            var result = live
            var safety = 0
            while (!result.finished && safety < 150) {
                result = ParallelFixtureEngine.advance(result)
                safety++
            }
            result
        }
        matchdayState = matchdayState.copy(parallelMatches = completedParallel)
        completedParallel.forEach { matchdayState = CareerSeasonEngine.recordRivalFixtureResult(matchdayState, it) }
        state = matchdayState
        val clubGoals = advanced.homeGoals
        val opponentGoals = advanced.awayGoals
        val tacticalState = (pendingMatchState ?: state).copy(
            startingLineup = advanced.activeLineup.ifEmpty { (pendingMatchState ?: state).startingLineup }
        )
        var finishedState = state.recordMatchPlayerStats(
            advanced.participants.ifEmpty { tacticalState.startingLineup },
            advanced.events, matchId, advanced.playerMinutes,
            fixture?.competitionId ?: state.activeCompetitionId
        ).copy(activeMatch = null, lastMatchReport = buildString {
            append("APITO FINAL • ${state.clubName} $clubGoals x $opponentGoals ${advanced.opponent}\n")
            if (advanced.penaltyRoundsTaken > 0) append("PÊNALTIS • ${advanced.penaltyClubScore} x ${advanced.penaltyOpponentScore}\n")
            append("Formação: ${tacticalState.formation} • ${tacticalState.tacticalApproach} • Pressão ${tacticalState.pressingIntensity}/100\n")
            append("ESTATÍSTICAS\n")
            val possessionTotal = advanced.clubPossessionMinutes + advanced.opponentPossessionMinutes
            val clubPossession = if (possessionTotal > 0) advanced.clubPossessionMinutes * 100 / possessionTotal else 50
            append("Finalizações: ${advanced.clubShots} x ${advanced.opponentShots} • No alvo: ${advanced.clubShotsOnTarget} x ${advanced.opponentShotsOnTarget}\n")
            append("Posse: ${clubPossession}% x ${100 - clubPossession}% • Escanteios: ${advanced.clubCorners} x ${advanced.opponentCorners} • Faltas: ${advanced.clubFouls} x ${advanced.opponentFouls}\n")
            append("EVENTOS\n")
            append(advanced.events.joinToString("\n") { it.description }.ifBlank { "Partida sem ocorrências relevantes." })
        })
        if (fixture != null) {
            val winner = if (advanced.penaltyRoundsTaken > 0) {
                if (advanced.penaltyClubScore > advanced.penaltyOpponentScore) state.clubName else advanced.opponent
            } else null
            finishedState = CareerSeasonEngine.recordClubResult(finishedState, fixture, state.clubName, clubGoals, opponentGoals, winner)
        }
        pendingMatchState = finishedState
        state = finishedState
        matchRunning = false
        tacticalPause = false
        replaceCurrentRoute("Pós-jogo")
        notice = "Apito final. Resultado e classificação atualizados."
    }
    fun applyTacticalSwap(first: Int, second: Int) {
        val currentLineup = liveMatch?.takeIf { !it.finished }?.activeLineup?.ifEmpty { state.startingLineup } ?: state.startingLineup
        if (first !in currentLineup.indices || second !in currentLineup.indices || first == second) return
        val names = currentLineup.toMutableList()
        val temp = names[first]; names[first] = names[second]; names[second] = temp
        val active = liveMatch?.takeIf { !it.finished }
        if (active != null) {
            val updated = active.copy(activeLineup = names)
            liveMatch = updated
            pendingMatchState = (pendingMatchState ?: state).copy(startingLineup = names, activeMatch = updated)
            state = state.copy(startingLineup = names, activeMatch = updated)
        } else state = state.copy(startingLineup = names)
        selectedTacticalSlot = -1
        notice = "Posições trocadas. A nova função considera o posicionamento improvisado."
    }
    fun applyTacticalReplacement(slot: Int, incomingName: String) {
        val active = liveMatch?.takeIf { !it.finished }
        if (active != null) {
            val lineup = active.activeLineup.ifEmpty { state.startingLineup }
            val outgoing = lineup.getOrNull(slot) ?: return
            val result = ReactiveMatchEngine.requestSubstitution(active, state, outgoing, incomingName)
            liveMatch = result.first
            pendingMatchState = (pendingMatchState ?: state).copy(startingLineup = result.first.activeLineup, activeMatch = result.first)
            state = state.copy(startingLineup = result.first.activeLineup, activeMatch = result.first)
            notice = result.second
        } else {
            val names = state.startingLineup.toMutableList()
            if (slot !in names.indices) return
            val existing = names.indexOf(incomingName)
            val previous = names[slot]
            if (existing >= 0) names[existing] = previous
            names[slot] = incomingName
            state = state.copy(startingLineup = names)
            notice = "$incomingName atribuído à posição selecionada. Improvisação permitida."
        }
        selectedTacticalSlot = -1
    }
    LaunchedEffect(tab) {
        if (tab !in setOf("Escalação", "Tática", "Partida")) selectedTacticalSlot = -1
    }
        LaunchedEffect(restoredActiveMatch) {
        if (restoredActiveMatch != null && state.activeMatch != restoredActiveMatch) {
            state = state.copy(activeMatch = restoredActiveMatch)
        }
    }
    LaunchedEffect(state.activeMatch, state.parallelMatches) {
        val active = state.activeMatch
        if (active != null && !active.finished && state.parallelMatches.isEmpty()) {
            val fixture = CareerSeasonEngine.nextClubFixture(state)
            if (fixture != null) {
                val parallel = state.careerFixtures.filter {
                    it.competitionId == fixture.competitionId && it.matchDay == fixture.matchDay &&
                        !it.played && it != fixture
                }.map { ParallelFixtureEngine.start(it, state) }
                if (parallel.isNotEmpty()) state = state.copy(parallelMatches = parallel)
            }
        }
    }
    LaunchedEffect(liveMatch?.events?.size) {
        val events = liveMatch?.events.orEmpty()
        if (events.size < lastSeenMatchEventCount) lastSeenMatchEventCount = 0
        if (events.size > lastSeenMatchEventCount) {
            val newAlerts = matchEventAlertMessages(events, lastSeenMatchEventCount)
            if (newAlerts.isNotEmpty()) matchEventAlert = newAlerts.joinToString("\n")
            lastSeenMatchEventCount = events.size
        }
    }

    LaunchedEffect(matchRunning, fastMatch) {
        while (matchRunning) {
            delay(if (fastMatch) 120L else 500L)
            val before = liveMatch ?: break
            if (before.finished) {
                finalizeLiveMatch(before)
                break
            }
            if (before.phase == "PENALTIES") break
            val tacticalState = pendingMatchState ?: state
            val advanced = ReactiveMatchEngine.advance(before, tacticalState)
            liveMatch = advanced
            val parallelAdvanced = state.parallelMatches.map { parallel ->
                if (parallel.finished) parallel else ParallelFixtureEngine.advance(parallel)
            }
            var progressedState = state.copy(activeMatch = advanced, parallelMatches = parallelAdvanced)
            parallelAdvanced.forEach { progressedState = CareerSeasonEngine.recordRivalFixtureResult(progressedState, it) }
            state = progressedState
            matchMinute = advanced.minute
            val latestEvent = advanced.events.lastOrNull()?.takeIf { it.minute == advanced.minute }
            val reason = when {
                advanced.phase == "HALF_TIME" -> "INTERVALO • reorganize a equipe para o segundo tempo."
                advanced.phase == "EXTRA_TIME_BREAK" -> "FIM DO TEMPO NORMAL • empate no mata-mata. Prepare a prorrogação."
                advanced.phase == "EXTRA_TIME_HALF_TIME" -> "INTERVALO DA PRORROGAÇÃO • ajuste o time para os 15 minutos finais."
                advanced.phase == "PENALTIES" -> "DECISÃO POR PÊNALTIS • acompanhe a disputa."
                latestEvent?.kind == "INJURY" -> "CONTUSÃO: atendimento médico. Avalie uma substituição."
                latestEvent?.kind == "RED_HOME" -> "EXPULSÃO: sua equipe está com um jogador a menos."
                advanced.minute == 63 -> "PARADA TÁTICA: ajuste estratégia e intensidade."
                advanced.minute == 84 -> "RETA FINAL: administre o resultado."
                else -> null
            }
            val mandatoryBreak = advanced.phase in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME", "PENALTIES", "FINISHED")
            if (reason != null && (!fastMatch || mandatoryBreak)) {
                pauseReason = reason
                tacticalPause = advanced.phase != "PENALTIES"
                if (advanced.phase == "PENALTIES") notice = reason
                matchRunning = false
            }
            if (advanced.finished) {
                finalizeLiveMatch(advanced)
                break
            }
        }
    }
    MaterialTheme(colorScheme = FiDesign.colorSchemeFor(clubThemePrimary, clubThemeSecondary), shapes = FiDesign.shapes, typography = FiDesign.typography) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
            if (state.careerStarted && state.activeMatch == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = Color.White) {
                NavigationBarItem(selected = tab == "Início", onClick = { navigateTo("Início") }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Início", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) })
                NavigationBarItem(selected = tab == "Elenco", onClick = { navigateTo("Elenco") }, icon = { Icon(Icons.Default.Groups, null) }, label = { Text("Elenco", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) })
                NavigationBarItem(selected = tab == "Escalação" || tab == "Tática", onClick = { navigateTo("Escalação") }, icon = { Icon(Icons.Default.SportsSoccer, null) }, label = { Text("Tática", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) })
                NavigationBarItem(selected = tab == "Mercado", onClick = { navigateTo("Mercado") }, icon = { Icon(Icons.Default.SwapHoriz, null) }, label = { Text("Mercado", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) })
                NavigationBarItem(selected = tab in listOf("Menu","Liga","Calendário","Pós-jogo","Técnico","IA","Rivais","Bastidores","Imprensa","Mensagens","Dados","Base de dados","Rankings","Base","Clube","Finanças","Nova carreira"), onClick = { navigateTo("Menu") }, icon = { Icon(Icons.Default.Apps, contentDescription = "Mais seções") }, label = { Text("Mais", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) })
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding(), contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                        if (navigationHistory.size > 1 && state.activeMatch == null) {
                            IconButton(onClick = { navigateBack() }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Voltar à tela anterior", tint = Color.White)
                            }
                        }
                        ClubCrest(state.clubName, 38, currentDatabaseClub?.crestPath.orEmpty())
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(if (state.clubName.isBlank()) "FOOTBALL INTELLIGENCE" else state.clubName.uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 0.5.sp, maxLines = 1)
                            Text(if (state.careerStarted) "TEMPORADA ${state.seasonYear} • ${state.managerName}" else "GERENCIADOR DE FUTEBOL", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, letterSpacing = 0.5.sp, maxLines = 1)
                        }
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.large) {
                            TextButton(onClick = { state = state.copy(soundEnabled = !state.soundEnabled); if (!state.soundEnabled) sound.startTone(ToneGenerator.TONE_PROP_ACK, 100) }) {
                                Text(if (state.soundEnabled) "♫ ON" else "♫ OFF", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            }
                        }
                    }
                }
                when(tab) {
                    "Menu" -> {
                        item { SectionHeading("MENU PRINCIPAL", "Acesse as áreas de gestão sem perder o contexto da carreira") }
                        item {
                            CardBlock {
                                SectionHeading("GESTÃO DO CLUBE", "Estrutura, orçamento e comissão")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Meu clube", "Estádio e estrutura", Modifier.weight(1f)) { navigateTo("Clube") }
                                    QuickAction("Finanças", "Receitas e despesas", Modifier.weight(1f)) { navigateTo("Finanças") }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Comissão técnica", "Equipe de apoio", Modifier.weight(1f)) { navigateTo("Técnico") }
                                    QuickAction("Categorias de base", "Formação de atletas", Modifier.weight(1f)) { navigateTo("Base") }
                                }
                            }
                        }
                        item {
                            CardBlock {
                                SectionHeading("COMPETIÇÕES", "Acompanhe o caminho esportivo")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Competições", "Ligas e copas", Modifier.weight(1f)) { navigateTo("Liga") }
                                    QuickAction("Calendário", "Próximos jogos", Modifier.weight(1f)) { navigateTo("Calendário") }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Rankings", "Destaques da temporada", Modifier.weight(1f)) { navigateTo("Rankings") }
                                    QuickAction("Dados", "Estatísticas e registros", Modifier.weight(1f)) { navigateTo("Dados") }
                                }
                            }
                        }
                        item {
                            CardBlock {
                                SectionHeading("MUNDO DO FUTEBOL", "Informação, rivalidade e bastidores")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Análise", "Leitura do cenário", Modifier.weight(1f)) { navigateTo("IA") }
                                    QuickAction("Rivais", "Clubes concorrentes", Modifier.weight(1f)) { navigateTo("Rivais") }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Imprensa", "Repercussão", Modifier.weight(1f)) { navigateTo("Imprensa") }
                                    QuickAction("Bastidores", "Ambiente do clube", Modifier.weight(1f)) { navigateTo("Bastidores") }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QuickAction("Mensagens", "Caixa de entrada", Modifier.weight(1f)) { navigateTo("Mensagens") }
                                    QuickAction("Base de dados", "Clubes e jogadores", Modifier.weight(1f)) { navigateTo("Base de dados") }
                                }
                            }
                        }
                        item {
                            CardBlock {
                                SectionHeading("CARREIRA", "Decisões de longo prazo")
                                QuickAction("Nova carreira", "Escolher outro clube e iniciar uma nova jornada", Modifier.fillMaxWidth()) {
                                    navigateTo("Nova carreira")
                                }
                            }
                        }
                    }
                    "Novo Jogo", "Nova carreira" -> {
                        item { CardBlock {
                            Text("NOVA CARREIRA", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 20.sp)
                            Text("Escolha um clube por país e divisão. As ligas configuradas na base definem participantes, tamanho e formato; quando não houver regulamento cadastrado, a competição será identificada como simulada. Força, orçamento e ratings continuam estimativas de jogo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            OutlinedTextField(value = managerDraft, onValueChange = { managerDraft = it }, label = { Text("Nome do treinador") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedButton(onClick = { navigateTo("Base de dados") }, modifier = Modifier.fillMaxWidth()) { Text("CONSULTAR BASE GLOBAL DE CLUBES E JOGADORES") }
                            OutlinedTextField(value = careerClubSearch, onValueChange = { careerClubSearch = it },
                                label = { Text("Buscar clube, país ou divisão") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.weight(1f)) {
                                    OutlinedButton(onClick = { careerCountryMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("PAÍS: ${if (careerCountryFilter == "TODOS") "TODOS" else countryLabel(careerCountryFilter)}", fontSize = 9.sp, maxLines = 1)
                                    }
                                    DropdownMenu(expanded = careerCountryMenu, onDismissRequest = { careerCountryMenu = false }) {
                                        DropdownMenuItem(text = { Text("Todos os países") }, onClick = { careerCountryFilter = "TODOS"; careerDivisionFilter = "TODOS"; careerCountryMenu = false })
                                        careerCountryOptions.forEach { code -> DropdownMenuItem(text = { Text(countryLabel(code)) }, onClick = { careerCountryFilter = code; careerDivisionFilter = "TODOS"; careerCountryMenu = false }) }
                                    }
                                }
                                Box(Modifier.weight(1f)) {
                                    OutlinedButton(onClick = { careerDivisionMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("DIVISÃO: $careerDivisionFilter", fontSize = 9.sp, maxLines = 1)
                                    }
                                    DropdownMenu(expanded = careerDivisionMenu, onDismissRequest = { careerDivisionMenu = false }) {
                                        DropdownMenuItem(text = { Text("Todas as divisões") }, onClick = { careerDivisionFilter = "TODOS"; careerDivisionMenu = false })
                                        careerDivisionOptions.forEach { division -> DropdownMenuItem(text = { Text(division) }, onClick = { careerDivisionFilter = division; careerDivisionMenu = false }) }
                                    }
                                }
                            }
                            Text("${visibleCareerClubs.size} de ${careerClubOptions.size} clubes • agrupados por país e divisão", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        } }
                        items(visibleCareerClubs.mapIndexed { index, club -> index to club }) { (index, club) ->
                            val groupTitle = "${countryLabel(careerCountryFor(club))} • ${careerDivisionFor(club)}"
                            val previousGroup = visibleCareerClubs.getOrNull(index - 1)?.let { "${countryLabel(careerCountryFor(it))} • ${careerDivisionFor(it)}" }
                            if (groupTitle != previousGroup) {
                                Text(groupTitle, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 10.sp,
                                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 2.dp))
                            }
                            Surface(
                                color = if (selectedClub.name == club.name) Color(0xFF203B2B) else MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.medium,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if (selectedClub.name == club.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().clickable { selectedClub = club }
                            ) {
                                val databaseClub = databaseTeamFor(club)
                                Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClubCrest(club.name, 34, databaseClub?.crestPath.orEmpty())
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(club.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        val divisionText = careerDivisionFor(club) + (databaseClub?.leagueName?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: "")
                                        val rosterLabel = databaseClub?.let {
                                            if (it.players.size >= 18) "${it.players.size} atletas" else "elenco curto • ${it.players.size} atletas"
                                        } ?: "elenco gerado"
                                        val ranking = databaseClubForRanking(club)
                                        val rankingLabel = ranking?.let { "RNC #${it.position} • ${it.points} pts" }.orEmpty()
                                        Text(listOf(divisionText, rosterLabel, rankingLabel, "Força ${club.strength}")
                                            .filter { it.isNotBlank() }.joinToString(" • "),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                    Checkbox(checked = selectedClub.name == club.name, onCheckedChange = { checked -> if (checked) selectedClub = club }, modifier = Modifier.size(38.dp))
                                }
                            }
                        }
                        item { CardBlock {
                            Text("PRONTO PARA COMEÇAR?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("A divisão é determinada pelo clube escolhido: Séries A/B com 20 clubes e turno e returno; Série C com 24 clubes e primeira fase em turno único; Série D com grupo regional provisório até publicação do regulamento 2027. A Copa do Brasil oficial permanece integrada ao calendário.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Button(onClick = {
                                if (state.careerStarted) confirmNewCareer = true else startSelectedCareer()
                            }, modifier = Modifier.fillMaxWidth()) { Text(if (state.careerStarted) "INICIAR NOVA CARREIRA" else "INICIAR CARREIRA") }
                        } }
                    }
                    "Início" -> {
                        item {
                            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF244B35), Color(0xFF17251D), Color(0xFF26372D)))).padding(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("PAINEL DA TEMPORADA", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                                                Text(state.clubName, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
                                                Text("Comandante: ${state.managerName}", color = Color(0xFFD0DDD3), fontSize = 12.sp)
                                            }
                                            ClubCrest(state.clubName, 50, currentDatabaseClub?.crestPath.orEmpty())
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            DashboardMetric("PONTOS", state.points.toString(), Modifier.weight(1f))
                                            DashboardMetric("JOGOS", state.played.toString(), Modifier.weight(1f))
                                            DashboardMetric("MORAL", "${state.morale}%", Modifier.weight(1f))
                                        }
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("ORÇAMENTO DISPONÍVEL", color = Color(0xFFD0DDD3), fontSize = 11.sp, letterSpacing = 0.7.sp)
                                                Text(money(state.cash), color = MaterialTheme.colorScheme.secondary, fontSize = 19.sp, fontWeight = FontWeight.Black)
                                            }
                                            val nextCareerFixture = CareerSeasonEngine.nextClubFixture(state)
                                            Button(onClick = {
                                                val fixture = nextCareerFixture ?: return@Button
                                                val opponent = if (fixture.home == state.clubName) fixture.away else fixture.home
                                                val home = fixture.home == state.clubName && !fixture.neutralVenue
                                                val matchReadyState = state.copy(activeCompetitionId = fixture.competitionId).normalizeLineup()
                                                val parallelMatches = state.careerFixtures.filter {
                                                    it.competitionId == fixture.competitionId && it.matchDay == fixture.matchDay &&
                                                        !it.played && it != fixture
                                                }.map { ParallelFixtureEngine.start(it, matchReadyState) }
                                                showRoundDetails = false
                                                val previousLeg = if (fixture.competitionId == BrazilCupCareerEngine.competitionId && fixture.leg == 2) {
                                                    matchReadyState.careerFixtures.firstOrNull {
                                                        it.competitionId == BrazilCupCareerEngine.competitionId &&
                                                            it.tieId == fixture.tieId && it.leg == 1 && it.played
                                                    }
                                                } else null
                                                val aggregateClubGoals = previousLeg?.let {
                                                    if (it.home == state.clubName) it.homeGoals ?: 0 else it.awayGoals ?: 0
                                                } ?: 0
                                                val aggregateOpponentGoals = previousLeg?.let {
                                                    if (it.home == state.clubName) it.awayGoals ?: 0 else it.homeGoals ?: 0
                                                } ?: 0
                                                val knockoutMatch = when {
                                                    fixture.competitionId == "cup" -> true
                                                    fixture.competitionId == BrazilCupCareerEngine.competitionId ->
                                                        fixture.round !in 5..8 || fixture.leg == 2
                                                    else -> false
                                                }
                                                val opponentSquad = state.rivalClubs.firstOrNull { it.name == opponent }
                                                    ?.let { RivalClubAI.roster(it) }.orEmpty()
                                                val startedMatch = ReactiveMatchEngine.start(
                                                    opponent, CareerSeasonEngine.opponentStrength(state, opponent), home,
                                                    seed = (state.careerDay * 31 + state.played * 997 + opponent.hashCode()).absoluteValue,
                                                    knockout = knockoutMatch,
                                                    startingLineup = matchReadyState.startingLineup,
                                                    aggregateClubGoals = aggregateClubGoals,
                                                    aggregateOpponentGoals = aggregateOpponentGoals,
                                                    opponentLineup = opponentSquad.sortedByDescending { it.rating }.take(11).map { it.name }
                                                ).copy(
                                                    participants = matchReadyState.startingLineup,
                                                    typedFixtureId = "${state.seasonYear}:${fixture.competitionId}:${fixture.round}:${fixture.matchDay}:${fixture.home}:${fixture.away}"
                                                )
                                                pendingMatchState = matchReadyState
                                                lastSeenMatchEventCount = 0
                                                matchEventAlert = ""
                                                liveMatch = startedMatch
                                                state = matchReadyState.copy(activeMatch = startedMatch, parallelMatches = parallelMatches)
                                                matchMinute = 0; fastMatch = false; tacticalPause = false; substitutionCount = 0; matchRunning = true; navigateTo("Partida")
                                                notice = "Partida iniciada contra $opponent."
                                            }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color(0xFF092012))) {
                                                Text("INICIAR PARTIDA", fontWeight = FontWeight.Black, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                DashboardMetric("VITÓRIAS", state.wins.toString(), Modifier.weight(1f), Color(0xFF193B2A))
                                DashboardMetric("EMPATES", state.draws.toString(), Modifier.weight(1f), MaterialTheme.colorScheme.surfaceVariant)
                                DashboardMetric("DERROTAS", state.losses.toString(), Modifier.weight(1f), Color(0xFF3A2925))
                            }
                        }
                        item {
                            val next = CareerSeasonEngine.nextFixture(state)
                            val position = CareerSeasonEngine.table(state, "league").indexOfFirst { it.team == state.clubName } + 1
                            CardBlock {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("PRÓXIMO DESAFIO", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                        Text(next?.let { if (it.home == state.clubName) "EM CASA" else "FORA DE CASA" } ?: "TEMPORADA", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        Text(next?.let { if (it.home == state.clubName) it.away else it.home } ?: "Calendário concluído",
                                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(if (position > 0) "${position}º" else "—", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 25.sp)
                                        Text("na liga", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                }
                                Text("${if (state.stadiumCapacity > 0) "Estádio: ${state.stadiumCapacity} lugares" else "Estádio: capacidade pendente"} • Torcida: ${state.supporterMood}/100",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                OutlinedButton(onClick = { navigateTo("Calendário") }, modifier = Modifier.fillMaxWidth()) {
                                    Text("VER CALENDÁRIO E CLASSIFICAÇÃO")
                                }
                            }
                        }
                        item { SectionHeading("OPORTUNIDADES DE GESTÃO", "Pontos que merecem sua atenção agora") }
                        item { CardBlock {
                            val expiringContracts = state.players.count { it.contractMonths <= 6 }
                            val lowFitness = state.players.count { it.fitness < 55 && it.injuryDays == 0 }
                            val injured = state.players.count { it.injuryDays > 0 }
                            val weakPositions = listOf("GOL", "ZAG", "VOL", "ATA").filter { pos ->
                                state.players.filter { it.position == pos }.maxOfOrNull { it.rating }?.let { it < 58 } ?: true
                            }
                            if (expiringContracts + lowFitness + injured + weakPositions.size == 0) {
                                Text("Elenco sem alertas prioritários neste momento.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text("Acompanhe contratos, condição física e equilíbrio por posição ao longo da temporada.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            } else {
                                if (expiringContracts > 0) {
                                    Text("$expiringContracts contrato(s) com até seis meses", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                    Text("Renovações antecipadas podem evitar perder atletas importantes.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                                if (lowFitness > 0) Text("$lowFitness atleta(s) com condição abaixo de 55", color = Color.White, fontSize = 12.sp)
                                if (injured > 0) Text("$injured jogador(es) em recuperação", color = Color.White, fontSize = 12.sp)
                                if (weakPositions.isNotEmpty()) Text("Posições com pouca profundidade: ${weakPositions.joinToString()}", color = Color.White, fontSize = 12.sp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { navigateTo("Elenco") }, modifier = Modifier.weight(1f)) { Text("ANALISAR ELENCO") }
                                    Button(onClick = { navigateTo(if (weakPositions.isNotEmpty()) "Mercado" else "Escalação") }, modifier = Modifier.weight(1f)) { Text(if (weakPositions.isNotEmpty()) "BUSCAR REFORÇO" else "AJUSTAR TIME") }
                                }
                            }
                        } }
                        item { SectionHeading("ÚLTIMO RELATÓRIO", "Desempenho e leitura da partida") }
                        item { MatchReportPanel(state.lastMatchReport, compact = true) }
                        item { Text(notice, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp) }
                        item { SectionHeading("GESTÃO DO CLUBE", "Indicadores financeiros e estrutura") }
                        item { CardBlock {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column { Text("RECEITAS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp); Text(money(state.totalRevenue), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                                Column { Text("DESPESAS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp); Text(money(state.totalExpenses), color = Color(0xFFFFA58D), fontWeight = FontWeight.Bold) }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(if (state.stadiumCapacity > 0) "Estádio • ${state.stadiumCapacity} lugares" else "Estádio • capacidade oficial pendente", color = Color.White, fontSize = 12.sp)
                            Text("Ingresso médio • ${money(state.averageTicketPrice)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("Confiança da diretoria • ${state.boardConfidence}/100", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                        } }
                        item { SectionHeading("ACESSO RÁPIDO", "Escolha o próximo passo da carreira") }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QuickAction("Elenco", "Escalação e contratos", Modifier.weight(1f), compact = true) { navigateTo("Elenco") }
                                QuickAction("Mercado", "Negociar atletas", Modifier.weight(1f), compact = true) { navigateTo("Mercado") }
                                QuickAction("Tática", "Plano de jogo", Modifier.weight(1f), compact = true) { navigateTo("Tática") }
                                QuickAction("Imprensa", "Repercussão", Modifier.weight(1f), compact = true) { navigateTo("Imprensa") }
                            }
                        }
                    }
                    "Partida" -> {
                        item { CardBlock {
                            Text("DIA DE JOGO", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text("TEMPO DE JOGO", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(liveMatch?.let { ReactiveMatchEngine.displayTime(it) } ?: "0’", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                            LinearProgressIndicator(progress = { (matchMinute / 128f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                            Text(when (liveMatch?.phase) {
                                "FIRST_HALF" -> "PRIMEIRO TEMPO"
                                "HALF_TIME" -> "INTERVALO"
                                "SECOND_HALF" -> "SEGUNDO TEMPO"
                                "EXTRA_TIME_BREAK" -> "FIM DO TEMPO NORMAL"
                                "EXTRA_TIME_FIRST_HALF" -> "PRORROGAÇÃO • 1º TEMPO"
                                "EXTRA_TIME_HALF_TIME" -> "INTERVALO DA PRORROGAÇÃO"
                                "EXTRA_TIME_SECOND_HALF" -> "PRORROGAÇÃO • 2º TEMPO"
                                "PENALTIES" -> "DISPUTA DE PÊNALTIS"
                                else -> "APITO FINAL"
                            }, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            val matchOpponent = liveMatch?.opponent.orEmpty()
                            val opponentDatabaseClub = footballDatabase?.teams?.firstOrNull {
                                canonicalClubKey(it.name) == canonicalClubKey(matchOpponent)
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly) {
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    ClubCrest(state.clubName, 44, currentDatabaseClub?.crestPath.orEmpty())
                                    Text(state.clubName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                                }
                                Text("×", color = MaterialTheme.colorScheme.secondary, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    ClubCrest(matchOpponent.ifBlank { "Adversário" }, 44, opponentDatabaseClub?.crestPath.orEmpty())
                                    Text(matchOpponent.ifBlank { "Adversário" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                            Text(if (matchMinute == 0) "Bola rolando em instantes..." else if (matchMinute < 15) "As equipes estudam os espaços e ajustam a marcação." else if (matchMinute < 30) "O jogo ganha ritmo; a disputa pelo meio-campo aumenta." else if (matchMinute < 45) "Reta final do primeiro tempo. A comissão prepara ajustes." else if (matchMinute < 60) "Intervalo encerrado. As equipes voltam para o segundo tempo." else if (matchMinute < 75) "Último quarto de jogo. Condição física e banco ganham importância." else if (matchMinute < 90) "Minutos decisivos. A equipe administra o resultado." else "Partida encerrada.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("Placar ao vivo: ${liveMatch?.let { ReactiveMatchEngine.scoreLabel(it, state.clubName) } ?: "0 x 0"}", color = MaterialTheme.colorScheme.secondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            val currentFixture = CareerSeasonEngine.nextClubFixture(state)
                            if (currentFixture != null) {
                                val roundFixtures = state.careerFixtures.filter {
                                    it.competitionId == currentFixture.competitionId && it.matchDay == currentFixture.matchDay
                                }
                                val roundScores = roundFixtures.map { fixture ->
                                    val score = when {
                                        fixture.played -> (fixture.homeGoals!! to fixture.awayGoals!!)
                                        fixture.home == state.clubName || fixture.away == state.clubName -> {
                                            val own = liveMatch?.homeGoals ?: 0
                                            val rival = liveMatch?.awayGoals ?: 0
                                            if (fixture.home == state.clubName) own to rival else rival to own
                                        }
                                        else -> state.parallelMatches.firstOrNull {
                                            it.competitionId == fixture.competitionId && it.round == fixture.round &&
                                                it.matchDay == fixture.matchDay && it.home == fixture.home && it.away == fixture.away
                                        }?.let { it.homeGoals to it.awayGoals } ?: (0 to 0)
                                    }
                                    Triple(fixture, score.first, score.second)
                                }
                                if (roundScores.isNotEmpty()) {
                                    OutlinedButton(onClick = { showRoundDetails = !showRoundDetails }, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (showRoundDetails) "OCULTAR DETALHES DA RODADA" else "VER PLACARES E CLASSIFICAÇÃO DA RODADA")
                                    }
                                    if (showRoundDetails) {
                                        Text("PLACARES DA RODADA • ${CareerSeasonEngine.rules[currentFixture.competitionId]?.name ?: currentFixture.competitionId}",
                                            color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            roundScores.forEach { (fixture, homeScore, awayScore) ->
                                                val parallel = state.parallelMatches.firstOrNull {
                                                    it.competitionId == fixture.competitionId && it.round == fixture.round &&
                                                        it.matchDay == fixture.matchDay && it.home == fixture.home && it.away == fixture.away
                                                }
                                                val status = when {
                                                    fixture.played || parallel?.finished == true -> "FIM"
                                                    fixture.home == state.clubName || fixture.away == state.clubName -> "SEU JOGO"
                                                    parallel != null -> ParallelFixtureEngine.displayTime(parallel)
                                                    else -> "AGUARDANDO"
                                                }
                                                Row(
                                                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    ClubCrest(fixture.home, 22, footballDatabase?.teams?.firstOrNull {
                                                        canonicalClubKey(it.name) == canonicalClubKey(fixture.home)
                                                    }?.crestPath.orEmpty())
                                                    Text(fixture.home, color = if (fixture.home == state.clubName) MaterialTheme.colorScheme.secondary else Color.White,
                                                        fontSize = 9.sp, fontWeight = if (fixture.home == state.clubName) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1, modifier = Modifier.weight(1f))
                                                    Text("$homeScore x $awayScore", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp,
                                                        fontWeight = FontWeight.Black, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
                                                    Text(fixture.away, color = if (fixture.away == state.clubName) MaterialTheme.colorScheme.secondary else Color.White,
                                                        fontSize = 9.sp, fontWeight = if (fixture.away == state.clubName) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                                                    ClubCrest(fixture.away, 22, footballDatabase?.teams?.firstOrNull {
                                                        canonicalClubKey(it.name) == canonicalClubKey(fixture.away)
                                                    }?.crestPath.orEmpty())
                                                    Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.width(58.dp), textAlign = TextAlign.End, maxLines = 1)
                                                }
                                                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                            }
                                        }
                                        if (currentFixture.competitionId == "league") {
                                            val liveFixtureRows = state.careerFixtures
                                                .filter { it.competitionId == currentFixture.competitionId && (it.played || it.matchDay == currentFixture.matchDay) }
                                                .map { fixture ->
                                                    val score = roundScores.firstOrNull { it.first == fixture }
                                                    val homeGoals = if (fixture.played) fixture.homeGoals else score?.second
                                                    val awayGoals = if (fixture.played) fixture.awayGoals else score?.third
                                                    ImportedFixture(
                                                        competition = fixture.competitionId,
                                                        round = fixture.round.toString(),
                                                        date = fixture.matchDay.toString(),
                                                        home = fixture.home,
                                                        away = fixture.away,
                                                        homeGoals = homeGoals,
                                                        awayGoals = awayGoals
                                                    )
                                                }
                                            val liveTable = StandingsCalculator.calculate(liveFixtureRows, currentFixture.competitionId)
                                            Text("CLASSIFICAÇÃO PROVISÓRIA • ATUALIZADA A CADA LANCE",
                                                color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("POS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, modifier = Modifier.width(22.dp))
                                                Text("CLUBE", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, modifier = Modifier.weight(1f))
                                                Text("J", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, modifier = Modifier.width(20.dp))
                                                Text("SG", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, modifier = Modifier.width(24.dp))
                                                Text("PTS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 8.sp, modifier = Modifier.width(42.dp))
                                            }
                                            liveTable.withIndex().filter { it.index < 6 || it.value.team == state.clubName }.forEach { (index, row) ->
                                                Row(
                                                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Text("${index + 1}", color = if (row.team == state.clubName) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(22.dp))
                                                    Text(row.team, color = if (row.team == state.clubName) MaterialTheme.colorScheme.secondary else Color.White,
                                                        fontSize = 10.sp, fontWeight = if (row.team == state.clubName) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1, modifier = Modifier.weight(1f))
                                                    Text("${row.played}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, modifier = Modifier.width(20.dp))
                                                    Text("${row.goalDifference}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, modifier = Modifier.width(24.dp))
                                                    Text("${row.points} pts", color = if (row.team == state.clubName) MaterialTheme.colorScheme.primary else Color.White,
                                                        fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                                                }
                                            }
                                            Text("Classificação provisória calculada com placares reais da simulação paralela desta rodada. Os resultados são gravados quando cada partida termina.",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, lineHeight = 12.sp)
                                        }
                                    }
                                }
                            }
                            liveMatch?.let { matchStats ->
                                Text("ADERÊNCIA À FORMAÇÃO: ${ReactiveMatchEngine.formationFitScore(pendingMatchState ?: state)}%", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                val possessionTotal = (matchStats.clubPossessionMinutes + matchStats.opponentPossessionMinutes).coerceAtLeast(1)
                                val clubPossession = matchStats.clubPossessionMinutes * 100 / possessionTotal
                                Text("FINALIZAÇÕES ${matchStats.clubShots} x ${matchStats.opponentShots} • NO ALVO ${matchStats.clubShotsOnTarget} x ${matchStats.opponentShotsOnTarget}", color = Color.White, fontSize = 11.sp)
                                Text("POSSE ${clubPossession}% x ${100 - clubPossession}% • ESCANTEIOS ${matchStats.clubCorners} x ${matchStats.opponentCorners} • FALTAS ${matchStats.clubFouls} x ${matchStats.opponentFouls}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            }
                            if (matchEventAlert.isNotBlank()) {
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("LANCE IMPORTANTE", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 9.sp)
                                            Text(matchEventAlert, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp)
                                        }
                                        TextButton(onClick = { matchEventAlert = "" }) { Text("FECHAR", fontSize = 9.sp) }
                                    }
                                    if (liveMatch?.finished == false && !tacticalPause && liveMatch?.phase != "PENALTIES") {
                                        TextButton(onClick = {
                                            matchRunning = false
                                            tacticalPause = true
                                            pauseReason = "PAUSA TÁTICA • ${liveMatch?.let { ReactiveMatchEngine.displayTime(it) }.orEmpty()} • ajuste a equipe após o lance."
                                        }) { Text("ABRIR COMANDO TÁTICO", fontSize = 10.sp) }
                                    }
                                }
                            }
                            Text(liveMatch?.events?.takeLast(5)?.joinToString("\n") { it.description } ?: "A partida ainda não teve eventos.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            if (liveMatch != null && !liveMatch!!.finished && !matchRunning && !tacticalPause &&
                                liveMatch!!.phase !in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME", "PENALTIES")) {
                                Button(onClick = { matchRunning = true; notice = "Partida recuperada. A simulação foi retomada."; }, modifier = Modifier.fillMaxWidth()) {
                                    Text("RETOMAR PARTIDA")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    matchRunning = false
                                    tacticalPause = true
                                    pauseReason = "PAUSA TÁTICA • ajuste o plano e confirme para retomar."
                                }, enabled = matchRunning) { Text("PAUSAR / TÁTICA") }
                                OutlinedButton(onClick = { fastMatch = !fastMatch }, enabled = matchRunning) { Text(if (fastMatch) "NORMAL" else "ACELERAR") }
                                OutlinedButton(onClick = { fastMatch = true; matchRunning = true; notice = "Acelerando a partida até o apito final."; }, enabled = matchRunning) { Text("ACELERAR ATÉ O FIM") }
                            }
                        } }
                        item {
                            val activeLineup = liveMatch?.activeLineup?.ifEmpty { pendingMatchState?.startingLineup.orEmpty() }.orEmpty()
                            val dismissed = liveMatch?.events.orEmpty().filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
                            val outgoingOptions = activeLineup.mapNotNull { name -> state.players.firstOrNull { it.name == name } }.filter { it.name !in dismissed }
                            val incomingOptions = state.players.filter {
                                it.name !in activeLineup && it.name !in (liveMatch?.participants.orEmpty()) && it.name !in (liveMatch?.substitutedOutNames.orEmpty()) && it.injuryDays == 0 && it.suspensionMatches == 0 && it.fitness >= 40
                            }
                            val outgoingName = selectedOutgoingName.takeIf { name -> outgoingOptions.any { it.name == name } } ?: outgoingOptions.firstOrNull()?.name.orEmpty()
                            val incomingName = selectedIncomingName.takeIf { name -> incomingOptions.any { it.name == name } } ?: incomingOptions.firstOrNull()?.name.orEmpty()
                            val extraTimePhase = liveMatch?.phase?.let { it in setOf("EXTRA_TIME_BREAK", "EXTRA_TIME_FIRST_HALF", "EXTRA_TIME_HALF_TIME", "EXTRA_TIME_SECOND_HALF") } == true
                            val substitutionLimit = if (liveMatch?.knockout == true && extraTimePhase) 6 else 5
                            CardBlock {
                                Text("COMANDO TÁTICO • TEMPO REAL", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                Text("Ajuste o plano enquanto o jogo acontece. Pedidos de substituição feitos com a bola rolando entram na próxima paralisação.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                Text("FORMAÇÃO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf("4-3-3", "4-4-2", "4-2-3-1", "3-5-2", "5-3-2").forEach { shape ->
                                        FilterChip(selected = (pendingMatchState ?: state).formation == shape, onClick = {
                                            state = state.copy(formation = shape, activeMatch = liveMatch)
                                            pendingMatchState = (pendingMatchState ?: state).copy(formation = shape)
                                            matchEventAlert = "AJUSTE TÁTICO • Formação alterada para $shape."
                                        }, label = { Text(shape, fontSize = 10.sp) })
                                    }
                                }
                                Text("ABORDAGEM", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf("Equilibrada", "Ofensiva", "Defensiva", "Contra-ataque").forEach { approach ->
                                        FilterChip(selected = (pendingMatchState ?: state).tacticalApproach == approach, onClick = {
                                            state = state.copy(tacticalApproach = approach, activeMatch = liveMatch)
                                            pendingMatchState = (pendingMatchState ?: state).copy(tacticalApproach = approach)
                                            matchEventAlert = "AJUSTE TÁTICO • Abordagem alterada para $approach."
                                        }, label = { Text(approach, fontSize = 10.sp) })
                                    }
                                }
                                Text("PRESSÃO • " + (pendingMatchState ?: state).pressingIntensity + "/100", color = Color.White, fontSize = 11.sp)
                                Slider(value = (pendingMatchState ?: state).pressingIntensity.toFloat(), onValueChange = { value ->
                                    val level = value.toInt()
                                    state = state.copy(pressingIntensity = level, activeMatch = liveMatch)
                                    pendingMatchState = (pendingMatchState ?: state).copy(pressingIntensity = level)
                                }, valueRange = 0f..100f)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("SUBSTITUIÇÕES • " + (liveMatch?.substitutionsUsed ?: 0) + "/" + substitutionLimit + " • JANELAS " + (liveMatch?.substitutionWindowsUsed ?: 0) + "/" + (if (substitutionLimit == 6) 4 else 3),
                                    color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) {
                                        OutlinedButton(onClick = { outgoingMenuOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = outgoingOptions.isNotEmpty()) {
                                            Text("SAI: " + (outgoingName.ifBlank { "Selecionar" }), maxLines = 1, fontSize = 10.sp)
                                        }
                                        DropdownMenu(expanded = outgoingMenuOpen, onDismissRequest = { outgoingMenuOpen = false }) {
                                            outgoingOptions.forEach { player ->
                                                DropdownMenuItem(text = { Text(player.name + " • " + player.position + " • OVR " + player.rating + " • ENE " + player.fitness) }, onClick = {
                                                    selectedOutgoingName = player.name
                                                    outgoingMenuOpen = false
                                                })
                                            }
                                        }
                                    }
                                    Box(Modifier.weight(1f)) {
                                        OutlinedButton(onClick = { incomingMenuOpen = true }, modifier = Modifier.fillMaxWidth(), enabled = incomingOptions.isNotEmpty()) {
                                            Text("ENTRA: " + (incomingName.ifBlank { "Selecionar" }), maxLines = 1, fontSize = 10.sp)
                                        }
                                        DropdownMenu(expanded = incomingMenuOpen, onDismissRequest = { incomingMenuOpen = false }) {
                                            incomingOptions.forEach { player ->
                                                DropdownMenuItem(text = { Text(player.name + " • " + player.position + " • OVR " + player.rating + " • ENE " + player.fitness) }, onClick = {
                                                    selectedIncomingName = player.name
                                                    incomingMenuOpen = false
                                                })
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val current = liveMatch
                                        if (current != null && outgoingName.isNotBlank() && incomingName.isNotBlank()) {
                                            val result = ReactiveMatchEngine.requestSubstitution(current, pendingMatchState ?: state, outgoingName, incomingName)
                                            liveMatch = result.first
                                            pendingMatchState = (pendingMatchState ?: state).copy(startingLineup = result.first.activeLineup, activeMatch = result.first)
                                            state = state.copy(startingLineup = result.first.activeLineup, activeMatch = result.first)
                                            notice = result.second
                                        }
                                    },
                                    enabled = liveMatch != null && outgoingName.isNotBlank() && incomingName.isNotBlank() &&
                                        (liveMatch?.substitutionsUsed ?: 0) + (liveMatch?.pendingSubstitutions?.size ?: 0) < substitutionLimit,
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text(if (liveMatch?.isStoppage == true || (liveMatch?.phase?.let { it in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME") } == true)) "CONFIRMAR SUBSTITUIÇÃO" else "SOLICITAR SUBSTITUIÇÃO") }
                                liveMatch?.pendingSubstitutions?.forEach { request ->
                                    Text("PENDENTE: " + request.outgoing + " → " + request.incoming + " • próxima paralisação", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                                }
                                if (liveMatch?.phase == "PENALTIES") {
                                    Text("DISPUTA DE PÊNALTIS • " + (liveMatch?.penaltyClubScore ?: 0) + " x " + (liveMatch?.penaltyOpponentScore ?: 0),
                                        color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    liveMatch?.penaltyHistory?.takeLast(4)?.forEach { Text(it, color = Color.White, fontSize = 11.sp) }
                                    Button(onClick = {
                                        val current = liveMatch ?: return@Button
                                        val next = ReactiveMatchEngine.takePenaltyRound(current, pendingMatchState ?: state)
                                        liveMatch = next
                                        state = state.copy(activeMatch = next)
                                        notice = next.penaltyHistory.lastOrNull() ?: "Cobrança registrada."
                                        if (next.finished) matchRunning = true
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text("SIMULAR PRÓXIMA RODADA DE COBRANÇAS")
                                    }
                                }
                                if (!tacticalPause && liveMatch?.phase?.let { it in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME") } == true) {
                                    Button(onClick = {
                                        tacticalPause = false
                                        matchRunning = true
                                        notice = "Jogo retomado: " + ReactiveMatchEngine.displayTime(liveMatch!!)
                                    }, modifier = Modifier.fillMaxWidth()) { Text("RETOMAR • " + ReactiveMatchEngine.displayTime(liveMatch!!)) }
                                }
                            }
                        }
                        if (tacticalPause) item { CardBlock {
                            Text("JOGO PAUSADO • " + pauseReason, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("Ajuste a equipe e confirme para retomar. A partida permanece salva neste ponto.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            val liveLineup = liveMatch?.activeLineup?.ifEmpty { (pendingMatchState ?: state).startingLineup } ?: (pendingMatchState ?: state).startingLineup
                            if (selectedTacticalSlot >= 0) Text("POSIÇÃO ${selectedTacticalSlot + 1} SELECIONADA • toque em outro titular para trocar", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                            TacticalPitchBoard(
                                state = (pendingMatchState ?: state).copy(startingLineup = liveLineup),
                                kitPath = currentDatabaseClub?.kitPath.orEmpty(),
                                onPlayerClick = { selectedPlayer = it },
                                onSlotTap = { index, player ->
                                    if (selectedTacticalSlot < 0) selectedTacticalSlot = index
                                    else if (selectedTacticalSlot == index) { selectedTacticalSlot = -1; selectedPlayer = player }
                                    else applyTacticalSwap(selectedTacticalSlot, index)
                                },
                                onSwapSlots = { from, to -> applyTacticalSwap(from, to) },
                                selectedSlot = selectedTacticalSlot
                            )
                            Button(onClick = {
                                tacticalPause = false
                                matchRunning = true
                                notice = "Plano tático confirmado. A partida foi retomada."
                            }, modifier = Modifier.fillMaxWidth().height(36.dp)) { Text("CONFIRMAR E RETOMAR", fontSize = 10.sp) }
                        } }
                        item { CardBlock {
                            Text("ACONTECIMENTOS RECENTES", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            val recentEvents = liveMatch?.events.orEmpty().takeLast(4)
                            Text(
                                when {
                                    recentEvents.isNotEmpty() -> recentEvents.joinToString("\n") { it.description }
                                    liveMatch == null -> "Nenhuma partida em andamento."
                                    liveMatch?.finished == true -> "Partida encerrada."
                                    else -> "A partida ainda não registrou lances relevantes."
                                },
                                color = Color.White, fontSize = 10.sp, lineHeight = 14.sp
                            )
                            if (liveMatch?.finished == true && pendingMatchState != null) {
                                TextButton(onClick = { navigateTo("Pós-jogo") }) { Text("ABRIR RELATÓRIO", fontSize = 10.sp) }
                            }
                        } }
                    }
                    "Pós-jogo" -> {
                        item { MatchReportPanel(pendingMatchState?.lastMatchReport ?: state.lastMatchReport) }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { navigationHistory = listOf("Início"); tab = "Início" }, modifier = Modifier.weight(1f)) { Text("PAINEL", fontSize = 10.sp) }
                                OutlinedButton(onClick = { navigateTo("Liga") }, modifier = Modifier.weight(1f)) { Text("CLASSIFICAÇÃO", fontSize = 10.sp) }
                            }
                        }
                    }
                    "Calendário" -> {
                        item { CardBlock {
                            Text("AGENDA • TEMPORADA ${state.seasonYear}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                            Text("Rodada atual: ${state.seasonWeek}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Partidas concluídas: ${state.careerFixtures.count { it.played }} de ${state.careerFixtures.size}", color = Color.White)
                            Text(
                                state.careerCompetitionName.ifBlank {
                                    if (state.careerDivision.startsWith("GLOBAL-")) "Liga nacional simulada • ${state.careerDivision.removePrefix("GLOBAL-")}"
                                    else "Divisão atual: Série ${state.careerDivision}"
                                },
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold
                            )
                            if (CareerSeasonEngine.isSeasonComplete(state)) {
                                Button(onClick = {
                                    val result = CareerSeasonEngine.finishSeason(state)
                                    state = result.first
                                    notice = result.second
                                    navigationHistory = listOf("Início")
                                    tab = "Início"
                                }, enabled = state.activeMatch == null, modifier = Modifier.fillMaxWidth().height(38.dp)) { Text("ENCERRAR TEMPORADA E INICIAR A PRÓXIMA", fontSize = 10.sp) }
                            } else {
                                Text(
                                    if (state.careerDivision.startsWith("GLOBAL-")) "Para encerrar a temporada, conclua todas as partidas da liga nacional simulada."
                                    else "Para encerrar a temporada, conclua a liga e todas as partidas da sua equipe na copa.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
                                )
                            }
                        } }
                        items(state.careerFixtures.sortedWith(compareBy<CareerFixture> { it.matchDay }.thenBy { it.competitionId })) { fixture ->
                            CardBlock {
                                val fixtureCompetitionName = if (state.careerDivision.startsWith("GLOBAL-") && fixture.competitionId == "league")
                                    "Liga nacional simulada" else CareerSeasonEngine.rules[fixture.competitionId]?.name ?: fixture.competitionId
                                Text("$fixtureCompetitionName • ${fixture.round}ª rodada/fase", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("Rodada ${fixture.matchDay} • ${fixture.home}  ${fixture.homeGoals?.toString() ?: "—"} x ${fixture.awayGoals?.toString() ?: "—"}  ${fixture.away}", color = Color.White, fontSize = 12.sp)
                                if (!fixture.played && (fixture.home == state.clubName || fixture.away == state.clubName)) Text("Próximo compromisso do seu clube", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                            }
                        }
                    }
                    "Escalação" -> {
                        item { CardBlock {
                            Text("ESCALAÇÃO DO JOGO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Escolha quem começa. Atletas lesionados, suspensos ou com condição abaixo de 40 não podem iniciar; vagas restantes são completadas automaticamente.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("Titulares escolhidos: ${state.startingLineup.size.coerceAtMost(11)}/11", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("FORMAÇÃO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("4-3-3", "4-4-2", "4-2-3-1", "3-5-2", "5-3-2").forEach { shape ->
                                    FilterChip(
                                        selected = state.formation == shape,
                                        enabled = state.activeMatch == null,
                                        onClick = { state = state.copy(formation = shape) },
                                        label = { Text(shape, fontSize = 10.sp) }
                                    )
                                }
                            }
                            Text("ADERÊNCIA À FORMAÇÃO: ${ReactiveMatchEngine.formationFitScore(state)}%", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text("Selecione os jogadores abaixo. Toque em um atleta no campo para abrir seu perfil.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            if (selectedTacticalSlot >= 0) Text("POSIÇÃO ${selectedTacticalSlot + 1} SELECIONADA • toque em outro titular ou escolha um atleta abaixo", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                            TacticalPitchBoard(
                                state = state,
                                kitPath = currentDatabaseClub?.kitPath.orEmpty(),
                                onPlayerClick = { selectedPlayer = it },
                                onSlotTap = { index, player ->
                                    if (selectedTacticalSlot < 0) {
                                        selectedTacticalSlot = index
                                        notice = "Posição selecionada: ${player.position}. Toque em outro atleta para trocar ou escolha alguém da lista."
                                    } else if (selectedTacticalSlot == index) {
                                        selectedTacticalSlot = -1
                                        selectedPlayer = player
                                    } else applyTacticalSwap(selectedTacticalSlot, index)
                                },
                                onSwapSlots = { from, to -> applyTacticalSwap(from, to) },
                                selectedSlot = selectedTacticalSlot
                            )
                            Text("FILTRAR ATLETAS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("TODOS", "GOL", "DEF", "MEI", "ATA").forEach { filter ->
                                    FilterChip(selected = squadPositionFilter == filter, onClick = { squadPositionFilter = filter },
                                        label = { Text(filter, fontSize = 10.sp) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    val best = LineupOptimizer.bestStartingEleven(state)
                                    val result = state.setStartingLineup(best); state = result.first; notice = "Escalação automática definida."
                                }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("ESCALAR MELHORES", fontSize = 9.sp) }
                                OutlinedButton(onClick = { state = state.copy(startingLineup = emptyList()); selectedTacticalSlot = -1; notice = "Seleção manual limpa; escalação automática será usada." }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("LIMPAR", fontSize = 9.sp) }
                            }
                        } }
                        items(state.players.filter { player ->
                            squadPositionFilter == "TODOS" || when (squadPositionFilter) {
                                "GOL" -> positionGroup(player.position) == PlayerPositionClassifier.GOALKEEPER
                                "DEF" -> positionGroup(player.position) == PlayerPositionClassifier.DEFENDER
                                "MEI" -> positionGroup(player.position) == PlayerPositionClassifier.MIDFIELDER
                                "ATA" -> positionGroup(player.position) == PlayerPositionClassifier.ATTACKER
                                else -> true
                            }
                        }) { player ->
                            val chosen = player.name in state.startingLineup
                            val unavailable = player.fitness < 40 || player.injuryDays > 0 || player.suspensionMatches > 0
                            CardBlock {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text("${player.position} • OVR ${player.rating} • Condição ${player.fitness}%", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                        if (player.injuryDays > 0) Text("Lesionado: ${player.injuryDays} dias", color = Color(0xFFFFA58D), fontSize = 10.sp)
                                        else if (player.suspensionMatches > 0) Text("Suspenso: ${player.suspensionMatches} partida(s)", color = Color(0xFFFFA58D), fontSize = 10.sp)
                                        else if (player.fitness < 40) Text("Condição física insuficiente", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                                    }
                                    OutlinedButton(enabled = !unavailable && (chosen || state.startingLineup.size < 11 || selectedTacticalSlot in state.startingLineup.indices), onClick = {
                                        if (selectedTacticalSlot in state.startingLineup.indices) {
                                            applyTacticalReplacement(selectedTacticalSlot, player.name)
                                        } else {
                                            val next = if (chosen) state.startingLineup - player.name else state.startingLineup + player.name
                                            val result = state.setStartingLineup(next); state = result.first; notice = result.second
                                        }
                                    }) { Text(if (selectedTacticalSlot in state.startingLineup.indices) "SUBSTITUIR POSIÇÃO" else if (chosen) "TITULAR" else "ESCALAR") }
                                }
                            }
                        }
                    }
                    "Elenco" -> {
                        val visibleSquad = state.players.filter { player ->
                            squadPositionFilter == "TODOS" || when (squadPositionFilter) {
                                "DEF" -> player.position in listOf("LD", "ZAG", "LE")
                                "MEI" -> player.position in listOf("VOL", "MC", "MEI")
                                "ATA" -> player.position in listOf("PE", "PD", "ATA")
                                else -> player.position == squadPositionFilter
                            }
                        }.let { list ->
                            when (squadSort) {
                                "CONDIÇÃO" -> list.sortedByDescending { it.fitness }
                                "IDADE" -> list.sortedBy { it.age }
                                "POTENCIAL" -> list.sortedByDescending { it.potential }
                                else -> list.sortedByDescending { it.rating }
                            }
                        }
                        item { Text("MEU TIME", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp) }
                        item { Text("Elenco e atributos disponíveis para gestão da temporada.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                        item { CardBlock {
                            Text("FILTRAR POR POSIÇÃO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("TODOS", "GOL", "DEF", "VOL", "MC", "MEI", "ATA").forEach { filter ->
                                    FilterChip(selected = squadPositionFilter == filter, onClick = { squadPositionFilter = filter }, label = { Text(filter) })
                                }
                            }
                            Text("ORDENAR POR", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("OVR", "POTENCIAL", "CONDIÇÃO", "IDADE").forEach { sort ->
                                    FilterChip(selected = squadSort == sort, onClick = { squadSort = sort }, label = { Text(sort) })
                                }
                            }
                            Text("${visibleSquad.size} de ${state.players.size} atletas • ${state.players.count { it.injuryDays > 0 }} lesionado(s) • ${state.players.count { it.suspensionMatches > 0 }} suspenso(s)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        } }
                        items(visibleSquad) { PlayerCard(it) { selectedPlayer = it } }
                        item { SectionHeading("CONTRATOS E SALÁRIOS", "Renove atletas e acompanhe o compromisso mensal") }
                        items(visibleSquad) { player ->
                            CardBlock {
                                Text(player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Salário: ${money(player.monthlyWage)}/mês • Contrato: ${player.contractMonths} meses", color = if (player.contractMonths <= 6) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Button(onClick = {
                                    val result = state.renewPlayerContract(player.name, (player.monthlyWage * 1.10).toLong(), 24)
                                    state = result.first; notice = result.second
                                }, enabled = player.contractMonths > 0) { Text("OFERECER RENOVAÇÃO (+10%)") }
                            }
                        }
                    }
                    "Rankings" -> {
                        val scorers = state.players.sortedWith(compareByDescending<Player> { it.goals }.thenByDescending { it.assists }).take(10)
                        val playmakers = state.players.sortedWith(compareByDescending<Player> { it.assists }.thenByDescending { it.goals }).take(10)
                        val rated = state.players.filter { it.appearances >= 1 }.sortedByDescending { it.averageMatchRating }.take(10)
                        item { CardBlock {
                            Text("RANKINGS DO ELENCO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Classificações internas da carreira atual, atualizadas após cada partida.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        } }
                        item { SectionHeading("ARTILHEIROS", "Gols marcados em partidas concluídas") }
                        items(scorers) { player -> RankingPlayerRow(player, "${player.goals} gols") { selectedPlayer = player } }
                        item { SectionHeading("GARÇONS", "Assistências registradas") }
                        items(playmakers) { player -> RankingPlayerRow(player, "${player.assists} assist.") { selectedPlayer = player } }
                        item { SectionHeading("MELHOR MÉDIA", "Mínimo de uma partida disputada") }
                        if (rated.isEmpty()) item { Text("Ainda não há notas registradas.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(rated) { player -> RankingPlayerRow(player, "${"%.1f".format(java.util.Locale.US, player.averageMatchRating)} média") { selectedPlayer = player } }
                    }
                    "Base" -> {
                        item { CardBlock {
                            Text("FÁBRICA DE TALENTOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Prospectar custa R$ 75 mil. Limite de 8 jovens. A evolução acontece automaticamente a cada semana e é influenciada pelo nível da academia e pelo plano de treino.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text("ATLETAS NA BASE: ${state.youth.size}/8", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Button(onClick = {
                                val result = state.createYouth()
                                state = result.first
                                notice = result.second
                            }, enabled = state.youth.size < 8 && state.cash >= 75_000L && state.activeMatch == null, modifier = Modifier.height(36.dp)) { Text("OBSERVAR NOVO JOVEM • R$ 75 MIL", fontSize = 10.sp) }
                        } }
                        items(state.youth) { PlayerCard(it, isYouth = true) { selectedPlayer = it } }
                    }
                    "Mercado" -> {
                        item {
                            CardBlock {
                                Text("MERCADO DA BOLA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                Text("Compare custo inicial, salário e compromisso mensal antes de fechar negócio.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("COMPRAR", "OBSERVAR", "LIVRES", "EMPRÉSTIMOS", "VENDAS").forEach { section ->
                                        FilterChip(
                                            selected = marketSection == section,
                                            onClick = { marketSection = section },
                                            label = { Text(section, fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                        }
                        if (marketSection == "COMPRAR") {
                            items(state.availableListings()) { listing ->
                                CardBlock {
                                    Text(listing.player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("${listing.player.position} • ${listing.player.age} anos • OVR ${listing.player.rating} • potencial ${listing.player.potential}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Clube: ${listing.sellingClub} • Pedido: ${money(listing.askingPrice)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    var value by remember(listing.id) { mutableStateOf(listing.askingPrice.toString()) }
                                    OutlinedTextField(
                                        value = value,
                                        onValueChange = { newValue -> if (newValue.all { it.isDigit() }) value = newValue },
                                        label = { Text("Proposta em R$") }
                                    )
                                    Button(onClick = {
                                        val result = state.makeOffer(listing.id, value.toLongOrNull() ?: 0L)
                                        state = result.first
                                        notice = result.second
                                    }) { Text("ENVIAR PROPOSTA") }
                                }
                            }
                            item { Text("Histórico de negociações", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            items(state.transferHistory) { transfer ->
                                Text("${transfer.playerName} • ${transfer.status} • ${money(transfer.offeredFee)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (marketSection == "OBSERVAR") {
                            item {
                                CardBlock {
                                    Text("OBSERVAÇÃO DE ADVERSÁRIOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text("Consulte os elencos dos clubes rivais. Contratos curtos, idade, força e orçamento influenciam a negociação.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                            items(state.rivalClubs) { rival ->
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(rival.name, color = Color.White, fontWeight = FontWeight.Bold)
                                            Text("Força ${rival.strength} • Caixa ${money(rival.cash)} • ${rival.style}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        }
                                        TextButton(onClick = { scoutingClubName = if (scoutingClubName == rival.name) "" else rival.name }) {
                                            Text(if (scoutingClubName == rival.name) "FECHAR" else "OBSERVAR")
                                        }
                                    }
                                    if (scoutingClubName == rival.name) {
                                        RivalClubAI.roster(rival).forEach { scouted ->
                                            var offerText by remember(rival.name, scouted.name) { mutableStateOf((scouted.marketValue * 118 / 100).toString()) }
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(scouted.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    Text("${scouted.position} • ${scouted.age} anos • OVR ${scouted.rating} • contrato ${scouted.contractMonths}m", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
                                                    OutlinedTextField(value = offerText, onValueChange = { v -> if (v.all { it.isDigit() }) offerText = v },
                                                        label = { Text("Sua proposta (R$)", fontSize = 9.sp) }, modifier = Modifier.height(54.dp), singleLine = true)
                                                }
                                                TextButton(enabled = state.activeMatch == null, onClick = {
                                                    val result = TransferMarketEngine.makeScoutingOffer(state, rival.name, scouted, offerText.toLongOrNull() ?: 0L)
                                                    state = result.first
                                                    notice = result.second
                                                }) { Text("OFERTAR") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (marketSection == "LIVRES") {
                            item {
                                CardBlock {
                                    Text("AGENTES LIVRES", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text("Contratações sem taxa de transferência. O clube assume salário, luvas e compromisso contratual.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }
                            items(state.availableFreeAgents()) { freeAgent ->
                                CardBlock {
                                    Text(freeAgent.name, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("${freeAgent.position} • ${freeAgent.age} anos • OVR ${freeAgent.rating} • ${money(freeAgent.monthlyWage)}/mês", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(onClick = {
                                        val result = state.signFreeAgent(freeAgent.name)
                                        state = result.first
                                        notice = result.second
                                    }) { Text("CONTRATAR") }
                                }
                            }
                        }
                        if (marketSection == "EMPRÉSTIMOS") {
                            item {
                                CardBlock {
                                    Text("EMPRÉSTIMOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text("Taxa mensal estimada em 35% do salário, prazo de 12 meses e opção de compra.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }
                            items(state.availableListings()) { loanListing ->
                                CardBlock {
                                    Text(loanListing.player.name, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Origem: ${loanListing.sellingClub} • Taxa mensal: ${money((loanListing.player.monthlyWage * 0.35).toLong().coerceAtLeast(5_000L))}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(onClick = {
                                        val result = state.takePlayerOnLoan(loanListing.player.name)
                                        state = result.first
                                        notice = result.second
                                    }) { Text("SOLICITAR EMPRÉSTIMO") }
                                }
                            }
                            item { CardBlock {
                                Text("EMPRESTAR JOGADORES DO SEU ELENCO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text("Escolha atleta, destino, duração e compensação mensal. O jogador ficará indisponível até retornar.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            } }
                            items(state.players.sortedByDescending { it.rating }) { squadPlayer ->
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(squadPlayer.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${squadPlayer.position} • ${squadPlayer.age} anos • OVR ${squadPlayer.rating} • salário ${money(squadPlayer.monthlyWage)}/mês", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        }
                                        TextButton(enabled = state.players.size > 11, onClick = {
                                            loanCandidate = squadPlayer; loanDestination = ""; loanMonths = 6
                                            loanMonthlyFee = (squadPlayer.monthlyWage * 0.5).toLong().coerceAtLeast(1L).toString()
                                        }) { Text("EMPRESTAR") }
                                    }
                                }
                            }
                            if (state.loanedPlayers.isNotEmpty()) { item { CardBlock {
                                Text("EMPRÉSTIMOS ATIVOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                state.loanedPlayers.forEach { loan ->
                                    Text("${loan.player.name} • ${if (loan.isOutgoing) "Destino" else "Origem"}: ${loan.parentClub} • ${loan.monthsRemaining} meses • ${money(loan.monthlyLoanFee)}/mês", color = Color.White, fontSize = 11.sp)
                                }
                            } } }
                        }
                        if (marketSection == "VENDAS") {
                            item {
                                CardBlock {
                                    Text("PROPOSTAS RECEBIDAS PELO ELENCO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text("Outros clubes podem tentar contratar seus jogadores. Avalie o valor esportivo e financeiro antes de aceitar.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                    Text("Propostas de outros clubes surgem automaticamente durante a progressão do calendário. Você decide se aceita ou recusa.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                }
                            }
                            items(state.incomingBids) { bid ->
                                CardBlock {
                                    Text(bid.playerName, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text("Interessado: ${bid.buyingClub} • Oferta: ${money(bid.fee)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val index = state.incomingBids.indexOf(bid)
                                            val result = TransferMarketEngine.resolveBid(state, index, true)
                                            state = result.first
                                            notice = result.second
                                        }) { Text("ACEITAR") }
                                        OutlinedButton(onClick = {
                                            val index = state.incomingBids.indexOf(bid)
                                            val result = TransferMarketEngine.resolveBid(state, index, false)
                                            state = result.first
                                            notice = result.second
                                        }) { Text("RECUSAR") }
                                    }
                                }
                            }
                        }
                    }
                    "Clube" -> {
                        item { CardBlock {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ClubCrest(state.clubName, 62, currentDatabaseClub?.crestPath.orEmpty())
                                Column {
                                    Text(state.clubName, color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                    Text("Temporada ${state.seasonYear}", color = MaterialTheme.colorScheme.primary)
                                    Text("Identidade, estádio e relação com a torcida", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                            Text("ESTÁDIO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(if (state.stadiumCapacity > 0) "${state.stadiumCapacity} lugares • Ingresso médio ${money(state.averageTicketPrice)}" else "Capacidade oficial ainda não vinculada • Ingresso estimado ${money(state.averageTicketPrice)}", color = Color.White)
                            Text("Preço do ingresso: ${money(state.averageTicketPrice)} • estimativa de jogo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Slider(value = state.averageTicketPrice.toFloat(), onValueChange = { state = state.copy(averageTicketPrice = it.toLong().coerceIn(20L, 200L)) }, valueRange = 20f..200f)
                            Text("Aumentar o preço pode elevar a receita por torcedor e reduzir a procura.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Button(enabled = state.stadiumCapacity > 0 && state.cash >= 3_500_000L, onClick = { state = state.copy(cash = state.cash - 3_500_000L, stadiumCapacity = state.stadiumCapacity + 2_500, totalExpenses = state.totalExpenses + 3_500_000L); notice = "Obras do estádio concluídas: +2.500 lugares." }, modifier = Modifier.fillMaxWidth()) { Text(if (state.stadiumCapacity > 0) "AMPLIAR ESTÁDIO • R$ 3,5 MI" else "CAPACIDADE OFICIAL PENDENTE") }
                            Text("ESTRUTURA DO CLUBE", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("Invista na evolução do elenco, na formação de jovens, na recuperação física e no gramado.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            listOf(
                                Triple("training", "Centro de treinamento", state.trainingCenterLevel),
                                Triple("academy", "Categorias de base", state.academyLevel),
                                Triple("medical", "Departamento médico", state.medicalCenterLevel),
                                Triple("pitch", "Gramado e instalações", state.pitchQualityLevel)
                            ).forEach { (id, title, level) ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Nível $level/5", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        Text(when (id) {
                                            "training" -> "Aumenta a evolução semanal dos jogadores."
                                            "academy" -> "Melhora o desenvolvimento dos jovens."
                                            "medical" -> "Reduz o risco de lesões nas partidas."
                                            else -> "Melhora o desempenho em casa e reduz lesões."
                                        }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                    Button(enabled = level < 5 && state.activeMatch == null, onClick = {
                                        val result = state.upgradeFacility(id); state = result.first; notice = result.second
                                    }) { Text(if (level >= 5) "MÁXIMO" else "MELHORAR") }
                                }
                                LinearProgressIndicator(progress = { level / 5f }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                            }
                        } }
                        item { CardBlock {
                            Text("TORCIDA E DIRETORIA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Diretoria ${state.boardConfidence}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Torcida ${state.supporterMood}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.supporterMood / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Imprensa ${state.mediaReputation}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.mediaReputation / 100f }, modifier = Modifier.fillMaxWidth())
                        } }
                    }
                    "Finanças" -> {
                        item { CardBlock {
                            Text("FINANÇAS DO CLUBE", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            DashboardMetric("CAIXA DISPONÍVEL", money(state.cash), Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column { Text("RECEITAS ACUMULADAS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp); Text(money(state.totalRevenue), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                                Column { Text("DESPESAS ACUMULADAS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp); Text(money(state.totalExpenses), color = Color(0xFFFFA58D), fontWeight = FontWeight.Bold) }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("Folha salarial mensal: ${money(state.monthlyWageBill)}", color = Color.White)
                            Text("Salário do treinador: ${money(state.managerSalary)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text("Compromisso mensal estimado: ${money(state.monthlyWageBill + state.managerSalary)}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                            Text("Receita e despesas são atualizadas após partidas e decisões de gestão.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        } }
                    }
                    "Técnico" -> {
                        item { CardBlock {
                            Text("PLANO SEMANAL DE TREINO", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Centro de treinamento nível ${state.trainingCenterLevel}. O foco orienta o desenvolvimento; a intensidade equilibra evolução e recuperação.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("FOCO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Equilibrado", "Técnico", "Físico").forEach { focus ->
                                    FilterChip(selected = state.trainingFocus == focus, enabled = state.activeMatch == null, onClick = { state = state.copy(trainingFocus = focus) }, label = { Text(focus, fontSize = 10.sp) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Juventude", "Recuperação").forEach { focus ->
                                    FilterChip(selected = state.trainingFocus == focus, onClick = { state = state.copy(trainingFocus = focus) }, label = { Text(focus, fontSize = 10.sp) })
                                }
                            }
                            Text("INTENSIDADE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Leve", "Normal", "Intenso").forEach { intensity ->
                                    FilterChip(selected = state.trainingIntensity == intensity, enabled = state.activeMatch == null, onClick = { state = state.copy(trainingIntensity = intensity) }, label = { Text(intensity, fontSize = 10.sp) })
                                }
                            }
                            Text("O treino é aplicado automaticamente ao avançar cada semana. Intensidade intensa aumenta a carga; recuperação prioriza condição física.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        } }
                        item { CardBlock {
                            Text("COMISSÃO TÉCNICA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("Você: ${state.managerName}", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Reputação: ${state.managerReputation}/100 • Salário: ${money(state.managerSalary)}/mês • Contrato: ${state.managerContractMonths} meses", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Confiança da diretoria: ${state.boardConfidence}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.managerDismissed) {
                                Text("Você está sem clube. Sua carreira continua.", color = Color.White)
                                Button(onClick = { state = ManagerCareerEngine.approachJobMarket(state); notice = "Mercado de treinadores consultado." }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("BUSCAR NOVO CLUBE", fontSize = 9.sp) }
                            } else {
                                Button(onClick = { state = ManagerCareerEngine.generateOffers(state); notice = if (state.managerOffers.isEmpty()) "Nenhuma proposta chegou desta vez." else "Você recebeu proposta(s) de trabalho." }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("CONSULTAR MERCADO DE TREINADORES", fontSize = 9.sp) }
                                OutlinedButton(onClick = { val r = ManagerCareerEngine.boardReview(state); state = r.first; notice = r.second }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("REUNIÃO COM A DIRETORIA", fontSize = 9.sp) }
                                if (state.managerContractMonths <= 3) {
                                    OutlinedButton(onClick = {
                                        val r = ManagerCareerEngine.renewContract(state)
                                        state = r.first
                                        notice = r.second
                                    }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("NEGOCIAR RENOVAÇÃO", fontSize = 9.sp) }
                                }
                            }
                        } }
                        items(state.managerOffers) { job ->
                            CardBlock {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClubCrest(job.club, 42, footballDatabase?.teams?.firstOrNull { canonicalClubKey(it.name) == canonicalClubKey(job.club) }?.crestPath.orEmpty())
                                    Text(job.club, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Text("Força do clube: ${job.clubStrength} • Salário: ${money(job.monthlySalary)}/mês • Contrato: ${job.contractMonths} meses", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Objetivo: ${job.objective}", color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { val index = state.managerOffers.indexOf(job); val r = ManagerCareerEngine.acceptOffer(state,index); state = r.first; notice = r.second }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("ACEITAR", fontSize = 9.sp) }
                                    OutlinedButton(onClick = { val index = state.managerOffers.indexOf(job); val r = ManagerCareerEngine.rejectOffer(state,index); state = r.first; notice = r.second }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("RECUSAR", fontSize = 9.sp) }
                                }
                            }
                        }
                        item { CardBlock {
                            Text("MENSAGENS DA CARREIRA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.managerInbox.isEmpty()) Text("Nenhuma mensagem nova.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.managerInbox.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Tática" -> {
                        item { CardBlock {
                            Text("PLANO DE JOGO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 18.sp)
                            Text("As escolhas abaixo alteram a simulação: produção ofensiva, proteção defensiva, faltas e desgaste físico.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Formação: ${state.formation}", color = Color.White, fontWeight = FontWeight.Bold)
                            if (selectedTacticalSlot >= 0) Text("POSIÇÃO ${selectedTacticalSlot + 1} SELECIONADA • toque em outro atleta para trocar", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                            TacticalPitchBoard(
                                state = state,
                                kitPath = currentDatabaseClub?.kitPath.orEmpty(),
                                onPlayerClick = { selectedPlayer = it },
                                onSlotTap = { index, player ->
                                    if (selectedTacticalSlot < 0) selectedTacticalSlot = index
                                    else if (selectedTacticalSlot == index) { selectedTacticalSlot = -1; selectedPlayer = player }
                                    else applyTacticalSwap(selectedTacticalSlot, index)
                                },
                                onSwapSlots = { from, to -> applyTacticalSwap(from, to) },
                                selectedSlot = selectedTacticalSlot
                            )
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("4-3-3","4-4-2","4-2-3-1","3-5-2","5-3-2").forEach { shape ->
                                    FilterChip(selected = state.formation == shape, onClick = { state = state.copy(formation = shape) },
                                        label = { Text(shape, fontSize = 10.sp) })
                                }
                            }
                            Text("Abordagem: ${state.tacticalApproach}", color = Color.White, fontWeight = FontWeight.Bold)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("Equilibrada","Ofensiva","Defensiva","Contra-ataque").forEach { style ->
                                    FilterChip(selected = state.tacticalApproach == style, onClick = { state = state.copy(tacticalApproach = style) },
                                        label = { Text(style, fontSize = 10.sp) })
                                }
                            }
                            Text("Intensidade de pressão: ${state.pressingIntensity}/100", color = Color.White, fontWeight = FontWeight.Bold)
                            Slider(value = state.pressingIntensity.toFloat(), onValueChange = { state = state.copy(pressingIntensity = it.toInt().coerceIn(0,100)) }, valueRange = 0f..100f)
                            Text("Pressão alta aumenta a intensidade defensiva, mas acelera o desgaste físico.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } }
                    }
                    "Liga" -> {
                        item { CardBlock {
                            Text("CAMPEONATOS", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            val globalCareer = state.careerDivision.startsWith("GLOBAL-")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (if (globalCareer) listOf("league" to "LIGA NACIONAL") else
                                    listOf("league" to "LIGA", "cup" to "COPA") +
                                        if (state.careerFixtures.any { it.competitionId == BrazilCupCareerEngine.competitionId })
                                            listOf(BrazilCupCareerEngine.competitionId to "COPA BR") else emptyList()
                                ).forEach { (id, label) ->
                                    Button(onClick = { state = state.copy(activeCompetitionId = id) }, colors = ButtonDefaults.buttonColors(containerColor = if (state.activeCompetitionId == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, contentColor = if (state.activeCompetitionId == id) MaterialTheme.colorScheme.background else Color.White)) { Text(label) }
                                }
                            }
                            val nextClubFixture = CareerSeasonEngine.nextClubFixture(state)
                            if (nextClubFixture != null && nextClubFixture.competitionId != state.activeCompetitionId) {
                                Text("Sua próxima partida é da ${CareerSeasonEngine.rules[nextClubFixture.competitionId]?.name ?: nextClubFixture.competitionId}. Selecione essa competição para continuar.", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
                            }
                            val importedTeamCount = state.careerLeagueTeams.size.takeIf { it > 0 }
                                ?: state.careerFixtures.filter { it.competitionId == "league" }
                                    .flatMap { listOf(it.home, it.away) }.distinct().size
                            val rules = if (globalCareer) CompetitionRules(
                                name = state.careerCompetitionName.ifBlank { "Liga nacional simulada • ${state.careerDivision.removePrefix("GLOBAL-")}" },
                                format = "${if (state.careerCompetitionName.contains("formato avançado simplificado", true)) "Tabela corrida simplificada" else if (state.careerLeagueTwoRounds) "Turno e returno" else "Turno único"} • $importedTeamCount clubes",
                                promotionPlaces = state.careerPromotionPlaces,
                                relegationPlaces = state.careerRelegationPlaces,
                                rulesSummary = when {
                                    state.careerCompetitionName.contains("formato avançado simplificado", true) ->
                                        "A liga e a divisão existem na base comunitária v27, mas o formato de grupos/playoffs ainda não está totalmente modelado. Nesta versão, o calendário usa uma tabela corrida simplificada; não tratamos esta classificação como reprodução oficial. Resultados e ratings são simulados."
                                    state.careerCompetitionConfigured ->
                                        "País, divisão, tamanho, formato básico e vagas previstas de acesso/rebaixamento foram lidos da liga cadastrada na base comunitária v27. A competição e os resultados são simulados; o motor ainda não executa a movimentação automática entre divisões globais. Força, orçamento e ratings são estimativas."
                                    else ->
                                        "Não há regulamento nacional configurado para esta divisão na base. A carreira usa uma liga simulada com clubes do mesmo país e nível, sem apresentar participantes, acesso ou rebaixamento como oficiais."
                                }
                            ) else CareerSeasonEngine.rules[state.activeCompetitionId]?.let { baseRules ->
                                if (state.activeCompetitionId == "league") baseRules.copy(
                                    promotionPlaces = state.careerPromotionPlaces,
                                    relegationPlaces = state.careerRelegationPlaces
                                ) else baseRules
                            }
                            Text(rules?.name ?: "Competição", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(rules?.format ?: "", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                            if ((rules?.promotionPlaces ?: 0) > 0 || (rules?.relegationPlaces ?: 0) > 0) {
                                Text("Vagas previstas • acesso: ${rules?.promotionPlaces ?: 0} • rebaixamento: ${rules?.relegationPlaces ?: 0}",
                                    color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                            }
                            Text(rules?.rulesSummary ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
                            Text("Critérios: ${rules?.tieBreakers?.joinToString(" → ") ?: "—"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            Text("${state.careerCompetitionName.ifBlank { if (globalCareer) "LIGA NACIONAL SIMULADA" else "CAMPEONATO BRASILEIRO • SÉRIE ${state.careerDivision}" }} • temporada ${state.seasonYear}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        } }
                        if (!state.careerDivision.startsWith("GLOBAL-")) {
                        item { Text("CATÁLOGO BRASILEIRO 2027", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 14.sp) }
                        items(Brazil2027Data.competitions) { competition ->
                            CardBlock {
                                Text(competition.name, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("${competition.format} • ${if (competition.teams > 0) "${competition.teams} clubes" else "participantes a confirmar"}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                Text(competition.status, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text(competition.notes, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
                                Text("Fonte: ${competition.source}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            }
                        }
                        item { CardBlock {
                            Text("COPA DO BRASIL 2027 • 128 CLASSIFICADOS", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black)
                            Text(CopaDoBrasil2027.sourceStatus, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            Text("Entrada por fase conforme lista publicada pela CBF.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        } }
                        items(CopaDoBrasil2027.entries) { entry ->
                            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium).padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.club, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text(entry.state, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                }
                                Text("ENTRADA • ${entry.entryPhase}ª FASE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }
                        }
                        if (state.activeCompetitionId == "league") {
                            val table = CareerSeasonEngine.table(state, "league")
                            item { Text("TABELA • LIGA NACIONAL", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            item { Text("POS  CLUBE                         J   V   E   D   SG   PTS", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp) }
                            items(table) { row ->
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${table.indexOf(row) + 1}.", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, modifier = Modifier.width(24.dp))
                                        Text(row.team, color = Color.White, modifier = Modifier.weight(1f), fontSize = 11.sp)
                                        Text("${row.played}  ${row.wins}  ${row.draws}  ${row.losses}  ${row.goalDifference}  ${row.points}", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                                    }
                                }
                            }
                        } else {
                            item { Text("CHAVEAMENTO DA COPA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            items(state.careerFixtures.filter { it.competitionId == state.activeCompetitionId }) { fixture ->
                                Text("${fixture.round}ª fase • ${fixture.home} ${fixture.homeGoals?.toString() ?: "—"} x ${fixture.awayGoals?.toString() ?: "—"} ${fixture.away}" + (fixture.winnerOnPenalties?.let { " • Pênaltis: $it" } ?: ""), color = Color.White, fontSize = 12.sp)
                            }
                        }
                        item { Text("CALENDÁRIO E RESULTADOS DA CARREIRA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                        items(state.careerFixtures.filter { it.competitionId == state.activeCompetitionId }.sortedBy { it.matchDay }) { fixture ->
                            Text("Rodada ${fixture.matchDay} • ${fixture.home} ${fixture.homeGoals?.toString() ?: "—"} x ${fixture.awayGoals?.toString() ?: "—"} ${fixture.away}" + (fixture.winnerOnPenalties?.let { " • Pênaltis: $it" } ?: ""), color = Color.White, fontSize = 11.sp)
                        }
                        item { CardBlock {
                            Text("COMPETIÇÕES E CLASSIFICAÇÃO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Calendários e resultados importados são dados públicos; os resultados da carreira permanecem separados.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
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
                            item { Text("CLASSIFICAÇÃO • $selectedCompetition", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Clube", color = MaterialTheme.colorScheme.onSurfaceVariant); Text("J  V  E  D  SG  P", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } }
                            items(table) { row -> CardBlock {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(row.team, color = Color.White, modifier = Modifier.weight(1f))
                                    Text("${row.played}  ${row.wins}  ${row.draws}  ${row.losses}  ${row.goalDifference}  ${row.points}", color = MaterialTheme.colorScheme.primary)
                                }
                            } }
                            val matches = state.importedFixtures.filter { it.competition == selectedCompetition }.take(40)
                            item { Text("JOGOS E RESULTADOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
                            items(matches) { match ->
                                Text("${match.date} • ${match.home} ${match.homeGoals?.toString() ?: "—"} x ${match.awayGoals?.toString() ?: "—"} ${match.away}", color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    "IA" -> {
                        val advice = FootballManagerAI.recommend(state)
                        item { CardBlock {
                            Text("CENTRAL DE INTELIGÊNCIA OFFLINE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Motor local de decisão: avalia força do elenco, setores, moral e condição física. Não usa internet, API ou assinatura.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(advice.headline, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Pressão sugerida: ${advice.pressing}/100", color = MaterialTheme.colorScheme.primary)
                            advice.reasons.forEach { reason -> Text("• $reason", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                            Button(onClick = {
                                state = state.copy(formation = advice.formation, tacticalApproach = advice.approach, pressingIntensity = advice.pressing)
                                notice = "Plano da IA aplicado: ${advice.formation}, ${advice.approach}."
                            }) { Text("APLICAR PLANO DA IA") }
                        } }
                        item { CardBlock {
                            Text("AVALIAÇÃO DE MERCADO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            state.availableListings().forEach { listing ->
                                val score = FootballManagerAI.evaluateTransfer(state, listing.player, listing.askingPrice)
                                Text("${listing.player.name}: ${score}/70 • ${if (score >= 48) "Prioridade alta" else if (score >= 30) "Monitorar" else "Baixa prioridade"}", color = Color.White, fontSize = 12.sp)
                            }
                        } }
                    }
                    "Rivais" -> {
                        item { CardBlock {
                            Text("INTELIGÊNCIA DOS CLUBES RIVAIS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Cada adversário possui orçamento, folha salarial, ambição, moral e perfil de gestão. As decisões são calculadas localmente.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("O mercado e as decisões dos clubes rivais avançam automaticamente junto com o calendário da sua carreira.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } }
                        items(state.rivalClubs) { rival ->
                            CardBlock {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ClubCrest(rival.name, 38, footballDatabase?.teams?.firstOrNull { canonicalClubKey(it.name) == canonicalClubKey(rival.name) }?.crestPath.orEmpty())
                                    Column(Modifier.weight(1f)) { Text(rival.name, color = Color.White, fontWeight = FontWeight.Bold); Text("OVR ${rival.strength}", color = MaterialTheme.colorScheme.primary) }
                                }
                                Text("Caixa: ${money(rival.cash)} • Folha/mês: ${money(rival.monthlyWages)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Text("Ambição ${rival.ambition}% • Moral ${rival.morale}% • Perfil: ${rival.style}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                Text(rival.lastDecision, color = Color.White, fontSize = 12.sp)
                                Text(RivalClubAI.strategicSummary(rival), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                        item { CardBlock {
                            Text("NOTÍCIAS DO MERCADO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            state.rivalNews.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Bastidores" -> {
                        item { CardBlock {
                            Text("INTEGRIDADE E FATORES EXTERNOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Indicadores fictícios da carreira. Denúncias podem ser verdadeiras, inconclusivas ou sem sustentação; erros de arbitragem não significam corrupção.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("Integridade institucional: ${state.integrityScore}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.integrityScore / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Pressão externa: ${state.externalPressure}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.externalPressure / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.pendingIntegrityEvent.isBlank()) {
                                Text("Novas ocorrências são avaliadas automaticamente quando o calendário avança.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            } else {
                                Text("OCORRÊNCIA PENDENTE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(state.pendingIntegrityEvent, color = Color.White)
                                Button(onClick = { val r = IntegrityEventEngine.resolve(state, "INVESTIGAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("ABRIR INVESTIGAÇÃO") }
                                OutlinedButton(onClick = { val r = IntegrityEventEngine.resolve(state, "DENUNCIAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("FORMALIZAR DENÚNCIA") }
                                OutlinedButton(onClick = { val r = IntegrityEventEngine.resolve(state, "RECUSAR"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("RECUSAR E NÃO SE ENVOLVER") }
                            }
                        } }
                        item { CardBlock {
                            Text("HISTÓRICO DE INTEGRIDADE", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.integrityLog.isEmpty()) Text("Nenhuma ocorrência registrada.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.integrityLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Imprensa" -> {
                        item { CardBlock {
                            Text("IMPRENSA, TORCIDA E DIRETORIA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("A repercussão depende da fase esportiva e da pressão externa. As respostas alteram relações institucionais, sem garantir resultados em campo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Text("Reputação na imprensa: ${state.mediaReputation}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.mediaReputation / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Humor da torcida: ${state.supporterMood}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.supporterMood / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Confiança da diretoria: ${state.boardConfidence}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.boardConfidence / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("Atenção da imprensa: ${state.pressAttention}/100", color = Color.White)
                            LinearProgressIndicator(progress = { state.pressAttention / 100f }, modifier = Modifier.fillMaxWidth())
                            if (state.pendingMediaEvent.isBlank()) {
                                Text("A imprensa e a torcida reagem automaticamente aos acontecimentos da carreira.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            } else {
                                Text("PAUTA EM ABERTO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(state.pendingMediaEvent, color = Color.White)
                                Button(onClick = { val r = MediaSupporterEngine.respond(state, "TRANSPARÊNCIA"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("RESPONDER COM TRANSPARÊNCIA") }
                                OutlinedButton(onClick = { val r = MediaSupporterEngine.respond(state, "COBRAR ELENCO"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("COBRAR O ELENCO") }
                                OutlinedButton(onClick = { val r = MediaSupporterEngine.respond(state, "EVASIVA"); state = r.first; notice = r.second }, modifier = Modifier.fillMaxWidth()) { Text("EVITAR COMENTÁRIOS") }
                            }
                        } }
                        item { CardBlock {
                            Text("HISTÓRICO DE REPERCUSSÃO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.mediaLog.isEmpty()) Text("Nenhuma repercussão registrada.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.mediaLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Mensagens" -> {
                        item { CardBlock {
                            Text("CENTRAL DE MENSAGENS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("Comunicados da torcida, imprensa, diretoria e bastidores da carreira.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        } }
                        item { CardBlock {
                            Text("TORCIDA E IMPRENSA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.mediaLog.isEmpty()) Text("Nenhuma mensagem nova.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.mediaLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("DIRETORIA E CARREIRA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.managerInbox.isEmpty()) Text("Nenhum comunicado da diretoria.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.managerInbox.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("INTEGRIDADE E BASTIDORES", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (state.integrityLog.isEmpty()) Text("Nenhum registro.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            state.integrityLog.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                        item { CardBlock {
                            Text("MERCADO E RIVAIS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            state.rivalNews.forEach { Text("• $it", color = Color.White, fontSize = 12.sp) }
                        } }
                    }
                    "Dados" -> {
                        item { CardBlock {
                            Text("HISTÓRICO DA CARREIRA", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            if (state.seasonHistory.isEmpty()) {
                                Text("Sua história será registrada ao concluir a primeira temporada.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            } else {
                                state.seasonHistory.asReversed().forEach { record ->
                                    Text("${record.seasonYear} • ${record.clubName} • Série ${record.division}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("${record.position}º lugar • ${record.points} pts • V ${record.wins} / E ${record.draws} / D ${record.losses} • Copa: ${record.cupOutcome}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    Text(record.movement, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                                }
                            }
                        } }
                        item { CardBlock {
                            Text("CALENDÁRIO E RESULTADOS", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            Text("OpenFootball fornece calendário e resultados comunitários. Esta sincronização é separada da base local de clubes e atletas.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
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
                            }) { Text(if(syncing) "SINCRONIZANDO..." else "SINCRONIZAR CALENDÁRIO") }
                        } }
                        items(state.importedCompetitions) { Text(it, color = Color.White) }
                        item { Text("${state.importedFixtures.size} partidas carregadas", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    "Base de dados" -> {
                        item { CardBlock {
                            Text("BASE GLOBAL BRASFOOT 2027 • V27", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            Text("Corte da base: 22/12/2026 • RNC CBF 2027 • transferências confirmadas", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            if (!state.careerStarted) OutlinedButton(onClick = { navigateTo("Novo Jogo") }, modifier = Modifier.fillMaxWidth()) { Text("VOLTAR À NOVA CARREIRA") }
                            Text("Importe o arquivo Base_Global_Brasfoot_2027_v27_atualizada_2026-12-23.zip. A leitura é offline e carrega clubes, jogadores, escudos e formatos de ligas para consulta no jogo.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Button(enabled = !importingDatabase, onClick = {
                                databasePicker.launch(arrayOf("application/zip", "application/octet-stream"))
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (importingDatabase) "IMPORTANDO BASE..." else if (footballDatabase == null) "IMPORTAR BASE V27" else "ATUALIZAR BASE V27")
                            }
                            if (footballDatabase != null) {
                                Text("Base ${footballDatabase!!.version} • ${footballDatabase!!.teams.size} clubes • ${footballDatabase!!.playerCount} jogadores • ${footballDatabase!!.leagues.size} ligas", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                if (footballDatabase!!.identityVersion < 3) {
                                    Text("ATUALIZAÇÃO NECESSÁRIA: reimporte o ZIP v27 para carregar divisão nacional, ranking CBF 2027, status de elenco e cores.", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                                }
                                Text("Base local disponível offline. Fonte: Brasfoot Next comunitário v27, licença CC BY-SA 4.0. Escudos e marcas de terceiros podem ter direitos próprios.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            } else {
                                Text("Nenhuma base importada neste aparelho. O arquivo ZIP precisa estar salvo no dispositivo.", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
                            }
                            Text(notice, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        } }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("CLUBES", "JOGADORES", "LIGAS", "ESTADUAIS").forEach { section ->
                                    FilterChip(selected = databaseSection == section, onClick = { databaseSection = section },
                                        label = { Text(section, fontSize = 10.sp) })
                                }
                            }
                        }
                        if (databaseLoading) {
                            item { CardBlock { Text("Carregando base local...", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        } else if (footballDatabase == null) {
                            item { CardBlock { Text("A base aparecerá aqui após a importação.", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        } else if (databaseSection == "CLUBES") {
                            item { OutlinedTextField(value = databaseSearch, onValueChange = { databaseSearch = it },
                                label = { Text("Buscar clube ou país") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                            val countries = footballDatabase!!.teams.map { it.country }.filter { it.isNotBlank() }.distinct().sortedBy(::countryLabel)
                            val levels = footballDatabase!!.teams.map { divisionLabelFor(it) }.distinct().sorted()
                            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box {
                                    OutlinedButton(onClick = { countryMenu = true }) { Text("PAÍS: ${if (databaseCountry == "TODOS") "TODOS" else countryLabel(databaseCountry)}", fontSize = 10.sp) }
                                    DropdownMenu(expanded = countryMenu, onDismissRequest = { countryMenu = false }) {
                                        DropdownMenuItem(text = { Text("Todos os países") }, onClick = { databaseCountry = "TODOS"; countryMenu = false })
                                        countries.forEach { country -> DropdownMenuItem(text = { Text(countryLabel(country)) }, onClick = { databaseCountry = country; databaseLevel = "TODOS"; countryMenu = false }) }
                                    }
                                }
                                Box {
                                    OutlinedButton(onClick = { levelMenu = true }) { Text("DIVISÃO: $databaseLevel", fontSize = 10.sp) }
                                    DropdownMenu(expanded = levelMenu, onDismissRequest = { levelMenu = false }) {
                                        DropdownMenuItem(text = { Text("Todas as divisões") }, onClick = { databaseLevel = "TODOS"; levelMenu = false })
                                        levels.forEach { division -> DropdownMenuItem(text = { Text(division) }, onClick = { databaseLevel = division; levelMenu = false }) }
                                    }
                                }
                            } }
                            val filtered = footballDatabase!!.teams.filter {
                                (databaseSearch.isBlank() || it.name.contains(databaseSearch, true) || it.country.contains(databaseSearch, true) ||
                                    divisionLabelFor(it).contains(databaseSearch, true) || it.leagueName.contains(databaseSearch, true)) &&
                                    (databaseCountry == "TODOS" || it.country == databaseCountry) &&
                                    (databaseLevel == "TODOS" || divisionLabelFor(it) == databaseLevel)
                            }.sortedWith(compareBy<DatabaseTeam> { countryLabel(it.country) }.thenBy { divisionLabelFor(it) }.thenBy { it.name })
                            item { Text("${filtered.size} clubes encontrados", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp) }
                            items(filtered.mapIndexed { index, team -> index to team }) { (index, team) ->
                                val groupTitle = "${countryLabel(team.country)} • ${divisionLabelFor(team)}"
                                val previousGroup = filtered.getOrNull(index - 1)?.let { "${countryLabel(it.country)} • ${divisionLabelFor(it)}" }
                                if (groupTitle != previousGroup) Text(groupTitle, color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp))
                                val squadStatus = when {
                                    team.players.isEmpty() -> "SEM ELENCO"
                                    team.players.size < 18 -> "ELENCO CURTO"
                                    else -> "ELENCO CADASTRADO"
                                } + if (team.advancedCompetitionFormat) " • FORMATO AVANÇADO SIMPLIFICADO" else ""
                                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraLarge,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    onClick = { selectedDatabaseTeam = team }, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        DatabaseCrest(team.crestPath, team.name)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(team.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text("${team.leagueName.ifBlank { countryLabel(team.country) }} • ${divisionLabelFor(team)} • ${squadStatus}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                            val ranking = if (team.rncRank > 0) BrazilClubRankingRecord(team.name, team.rncRank, team.rncPoints)
                                                else if (team.country.equals("BRA", true)) Brazil2027Data.ranking(team.name) else null
                                            val rankingLabel = ranking?.let { "RNC #${it.position} • ${it.points} pts" } ?: "RNC não listado"
                                            Text("${team.players.size} atletas • ${team.players.count { it.starter }} titulares • ${team.players.count { it.worldClass }} elite • reputação ${team.reputation}/5 • $rankingLabel • ${if (team.coach.isBlank()) "técnico pendente" else team.coach}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                            Text("${team.stadium.ifBlank { "Estádio não informado" }} • ${if (team.capacity > 0) "${team.capacity} lugares" else "capacidade pendente"}",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        }
                                        Text("›", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else if (databaseSection == "JOGADORES") {
                            item { OutlinedTextField(value = databaseSearch, onValueChange = { databaseSearch = it },
                                label = { Text("Buscar jogador ou clube") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
                            item { Text("A base contém nomes, posição, idade e potencial. Não possui overall atual individual.", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp) }
                            val playerResults = allDatabasePlayers.filter { (team, player) ->
                                databaseSearch.isBlank() || player.name.contains(databaseSearch, true) ||
                                    team.name.contains(databaseSearch, true)
                            }.take(500)
                            item { Text("${playerResults.size} resultados (limite visual de 500)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp) }
                            items(playerResults) { (team, player) ->
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(player.name.ifBlank { "Nome não informado" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text("${team.name} • ${player.position} • ${player.age} anos • ${player.country}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("POT ${player.potential}/10", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                            Text(when { player.worldClass -> "ELITE"; player.star -> "DESTAQUE"; player.starter -> "TITULAR"; else -> "ELENCO" }, color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        } else {
                            val leagues = footballDatabase!!.leagues.filter { it.stateLeague == (databaseSection == "ESTADUAIS") }
                            items(leagues) { league ->
                                CardBlock {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(league.name, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(league.code, color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                                    }
                                    league.divisions.forEach { division ->
                                        Text("${division.number}ª • ${division.name} • ${division.teams} clubes",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                        Text("${if (division.twoRounds) "Turno e returno" else "Formato específico"} • ${division.relegated} rebaixados",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmNewCareer) {
        AlertDialog(
            onDismissRequest = { confirmNewCareer = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Começar outra carreira?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("A carreira atual será substituída neste dispositivo. O progresso salvo não será apagado silenciosamente. Deseja continuar?", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = { Button(onClick = { startSelectedCareer() }) { Text("SUBSTITUIR CARREIRA") } },
            dismissButton = { TextButton(onClick = { confirmNewCareer = false }) { Text("CANCELAR") } }
        )
    }
    val currentBid = state.incomingBids.firstOrNull()
    val currentBidKey = currentBid?.let { "${it.playerName}|${it.buyingClub}|${it.fee}" }.orEmpty()
    if (currentBid != null && currentBidKey != dismissedBidKey && state.activeMatch == null) {
        AlertDialog(
            onDismissRequest = { dismissedBidKey = currentBidKey },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("PROPOSTA DE TRANSFERÊNCIA", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(currentBid.playerName, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${currentBid.buyingClub} oferece ${money(currentBid.fee)}.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    val player = state.players.firstOrNull { it.name == currentBid.playerName }
                    if (player != null) Text("OVR ${player.rating} • ${player.age} anos • Valor estimado ${money(player.marketValue)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text("A oferta expira ao fim da semana da carreira. Você pode decidir agora ou consultar a aba Mercado.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = {
                        val result = TransferMarketEngine.resolveBid(state, 0, true)
                        state = result.first; notice = result.second; dismissedBidKey = ""
                    }) { Text("ACEITAR") }
                    OutlinedButton(onClick = {
                        val result = TransferMarketEngine.resolveBid(state, 0, false)
                        state = result.first; notice = result.second; dismissedBidKey = ""
                    }) { Text("RECUSAR") }
                }
            },
            dismissButton = { TextButton(onClick = { dismissedBidKey = currentBidKey }) { Text("VER DEPOIS") } }
        )
    }
    selectedDatabaseTeam?.let { team ->
        AlertDialog(
            onDismissRequest = { selectedDatabaseTeam = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DatabaseCrest(team.crestPath, team.name)
                Column { Text(team.name, color = Color.White, fontWeight = FontWeight.Bold); Text("${team.country} • ${team.state}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp) }
            } },
            text = {
                Column(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TREINADOR • ${team.coach.ifBlank { "Não informado" }}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("ESTÁDIO • ${team.stadium.ifBlank { "Não informado" }} • ${team.capacity} lugares", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        DatabaseKit(team.kitPath, "Uniforme titular")
                        DatabaseKit(team.kit2Path, "Uniforme reserva")
                    }
                    Text("ELENCO • ${team.players.size} jogadores", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    team.players.forEach { player ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(player.name.ifBlank { "Atleta sem nome na fonte" }, color = Color.White, fontSize = 11.sp)
                                Text("${player.position} • ${player.age} anos • ${player.country}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("POT ${player.potential}", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                if (player.starter || player.star) Text(if (player.star) "DESTAQUE" else "TITULAR", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedDatabaseTeam = null }) { Text("FECHAR") } }
        )
    }
    loanCandidate?.let { player ->
        AlertDialog(
            onDismissRequest = { loanCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Emprestar ${player.name}", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("O atleta ficará fora do elenco durante o acordo. A compensação será creditada mensalmente e o retorno será automático.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    OutlinedTextField(value = loanDestination, onValueChange = { loanDestination = it }, label = { Text("Clube de destino") }, singleLine = true)
                    Text("DURAÇÃO DO EMPRÉSTIMO", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 6, 12, 18, 24).forEach { months ->
                            FilterChip(selected = loanMonths == months, onClick = { loanMonths = months }, label = { Text("${months}m", fontSize = 10.sp) })
                        }
                    }
                    OutlinedTextField(value = loanMonthlyFee, onValueChange = { loanMonthlyFee = it.filter(Char::isDigit) }, label = { Text("Compensação mensal (R$)") }, singleLine = true)
                    Text("Salário atual: ${money(player.monthlyWage)}/mês. Sugestão inicial: 50% do salário.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                }
            },
            confirmButton = { Button(onClick = {
                val fee = loanMonthlyFee.toLongOrNull() ?: 0L
                val result = state.loanPlayerOut(player.name, loanDestination.trim(), loanMonths, fee)
                state = result.first; notice = result.second; loanCandidate = null
            }, enabled = loanDestination.isNotBlank() && (loanMonthlyFee.toLongOrNull() ?: 0L) > 0L) { Text("CONFIRMAR EMPRÉSTIMO") } },
            dismissButton = { TextButton(onClick = { loanCandidate = null }) { Text("CANCELAR") } }
        )
    }
    retirementCandidate?.let { player ->
        AlertDialog(
            onDismissRequest = { retirementCandidate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Confirmar aposentadoria", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Encerrar a carreira de ${player.name}? O atleta sairá do elenco, mas jogos, gols, assistências e registro da aposentadoria permanecerão no histórico.", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = { Button(onClick = {
                val result = state.retirePlayer(player.name)
                state = result.first; notice = result.second
                selectedPlayer = null; retirementCandidate = null
            }) { Text("CONFIRMAR") } },
            dismissButton = { TextButton(onClick = { retirementCandidate = null }) { Text("CANCELAR") } }
        )
    }
    selectedPlayer?.let { player ->
        val isYouthPlayer = state.youth.any { it.name == player.name }
        AlertDialog(
            onDismissRequest = { selectedPlayer = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(player.name, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${player.position} • ${player.age} anos", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("OVR ${player.rating}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black)
                    }
                    PlayerAttribute("Técnica geral", player.rating)
                    PlayerAttribute("Potencial", player.potential)
                    PlayerAttribute("Condição física", player.fitness)
                    PlayerAttribute("Moral", player.morale)
                    Text("Valor estimado: ${money(player.marketValue)}", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                    if (player.injuryDays > 0) Text("Departamento médico: ${player.injuryDays} dias", color = Color(0xFFFFA58D))
                    else Text("Status médico: apto", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                    Text("ESTATÍSTICAS NA CARREIRA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PlayerStat("JOGOS", player.careerAppearances)
                        PlayerStat("GOLS", player.careerGoals)
                        PlayerStat("ASSIST.", player.careerAssists)
                    }
                    Text("Nota média: ${"%.1f".format(java.util.Locale.US, player.averageMatchRating)} • Temporada: ${player.appearances} jogos", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
                    Text("Minutos: ${player.minutesPlayedSeason} na temporada • ${player.careerMinutesPlayed} na carreira", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    Text("Disciplina: ${player.yellowCardsSeason} amarelos • ${player.redCardsSeason} vermelhos • ${player.suspensionMatches} suspensão(ões)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    if (isYouthPlayer) {
                        Text("ATLETA DA BASE • SEM CONTRATO PROFISSIONAL", color = MaterialTheme.colorScheme.secondary, fontSize = 10.sp)
                        Text(if (player.age < 16) "Elegível para promoção a partir dos 16 anos." else "Pode assinar o primeiro contrato profissional.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    } else {
                        Text("Salário: ${money(player.monthlyWage)}/mês • Contrato: ${player.contractMonths} meses", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                    Text("ORIGEM: ${player.sourceLabel}", color = if (player.generated) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    if (player.generated) Text("Atributos e estatísticas gerados pelo motor; não são dados oficiais.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isYouthPlayer) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val result = state.promoteYouth(player.name)
                                    state = result.first
                                    notice = result.second
                                    if (state.players.any { it.name == player.name }) selectedPlayer = null
                                },
                                enabled = player.age >= 16 && state.players.size < 30 && state.activeMatch == null
                            ) { Text("PROMOVER") }
                            OutlinedButton(onClick = {
                                val result = state.releaseYouth(player.name)
                                state = result.first
                                notice = result.second
                                selectedPlayer = null
                            }, enabled = state.activeMatch == null, modifier = Modifier.height(34.dp)) { Text("LIBERAR VAGA", fontSize = 9.sp) }
                        }
                    }
                    if (!isYouthPlayer && state.players.any { it.name == player.name } && state.activeMatch == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                val result = state.sellPlayer(player.name, player.marketValue.coerceAtLeast(1L))
                                state = result.first; notice = result.second; selectedPlayer = null
                            }, enabled = state.players.size > 1 && state.loanedPlayers.none { it.player.name == player.name }) { Text("VENDER") }
                            OutlinedButton(onClick = { retirementCandidate = player },
                                enabled = state.players.size > 1 && state.loanedPlayers.none { it.player.name == player.name }) { Text("APOSENTAR") }
                        }
                    }
                    TextButton(onClick = { selectedPlayer = null }) { Text("FECHAR") }
                }
            }
        )
    }
}

@Composable
private fun TacticalPitchBoard(
    state: AlphaGameState,
    onPlayerClick: (Player) -> Unit = {},
    onSlotTap: (Int, Player) -> Unit = { _, _ -> },
    onSwapSlots: (Int, Int) -> Unit = { _, _ -> },
    selectedSlot: Int = -1,
    kitPath: String = ""
) {
    val shape = LineupOptimizer.shapeFor(state.formation) ?: FormationShape(1, 4, 3, 3)
    val kitBitmap = remember(kitPath) {
        if (kitPath.isBlank()) null else runCatching { BitmapFactory.decodeFile(kitPath)?.asImageBitmap() }.getOrNull()
    }
    val lineup = state.startingLineup.take(11)
    val playersByName = state.players.associateBy { it.name }
    val slots = (0 until 11).map { index -> index to lineup.getOrNull(index)?.let(playersByName::get) }
    val goalkeeper = slots.first()
    val defense = slots.subList(1, (1 + shape.defenders).coerceAtMost(11))
    val midfieldStart = 1 + shape.defenders
    val midfield = slots.subList(midfieldStart.coerceAtMost(11), (midfieldStart + shape.midfielders).coerceAtMost(11))
    val attackStart = midfieldStart + shape.midfielders
    val attack = slots.subList(attackStart.coerceAtMost(11), 11)
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    Surface(
        color = Color(0xFF15512F),
        shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4E9867)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(Modifier.fillMaxWidth().height(350.dp).padding(7.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 1.2.dp.toPx()
                val white = Color(0x668FE0A5)
                drawRect(color = white, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
                drawLine(white, androidx.compose.ui.geometry.Offset(0f, size.height / 2f), androidx.compose.ui.geometry.Offset(size.width, size.height / 2f), stroke)
                drawCircle(white, radius = size.width * 0.13f, center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
                drawRect(white, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.22f, 0f), size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.14f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
                drawRect(white, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.22f, size.height * 0.86f), size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.14f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
            }
            Column(
                Modifier.fillMaxSize().padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ATAQUE", color = Color(0xFFB9E9C5), fontSize = 9.sp, fontWeight = FontWeight.Black)
                TacticalFormationLine(attack, "ATA", slotBounds, onPlayerClick, onSlotTap, onSwapSlots, selectedSlot, kitBitmap)
                TacticalFormationLine(midfield, "MEI", slotBounds, onPlayerClick, onSlotTap, onSwapSlots, selectedSlot, kitBitmap)
                TacticalFormationLine(defense, "DEF", slotBounds, onPlayerClick, onSlotTap, onSwapSlots, selectedSlot, kitBitmap)
                TacticalFormationLine(listOf(goalkeeper), "GOL", slotBounds, onPlayerClick, onSlotTap, onSwapSlots, selectedSlot, kitBitmap)
                Text("DEFESA", color = Color(0xFFB9E9C5), fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Surface(color = Color(0xDD0C321D), shape = MaterialTheme.shapes.small, modifier = Modifier.align(Alignment.TopEnd)) {
                Text(state.formation, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("TITULARES ${lineup.size}/11", color = if (lineup.size == 11) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Black, fontSize = 10.sp)
        Text("Arraste para trocar • toque para selecionar", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
    }
}

@Composable
private fun TacticalFormationLine(
    slots: List<Pair<Int, Player?>>,
    role: String,
    slotBounds: MutableMap<Int, Rect>,
    onPlayerClick: (Player) -> Unit,
    onSlotTap: (Int, Player) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    selectedSlot: Int,
    kitBitmap: androidx.compose.ui.graphics.ImageBitmap?
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        slots.forEach { (index, player) ->
            TacticalPlayerMarker(index, player, role, slotBounds, onPlayerClick, onSlotTap, onSwapSlots, selectedSlot == index, kitBitmap)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TacticalPlayerMarker(
    slotIndex: Int,
    player: Player?,
    role: String,
    slotBounds: MutableMap<Int, Rect>,
    onPlayerClick: (Player) -> Unit,
    onSlotTap: (Int, Player) -> Unit,
    onSwapSlots: (Int, Int) -> Unit,
    selected: Boolean,
    kitBitmap: androidx.compose.ui.graphics.ImageBitmap?
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dropPosition by remember { mutableStateOf<Offset?>(null) }
    Column(
        modifier = Modifier.widthIn(min = 46.dp, max = 66.dp).heightIn(min = 59.dp).padding(horizontal = 1.dp)
            .onGloballyPositioned {
                coordinates = it
                slotBounds[slotIndex] = it.boundsInRoot()
            }
            .pointerInput(slotIndex, player?.name) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dropPosition = null },
                    onDragEnd = {
                        val target = dropPosition?.let { point -> slotBounds.entries.firstOrNull { it.value.contains(point) }?.key }
                        if (target != null && target != slotIndex && player != null) onSwapSlots(slotIndex, target)
                        dropPosition = null
                    },
                    onDragCancel = { dropPosition = null },
                    onDrag = { change, _ ->
                        change.consume()
                        dropPosition = coordinates?.localToRoot(change.position)
                    }
                )
            }
            .clickable(enabled = player != null) { player?.let { onSlotTap(slotIndex, it) } },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Surface(
            color = Color.Transparent,
            shape = MaterialTheme.shapes.medium,
            border = androidx.compose.foundation.BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.secondary else Color(0xFFB7E5C2)
            ),
            modifier = Modifier.size(width = 38.dp, height = 44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (player != null && kitBitmap != null) {
                    Image(bitmap = kitBitmap, contentDescription = "Uniforme de ${player.name}",
                        modifier = Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit)
                    Text(player.position, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.Center).background(Color(0xAA101810), MaterialTheme.shapes.extraSmall).padding(horizontal = 3.dp, vertical = 1.dp))
                } else {
                    Surface(
                        color = if (player == null) Color(0xFF275E3C) else Color(0xFFE8F5EA),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(if (player == null) "+" else player.position, color = if (player == null) Color.White else Color(0xFF174B32), fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
        Text(player?.name?.substringBefore(" ") ?: "VAGA", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(if (player == null) role else "OVR ${player.rating} • ENE ${player.fitness}", color = Color(0xFFB7DCC2), fontSize = 8.sp, maxLines = 1)
    }
}

@Composable
private fun MatchReportPanel(report: String, compact: Boolean = false) {
    val lines = report.lines().filter { it.isNotBlank() }
    val headline = lines.firstOrNull().orEmpty()
    val formation = lines.firstOrNull { it.startsWith("Formação:") }.orEmpty()
    val stats = lines.filter { it.startsWith("Finalizações:") || it.startsWith("Posse:") }
    val eventStart = lines.indexOf("EVENTOS")
    val events = if (eventStart >= 0) lines.drop(eventStart + 1) else emptyList()
    CardBlock {
        Text(if (compact) "ÚLTIMO RESULTADO" else "RELATÓRIO DA PARTIDA", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 11.sp)
        if (headline.isBlank() || headline == "Ainda não houve partidas.") {
            Text(headline.ifBlank { "Ainda não houve partidas." }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        } else {
            Text(headline, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (compact) 13.sp else 16.sp)
            if (formation.isNotBlank()) Text(formation, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            stats.forEach { reportLine ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(reportLine, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
                }
            }
            if (!compact && events.isNotEmpty()) {
                Text("LINHA DO TEMPO", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                events.take(10).forEach { event ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), shape = MaterialTheme.shapes.small) {
                            Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                        Text(event, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.weight(1f))
                    }
                }
                if (events.size > 10) Text("+ ${events.size - 10} eventos anteriores", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun PlayerStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

@Composable
private fun RankingPlayerRow(player: Player, stat: String, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("${player.position} • OVR ${player.rating}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
            Text(stat, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}

@Composable
private fun DatabaseCrest(path: String, name: String) {
    val bitmap = remember(path) {
        if (path.isBlank()) null else runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.size(48.dp)) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = "Escudo de $name",
                modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(name.split(" ").take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase(),
                    color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun DatabaseKit(path: String, label: String) {
    val bitmap = remember(path) {
        if (path.isBlank()) null else runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (bitmap != null) Image(bitmap = bitmap, contentDescription = label,
            modifier = Modifier.size(width = 34.dp, height = 42.dp), contentScale = ContentScale.Fit)
        else Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.size(34.dp, 42.dp)) {
            Box(contentAlignment = Alignment.Center) { Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

@Composable
private fun PlayerAttribute(label: String, value: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            Text("$value/100", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        LinearProgressIndicator(progress = { value.coerceIn(0,100) / 100f }, modifier = Modifier.fillMaxWidth(), color = if (value < 50) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ClubCrest(name: String, size: Int, crestPath: String = "") {
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2)
        .mapNotNull { it.firstOrNull()?.toString() }.joinToString("").uppercase()
    val bitmap = remember(crestPath) {
        if (crestPath.isBlank()) null else runCatching {
            BitmapFactory.decodeFile(crestPath)?.asImageBitmap()
        }.getOrNull()
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.size(size.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Escudo de $name",
                modifier = Modifier.fillMaxSize().padding((size / 12).coerceAtLeast(2).dp),
                contentScale = ContentScale.Fit
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    initials.ifBlank { "FI" },
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Black,
                    fontSize = (size / 2.8).sp
                )
            }
        }
    }
}

@Composable
private fun CardBlock(content: @Composable ColumnScope.() -> Unit) {
    Surface(color=MaterialTheme.colorScheme.surface, shape=MaterialTheme.shapes.medium, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp), verticalArrangement=Arrangement.spacedBy(6.dp), content=content)
    }
}
@Composable
private fun PlayerCard(player: Player, isYouth: Boolean = false, onClick: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), onClick = onClick,
        modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = if (player.rating >= 75) Color(0xFF3C4930) else MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium, modifier = Modifier.size(50.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(player.rating.toString(), color = if (player.rating >= 75) MaterialTheme.colorScheme.secondary else Color.White,
                            fontWeight = FontWeight.Black, fontSize = 19.sp)
                        Text(player.position, color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(player.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                    
                }
                Text("${player.age} anos • Potencial ${player.potential} • ${money(player.marketValue)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Físico", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    LinearProgressIndicator(progress = { player.fitness.coerceIn(0,100) / 100f },
                        modifier = Modifier.weight(1f).height(6.dp), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                    Text("${player.fitness}%", color = Color.White, fontSize = 11.sp)
                }
                Text(
                    if (isYouth) "Moral ${player.morale}% • Atleta da base • Sem contrato"
                    else "Moral ${player.morale}% • Contrato ${player.contractMonths} meses",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp
                )
            }
            Icon(Icons.Default.Groups, contentDescription = "Ver atleta", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
@Composable
private fun DashboardMetric(label: String, value: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceVariant) {
    Surface(modifier = modifier, color = color, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, color = FiDesign.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp, maxLines = 1)
            Text(value, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val actionIcon = when (title.lowercase()) {
        "meu clube", "clube" -> Icons.Default.Stadium
        "finanças" -> Icons.Default.AccountBalanceWallet
        "competições", "liga" -> Icons.Default.EmojiEvents
        "calendário" -> Icons.Default.CalendarMonth
        "rankings" -> Icons.Default.BarChart
        "dados" -> Icons.Default.QueryStats
        "análise" -> Icons.Default.Psychology
        "rivais" -> Icons.Default.Groups
        "imprensa" -> Icons.Default.Newspaper
        "mensagens" -> Icons.Default.Mail
        "categorias de base", "base" -> Icons.Default.School
        "comissão técnica" -> Icons.Default.BusinessCenter
        "elenco" -> Icons.Default.Groups
        "mercado" -> Icons.Default.SwapHoriz
        "tática" -> Icons.Default.SportsSoccer
        else -> Icons.Default.Apps
    }
    Surface(modifier = modifier.heightIn(min = if (compact) 60.dp else 54.dp), color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick) {
        if (compact) {
            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(actionIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(actionIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
                }
            }
        }
    }
}
