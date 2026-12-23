package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerPositionClassifierTest {
    @Test
    fun mapsAllBrasfootNextBaseRoles() {
        assertEquals("GOL", PlayerPositionClassifier.fromBrasfoot("GK", "R", "reflexes", "positioning"))
        assertEquals("ZAG", PlayerPositionClassifier.fromBrasfoot("CB", "R", "tackling", "heading"))
        assertEquals("LE", PlayerPositionClassifier.fromBrasfoot("FB", "L", "pace", "tackling"))
        assertEquals("LD", PlayerPositionClassifier.fromBrasfoot("FB", "R", "pace", "tackling"))
        assertEquals("VOL", PlayerPositionClassifier.fromBrasfoot("MF", "R", "tackling", "stamina"))
        assertEquals("MEI", PlayerPositionClassifier.fromBrasfoot("MF", "R", "playmaking", "passing"))
        assertEquals("MC", PlayerPositionClassifier.fromBrasfoot("MF", "R", "passing", "stamina"))
        assertEquals("PE", PlayerPositionClassifier.fromBrasfoot("FW", "L", "crossing", "pace"))
        assertEquals("PD", PlayerPositionClassifier.fromBrasfoot("FW", "R", "crossing", "pace"))
        assertEquals("ATA", PlayerPositionClassifier.fromBrasfoot("FW", "R", "finishing", "heading"))
        assertNull(PlayerPositionClassifier.fromBrasfoot("UNKNOWN", "R", "", ""))
    }
}
