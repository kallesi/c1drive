package com.c1drive.dashboard

import org.junit.Test
import org.junit.Assert.*

class PanelTest {
    @Test fun onlyAvailableShortcutsAreShown(){
        for(trip in listOf(false,true))for(obd in listOf(false,true)){
            val actions=QuickAction.visible(trip,obd)
            assertEquals(trip,QuickAction.TRIP in actions)
            assertEquals(obd,QuickAction.OBD in actions)
            assertEquals(listOf(QuickAction.WIFI,QuickAction.BLUETOOTH,QuickAction.DIM,QuickAction.CLEAN),
                actions.filterNot{it==QuickAction.TRIP || it==QuickAction.OBD})
        }
    }
}
