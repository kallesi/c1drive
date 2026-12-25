package com.c1drive.dashboard

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

fun tint(a:Int,b:Int,t:Float):Int{
    fun mix(x:Int,y:Int)=(x+(y-x)*t).roundToInt()
    return Color.rgb(mix(Color.red(a),Color.red(b)),mix(Color.green(a),Color.green(b)),mix(Color.blue(a),Color.blue(b)))
}
val night=Color.rgb(5,11,20)
val white=Color.WHITE
val pale=Color.rgb(198,213,229)
val warning=Color.rgb(255,111,85)

// Static landscape. Only the small gauges invalidate while driving.
class Studio(ctx:Context,val tone:Int):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas){
        val w=width.toFloat()
        val h=height.toFloat()
        val sky=tint(tone,white,.25f)
        val clamp=Shader.TileMode.CLAMP
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(night,tint(tone,night,.64f),
            tint(sky,night,.18f),tint(sky,white,.36f),tint(sky,night,.57f),night),
            floatArrayOf(0f,.26f,.423f,.448f,.46f,.81f),clamp)
        canvas.drawPaint(p)
        p.shader=RadialGradient(.75f*w,.445f*h,.56f*h,intArrayOf(0xc0fff0db.toInt(),0x47cfebff,0x00ffffff),null,clamp)
        canvas.drawPaint(p)
        p.shader=LinearGradient(0f,0f,.75f*w,0f,intArrayOf(0xff06101d.toInt(),0xe607101d.toInt(),0x0008101c),floatArrayOf(0f,.36f,1f),clamp)
        canvas.drawPaint(p)
        p.shader=null
        p.color=0x1fffffff
        p.strokeWidth=1f
        for(i in 1..5)canvas.drawLine(.44f*w,h*(.45f+i*.001f),w,h*(.45f+i*.001f),p)

    }
}

class Glyph(ctx:Context,val icon:String,val color:Int):View(ctx){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        style=Paint.Style.STROKE;strokeWidth=1.65f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
        color=this@Glyph.color
    }
    override fun onDraw(c:Canvas){
        val s=min(width,height)/26f
        c.translate(width/2f,height/2f);c.scale(s,s);c.translate(-12f,-12f)
        fun line(x:Int,y:Int,u:Int,v:Int)=c.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),pen)
        fun box(x:Int,y:Int,w:Int,h:Int,r:Float=2f)=c.drawRoundRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),r,r,pen)
        fun ring(x:Int,y:Int,r:Float)=c.drawCircle(x.toFloat(),y.toFloat(),r,pen)
        when(icon){
            "Controls" -> {box(2,4,20,7,3.5f);box(2,14,20,7,3.5f);ring(6,7,1f);ring(18,18,1f)}
            "Camera" -> {box(2,6,20,15,3f);ring(12,13,4f);line(9,3,15,3)}
            "Radio" -> {box(2,7,20,14,3f);line(4,7,18,2);ring(8,14,3f);line(14,12,18,12);line(14,16,18,16)}
            "Phone" -> c.drawPath(Path().apply{
                moveTo(4f,3f);lineTo(8f,3f);lineTo(10f,8f);lineTo(7f,10f)
                quadTo(9f,15f,14f,17f);lineTo(16f,14f);lineTo(21f,16f)
                lineTo(21f,20f);quadTo(6f,23f,3f,4f);close()
            },pen)
            "Play" -> {
                pen.style=Paint.Style.FILL
                c.drawPath(Path().apply{moveTo(6f,3f);lineTo(21f,12f);lineTo(6f,21f);close()},pen)
            }
            "Pause" -> {pen.strokeWidth=4f;line(8,5,8,19);line(16,5,16,19)}
            "Next","Previous" -> {
                if(icon=="Previous")c.rotate(180f,12f,12f)
                line(19,5,19,19);pen.style=Paint.Style.FILL
                c.drawPath(Path().apply{moveTo(4f,5f);lineTo(16f,12f);lineTo(4f,19f);close()},pen)
            }
            "CarPlay" -> {
                box(1,1,22,22,6f);ring(12,12,7.3f)
                pen.style=Paint.Style.FILL
                c.drawPath(Path().apply{moveTo(10f,8f);lineTo(16f,12f);lineTo(10f,16f);close()},pen)
            }
            "Apps" -> for(x in listOf(3,14))for(y in listOf(3,14))box(x,y,7,7)
            "Settings" -> {
                ring(12,12,7.8f);ring(12,12,3f)
                pen.strokeWidth=3f
                repeat(8){line(12,2,12,4);c.rotate(45f,12f,12f)}
            }
            "Preferences" -> {
                for((y,x) in listOf(5 to 9,12 to 16,19 to 7)){
                    line(2,y,x-3,y);ring(x,y,2.6f);line(x+3,y,22,y)
                }
            }
            "Drive" -> {c.drawArc(2f,3f,22f,23f,145f,250f,false,pen);line(12,14,17,8);ring(12,14,1.3f)}
            "Graphs" -> {line(2,13,6,13);line(6,13,10,4);line(10,4,14,20);line(14,20,18,11);line(18,11,22,11)}
            "Faults" -> {line(12,2,1,21);line(1,21,23,21);line(23,21,12,2);line(12,9,12,13);ring(12,17,.4f)}
            "Clock" -> {ring(12,12,10f);line(12,6,12,12);line(12,12,17,14)}
            "Files" -> {box(2,6,20,14);line(4,4,10,4)}
            "Calculator" -> {box(4,2,16,20);line(8,7,16,7);for(y in listOf(12,17))for(x in listOf(9,15))ring(x,y,.6f)}
            else -> {box(3,3,18,18,5f);line(8,12,16,12);line(12,8,12,16)}
        }
        pen.style=Paint.Style.STROKE;pen.strokeWidth=1.65f
    }
}

class Chart(ctx:Context,val accent:Int):View(ctx){
    var values=emptyList<Double>()
    var limit=100.0
    var rpm=false
    var signed=false
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND}
    override fun onDraw(c:Canvas){
        val h=height.toFloat();val w=width.toFloat()
        if(rpm){
            pen.strokeWidth=h*.09f
            pen.color=0x40ffffff
            val v=(values.lastOrNull() ?:0.0).toFloat()
            val r=RectF(.06f*w,.08f*h,.94f*w,1.91f*h)
            c.drawArc(r,190f,160f,false,pen)
            pen.color=if(v>5500)warning else accent
            c.drawArc(r,190f,160f*(v/7000f).coerceIn(0f,1f),false,pen)
            return
        }
        pen.strokeWidth=1f;pen.color=0x30ffffff
        for(i in 1..4)c.drawLine(0f,h*i/5,w,h*i/5,pen)
        pen.strokeWidth=3f;pen.color=accent
        var start=true
        val path=Path()
        values.forEachIndexed { i,v ->
            if(v.isFinite()){
                val y=(if(signed)h*.63-h*.54*v/limit else h*.9-h*.78*v/limit).toFloat().coerceIn(0f,h)
                val x=w*(120-values.size+i)/119
                if(start)path.moveTo(x,y) else path.lineTo(x,y)
                start=false
            } else start=true
        }
        c.drawPath(path,pen)
    }
}
