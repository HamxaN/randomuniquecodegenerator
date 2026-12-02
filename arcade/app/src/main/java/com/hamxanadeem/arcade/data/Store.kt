package com.hamxanadeem.arcade.data

import android.content.Context
import androidx.core.content.edit
import com.hamxanadeem.arcade.game.GameKind

/** Best scores, puzzle progress and settings, saved on this phone. */
object Store {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("arcade", Context.MODE_PRIVATE)

    fun best(c: Context, k: GameKind): Int = p(c).getInt("best_${k.name}", if (k.puzzle) 1 else 0)

    /** Saves [score] if it beats the best; returns true for a new best. */
    fun submit(c: Context, k: GameKind, score: Int): Boolean {
        if (score <= best(c, k)) return false
        p(c).edit { putInt("best_${k.name}", score) }
        return true
    }

    /** The level a puzzle is on. */
    fun level(c: Context, k: GameKind): Int = p(c).getInt("level_${k.name}", 1)
    fun setLevel(c: Context, k: GameKind, v: Int) = p(c).edit {
        putInt("level_${k.name}", v)
        if (v > best(c, k)) putInt("best_${k.name}", v)
    }

    fun runs(c: Context): Int = p(c).getInt("runs", 0)
    fun addRun(c: Context) = p(c).edit { putInt("runs", runs(c) + 1) }

    fun sound(c: Context): Boolean = p(c).getBoolean("sound", true)
    fun setSound(c: Context, v: Boolean) = p(c).edit { putBoolean("sound", v) }

    fun haptics(c: Context): Boolean = p(c).getBoolean("haptics", true)
    fun setHaptics(c: Context, v: Boolean) = p(c).edit { putBoolean("haptics", v) }

    fun adsRemoved(c: Context): Boolean = p(c).getBoolean("no_ads", false)
    fun setAdsRemoved(c: Context, v: Boolean) = p(c).edit { putBoolean("no_ads", v) }
}
