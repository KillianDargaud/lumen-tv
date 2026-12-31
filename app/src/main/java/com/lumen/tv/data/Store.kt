package com.lumen.tv.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Stockage local : identifiants chiffrés, profils, données par profil, cache du catalogue. */
class Store(private val ctx: Context) {

    private val prefs: SharedPreferences = ctx.getSharedPreferences("lumen", Context.MODE_PRIVATE)

    private val secure: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            "lumen_secure",
            MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
            ctx,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        ctx.getSharedPreferences("lumen_secure_fallback", Context.MODE_PRIVATE)
    }

    // ---------- Compte ----------
    fun account(): Account? {
        val server = secure.getString("server", null) ?: return null
        return Account(server, secure.getString("user", "") ?: "", secure.getString("pass", "") ?: "")
    }

    fun saveAccount(a: Account?) {
        val e = secure.edit()
        if (a == null) e.clear() else {
            e.putString("server", a.server)
            e.putString("user", a.user)
            e.putString("pass", a.pass)
        }
        e.apply()
    }

    // ---------- Réglages globaux ----------
    var expiry: Long
        get() = prefs.getLong("expiry", 0L)
        set(v) = prefs.edit().putLong("expiry", v).apply()
    var lastSync: Long
        get() = prefs.getLong("lastSync", 0L)
        set(v) = prefs.edit().putLong("lastSync", v).apply()
    var newMovies: Int
        get() = prefs.getInt("newMovies", 0)
        set(v) = prefs.edit().putInt("newMovies", v).apply()
    var newSeries: Int
        get() = prefs.getInt("newSeries", 0)
        set(v) = prefs.edit().putInt("newSeries", v).apply()
    var startLast: Boolean
        get() = prefs.getBoolean("startLast", false)
        set(v) = prefs.edit().putBoolean("startLast", v).apply()
    var liveHls: Boolean
        get() = prefs.getBoolean("liveHls", false)
        set(v) = prefs.edit().putBoolean("liveHls", v).apply()
    var hideAdult: Boolean
        get() = prefs.getBoolean("hideAdult", true)
        set(v) = prefs.edit().putBoolean("hideAdult", v).apply()
    var lastProfile: String?
        get() = prefs.getString("lastProfile", null)
        set(v) = prefs.edit().putString("lastProfile", v).apply()

    // ---------- Profils ----------
    fun profiles(): List<Profile> {
        val s = prefs.getString("profiles", null)
            ?: return listOf(
                Profile("p1", "Moi", 0xFF9C4A26, false),
                Profile("p2", "Enfants", 0xFFD99A14, true),
            )
        return try {
            val a = JSONArray(s)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                Profile(o.getString("id"), o.getString("n"), o.getLong("c"), o.optBoolean("k"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveProfiles(list: List<Profile>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("c", it.color).put("k", it.kid)) }
        prefs.edit().putString("profiles", a.toString()).apply()
    }

    private fun k(pid: String, key: String) = "$pid.$key"

    fun deleteProfileData(pid: String) {
        val e = prefs.edit()
        listOf("fav", "prog", "hist", "theme", "big", "histOn", "lastCh").forEach { e.remove(k(pid, it)) }
        e.apply()
    }

    fun favorites(pid: String): Set<String> = prefs.getStringSet(k(pid, "fav"), emptySet())?.toSet() ?: emptySet()
    fun saveFavorites(pid: String, s: Set<String>) = prefs.edit().putStringSet(k(pid, "fav"), HashSet(s)).apply()

    fun theme(pid: String, kid: Boolean): String = prefs.getString(k(pid, "theme"), if (kid) "rose" else "nuit") ?: "nuit"
    fun saveTheme(pid: String, t: String) = prefs.edit().putString(k(pid, "theme"), t).apply()
    fun bigText(pid: String): Boolean = prefs.getBoolean(k(pid, "big"), false)
    fun saveBigText(pid: String, v: Boolean) = prefs.edit().putBoolean(k(pid, "big"), v).apply()
    fun historyOn(pid: String): Boolean = prefs.getBoolean(k(pid, "histOn"), true)
    fun saveHistoryOn(pid: String, v: Boolean) = prefs.edit().putBoolean(k(pid, "histOn"), v).apply()
    fun lastChannel(pid: String): Int = prefs.getInt(k(pid, "lastCh"), -1)
    fun saveLastChannel(pid: String, id: Int) = prefs.edit().putInt(k(pid, "lastCh"), id).apply()

    private fun JSONObject.ns(key: String): String? = if (isNull(key)) null else optString(key, "").ifBlank { null }

    fun progress(pid: String): Map<String, Progress> {
        val s = prefs.getString(k(pid, "prog"), null) ?: return emptyMap()
        return try {
            val a = JSONArray(s)
            (0 until a.length()).associate {
                val o = a.getJSONObject(it)
                val p = Progress(
                    key = o.getString("k"), url = o.getString("u"), title = o.getString("t"),
                    subtitle = o.optString("s"), image = o.ns("i"), position = o.getLong("p"),
                    duration = o.getLong("d"), updated = o.getLong("w"), seriesId = o.optInt("sid", -1), episodeId = o.ns("eid"),
                )
                p.key to p
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun saveProgress(pid: String, m: Map<String, Progress>) {
        val a = JSONArray()
        m.values.sortedByDescending { it.updated }.take(200).forEach {
            a.put(
                JSONObject().put("k", it.key).put("u", it.url).put("t", it.title).put("s", it.subtitle)
                    .put("i", it.image ?: JSONObject.NULL).put("p", it.position).put("d", it.duration).put("w", it.updated)
                    .put("sid", it.seriesId).put("eid", it.episodeId ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(k(pid, "prog"), a.toString()).apply()
    }

    fun history(pid: String): List<HistoryEntry> {
        val s = prefs.getString(k(pid, "hist"), null) ?: return emptyList()
        return try {
            val a = JSONArray(s)
            (0 until a.length()).map {
                val o = a.getJSONObject(it)
                HistoryEntry(
                    key = o.getString("k"), url = o.getString("u"), title = o.getString("t"), subtitle = o.optString("s"),
                    image = o.ns("i"), live = o.optBoolean("l"), time = o.getLong("w"), watchedSec = o.getLong("d"),
                    seriesId = o.optInt("sid", -1), episodeId = o.ns("eid"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveHistory(pid: String, l: List<HistoryEntry>) {
        val a = JSONArray()
        l.take(300).forEach {
            a.put(
                JSONObject().put("k", it.key).put("u", it.url).put("t", it.title).put("s", it.subtitle)
                    .put("i", it.image ?: JSONObject.NULL).put("l", it.live).put("w", it.time).put("d", it.watchedSec)
                    .put("sid", it.seriesId).put("eid", it.episodeId ?: JSONObject.NULL)
            )
        }
        prefs.edit().putString(k(pid, "hist"), a.toString()).apply()
    }

    // ---------- Cache du catalogue ----------
    private val catalogFile get() = File(ctx.filesDir, "catalog.json")

    fun clearCatalog() {
        catalogFile.delete()
    }

    fun saveCatalog(c: Catalog) {
        fun cats(l: List<Category>) = JSONArray().also { a -> l.forEach { a.put(JSONArray().put(it.id).put(it.name)) } }
        fun n(s: String?): Any = s ?: JSONObject.NULL
        val o = JSONObject()
        o.put("t", c.fetchedAt)
        o.put("lc", cats(c.liveCats))
        o.put("vc", cats(c.vodCats))
        o.put("sc", cats(c.seriesCats))
        o.put("ch", JSONArray().also { a ->
            c.channels.forEach { a.put(JSONArray().put(it.id).put(it.num).put(it.name).put(n(it.logo)).put(it.categoryId).put(n(it.epgId)).put(it.archive)) }
        })
        o.put("mv", JSONArray().also { a ->
            c.movies.forEach { a.put(JSONArray().put(it.id).put(it.name).put(n(it.poster)).put(it.categoryId).put(n(it.rating)).put(it.added).put(it.ext)) }
        })
        o.put("se", JSONArray().also { a ->
            c.series.forEach {
                a.put(JSONArray().put(it.id).put(it.name).put(n(it.cover)).put(it.categoryId).put(n(it.rating)).put(n(it.plot)).put(n(it.genre)).put(n(it.year)).put(it.lastModified))
            }
        })
        val tmp = File(ctx.filesDir, "catalog.tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(catalogFile)
    }

    fun loadCatalog(): Catalog? = try {
        val f = catalogFile
        if (!f.exists()) null else {
            val o = JSONObject(f.readText())
            fun s(a: JSONArray, i: Int): String? {
                val v = a.opt(i)
                return if (v == null || v == JSONObject.NULL) null else v.toString()
            }
            fun cats(key: String): List<Category> {
                val a = o.getJSONArray(key)
                return (0 until a.length()).map { val x = a.getJSONArray(it); Category(x.getString(0), x.getString(1)) }
            }
            val ch = o.getJSONArray("ch")
            val mv = o.getJSONArray("mv")
            val se = o.getJSONArray("se")
            Catalog(
                liveCats = cats("lc"),
                channels = (0 until ch.length()).map {
                    val x = ch.getJSONArray(it)
                    Channel(x.getInt(0), x.getInt(1), x.getString(2), s(x, 3), x.getString(4), s(x, 5), x.optBoolean(6))
                },
                vodCats = cats("vc"),
                movies = (0 until mv.length()).map {
                    val x = mv.getJSONArray(it)
                    Movie(x.getInt(0), x.getString(1), s(x, 2), x.getString(3), s(x, 4), x.getLong(5), x.getString(6))
                },
                seriesCats = cats("sc"),
                series = (0 until se.length()).map {
                    val x = se.getJSONArray(it)
                    Series(x.getInt(0), x.getString(1), s(x, 2), x.getString(3), s(x, 4), s(x, 5), s(x, 6), s(x, 7), x.getLong(8))
                },
                fetchedAt = o.getLong("t"),
            )
        }
    } catch (e: Exception) {
        null
    }
}
