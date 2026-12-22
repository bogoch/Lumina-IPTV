package com.example.widget

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The widget's own small copy of the followed teams' matches, so it never has to load anything. */
internal object NextMatchStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("next_match_widget", Context.MODE_PRIVATE)

    fun read(context: Context): WidgetSnapshot? = prefs(context).getString("snapshot", null)?.let(::decode)

    fun write(context: Context, snapshot: WidgetSnapshot) {
        prefs(context).edit().putString("snapshot", encode(snapshot)).apply()
    }

    fun daysLog(context: Context) = object : NextMatchDays.Log {
        override suspend fun read(): NextMatchDays.LastLoad? = withContext(Dispatchers.IO) {
            val p = prefs(context)
            p.getString("daysFor", null)?.let { NextMatchDays.LastLoad(p.getLong("daysAt", 0L), it) }
        }

        override suspend fun write(load: NextMatchDays.LastLoad) = withContext(Dispatchers.IO) {
            prefs(context).edit().putLong("daysAt", load.atMs).putString("daysFor", load.followed).apply()
        }
    }

    fun encode(snapshot: WidgetSnapshot): String = JSONObject()
        .put("hasTeams", snapshot.hasTeams)
        .put("matches", JSONArray(snapshot.matches.map {
            JSONObject()
                .put("id", it.eventId).put("home", it.homeTeam).put("away", it.awayTeam)
                .put("homeName", it.homeName).put("awayName", it.awayName).put("kickoff", it.kickoffMs)
                .put("inPlay", it.inPlay).put("over", it.over).put("channel", it.channel)
                .put("league", it.league)
        }))
        .toString()

    fun decode(raw: String): WidgetSnapshot? = runCatching {
        val root = JSONObject(raw)
        val list = root.getJSONArray("matches")
        WidgetSnapshot(root.getBoolean("hasTeams"), List(list.length()) { i ->
            val m = list.getJSONObject(i)
            WidgetMatch(
                m.getString("id"), m.getString("home"), m.getString("away"), m.getString("homeName"),
                m.getString("awayName"), m.getLong("kickoff"), m.getBoolean("inPlay"), m.getBoolean("over"),
                m.getString("channel"), m.optString("league")
            )
        })
    }.getOrNull()
}
