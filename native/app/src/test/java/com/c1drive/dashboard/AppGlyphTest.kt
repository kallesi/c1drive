package com.c1drive.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class AppGlyphTest {
    @Test fun localizedAppsUsePackage(){
        assertEquals("Clock",appGlyph("Kello","com.android.deskclock/.Main"))
        assertEquals("Files",appGlyph("Bestanden","com.android.documentsui/.Files"))
    }
    @Test fun headUnitAliases(){
        assertEquals("Phone",appGlyph("BT Call","vendor.call/.Main"))
        assertEquals("Media",appGlyph("BT Music","vendor.player/.Main"))
        assertEquals("Projection",appGlyph("CPLink","vendor.link/.Main"))
    }
    @Test fun unknownAppsUseMonochromeFallback(){
        assertEquals("InitialÜ",appGlyph("• über","vendor.misc/.Main"))
        assertEquals("Apps",appGlyph("🎵","vendor.misc/.Main"))
    }
}
