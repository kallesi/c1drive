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
        val horizon=h*.545f
        val sky=tint(tone,white,.34f)
        val sea=tint(tone,night,.66f)
        val clamp=Shader.TileMode.CLAMP
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(night,tint(tone,night,.65f),sky,tint(sky,white,.65f),sea,night,night),floatArrayOf(0f,.23f,.47f,.54f,.56f,.85f,1f),clamp)
        canvas.drawPaint(p)
        p.shader=RadialGradient(.79f*w,.5f*h,.56f*h,intArrayOf(0xffffebce.toInt(),0x66ffdbc5,0x00ffd9c5),null,clamp)
        canvas.drawPaint(p)
        p.shader=null
        p.color=0xfffff2dc.toInt()
        canvas.drawCircle(w*.79f,h*.458f,h*.045f,p)
        for(i in 0..2){
            val path=Path()
            path.moveTo(0f,horizon)
            for(j in 0..160){
                val x=j/160f
                val wave=.046*sin(21*x+i*2.7)+.018*sin(53*x+2*i)+.01*sin(130*x+i)+.005*sin(316*x)
                val depth=.13-.035*i+wave+abs(.72-x)*.12
                path.lineTo(x*w,horizon-h*max(.005,depth*(1-.85*exp(-120*(x-.79).pow(2)))).toFloat())
            }
            path.lineTo(w,horizon);path.close()
            p.shader=LinearGradient(0f,h*.30f,0f,horizon,tint(sea,night,.45f),tint(sky,night,.24f+i*.29f),clamp)
            canvas.drawPath(path,p)
        }
        p.shader=LinearGradient(0f,0f,w*.72f,0f,intArrayOf(0xf306101f.toInt(),0xb506101f.toInt(),0x0006101f),null,clamp)
        canvas.drawPaint(p)
        p.shader=null
        p.strokeWidth=1f
        for(i in 1..16){
            p.color=Color.argb(35-i*2,220,237,255)
            val y=horizon+h*.001f*i*i
            canvas.drawLine(0f,y,w,y,p)
        }
        p.color=0x13ffffff
        for(i in -6..6)canvas.drawLine(.76f*w,horizon,w*(.76f+i*.37f),h,p)
        p.shader=RadialGradient(.67f*w,.645f*h,.36f*w,Color.argb(87,Color.red(sky),Color.green(sky),Color.blue(sky)),0,clamp)
        canvas.drawPaint(p)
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
