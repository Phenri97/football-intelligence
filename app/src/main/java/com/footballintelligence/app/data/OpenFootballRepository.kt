package com.footballintelligence.app.data

import com.footballintelligence.app.domain.ImportedFixture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object OpenFootballRepository {
    data class CompetitionSource(val label: String, val url: String)
    data class SyncResult(val fixtures: List<ImportedFixture>, val competitions: List<String>, val updatedAt: String)
    val sources = listOf(
        CompetitionSource("Brasil • Série A 2026", "https://raw.githubusercontent.com/openfootball/football.json/master/2026/br.1.json"),
        CompetitionSource("Inglaterra • Premier League 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/en.1.json"),
        CompetitionSource("Inglaterra • Championship 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/en.2.json"),
        CompetitionSource("Alemanha • Bundesliga 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/de.1.json"),
        CompetitionSource("Espanha • La Liga 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/es.1.json"),
        CompetitionSource("Itália • Serie A 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/it.1.json"),
        CompetitionSource("França • Ligue 1 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/fr.1.json"),
        CompetitionSource("Portugal • Primeira Liga 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/pt.1.json"),
        CompetitionSource("Países Baixos • Eredivisie 2026/27", "https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/nl.1.json")
    )
    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        val fixtures = mutableListOf<ImportedFixture>()
        val successful = mutableListOf<String>()
        sources.forEach { source ->
            try {
                val root = JSONObject(download(source.url))
                val matches = root.optJSONArray("matches") ?: JSONArray()
                for (i in 0 until matches.length()) {
                    val match = matches.optJSONObject(i) ?: continue
                    val score = parseScore(match.opt("score"))
                    fixtures += ImportedFixture(source.label, match.optString("round", "Rodada"),
                        match.optString("date", ""), match.optString("team1", "Mandante"),
                        match.optString("team2", "Visitante"), score?.first, score?.second)
                }
                if (matches.length() > 0) successful += source.label
            } catch (_: Exception) { }
        }
        if (successful.isEmpty()) throw IllegalStateException("Não foi possível baixar os dados públicos. Verifique a conexão e tente novamente.")
        SyncResult(fixtures, successful, LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
    }
    private fun download(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 12_000
        connection.readTimeout = 18_000
        connection.setRequestProperty("User-Agent", "FootballIntelligence-Android-Alpha/0.2")
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally { connection.disconnect() }
    }
    private fun parseScore(raw: Any?): Pair<Int, Int>? {
        return when (raw) {
            is JSONArray -> if (raw.length() >= 2 && raw.opt(0) is Number && raw.opt(1) is Number) raw.optInt(0) to raw.optInt(1) else null
            is JSONObject -> {
                val fullTime = raw.optJSONArray("ft")
                if (fullTime != null && fullTime.length() >= 2) fullTime.optInt(0) to fullTime.optInt(1) else null
            }
            else -> null
        }
    }
}