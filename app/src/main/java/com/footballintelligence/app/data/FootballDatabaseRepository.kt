package com.footballintelligence.app.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

data class DatabasePlayer(
    val name: String, val position: String, val age: Int, val country: String,
    val potential: Int, val starter: Boolean, val star: Boolean,
    val trait1: String, val trait2: String, val side: String = "R",
    val worldClass: Boolean = false
)

data class DatabaseTeam(
    val id: String, val name: String, val country: String, val state: String,
    val level: Int, val reputation: Int, val stadium: String, val capacity: Int,
    val coach: String, val crestPath: String, val kitPath: String, val kit2Path: String, val players: List<DatabasePlayer>,
    val primaryColor: String = "#55D98A", val secondaryColor: String = "#FFFFFF",
    val divisionNumber: Int = 0, val divisionName: String = "", val leagueName: String = "",
    val competitionTeamCount: Int = 0, val competitionTwoRounds: Boolean = true,
    val promotionPlaces: Int = 0, val relegatedPlaces: Int = 0,
    val competitionConfigured: Boolean = false, val advancedCompetitionFormat: Boolean = false,
    val nationalDivision: String = "", val rncRank: Int = 0, val rncPoints: Int = 0
)

data class DatabaseDivision(
    val number: Int, val name: String, val teams: Int, val twoRounds: Boolean,
    val relegated: Int, val promoted: Int = 0,
    val groups: Int = 0, val knockoutTeams: Int = 0
)
data class DatabaseLeague(val code: String, val name: String, val divisions: List<DatabaseDivision>, val stateLeague: Boolean = false)

data class FootballDatabaseSnapshot(
    val version: String, val teams: List<DatabaseTeam>, val leagues: List<DatabaseLeague>,
    val identityVersion: Int = 0
) {
    val playerCount: Int get() = teams.sumOf { it.players.size }
}

object FootballDatabaseRepository {
    private const val DB_FILE = "football_database_v26.json"

    fun load(context: Context): FootballDatabaseSnapshot? {
        val file = File(context.filesDir, DB_FILE)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            val teams = root.optJSONArray("teams") ?: JSONArray()
            val leagues = root.optJSONArray("leagues") ?: JSONArray()
            FootballDatabaseSnapshot(
                root.optString("version", "v26"),
                (0 until teams.length()).mapNotNull { i ->
                    val t = teams.optJSONObject(i) ?: return@mapNotNull null
                    val players = t.optJSONArray("players") ?: JSONArray()
                    DatabaseTeam(t.optString("id"), t.optString("name"), t.optString("country"),
                        t.optString("state"), t.optInt("level"), t.optInt("reputation"),
                        t.optString("stadium"), t.optInt("capacity"), t.optString("coach"),
                        t.optString("crestPath"), t.optString("kitPath"), t.optString("kit2Path"),
                        (0 until players.length()).mapNotNull { p ->
                            val item = players.optJSONObject(p) ?: return@mapNotNull null
                            DatabasePlayer(item.optString("name"), item.optString("position"),
                                item.optInt("age"), item.optString("country"), item.optInt("potential"),
                                item.optBoolean("starter"), item.optBoolean("star"),
                                item.optString("trait1"), item.optString("trait2"), item.optString("side", "R"),
                                item.optBoolean("worldClass"))
                        },
                        t.optString("primaryColor", "#55D98A"), t.optString("secondaryColor", "#FFFFFF"),
                        t.optInt("divisionNumber"), t.optString("divisionName"), t.optString("leagueName"),
                        t.optInt("competitionTeamCount"), t.optBoolean("competitionTwoRounds", true),
                        t.optInt("promotionPlaces"), t.optInt("relegatedPlaces"), t.optBoolean("competitionConfigured"), t.optBoolean("advancedCompetitionFormat"),
                        t.optString("nationalDivision"), t.optInt("rncRank"), t.optInt("rncPoints"))
                },
                (0 until leagues.length()).mapNotNull { i ->
                    val l = leagues.optJSONObject(i) ?: return@mapNotNull null
                    val divisions = l.optJSONArray("divisions") ?: JSONArray()
                    DatabaseLeague(l.optString("code"), l.optString("name"),
                        (0 until divisions.length()).mapNotNull { d ->
                            val item = divisions.optJSONObject(d) ?: return@mapNotNull null
                            DatabaseDivision(item.optInt("number"), item.optString("name"),
                                item.optInt("teams"), item.optBoolean("twoRounds"), item.optInt("relegated"), item.optInt("promoted"),
                                item.optInt("groups"), item.optInt("knockoutTeams"))
                        }, l.optBoolean("stateLeague"))
                },
                root.optInt("identityVersion", 0)
            )
        }.getOrNull()
    }

    /** Reads the installed database, or installs the packaged source archive on first launch. */
    fun loadOrInstallBundled(context: Context): FootballDatabaseSnapshot? =
        load(context) ?: runCatching { importBundledAsset(context) }.getOrNull()

    fun importZip(context: Context, uri: Uri): FootballDatabaseSnapshot =
        context.contentResolver.openInputStream(uri)?.use { importZip(context, it) }
            ?: throw IllegalArgumentException("Não foi possível abrir o arquivo selecionado.")

    /** Installs the packaged Brasfoot dataset on first launch, then keeps it in private app storage. */
    fun importBundledAsset(
        context: Context,
        assetName: String = "Base_Global_Brasfoot_2027_v27_atualizada_2026-12-23.zip"
    ): FootballDatabaseSnapshot = context.assets.open(assetName).use { importZip(context, it) }

    private fun importZip(context: Context, input: InputStream): FootballDatabaseSnapshot {
        val rootDir = File(context.filesDir, "football-db-assets").apply { mkdirs() }
        var datasetVersion = "2027.26"
        val clubs = linkedMapOf<String, MutableMap<String, String>>()
        val leagueFiles = linkedMapOf<String, String>()
        val stateFiles = linkedMapOf<String, String>()
        ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val path = entry.name
                        when {
                            path.contains("/clubs/") && path.endsWith("/club.toml") -> {
                                val key = path.substringBeforeLast("/")
                                clubs.getOrPut(key) { linkedMapOf() }["club"] = zip.readBytes().toString(Charsets.UTF_8)
                            }
                            path.contains("/clubs/") && path.endsWith("/squad.csv") -> {
                                val key = path.substringBeforeLast("/")
                                clubs.getOrPut(key) { linkedMapOf() }["squad"] = zip.readBytes().toString(Charsets.UTF_8)
                            }
                            path.contains("/clubs/") && (path.endsWith("/crest.png") || path.endsWith("/kit.png") || path.endsWith("/kit2.png")) -> {
                                val key = path.substringBeforeLast("/")
                                val bytes = zip.readBytes()
                                val id = key.substringAfter("/clubs/").replace("/", "_")
                                val kind = when { path.endsWith("/crest.png") -> "crest"; path.endsWith("/kit2.png") -> "kit2"; else -> "kit" }
                                val target = File(rootDir, "$id-$kind.png")
                                target.writeBytes(bytes)
                                clubs.getOrPut(key) { linkedMapOf() }[kind] = target.absolutePath
                            }
                            path.contains("/leagues/") && path.endsWith(".toml") ->
                                leagueFiles[path.substringAfterLast("/").substringBeforeLast(".")] = zip.readBytes().toString(Charsets.UTF_8)
                            path.contains("/state-leagues/") && path.endsWith(".toml") ->
                                stateFiles[path.substringAfterLast("/").substringBeforeLast(".")] = zip.readBytes().toString(Charsets.UTF_8)
                            path.endsWith("/manifest.toml") -> {
                                val manifest = zip.readBytes().toString(Charsets.UTF_8)
                                datasetVersion = manifest.lineSequence()
                                    .firstOrNull { it.trim().startsWith("version =") }
                                    ?.substringAfter("=")?.trim()?.trim('"') ?: datasetVersion
                            }
                        }
                    }
                    zip.closeEntry()
                }
        }
        val parsedTeams = clubs.mapNotNull { (path, parts) ->
            val raw = parts["club"] ?: return@mapNotNull null
            val id = path.substringAfterLast("/")
            val fields = parseToml(raw)
            val playerRows = parseCsv(parts["squad"].orEmpty())
            val clubColors = parseClubColors(raw)
            val players = playerRows.drop(1).mapNotNull(::parseDatabasePlayerRow)
            DatabaseTeam(id, fields["name"].orEmpty(), fields["country"].orEmpty(),
                fields["state"].orEmpty(), fields["level"]?.toIntOrNull() ?: 0,
                fields["reputation"]?.toIntOrNull() ?: 0, fields["stadium.name"].orEmpty(),
                fields["stadium.capacity"]?.toIntOrNull() ?: 0, fields["coach.name"].orEmpty(),
                parts["crest"].orEmpty(), parts["kit"].orEmpty(), parts["kit2"].orEmpty(), players,
                clubColors.first, clubColors.second,
                nationalDivision = fields["national_division"].orEmpty(),
                rncRank = fields["rnc_rank"]?.toIntOrNull() ?: 0,
                rncPoints = fields["rnc_points"]?.toIntOrNull() ?: 0)
        }.sortedWith(compareBy<DatabaseTeam> { it.country }.thenBy { it.name })

        val leagues = buildList {
            leagueFiles.forEach { (code, raw) -> add(parseLeague(code, raw, false)) }
            stateFiles.forEach { (code, raw) -> add(parseLeague(code.uppercase(), raw, true)) }
        }.sortedWith(compareBy<DatabaseLeague> { it.stateLeague }.thenBy { it.name })
        val teams = parsedTeams.map { attachLeagueMetadata(it, leagues) }
        require(teams.isNotEmpty()) { "O ZIP não contém a estrutura Brasfoot Next esperada (clubs/*/club.toml)." }
        val snapshot = FootballDatabaseSnapshot(datasetVersion, teams, leagues, identityVersion = 3)
        val json = JSONObject().put("version", snapshot.version).put("identityVersion", snapshot.identityVersion)
            .put("teams", JSONArray().apply { teams.forEach { team ->
                put(JSONObject().put("id", team.id).put("name", team.name).put("country", team.country)
                    .put("state", team.state).put("level", team.level).put("reputation", team.reputation)
                    .put("stadium", team.stadium).put("capacity", team.capacity).put("coach", team.coach)
                    .put("crestPath", team.crestPath).put("kitPath", team.kitPath).put("kit2Path", team.kit2Path)
                    .put("primaryColor", team.primaryColor).put("secondaryColor", team.secondaryColor)
                    .put("divisionNumber", team.divisionNumber).put("divisionName", team.divisionName)
                    .put("leagueName", team.leagueName).put("competitionTeamCount", team.competitionTeamCount)
                    .put("competitionTwoRounds", team.competitionTwoRounds).put("promotionPlaces", team.promotionPlaces)
                    .put("relegatedPlaces", team.relegatedPlaces).put("competitionConfigured", team.competitionConfigured)
                    .put("advancedCompetitionFormat", team.advancedCompetitionFormat)
                    .put("nationalDivision", team.nationalDivision).put("rncRank", team.rncRank).put("rncPoints", team.rncPoints)
                    .put("players", JSONArray().apply { team.players.forEach { p ->
                        put(JSONObject().put("name", p.name).put("position", p.position).put("age", p.age)
                            .put("country", p.country).put("potential", p.potential).put("starter", p.starter)
                            .put("star", p.star).put("trait1", p.trait1).put("trait2", p.trait2).put("side", p.side).put("worldClass", p.worldClass))
                    } }))
            } })
            .put("leagues", JSONArray().apply { leagues.forEach { league ->
                put(JSONObject().put("code", league.code).put("name", league.name).put("stateLeague", league.stateLeague)
                    .put("divisions", JSONArray().apply { league.divisions.forEach { d ->
                        put(JSONObject().put("number", d.number).put("name", d.name).put("teams", d.teams)
                            .put("twoRounds", d.twoRounds).put("relegated", d.relegated).put("promoted", d.promoted)
                            .put("groups", d.groups).put("knockoutTeams", d.knockoutTeams))
                    } }))
            } })
        File(context.filesDir, DB_FILE).writeText(json.toString())
        return snapshot
    }

    internal fun parseDatabasePlayerRow(row: List<String>): DatabasePlayer? {
        if (row.isEmpty()) return null
        return DatabasePlayer(
            name = row.getOrNull(0).orEmpty(),
            position = row.getOrNull(1).orEmpty(),
            age = row.getOrNull(3)?.toIntOrNull() ?: 0,
            country = row.getOrNull(4).orEmpty(),
            potential = row.getOrNull(5)?.toIntOrNull() ?: 0,
            starter = row.getOrNull(6).equals("true", true),
            star = row.getOrNull(7).equals("true", true),
            trait1 = row.getOrNull(9).orEmpty(),
            trait2 = row.getOrNull(10).orEmpty(),
            side = row.getOrNull(2).orEmpty(),
            worldClass = row.getOrNull(8).equals("true", true)
        )
    }

    internal fun attachLeagueMetadata(team: DatabaseTeam, leagues: List<DatabaseLeague>): DatabaseTeam {
        val league = leagues.firstOrNull { !it.stateLeague && it.code.equals(team.country, true) }
        val division = league?.divisions?.firstOrNull { it.number == team.level } ?: return team
        return team.copy(
            divisionNumber = division.number,
            divisionName = division.divisionName,
            leagueName = league.name,
            competitionTeamCount = division.teams,
            competitionTwoRounds = division.twoRounds,
            promotionPlaces = division.promoted,
            relegatedPlaces = division.relegated,
            competitionConfigured = true,
            advancedCompetitionFormat = division.groups > 0 || division.knockoutTeams > 0
        )
    }

    internal fun parseClubColors(raw: String): Pair<String, String> {
        val colors = Regex("#[0-9a-fA-F]{6}").findAll(raw).map { it.value.uppercase() }.toList()
        return (colors.getOrNull(0) ?: "#55D98A") to (colors.getOrNull(1) ?: "#FFFFFF")
    }

    private fun parseToml(raw: String): Map<String, String> {
        var section = ""
        val result = linkedMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.substringBefore("#").trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) section = trimmed.removePrefix("[").removeSuffix("]")
            else {
                val split = trimmed.indexOf("=")
                if (split > 0) {
                    val key = trimmed.substring(0, split).trim()
                    val value = trimmed.substring(split + 1).trim().trim('"')
                    result[if (section.isBlank()) key else "$section.$key"] = value
                }
            }
        }
        return result
    }

    private fun parseLeague(code: String, raw: String, state: Boolean): DatabaseLeague {
        val root = parseToml(raw)
        val firstName = raw.lineSequence().firstOrNull { it.trim().startsWith("name =") }?.substringAfter("=")?.trim()?.trim('"')
        val name = if (state) root["state"] ?: "Campeonato Estadual" else firstName ?: code.uppercase()
        val blocks = raw.split(Regex("(?=\\[\\[divisions\\]\\])")).filter { it.contains("[[divisions]]") }
        val divisions = blocks.mapIndexed { index, block ->
            val fields = parseToml(block).mapKeys { it.key.substringAfterLast(".") }
            DatabaseDivision(fields["division"]?.toIntOrNull() ?: index + 1,
                fields["division_name"] ?: fields["name"] ?: fields["format"] ?: "Divisão ${index + 1}",
                fields["teams"]?.toIntOrNull() ?: 0, fields["two_rounds"].equals("true", true),
                fields["relegated"]?.toIntOrNull() ?: 0, fields["promotion_places"]?.toIntOrNull() ?: 0,
                fields["groups"]?.toIntOrNull() ?: 0, fields["knockout_teams"]?.toIntOrNull() ?: 0)
        }
        return DatabaseLeague(code, name, divisions, state)
    }

    private fun parseCsv(raw: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            when {
                ch == '"' && quoted && i + 1 < raw.length && raw[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> { row.add(field.toString()); field.setLength(0) }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < raw.length && raw[i + 1] == '\n') i++
                    row.add(field.toString()); field.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
        if (rows.isNotEmpty()) rows[0] = rows[0].map { it.removePrefix("\uFEFF") }
        return rows
    }
}
