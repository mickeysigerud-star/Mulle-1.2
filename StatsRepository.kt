package se.mulle.kortspel.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MatchHistoryEntry(
    val date: String,
    val opponentText: String,
    val myScore: Int,
    val opponentScore: Int,
    val won: Boolean,
    val mode: String
)

data class PlayerStats(
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val hundraklubbenCount: Int = 0,
    val highestScore: Int = 0,
    val totalMulles: Int = 0,
    val totalTabbar: Int = 0,
    val history: List<MatchHistoryEntry> = emptyList()
)

class StatsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("mulle_stats_prefs", Context.MODE_PRIVATE)

    fun loadStats(): PlayerStats {
        val historyJson = prefs.getString("history_json", "[]") ?: "[]"
        val arr = JSONArray(historyJson)
        val list = mutableListOf<MatchHistoryEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                MatchHistoryEntry(
                    date = obj.getString("date"),
                    opponentText = obj.getString("opponentText"),
                    myScore = obj.getInt("myScore"),
                    opponentScore = obj.getInt("opponentScore"),
                    won = obj.getBoolean("won"),
                    mode = obj.optString("mode", "Bottar")
                )
            )
        }
        return PlayerStats(
            gamesPlayed = prefs.getInt("gamesPlayed", 0),
            wins = prefs.getInt("wins", 0),
            losses = prefs.getInt("losses", 0),
            hundraklubbenCount = prefs.getInt("hundraklubbenCount", 0),
            highestScore = prefs.getInt("highestScore", 0),
            totalMulles = prefs.getInt("totalMulles", 0),
            totalTabbar = prefs.getInt("totalTabbar", 0),
            history = list
        )
    }

    fun recordMatchResult(
        opponentText: String,
        myScore: Int,
        opponentScore: Int,
        won: Boolean,
        mullesInMatch: Int,
        tabbarInMatch: Int,
        mode: String
    ) {
        val current = loadStats()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val newEntry = MatchHistoryEntry(
            date = sdf.format(Date()),
            opponentText = opponentText,
            myScore = myScore,
            opponentScore = opponentScore,
            won = won,
            mode = mode
        )
        val updatedHistory = (listOf(newEntry) + current.history).take(50)
        val arr = JSONArray()
        updatedHistory.forEach { entry ->
            arr.put(JSONObject().apply {
                put("date", entry.date)
                put("opponentText", entry.opponentText)
                put("myScore", entry.myScore)
                put("opponentScore", entry.opponentScore)
                put("won", entry.won)
                put("mode", entry.mode)
            })
        }

        prefs.edit().apply {
            putInt("gamesPlayed", current.gamesPlayed + 1)
            putInt("wins", current.wins + if (won) 1 else 0)
            putInt("losses", current.losses + if (!won) 1 else 0)
            putInt("hundraklubbenCount", current.hundraklubbenCount + if (myScore >= 100 && won) 1 else 0)
            putInt("highestScore", maxOf(current.highestScore, myScore))
            putInt("totalMulles", current.totalMulles + mullesInMatch)
            putInt("totalTabbar", current.totalTabbar + tabbarInMatch)
            putString("history_json", arr.toString())
            apply()
        }
    }

    fun getPlayerName(): String = prefs.getString("player_name", "Spelare 1") ?: "Spelare 1"

    fun setPlayerName(name: String) {
        prefs.edit().putString("player_name", name.trim().ifEmpty { "Spelare 1" }).apply()
    }
}
