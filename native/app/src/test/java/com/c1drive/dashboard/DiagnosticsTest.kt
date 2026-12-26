package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test

class DiagnosticsTest {
    @Test fun mapsIsThirdAssignableShortcutInBothModes(){
        for(setting in listOf("true","false")){
            val dock=Diagnostics(setting).dock
            assertEquals("Maps",dock[dock.indexOf("Clock")+2])
            assertFalse("Calculator" in dock)
        }
    }

    @Test fun defaultsToLauncherEvenWithRememberedHardware(){
        for(setting in listOf(null,"","false","unknown")){
            val d=Diagnostics(setting)
            assertFalse(d.enabled)
            for(source in listOf("USB","Classic","BLE"))assertFalse(d.reconnect(true,source,"saved"))
            for(page in listOf("Graphs","Faults")){
                assertFalse(d.allows(page))
                assertFalse(page in d.dock)
            }
            assertTrue(d.dock.containsAll(listOf("Drive","Apps","Controls","Settings","Preferences")))
        }
    }
    @Test fun optInStillRequiresValidAutoConnectSettings(){
        val d=Diagnostics("true")
        assertTrue(d.dock.containsAll(listOf("Graphs","Faults")))
        assertTrue(d.reconnect(true,"Classic","saved"))
        assertFalse(d.reconnect(false,"Classic","saved"))
        assertFalse(d.reconnect(true,"BLE",""))
        assertFalse(d.reconnect(true,"Simulator","saved"))
    }
}
