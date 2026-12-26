package com.c1drive.dashboard

import kotlin.math.*

object Engine {
    val keys = listOf("speed","rpm","coolant","volts","load","throttle","intake","short","long")
    val commands = listOf("010D","010C","0105","ATRV","0104","0111","010F","0106","0107")
    val ratios = listOf(3.545,1.913,1.31,1.027,.85).map { 105 / (3.55*it) }
    fun gear(speed:Double, rpm:Double, scale:Double=1.0):String {
        if (speed<4 || rpm<550) return "N"
        val errors=ratios.map { abs(speed*1000/rpm/scale/it-1) }
        val closest=errors.minOrNull()!!
        return if(closest<.19) (1+errors.indexOf(closest)).toString() else "N"
    }
    // A speed-only cruising suggestion, never a measurement of the engaged gear.
    // Prefer the tallest gear allowing ~1700 rpm, with a small deadband for GPS jitter.
    fun suggestedGear(kmh:Double, scale:Double=1.0, previous:Int?=null):Int? {
        if(!kmh.isFinite() || kmh<5 || !scale.isFinite() || scale<=0)return null
        var result=1
        for(i in 1 until ratios.size){
            val threshold=ratios[i]*scale*1.7
            val margin=when { previous==null -> 0.0; previous>i -> -1.5; else -> 1.5 }
            if(kmh>=threshold+margin) result=i+1
        }
        return result
    }
    fun obdGear(active:Boolean, speed:Double, rpm:Double, speedAge:Long, rpmAge:Long, scale:Double):String? {
        if(!active || speedAge !in 0..3000 || rpmAge !in 0..3000 || !speed.isFinite() || !rpm.isFinite())return null
        return gear(speed,rpm,scale)
    }
    fun hintsEnabled(gear:String?, optedOut:Boolean=false)=gear!=null && !optedOut

    fun shift(g:String,rpm:Double)=when {
        g=="N" -> ""
        rpm>=2600 && g!="5" -> " ↑"
        rpm<1400 && g!="1" -> " ↓"
        else -> ""
    }
    fun shiftHint(gear:String,rpm:Double)=when(shift(gear,rpm)){
        " ↑" -> "↑ Shift up"
        " ↓" -> "↓ Shift down"
        else -> ""
    }
    private val voltage=Regex("""(?:ATRV\s*)?(\d{1,2}(?:\.\d+)?)\s*V\s*>?""")
    private val header=Regex("^(7E[89A-F]|18DAF1..)")
    private val hex=Regex("[0-9A-F]+")
    fun packets(raw:String):List<String>{
        val out=mutableListOf<String>()
        var pending=""
        var length=0
        var next=1
        for(line in raw.uppercase().split('\r','\n','>')){
            var s=line.replace(" ","").removePrefix("SEARCHING...")
            if(s.getOrNull(1)==':'){
                if(s[0]!='0'){
                    if(out.isNotEmpty() && hex.matches(s.drop(2))) out[out.lastIndex]+=s.drop(2)
                    continue
                }
                s=s.drop(2)
            }
            if(!hex.matches(s))continue
            if(header.containsMatchIn(s)){
                s=s.replaceFirst(header,"")
                if(s.length<2)continue
                val pci=s.take(2).toInt(16)
                when(pci shr 4){
                    0 -> {if(s.length<2+pci*2)continue; s=s.drop(2).take(pci*2)}
                    1 -> {if(s.length<4)continue; length=s.substring(1,4).toInt(16)*2; pending=s.drop(4);next=1;continue}
                    2 -> {
                        if(length==0 || pci!=32+next){ length=0;continue }
                        next=(next+1)%16
                        pending+=s.drop(2)
                        if(pending.length<length)continue
                        s=pending.take(length);length=0
                    }
                    else -> continue
                }
            }
            if(s.length%2==0)out.add(s)
        }
        return out
    }
    fun decode(i:Int,raw:String):Double?{
        if(i==3)return voltage.matchEntire(raw.uppercase().trim())?.groupValues?.get(1)?.toDoubleOrNull()
        val s=packets(raw).firstOrNull{it.startsWith("41"+commands[i].takeLast(2))} ?:return null
        if(s.length<6)return null
        val a=s.substring(4,6).toInt(16)
        return when(i){
            0 -> a.toDouble()
            1 -> if(s.length>=8)s.substring(4,8).toInt(16)/4.0 else null
            2,6 -> a-40.0
            4,5 -> a*100.0/255
            else -> (a-128)*100.0/128
        }
    }
    fun codes(raw:String):List<String>?{
        var valid=false
        val result=linkedSetOf<String>()
        for(packet in packets(raw)){
            if(!packet.startsWith("43") || packet.length<4)continue
            var body=packet.drop(2)
            if(body.length%4==2){
                val n=body.take(2).toInt(16)*4
                if(body.length<2+n)continue
                body=body.drop(2).take(n)
            }
            valid=true
            for(word in body.chunked(4)){
                if(word=="0000")continue
                val n=word.first().digitToInt(16)
                result.add("${"PCBU"[n/4]}${n%4}"+word.drop(1))
            }
        }
        return if(valid)result.toList() else null
    }
    fun simulate(t:Double,hot:Boolean):DoubleArray{
        val time=t%64
        val speed=when {
            time<5 -> 0.0
            time<34 -> (time-5)*3
            time<47 -> 87+sin(time)
            else -> (64-time)*87/17
        }
        val g=listOf(22,41,60,78).count{speed>it}
        val rpm=max(820+sin(time*2)*21,speed*1000/ratios[g])
        val throttle=when{speed==0.0 -> 3.0;time<34 -> 44+sin(time)*8;time<47 -> 21.0;else -> 4.0}
        return doubleArrayOf(speed,rpm,if(hot)108.0 else 89+sin(time/9)*3,14.1+sin(time)/10,throttle*1.35,throttle,29+sin(time/6),sin(time*2)*4,1.56)
    }
}
