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

class Glyph(ctx:Context,icon:String,val color:Int):View(ctx){
    private var icon=icon
    private var boundKey:String?=null
    private var mask:Bitmap?=null
    private val destination=RectF(1f,1f,23f,23f)
    private val ink by lazy { Paint(Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter=PorterDuffColorFilter(this@Glyph.color,PorterDuff.Mode.SRC_IN)
    } }
    fun bind(value:String,key:String?){
        if(icon!=value || boundKey!=key){ icon=value; boundKey=key; mask=null; invalidate() }
    }
    fun showMask(key:String,image:Bitmap){
        if(boundKey==key && mask!==image){ mask=image; invalidate() }
    }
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
        mask?.let { c.drawBitmap(it,null,destination,ink); return }
        when(icon){
            "Wifi" -> {
                for(r in listOf(6f,11f,16f))c.drawArc(12-r,20-r,12+r,20+r,228f,84f,false,pen)
                ring(12,19,1f)
            }
            "Bluetooth" -> {line(6,6,18,17);line(18,17,11,22);line(11,22,11,2);line(11,2,18,7);line(18,7,6,18)}
            "Sun" -> {ring(12,12,4.7f);repeat(8){line(12,2,12,4);c.rotate(45f,12f,12f)}}
            "Moon" -> c.drawPath(Path().apply{
                moveTo(21f,14f);cubicTo(17f,26f,0f,21f,3f,10f)
                quadTo(4f,4f,10f,3f);cubicTo(7f,10f,14f,17f,21f,14f);close()
            },pen)
            "Volume" -> {
                line(2,9,6,9);line(6,9,11,5);line(11,5,11,19);line(11,19,6,15);line(6,15,2,15);line(2,15,2,9)
                c.drawArc(5f,6f,17f,18f,-36f,72f,false,pen)
                c.drawArc(1f,2f,21f,22f,-38f,76f,false,pen)
            }
            "Clean" -> {
                c.drawPath(Path().apply{
                    moveTo(10f,5f);quadTo(11f,12f,18f,13f);quadTo(11f,14f,10f,21f)
                    quadTo(9f,14f,2f,13f);quadTo(9f,12f,10f,5f);close()
                },pen)
                line(19,2,19,8);line(16,5,22,5);line(20,17,20,21);line(18,19,22,19)
            }
            "Car" -> {
                box(2,10,20,9,3f);line(3,11,6,5);line(6,5,18,5);line(18,5,21,11)
                line(5,14,8,14);line(16,14,19,14);line(5,19,5,21);line(19,19,19,21)
            }
            "Layout" -> {box(2,4,20,16,3f);line(10,4,10,20);line(10,12,22,12)}
            "Paint" -> {ring(8,9,5f);ring(16,9,5f);ring(12,16,5f)}
            "Info" -> {ring(12,12,10f);line(12,11,12,17);ring(12,7,.6f)}
            "Chevron" -> {line(9,6,15,12);line(15,12,9,18)}
            "Calculator" -> {
                box(4,2,16,20,3f);line(8,7,16,7)
                for(x in 8..16 step 4)for(y in 12..17 step 5)ring(x,y,.4f)
            }
            "Calendar" -> {box(2,5,20,17,3f);line(7,2,7,7);line(17,2,17,7);line(2,10,22,10);line(7,15,10,15)}
            "Contacts" -> {ring(12,7,4.5f);c.drawArc(3f,14f,21f,28f,180f,180f,false,pen)}
            "Gallery" -> {box(2,3,20,18,3f);ring(8,9,2f);line(5,21,15,11);line(15,11,22,18)}
            "Messages" -> {box(2,3,20,15,4f);line(6,18,6,22);line(6,22,12,18);line(7,9,17,9);line(7,13,13,13)}
            "Mail" -> {box(2,5,20,15,3f);line(3,7,12,14);line(12,14,21,7)}
            "Browser" -> {ring(12,12,10f);c.drawOval(8f,2f,16f,22f,pen);line(2,12,22,12)}
            "Search" -> {ring(10,10,7.5f);line(16,16,22,22)}
            "Video" -> {box(2,4,20,16,3f);line(10,9,10,15);line(10,9,15,12);line(10,15,15,12)}
            "Projection" -> {box(2,3,20,15,3f);line(8,22,16,22);line(12,18,12,22);line(8,13,12,8);line(12,8,16,13)}
            "Road" -> {line(7,3,3,21);line(17,3,21,21);line(12,4,12,8);line(12,13,12,19)}
            "Expand" -> {line(5,19,18,6);line(7,6,18,6);line(18,6,18,17)}
            "Media" -> {line(3,10,3,15);line(7,6,7,18);line(12,2,12,22);line(17,8,17,16);line(21,10,21,14)}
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
            "Shift" -> {
                pen.strokeWidth=2.8f
                line(12,21,12,4);line(5,11,12,4);line(19,11,12,4)
            }
            "Maps" -> {
                c.drawPath(Path().apply{
                    moveTo(12f,22f)
                    cubicTo(10f,19f,4f,14f,4f,9f)
                    cubicTo(4f,-1f,20f,-1f,20f,9f)
                    cubicTo(20f,14f,14f,19f,12f,22f)
                    close()
                },pen)
                ring(12,9,3f)
            }
            else -> {
                box(2,2,20,20,5f)
                if(icon.startsWith("Initial")){
                    pen.style=Paint.Style.FILL
                    pen.textAlign=Paint.Align.CENTER
                    pen.textSize=13f
                    c.drawText(icon,7,icon.length,12f,12f-(pen.ascent()+pen.descent())/2,pen)
                }else{line(8,12,16,12);line(12,8,12,16)}
            }
        }
        pen.style=Paint.Style.STROKE;pen.strokeWidth=1.65f
    }
}

class Chart(ctx:Context,val accent:Int):View(ctx){
    var values=emptyList<Double>()
    var limit=100.0
    var rpm=false
    var light=false
    var signed=false
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND}
    override fun onDraw(c:Canvas){
        val h=height.toFloat();val w=width.toFloat()
        if(rpm){
            pen.strokeWidth=h*.09f
            pen.color=if(light)0x30182339 else 0x40ffffff
            val v=(values.lastOrNull() ?:0.0).toFloat()
            val r=RectF(.06f*w,.08f*h,.94f*w,1.91f*h)
            c.drawArc(r,190f,160f,false,pen)
            pen.color=if(v>5500)Appearance(light,false).danger else accent
            c.drawArc(r,190f,160f*(v/7000f).coerceIn(0f,1f),false,pen)
            return
        }
        pen.strokeWidth=1f;pen.color=if(light)0x30182339 else 0x30ffffff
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

// Seamless cyclorama with a broad, paint-tinted softbox behind the vehicle.
class Showroom(ctx:Context, private val tone:Int, private val day:Boolean, private val wide:Boolean=false):View(ctx) {
    private val light = Paint(Paint.DITHER_FLAG)
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        if(w<=0 || h<=0)return
        val base=if(day)0xffe6e9ef.toInt() else 0xff101215.toInt()
        val center=if(day)white else tint(0xff45494f.toInt(),tone,.21f)
        val middle=tint(base,tone,if(day).035f else .06f)
        light.shader=RadialGradient(w*(if(wide).68f else .49f),h*.44f,w*.55f,
            intArrayOf(center,middle,base),floatArrayOf(.06f,.61f,1f),Shader.TileMode.CLAMP)
    }
    override fun onDraw(canvas:Canvas)=canvas.drawPaint(light)
}

class SpeedLine(ctx:Context,private val accent:Int,private val day:Boolean):View(ctx){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
    private var speed=0f
    private var target=-1
    private var animator:android.animation.ValueAnimator?=null
    override fun onDetachedFromWindow(){
        animator?.cancel()
        super.onDetachedFromWindow()
    }
    fun update(value:Double){
        val next=if(value.isFinite())value.roundToInt().coerceIn(0,160) else 0
        if(target==next)return
        animator?.cancel()
        if(target<0 || !value.isFinite() || next==0){
            speed=next.toFloat()
            invalidate()
        }else{
            animator=android.animation.ValueAnimator.ofFloat(speed,next.toFloat()).apply{
                duration=155
                interpolator=android.view.animation.DecelerateInterpolator()
                addUpdateListener{speed=it.animatedValue as Float;invalidate()}
                start()
            }
        }
        target=next
    }
    override fun onDraw(canvas:Canvas){
        val mid=height*.5f
        pen.strokeWidth=height*.25f
        pen.color=if(day)0x29182234 else 0x36ffffff
        canvas.drawLine(2f,mid,width-2f,mid,pen)
        pen.color=accent
        val end=3f+(width-6f)*speed/160f
        canvas.drawLine(3f,mid,end,mid,pen)
        canvas.drawCircle(end,mid,height*.23f,pen)
    }
}

// A tip, not the gear engaged. The underlying text is available to accessibility services.
internal class GearTipSpan(private val height:Float):android.text.style.ReplacementSpan(){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        strokeCap=Paint.Cap.ROUND
        typeface=Typeface.DEFAULT_BOLD
        textAlign=Paint.Align.CENTER
    }
    override fun getSize(paint:Paint,text:CharSequence,start:Int,end:Int,fm:Paint.FontMetricsInt?):Int{
        fm?.apply{
            val mid=(paint.ascent()+paint.descent())*.5f
            ascent=floor(mid-height/2).toInt()
            descent=ceil(mid+height/2).toInt()
            top=ascent
            bottom=descent
        }
        return ceil(height*2.2f).toInt()
    }
    override fun draw(c:Canvas,text:CharSequence,start:Int,end:Int,x:Float,top:Int,y:Int,bottom:Int,paint:Paint){
        c.save()
        c.translate(x,(top+bottom-height)*.5f)
        val unit=height/40f
        c.scale(unit,unit)
        pen.style=Paint.Style.FILL
        pen.color=0xff1859bd.toInt()
        c.drawRoundRect(0f,0f,88f,40f,20f,20f,pen)
        pen.color=Color.WHITE
        pen.textSize=29f
        c.drawText(text,end-1,end,65f,20f-(pen.ascent()+pen.descent())*.5f,pen)
        pen.style=Paint.Style.STROKE
        // A manual shift gate points to the suggested gear. GPS cannot infer up/down.
        pen.strokeWidth=2.35f
        c.drawLine(13f,20f,31f,20f,pen)
        c.drawLine(13f,11f,13f,29f,pen)
        c.drawLine(22f,14f,22f,29f,pen)
        c.drawLine(31f,11f,31f,29f,pen)
        pen.style=Paint.Style.FILL
        c.drawCircle(22f,11.5f,3.4f,pen)
        pen.style=Paint.Style.STROKE
        c.drawLine(41f,15f,46f,20f,pen)
        c.drawLine(46f,20f,41f,25f,pen)
        c.restore()
    }
}
