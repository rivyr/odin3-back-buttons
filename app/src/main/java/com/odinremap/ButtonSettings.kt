package com.odinremap

import android.content.Context
import android.view.KeyEvent

/** A button the back paddles can be mapped to. */
data class Key(val label: String, val code: Int)

/** A named M1/M2 pair. */
data class Profile(val name: String, val m1: Int, val m2: Int)

object ButtonSettings {
    private const val KEY_M1 = "remap_custom_to_m1_value"
    private const val KEY_M2 = "remap_custom_to_m2_value"

    /** Value written for "no mapping". */
    const val NONE = KeyEvent.KEYCODE_UNKNOWN

    val KEYS = listOf(
        Key("Off", NONE),
        Key("A", KeyEvent.KEYCODE_BUTTON_A),
        Key("B", KeyEvent.KEYCODE_BUTTON_B),
        Key("X", KeyEvent.KEYCODE_BUTTON_X),
        Key("Y", KeyEvent.KEYCODE_BUTTON_Y),
        Key("L1", KeyEvent.KEYCODE_BUTTON_L1),
        Key("R1", KeyEvent.KEYCODE_BUTTON_R1),
        Key("L2", KeyEvent.KEYCODE_BUTTON_L2),
        Key("R2", KeyEvent.KEYCODE_BUTTON_R2),
        Key("L3", KeyEvent.KEYCODE_BUTTON_THUMBL),
        Key("R3", KeyEvent.KEYCODE_BUTTON_THUMBR),
        Key("Start", KeyEvent.KEYCODE_BUTTON_START),
        Key("Select", KeyEvent.KEYCODE_BUTTON_SELECT),
        Key("D-pad up", KeyEvent.KEYCODE_DPAD_UP),
        Key("D-pad down", KeyEvent.KEYCODE_DPAD_DOWN),
        Key("D-pad left", KeyEvent.KEYCODE_DPAD_LEFT),
        Key("D-pad right", KeyEvent.KEYCODE_DPAD_RIGHT),
        Key("Back", KeyEvent.KEYCODE_BACK),
    )

    private val ALLOWED = KEYS.map { it.code }.toSet()

    fun label(code: Int): String = KEYS.firstOrNull { it.code == code }?.label ?: "key $code"

    val DEFAULT_PROFILES = listOf(
        Profile("L3 / B", KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_B),
        Profile("A / R3", KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_THUMBR),
        Profile("L3 / A", KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_A),
        Profile("Off", NONE, NONE),
    )

    /** Current (m1, m2) as stored in the system settings. Blocking: call off the main thread. */
    fun read(): Pair<Int?, Int?> =
        PServer.run("settings get system $KEY_M1").toIntOrNull() to
            PServer.run("settings get system $KEY_M2").toIntOrNull()

    /** Writes both mappings. Only key codes from [KEYS] are ever accepted. Blocking. */
    fun apply(p: Profile) {
        require(p.m1 in ALLOWED && p.m2 in ALLOWED) { "Unsupported key code" }
        PServer.run("settings put system $KEY_M1 ${p.m1}")
        PServer.run("settings put system $KEY_M2 ${p.m2}")
        val (m1, m2) = read()
        if (m1 != p.m1 || m2 != p.m2) {
            throw PServer.Unavailable("Setting didn't stick (now M1=$m1, M2=$m2)")
        }
    }

    // ---- saved profiles ----

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("profiles", Context.MODE_PRIVATE)

    fun loadProfiles(ctx: Context): List<Profile> {
        val raw = prefs(ctx).getString("list", null) ?: return DEFAULT_PROFILES
        val list = raw.lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 3) return@mapNotNull null
            val m1 = parts[1].toIntOrNull() ?: return@mapNotNull null
            val m2 = parts[2].toIntOrNull() ?: return@mapNotNull null
            Profile(parts[0], m1, m2)
        }
        return list.ifEmpty { DEFAULT_PROFILES }
    }

    fun saveProfiles(ctx: Context, list: List<Profile>) {
        val raw = list.joinToString("\n") { p ->
            val name = p.name.replace(Regex("[\\t\\n\\r]"), " ").trim().ifEmpty { "Profile" }
            "$name\t${p.m1}\t${p.m2}"
        }
        prefs(ctx).edit().putString("list", raw).apply()
    }

    fun resetProfiles(ctx: Context) {
        prefs(ctx).edit().remove("list").apply()
    }

    /** Index of the saved profile matching the current mapping, or -1. */
    fun matchIndex(list: List<Profile>, m1: Int?, m2: Int?): Int =
        list.indexOfFirst { it.m1 == m1 && it.m2 == m2 }
}
