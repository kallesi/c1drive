package com.c1drive.dashboard

/** Resolve once per launcher activity, outside grid binding and drawing. */
internal fun appGlyph(name:String,id:String):String {
    val label=name.lowercase().filter(Char::isLetterOrDigit)
    val pkg=id.substringBefore('/').substringAfterLast('.').lowercase()
    fun matches(vararg keys:String)=keys.any { label==it || pkg==it }
    return when {
        matches("calculator","calculator2") -> "Calculator"
        matches("calendar","calendarapp") -> "Calendar"
        matches("clock","deskclock","alarmclock") -> "Clock"
        matches("files","filemanager","documentsui","downloads") -> "Files"
        matches("contacts","people") -> "Contacts"
        matches("camera","camera2","dvr","dashcam","reversecamera") -> "Camera"
        matches("gallery","gallery3d","photos") -> "Gallery"
        matches("maps","navigation","waze","navigator","amap","herewego") -> "Maps"
        matches("music","btmusic","bluetoothmusic","spotify","youtubemusic","audio","audioplayer") -> "Media"
        matches("phone","btcall","dialer","bluetooth","btphone") -> "Phone"
        matches("radio","fmradio","dab","fm") -> "Radio"
        matches("settings","carsettings","systemsettings") -> "Settings"
        matches("carinfo","vehicle","obd","torque") -> "Drive"
        matches("messaging","messages","mms","whatsapp","telegram") -> "Messages"
        matches("email","mail","gmail","gm") -> "Mail"
        matches("browser","chrome","firefox","webviewshell","webviewbrowsertester") -> "Browser"
        matches("search","quicksearchbox","googlequicksearchbox") -> "Search"
        matches("video","youtube","videoplayer","vlc") -> "Video"
        matches("cplink","zlink","tlink","carplay","androidauto","autokit","carlink") -> "Projection"
        else -> name.firstOrNull(Char::isLetterOrDigit)?.let { "Initial${it.uppercaseChar()}" } ?: "Apps"
    }
}
