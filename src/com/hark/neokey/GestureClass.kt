package com.hark.neokey

/** Classifies finished single-pointer paths. The view still owns rendering and input routing. */
internal object GestureClass {
    enum class Out { NONE, TAP, SWIPE_UP, SWIPE_DOWN, SWIPE_LEFT, SWIPE_RIGHT, GLIDE }

    const val ACT_ALT = "alt"
    const val ACT_MARK = "mark"
    const val ACT_REPEAT = "repeat"
    const val ACT_PREVIOUS = "previous"
    const val DOMINANCE = 1.4f
    const val MIN_DP = 18f

    class Map(
        @JvmField val up: String?, @JvmField val down: String?,
        @JvmField val left: String?, @JvmField val right: String?
    ) {
        companion object {
            @JvmStatic fun defaults() = Map(ACT_ALT, ACT_MARK, ACT_PREVIOUS, ACT_REPEAT)
            @JvmStatic fun disabled() = Map(null, null, null, null)
        }
    }

    /** A second letter always wins as a glide; ambiguous diagonals never resolve to a swipe. */
    @JvmStatic
    fun classify(letterKeysVisited: Int, dx: Float, dy: Float, keyW: Float, keyH: Float, dp: Float, m: Map?): Out {
        if (letterKeysVisited >= 2) return Out.GLIDE
        val ax = Math.abs(dx)
        val ay = Math.abs(dy)
        val needX = Math.max(keyW * 0.5f, MIN_DP * dp)
        val needY = Math.max(keyH * 0.5f, MIN_DP * dp)
        if (ay >= needY && ay >= ax * DOMINANCE) {
            if (dy < 0f) return if (m!!.up != null) Out.SWIPE_UP else Out.NONE
            return if (m!!.down != null) Out.SWIPE_DOWN else Out.NONE
        }
        if (ax >= needX && ax >= ay * DOMINANCE) {
            if (dx > 0f) return if (m!!.right != null) Out.SWIPE_RIGHT else Out.NONE
            return if (m!!.left != null) Out.SWIPE_LEFT else Out.NONE
        }
        return if (ax < needX && ay < needY) Out.TAP else Out.NONE
    }

    @JvmStatic
    fun action(out: Out?, m: Map?): String? = when (out!!) {
        Out.SWIPE_UP -> m!!.up
        Out.SWIPE_DOWN -> m!!.down
        Out.SWIPE_LEFT -> m!!.left
        Out.SWIPE_RIGHT -> m!!.right
        else -> null
    }
}
