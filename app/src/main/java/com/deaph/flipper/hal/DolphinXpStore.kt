package com.deaph.flipper.hal

import android.content.Context

data class DolphinStats(
    val xp: Int = 0,
    val level: Int = 1,
    val mood: String = "Heureux",
    val snakeHighScore: Int = 0,
    val name: String = "Flipper"
) {
    val nextLevelXp: Int get() = when (level) {
        1 -> 300
        2 -> 900
        else -> 2000
    }
}

class DolphinXpStore(context: Context) {

    private val prefs = context.getSharedPreferences("deaph_dolphin_prefs", Context.MODE_PRIVATE)

    fun load(): DolphinStats {
        val xp = prefs.getInt("xp", 0)
        val lvl = levelForXp(xp)
        val name = prefs.getString("name", "Flipper") ?: "Flipper"
        val hs = prefs.getInt("snake_hs", 0)
        val mood = when {
            xp >= 900 -> "Légende"
            xp >= 300 -> "Motivé"
            xp >= 50 -> "Prêt"
            else -> "Curieux"
        }
        return DolphinStats(xp = xp, level = lvl, mood = mood, snakeHighScore = hs, name = name)
    }

    fun addXp(amount: Int): DolphinStats {
        val next = (prefs.getInt("xp", 0) + amount).coerceAtLeast(0)
        prefs.edit().putInt("xp", next).apply()
        return load()
    }

    fun updateSnakeHighScore(score: Int): DolphinStats {
        val cur = prefs.getInt("snake_hs", 0)
        if (score > cur) prefs.edit().putInt("snake_hs", score).apply()
        return load()
    }

    fun setName(name: String): DolphinStats {
        val clean = name.trim().take(12).ifBlank { "Flipper" }
        prefs.edit().putString("name", clean).apply()
        return load()
    }

    private fun levelForXp(xp: Int): Int = when {
        xp >= 900 -> 3
        xp >= 300 -> 2
        else -> 1
    }
}
