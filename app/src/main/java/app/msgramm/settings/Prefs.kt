package app.msgramm.settings

import android.content.Context

/** Simple app settings. Accent colour picker UI comes in a later step. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("msgramm", Context.MODE_PRIVATE)

    var accent: Int
        get() = sp.getInt("accent", 0xFF4FA3E8.toInt())
        set(value) {
            sp.edit().putInt("accent", value).apply()
        }
}
