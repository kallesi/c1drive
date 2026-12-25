package com.c1drive.dashboard

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.*

/** Scenery travels along the projected long axis of the car. */
class Road(context:Context,val tone:Int,val motion:Motion,private val compact:Boolean=false,private val light:Boolean=false):View(context){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private var speed=0.0
    private var distance=0.0
    private var lastTime=0L
    private var delay=0L
    private var level=0
    private val intervals=longArrayOf(0,100,77,62,50,42)
    fun update(kmh:Double){
        speed=kmh
        level=motion.band(kmh)
        val next=intervals[level]
        if(next!=delay){
            delay=next
            lastTime=SystemClock.uptimeMillis()
            invalidate()
        }
    }
    override fun onDraw(c:Canvas){
        if(delay==0L || !isShown)return
        val now=SystemClock.uptimeMillis()
        distance=(distance+(now-lastTime).coerceIn(0,120)*speed/3600)%360
        lastTime=now
        if(compact){
            c.scale(width/436f,height/192f)
            c.rotate(5.5f,218f,147f)
            pen.color=if(light)0xff4b6486.toInt() else white
            for(row in 0..1){
                val y=if(row==0)112f else 172f
                val step=if(row==0)102f else 155f
                val offset=(distance*step/9%step).toFloat()
                for(i in 0..5){
                    val x=i*step-offset
                    pen.alpha=if(row==0)48 else 95
                    c.drawRoundRect(x,y,x+step*.41f,y+3f,1f,1f,pen)
                }
            }
            pen.alpha=42
            for(i in 0 until (level-1)*3){
                val x=(436-(distance*36+i*77)%500).toFloat()
                val y=97f+i*47%82
                c.drawLine(x,y,x+min(speed.toFloat(),85f),y,pen)
            }
            postInvalidateDelayed(delay)
            return
        }
        c.scale(width/1024f,height/600f)
        // Deepest plane, roadside markers and foreground all use the same odometer.
        pen.strokeWidth=2f
        pen.color=0x44d6edff
        c.drawLine(340f,268f,1024f,268f,pen)
        pen.color=tint(tone,white,.6f)
        for(i in 0..11){
            val x=(i*96-distance*8%96).toFloat()
            if(x<350)continue
            pen.alpha=((x-350)*.55f).toInt().coerceIn(0,125)
            c.drawRoundRect(x,253f,x+4f,269f,1f,1f,pen)
        }
        c.save()
        c.rotate(8f,704f,338f)
        for(row in 0..1){
            val step=if(row==0)246f else 352f
            val y=if(row==0)272f else 406f
            val offset=(distance*step/9%step).toFloat()
            pen.color=white
            for(i in 0..6){
                val x=i*step-offset
                pen.alpha=((x-270)*.6f).toInt().coerceIn(0,if(row==0)85 else 150)
                c.drawRoundRect(x,y,x+step*.38f,y+4+row*4,2f,2f,pen)
            }
        }
        if(level>=2){
            pen.strokeWidth=1.6f
            pen.color=tint(tone,white,.56f)
            for(i in 0 until (level-1)*5){
                val x=1030-((distance*52+i*257)%710).toFloat()
                val y=287f+(i*71%118)
                pen.alpha=((x-340)*.2f).toInt().coerceIn(0,60)
                c.drawLine(x,y,x+min(145f,speed.toFloat()),y,pen)
            }
        }
        if(level>=4){
            pen.color=white
            pen.alpha=if(level==5)70 else 37
            for(i in 0..6){
                val x=(1024-(distance*66+163*i)%660).toFloat()
                c.drawLine(x,382f,x+if(level==5)95f else 42f,382f,pen)
            }
        }
        c.restore()
        postInvalidateDelayed(delay)
    }
}
