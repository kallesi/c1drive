package com.c1drive.dashboard

/** The original layout preference combined palette and dashboard geometry. */
internal data class Appearance(val light:Boolean,val wide:Boolean) {
    companion object {
        fun restore(layout:String,theme:String?,format:String?)=Appearance(
            light=(theme ?: layout)=="Light",
            wide=(format ?: layout)=="Wide"
        )
    }
    val text get()=if(light)0xff162039.toInt() else 0xffffffff.toInt()
    val secondary get()=if(light)0xff485771.toInt() else 0xffb5c3d6.toInt()
    val surface get()=if(light)0xfff6f8ff.toInt() else 0xff151c28.toInt()
    val selectedText get()=if(light)0xffffffff.toInt() else 0xff050b14.toInt()
    val danger get()=if(light)0xffae281b.toInt() else 0xffff6f55.toInt()
    fun highlight(accent:Int)=if(light)0xff1455cb.toInt() else accent
}
