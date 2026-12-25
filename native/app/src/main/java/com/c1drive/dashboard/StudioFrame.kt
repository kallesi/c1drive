package com.c1drive.dashboard

// Dimensions and tire contact points in studio artwork pixels.
internal data class StudioFrame(
    val top: Int, val bottom: Int,
    val rearX: Int, val rearY: Int, val frontY: Int, val farY: Int
) {
    companion object {
        const val WIDTH = 1254
        const val SPLIT_X = 650
        const val LEFT_SEAM = 618
        const val RIGHT_SEAM = 652

        fun forCar(model: String, five: Boolean): StudioFrame = when (model) {
            "107" -> if (five) StudioFrame(0,627,178,549,610,565)
                     else StudioFrame(627,1254,178,550,611,565)
            "Aygo" -> if (five) StudioFrame(0,627,165,562,614,577)
                      else StudioFrame(627,1254,166,563,615,577)
            else -> if (five) StudioFrame(0,RIGHT_SEAM,124,584,644,605)
                    else StudioFrame(LEFT_SEAM,1254,126,585,635,603)
        }
    }
}
