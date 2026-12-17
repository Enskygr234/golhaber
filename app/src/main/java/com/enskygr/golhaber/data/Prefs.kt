package com.enskygr.golhaber.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Gol bildirimi kapsamı. */
object GoalMode {
    const val OFF = 0
    const val FAVORITES = 1
    const val ALL = 2
}

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("golhaber", Context.MODE_PRIVATE)

    var goalMode: Int
        get() = sp.getInt("goalMode", GoalMode.FAVORITES)
        set(v) = sp.edit().putInt("goalMode", v).apply()

    var notifyTransfer: Boolean
        get() = sp.getBoolean("notifyTransfer", true)
        set(v) = sp.edit().putBoolean("notifyTransfer", v).apply()

    var notifyFinal: Boolean
        get() = sp.getBoolean("notifyFinal", true)
        set(v) = sp.edit().putBoolean("notifyFinal", v).apply()

    /** whistle | crowd | classic */
    var sound: String
        get() = sp.getString("sound", "whistle") ?: "whistle"
        set(v) = sp.edit().putString("sound", v).apply()

    var favoriteTeams: Set<String>
        get() = sp.getStringSet("favTeams", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("favTeams", v.toSet()).apply()

    var followedMatches: Set<String>
        get() = sp.getStringSet("followed", emptySet())?.toSet() ?: emptySet()
        set(v) = sp.edit().putStringSet("followed", v.toSet()).apply()

    var leagues: Set<String>
        get() = sp.getStringSet("leagues", null)?.toSet() ?: Leagues.defaults
        set(v) = sp.edit().putStringSet("leagues", v.toSet()).apply()

    /** 0 = telefon ayarı, 1 = açık, 2 = koyu */
    var theme: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()

    /** Favori takımların ESPN kimlikleri: ad -> takım. */
    var teamRefs: Map<String, TeamRef>
        get() {
            val o = runCatching { JSONObject(sp.getString("teamRefs", "{}") ?: "{}") }.getOrElse { JSONObject() }
            return o.keys().asSequence().mapNotNull { k ->
                val t = o.optJSONObject(k) ?: return@mapNotNull null
                k to TeamRef(t.optString("id"), t.optString("name"), t.optString("league"), t.optString("logo"))
            }.toMap()
        }
        set(v) {
            val o = JSONObject()
            v.forEach { (k, t) -> o.put(k, JSONObject().put("id", t.id).put("name", t.name).put("league", t.league).put("logo", t.logo)) }
            sp.edit().putString("teamRefs", o.toString()).apply()
        }

    var savedNews: List<NewsItem>
        get() {
            val a = runCatching { JSONArray(sp.getString("savedNews", "[]") ?: "[]") }.getOrElse { JSONArray() }
            return (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                NewsItem(
                    title = o.optString("t"), source = o.optString("s"), link = o.optString("l"),
                    published = o.optLong("p").takeIf { it > 0 }?.let { Instant.ofEpochMilli(it) },
                )
            }
        }
        set(v) {
            val a = JSONArray()
            v.take(200).forEach { n ->
                a.put(JSONObject().put("t", n.title).put("s", n.source).put("l", n.link).put("p", n.published?.toEpochMilli() ?: 0L))
            }
            sp.edit().putString("savedNews", a.toString()).apply()
        }

    /** Puan durumu sekmesinde en son bakılan lig. */
    var tableLeague: String
        get() = sp.getString("tableLeague", "tur.1") ?: "tur.1"
        set(v) = sp.edit().putString("tableLeague", v).apply()

    /** maçId -> "ev-dep|DURUM" */
    var lastScores: Map<String, String>
        get() {
            val o = runCatching { JSONObject(sp.getString("lastScores", "{}") ?: "{}") }.getOrElse { JSONObject() }
            return o.keys().asSequence().associateWith { o.optString(it) }
        }
        set(v) = sp.edit().putString("lastScores", JSONObject(v).toString()).apply()

    var seenNews: List<String>
        get() {
            val a = runCatching { JSONArray(sp.getString("seenNews", "[]") ?: "[]") }.getOrElse { JSONArray() }
            return (0 until a.length()).map { a.optString(it) }
        }
        set(v) = sp.edit().putString("seenNews", JSONArray(v.takeLast(300)).toString()).apply()

    fun enabledLeagues(): List<League> = Leagues.all.filter { it.code in leagues }
}
