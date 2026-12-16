package com.hark.neokey

import android.content.Context

/** Catalog of quick features the two toolbar arrows can hold (5 each). Ids < 100 are "more" panel items. */
object Features {
    const val EMOJI = 100
    const val LANG = 101
    const val MIC = 102
    const val SETTINGS = 103
    const val MORE = 104
    const val SLOTS = 5

    /** {id, icon, Arabic label} in the order the picker lists them. */
    @JvmField
    val ALL: Array<Array<Any>> = arrayOf(
            arrayOf(5, "paste", "الحافظة"), arrayOf(EMOJI, "mood", "الإيموجي"), arrayOf(LANG, "globe", "تغيير اللغة"),
            arrayOf(MIC, "mic", "الكتابة بالصوت"), arrayOf(SETTINGS, "tune", "الإعدادات"), arrayOf(MORE, "tools", "كل الأدوات"),
            arrayOf(0, "edit", "تحرير"), arrayOf(1, "chat", "عبارات"), arrayOf(2, "sparkle", "زخرفة"), arrayOf(3, "hand", "يد واحدة"),
            arrayOf(4, "height", "الحجم"), arrayOf(6, "palette", "الثيمات"), arrayOf(7, "keyboard", "تبديل الكيبورد"),
            arrayOf(8, "hide", "إخفاء"), arrayOf(9, "spell", "تصحيح اللغة"), arrayOf(10, "calc", "احسب"), arrayOf(11, "calendar", "هجري"),
            arrayOf(12, "translate", "ترجمة"), arrayOf(13, "volume", "استمع"), arrayOf(14, "numbers", "الأرقام"),
            arrayOf(15, "incognito", "وضع التخفي"), arrayOf(16, "case", "حالة الأحرف"), arrayOf(17, "undo", "تراجع"),
            arrayOf(18, "search", "بحث"), arrayOf(19, "share", "مشاركة"), arrayOf(20, "edit_note", "مساعد المراسلات"),
            arrayOf(21, "text_increase", "تكبير المفاتيح"), arrayOf(22, "contrast", "تباين عالٍ"), arrayOf(23, "motion_off", "تقليل الحركة"),
    )

    const val DEF_RIGHT = "5,100,101,102,103"
    const val DEF_LEFT = "0,2,12,10,17"

    @JvmStatic
    fun index(id: Int): Int {
        for (i in ALL.indices) if ((ALL[i][0] as Int) == id) return i
        return -1
    }

    @JvmStatic
    fun icon(id: Int): String {
        val i = index(id)
        return if (i < 0) "tools" else ALL[i][1] as String
    }

    @JvmStatic
    fun label(id: Int): String {
        val i = index(id)
        return if (i < 0) "" else L.t(ALL[i][2] as String)
    }

    @JvmStatic
    fun parse(s: String?, def: String): IntArray {
        val out = IntArray(SLOTS)
        val p = (s ?: def).split(",")
        val d = def.split(",")
        for (i in 0 until SLOTS) {
            val v: Int = try {
                Integer.parseInt(if (i < p.size) p[i].trim() else d[i])
            } catch (e: Exception) {
                Integer.parseInt(d[i])
            }
            out[i] = if (index(v) < 0) Integer.parseInt(d[i]) else v
        }
        return out
    }

    @JvmStatic
    fun right(c: Context): IntArray = parse(Theme.prefs(c).getString("arrow_r", null), DEF_RIGHT)

    @JvmStatic
    fun left(c: Context): IntArray = parse(Theme.prefs(c).getString("arrow_l", null), DEF_LEFT)

    @JvmStatic
    fun on(c: Context): Boolean = Theme.prefs(c).getBoolean("arrows", true)

    @JvmStatic
    fun save(c: Context, right: Boolean, ids: IntArray) {
        val b = StringBuilder()
        for (i in ids.indices) {
            if (i > 0) b.append(',')
            b.append(ids[i])
        }
        Theme.prefs(c).edit().putString(if (right) "arrow_r" else "arrow_l", b.toString()).apply()
    }
}
