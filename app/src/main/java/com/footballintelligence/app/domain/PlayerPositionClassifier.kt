package com.footballintelligence.app.domain

/** Shared position vocabulary used by squad filters, lineup optimization and match simulation. */
object PlayerPositionClassifier {
    const val GOALKEEPER = "GOL"
    const val DEFENDER = "DEF"
    const val MIDFIELDER = "MID"
    const val ATTACKER = "ATT"

    /** Maps Brasfoot Next's five broad roles into the game's tactical position vocabulary. */
    fun fromBrasfoot(position: String, side: String, trait1: String, trait2: String): String? {
        val traits = setOf(trait1.trim().lowercase(), trait2.trim().lowercase())
        return when (position.trim().uppercase()) {
            "GK" -> "GOL"
            "CB" -> "ZAG"
            "FB" -> if (side.trim().uppercase() == "L") "LE" else "LD"
            "MF" -> when {
                "tackling" in traits || "marking" in traits -> "VOL"
                "playmaking" in traits -> "MEI"
                else -> "MC"
            }
            "FW" -> if ("crossing" in traits || ("dribbling" in traits && "finishing" !in traits)) {
                if (side.trim().uppercase() == "L") "PE" else "PD"
            } else "ATA"
            else -> null
        }
    }

    fun group(position: String): String = when (position.trim().uppercase()) {
        "GOL", "GK", "GOALKEEPER" -> GOALKEEPER
        "ZAG", "LE", "LD", "LAT", "DEF", "ZAGUEIRO",
        "CB", "LB", "RB", "LWB", "RWB", "DEFENDER" -> DEFENDER
        "VOL", "MC", "MEI", "MID", "DM", "CDM", "CM", "AM",
        "CAM", "LM", "RM", "MF", "MIDFIELDER" -> MIDFIELDER
        "PE", "PD", "ATA", "ATT", "ST", "CF", "FW", "LW", "RW",
        "FORWARD", "WINGER" -> ATTACKER
        else -> ATTACKER
    }
}
