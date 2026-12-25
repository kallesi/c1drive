package com.c1drive.dashboard

/** Explicit component selection always takes priority over receiver discovery. */
enum class PrimaryStyle(val label:String) {
    CARPLAY("CarPlay"), ANDROID_AUTO("Android Auto"), APP("App icon"), TEXT("Text only");

    fun title(appName:String?) = when(this){
        CARPLAY, ANDROID_AUTO -> label
        APP, TEXT -> appName ?: "Choose app"
    }

    fun receiverRank(name:String, id:String):Int {
        val normalized=name.lowercase().filter(Char::isLetterOrDigit)
        val pkg=id.substringBefore('/').substringAfterLast('.').lowercase()
        val cp=normalized.startsWith("cplink") || pkg.endsWith("cplink")
        if(this != ANDROID_AUTO) return if(cp) 0 else -1
        return when {
            normalized=="androidauto" || pkg=="androidauto" -> 0
            normalized.startsWith("headunitreloaded") -> 1
            normalized.startsWith("zlink") || normalized.startsWith("tlink") -> 2
            cp -> 3
            else -> -1
        }
    }

    companion object {
        fun restore(saved:String,custom:Boolean)=values().find{it.name==saved}
            ?: if(custom) APP else CARPLAY
    }
}
