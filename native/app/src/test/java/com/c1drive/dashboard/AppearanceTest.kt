package com.c1drive.dashboard

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

class AppearanceTest {
    @Test fun existingSelectionsSurviveUpgrade(){
        assertEquals(Appearance(false,false),Appearance.restore("",null,null))
        assertEquals(Appearance(false,false),Appearance.restore("Dark",null,null))
        assertEquals(Appearance(true,false),Appearance.restore("Light",null,null))
        assertEquals(Appearance(false,true),Appearance.restore("Wide",null,null))
    }

    @Test fun themeAndLayoutCanChangeIndependently(){
        assertEquals(Appearance(true,true),Appearance.restore("Light",null,"Wide"))
        assertEquals(Appearance(true,true),Appearance.restore("Wide","Light",null))
        for(theme in listOf("Light","Dark"))for(layout in listOf("Standard","Wide")){
            assertEquals(Appearance(theme=="Light",layout=="Wide"),Appearance.restore("Light",theme,layout))
        }
    }

    private fun luminance(rgb:Int):Double{
        fun linear(shift:Int):Double{
            val x=(rgb ushr shift and 255)/255.0
            return if(x<=.04045)x/12.92 else ((x+.055)/1.055).pow(2.4)
        }
        return .2126*linear(16)+.7152*linear(8)+.0722*linear(0)
    }
    private fun readable(a:Int,b:Int){
        val x=luminance(a)
        val y=luminance(b)
        assertTrue((maxOf(x,y)+.05)/(minOf(x,y)+.05)>=4.5)
    }
    @Test fun bothThemesHaveReadableLabelsAndActions(){
        for(light in listOf(true,false)){
            val theme=Appearance(light,false)
            val action=theme.highlight(0xff90a0b0.toInt())
            for(color in listOf(theme.text,theme.secondary,theme.danger,action))readable(color,theme.surface)
            readable(theme.selectedText,action)
        }
    }
}
