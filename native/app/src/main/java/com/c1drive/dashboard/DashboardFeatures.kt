package com.c1drive.dashboard

/** Visual preferences only. Diagnostics and location keep their own opt-ins. */
internal data class DashboardFeatures(
    val advanced:Boolean=false,
    private val logoOnly:Boolean=false,
    private val fixed:Boolean=false,
    private val hideMedia:Boolean=false
) {
    val model get()=!advanced || !logoOnly
    val orbit get()=model && (!advanced || !fixed)
    val media get()=!advanced || !hideMedia
}
