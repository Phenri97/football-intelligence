package com.footballintelligence.app.domain

/** Shared position vocabulary used by squad filters, lineup optimization and match simulation. */
object PlayerPositionClassifier {
    const val GOALKEEPER = "GOL"
    const val DEFENDER = "DEF"
    const val MIDFIELDER = "MID"
    const val ATTACKER = "ATT"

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
