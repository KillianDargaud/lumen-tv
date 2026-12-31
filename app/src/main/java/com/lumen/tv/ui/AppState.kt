package com.lumen.tv.ui

import android.app.Application
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumen.tv.data.Account
import com.lumen.tv.data.Catalog
import com.lumen.tv.data.Category
import com.lumen.tv.data.Channel
import com.lumen.tv.data.Episode
import com.lumen.tv.data.HistoryEntry
import com.lumen.tv.data.Movie
import com.lumen.tv.data.MovieInfo
import com.lumen.tv.data.PlayItem
import com.lumen.tv.data.Profile
import com.lumen.tv.data.Program
import com.lumen.tv.data.Progress
import com.lumen.tv.data.Series
import com.lumen.tv.data.SeriesInfo
import com.lumen.tv.data.Store
import com.lumen.tv.data.XtreamApi
import com.lumen.tv.work.Refresh
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Screen {
    data object Login : Screen()
    data object Profiles : Screen()
    data class EditProfile(val profile: Profile?) : Screen()
    data object Home : Screen()
    data object Guide : Screen()
    data object Movies : Screen()
    data object SeriesList : Screen()
    data object Search : Screen()
    data object Settings : Screen()
    data object History : Screen()
    data class MovieDetail(val movie: Movie) : Screen()
    data class SeriesDetail(val series: Series) : Screen()
}

data class LibraryView(
    val liveCats: List<Category> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val channelsByCat: Map<String, List<Channel>> = emptyMap(),
    val channelById: Map<Int, Channel> = emptyMap(),
    val channelNumbers: Map<Int, Int> = emptyMap(),
    val vodCats: List<Category> = emptyList(),
    val movies: List<Movie> = emptyList(),
    val moviesByCat: Map<String, List<Movie>> = emptyMap(),
    val recentMovies: List<Movie> = emptyList(),
    val seriesCats: List<Category> = emptyList(),
    val series: List<Series> = emptyList(),
    val seriesByCat: Map<String, List<Series>> = emptyMap(),
    val recentSeries: List<Series> = emptyList(),
)

private val adultRx = Regex("(?i)(adult|xxx|porn|\\+18|18\\+|\\bsex)")
private val kidRx = Regex("(?i)(kid|enfant|jeunesse|junior|anim|dessin|cartoon|disney|famil|toon|nick|gulli|piwi|tiji)")

class AppState(app: Application) : AndroidViewModel(app) {

    val store = Store(app)
    val topFocus = FocusRequester()

    var account by mutableStateOf(store.account())
        private set
    var catalog by mutableStateOf<Catalog?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set
    var loggingIn by mutableStateOf(false)
        private set

    var profiles by mutableStateOf(store.profiles())
        private set
    var profile by mutableStateOf<Profile?>(null)
        private set
    var manageProfiles by mutableStateOf(false)

    val stack = mutableStateListOf<Screen>()
    val screen: Screen get() = stack.lastOrNull() ?: Screen.Login

    var playing by mutableStateOf<PlayItem?>(null)
        private set
    var resume by mutableStateOf<Progress?>(null)
        private set
    var toast by mutableStateOf<Pair<Long, String>?>(null)
        private set
    var focusTick by mutableIntStateOf(0)
        private set

    // Réglages du profil
    var favorites by mutableStateOf(setOf<String>())
        private set
    var progress by mutableStateOf(mapOf<String, Progress>())
        private set
    var history by mutableStateOf(listOf<HistoryEntry>())
        private set
    var theme by mutableStateOf("nuit")
        private set
    var bigText by mutableStateOf(false)
        private set
    var historyOn by mutableStateOf(true)
        private set

    // Réglages globaux
    var startLast by mutableStateOf(store.startLast)
        private set
    var liveHls by mutableStateOf(store.liveHls)
        private set
    var hideAdult by mutableStateOf(store.hideAdult)
        private set
    var expiry by mutableStateOf(store.expiry)
        private set
    var lastSync by mutableStateOf(store.lastSync)
        private set

    // Mémoire des écrans
    var guideCat by mutableStateOf("fav")
    var movieCat by mutableStateOf("recent")
    var seriesCat by mutableStateOf("recent")
    var searchQuery by mutableStateOf("")
    var season by mutableIntStateOf(1)

    val epg = mutableStateMapOf<Int, List<Program>>()
    private val epgLoaded = HashMap<Int, Long>()
    val vodInfo = mutableStateMapOf<Int, MovieInfo>()
    val seriesInfo = mutableStateMapOf<Int, SeriesInfo>()

    val view: LibraryView by derivedStateOf { buildView() }

    init {
        Refresh.schedule(app)
        if (account == null) {
            stack.add(Screen.Login)
        } else {
            stack.add(Screen.Profiles)
            viewModelScope.launch {
                catalog = withContext(Dispatchers.IO) { store.loadCatalog() }
                val c = catalog
                if (c == null || System.currentTimeMillis() - c.fetchedAt > 20 * 3600 * 1000L) refresh(silent = c != null)
            }
        }
    }

    private fun api(): XtreamApi? = account?.let { XtreamApi(it) }

    // ---------------- Navigation ----------------
    fun go(s: Screen) {
        stack.add(s)
    }

    fun tab(s: Screen) {
        stack.clear()
        stack.add(Screen.Home)
        if (s != Screen.Home) stack.add(s)
    }

    val canGoBack: Boolean get() = resume != null || playing != null || stack.size > 1

    fun back() {
        when {
            resume != null -> { resume = null; focusTick++ }
            playing != null -> stopPlayback()
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
        }
    }

    fun showToast(msg: String) {
        toast = System.currentTimeMillis() to msg
    }

    // ---------------- Compte ----------------
    fun login(server: String, user: String, pass: String) {
        if (server.isBlank() || user.isBlank() || pass.isBlank()) {
            loginError = "Remplis les trois champs"
            return
        }
        val acc = Account(XtreamApi.normalize(server), user.trim(), pass)
        loggingIn = true
        loginError = null
        viewModelScope.launch {
            try {
                val ui = XtreamApi(acc).login()
                store.saveAccount(acc)
                val exp = ui.optString("exp_date").toLongOrNull()?.times(1000) ?: 0L
                store.expiry = exp
                expiry = exp
                account = acc
                stack.clear()
                stack.add(Screen.Profiles)
                refresh(silent = false)
            } catch (e: Exception) {
                loginError = e.message ?: "Connexion impossible"
            } finally {
                loggingIn = false
            }
        }
    }

    fun logout() {
        store.saveAccount(null)
        store.clearCatalog()
        account = null
        catalog = null
        profile = null
        playing = null
        stack.clear()
        stack.add(Screen.Login)
    }

    fun refresh(silent: Boolean) {
        val a = api() ?: return
        if (loading) return
        loading = true
        viewModelScope.launch {
            try {
                val old = catalog
                val fresh = a.catalog()
                withContext(Dispatchers.IO) { Refresh.commit(store, old, fresh) }
                catalog = fresh
                lastSync = store.lastSync
                if (!silent) showToast("Catalogue à jour : ${fresh.channels.size} chaînes, ${fresh.movies.size} films, ${fresh.series.size} séries")
            } catch (e: Exception) {
                showToast("Mise à jour impossible : ${e.message ?: "serveur injoignable"}")
            } finally {
                loading = false
            }
        }
    }

    // ---------------- Profils ----------------
    fun selectProfile(p: Profile) {
        profile = p
        store.lastProfile = p.id
        favorites = store.favorites(p.id)
        progress = store.progress(p.id)
        history = store.history(p.id)
        theme = store.theme(p.id, p.kid)
        bigText = store.bigText(p.id)
        historyOn = store.historyOn(p.id)
        guideCat = "fav"
        movieCat = "recent"
        seriesCat = "recent"
        searchQuery = ""
        manageProfiles = false
        stack.clear()
        stack.add(Screen.Home)
        if (startLast) {
            val id = store.lastChannel(p.id)
            view.channelById[id]?.let { playChannel(it) }
        }
    }

    fun saveProfile(p: Profile) {
        val list = profiles.toMutableList()
        val i = list.indexOfFirst { it.id == p.id }
        if (i >= 0) list[i] = p else list.add(p)
        profiles = list
        store.saveProfiles(list)
        if (profile?.id == p.id) profile = p
        manageProfiles = false
        stack.clear()
        stack.add(Screen.Profiles)
    }

    fun deleteProfile(p: Profile) {
        profiles = profiles.filter { it.id != p.id }
        store.saveProfiles(profiles)
        store.deleteProfileData(p.id)
        if (profile?.id == p.id) profile = null
        manageProfiles = false
        stack.clear()
        stack.add(Screen.Profiles)
    }

    fun setThemeName(t: String) {
        theme = t
        profile?.let { store.saveTheme(it.id, t) }
    }

    fun setBig(v: Boolean) {
        bigText = v
        profile?.let { store.saveBigText(it.id, v) }
    }

    fun setHistoryEnabled(v: Boolean) {
        historyOn = v
        profile?.let { store.saveHistoryOn(it.id, v) }
    }

    fun setStartLastChannel(v: Boolean) {
        startLast = v
        store.startLast = v
    }

    fun setLiveFormatHls(v: Boolean) {
        liveHls = v
        store.liveHls = v
    }

    fun setHideAdultContent(v: Boolean) {
        hideAdult = v
        store.hideAdult = v
    }

    // ---------------- Bibliothèque ----------------
    private fun buildView(): LibraryView {
        val c = catalog ?: return LibraryView()
        val kid = profile?.kid == true
        val hide = hideAdult
        fun ok(cat: Category): Boolean =
            if (kid) kidRx.containsMatchIn(cat.name) && !adultRx.containsMatchIn(cat.name) else !(hide && adultRx.containsMatchIn(cat.name))

        val liveCats = c.liveCats.filter { ok(it) }
        val liveIds = liveCats.mapTo(HashSet()) { it.id }
        val channels = c.channels.filter { it.categoryId in liveIds }
            .sortedWith(compareBy<Channel> { if (it.num > 0) it.num else Int.MAX_VALUE }.thenBy { it.name })
        val vodCats = c.vodCats.filter { ok(it) }
        val vodIds = vodCats.mapTo(HashSet()) { it.id }
        val movies = c.movies.filter { it.categoryId in vodIds }
        val seriesCats = c.seriesCats.filter { ok(it) }
        val seriesIds = seriesCats.mapTo(HashSet()) { it.id }
        val series = c.series.filter { it.categoryId in seriesIds }
        return LibraryView(
            liveCats = liveCats,
            channels = channels,
            channelsByCat = channels.groupBy { it.categoryId },
            channelById = channels.associateBy { it.id },
            channelNumbers = channels.mapIndexed { i, ch -> ch.id to (if (ch.num > 0) ch.num else i + 1) }.toMap(),
            vodCats = vodCats,
            movies = movies,
            moviesByCat = movies.groupBy { it.categoryId }.mapValues { e -> e.value.sortedByDescending { it.added } },
            recentMovies = movies.sortedByDescending { it.added }.take(300),
            seriesCats = seriesCats,
            series = series,
            seriesByCat = series.groupBy { it.categoryId }.mapValues { e -> e.value.sortedByDescending { it.lastModified } },
            recentSeries = series.sortedByDescending { it.lastModified }.take(300),
        )
    }

    fun channelNumber(ch: Channel): Int = view.channelNumbers[ch.id] ?: ch.num

    fun isFav(key: String) = key in favorites

    fun toggleFav(key: String) {
        val p = profile ?: return
        favorites = if (key in favorites) favorites - key else favorites + key
        store.saveFavorites(p.id, favorites)
        showToast(if (key in favorites) "Ajouté aux favoris" else "Retiré des favoris")
    }

    fun loadEpg(id: Int) {
        val now = System.currentTimeMillis()
        val t = epgLoaded[id]
        if (t != null && now - t < 20 * 60 * 1000L) return
        epgLoaded[id] = now
        val a = api() ?: return
        viewModelScope.launch {
            try {
                epg[id] = a.shortEpg(id, 12)
            } catch (_: Exception) {
            }
        }
    }

    fun nowProgram(id: Int, now: Long = System.currentTimeMillis()): Program? =
        epg[id]?.firstOrNull { it.start <= now && now < it.end }

    fun nextProgram(id: Int, now: Long = System.currentTimeMillis()): Program? =
        epg[id]?.firstOrNull { it.start > now }

    fun loadVodInfo(id: Int) {
        if (vodInfo.containsKey(id)) return
        val a = api() ?: return
        viewModelScope.launch {
            try {
                vodInfo[id] = a.vodInfo(id)
            } catch (_: Exception) {
            }
        }
    }

    fun loadSeriesInfo(s: Series) {
        if (seriesInfo.containsKey(s.id)) return
        val a = api() ?: return
        viewModelScope.launch {
            try {
                seriesInfo[s.id] = a.seriesInfo(s)
            } catch (_: Exception) {
                showToast("Impossible de charger les épisodes")
            }
        }
    }

    // ---------------- Lecture ----------------
    fun playChannel(ch: Channel) {
        android.util.Log.d("LUMENKEY", "playChannel ${ch.id} ${ch.name} api=${account != null}")
        val a = api() ?: return
        resume = null
        playing = PlayItem(
            key = "live:${ch.id}", url = a.liveUrl(ch.id, liveHls), title = ch.name, subtitle = "", image = ch.logo,
            live = true, channelId = ch.id,
        )
        profile?.let { store.saveLastChannel(it.id, ch.id) }
    }

    fun zapList(): List<Channel> {
        val cur = playing?.channelId ?: return view.channels
        val ch = view.channelById[cur] ?: return view.channels
        return view.channelsByCat[ch.categoryId] ?: view.channels
    }

    fun zap(delta: Int) {
        val list = zapList()
        android.util.Log.d("LUMENKEY", "zap $delta depuis ${playing?.channelId} liste=${list.map { it.id }}")
        if (list.isEmpty()) return
        val i = list.indexOfFirst { it.id == playing?.channelId }
        val next = list[((if (i < 0) 0 else i) + delta + list.size) % list.size]
        lastChannelBeforeZap = playing?.channelId ?: -1
        playChannel(next)
    }

    private var lastChannelBeforeZap = -1

    fun previousChannel() {
        view.channelById[lastChannelBeforeZap]?.let { ch ->
            lastChannelBeforeZap = playing?.channelId ?: -1
            playChannel(ch)
        }
    }

    fun zapToNumber(n: Int) {
        val id = view.channelNumbers.entries.firstOrNull { it.value == n }?.key
        val ch = id?.let { view.channelById[it] }
        if (ch != null) {
            lastChannelBeforeZap = playing?.channelId ?: -1
            playChannel(ch)
        } else showToast("Pas de chaîne $n")
    }

    fun playMovie(m: Movie, fromStart: Boolean = false) {
        val a = api() ?: return
        val key = "movie:${m.id}"
        resume = null
        playing = PlayItem(
            key = key, url = a.movieUrl(m.id, m.ext), title = m.name, subtitle = "Film", image = m.poster, live = false,
            startPosition = if (fromStart) 0L else progress[key]?.position ?: 0L,
        )
    }

    fun playEpisode(s: Series, e: Episode, fromStart: Boolean = false) {
        val a = api() ?: return
        val key = "ep:${s.id}:${e.id}"
        resume = null
        playing = PlayItem(
            key = key, url = a.episodeUrl(e.id, e.ext), title = s.name, subtitle = "Saison ${e.season} · épisode ${e.num}",
            image = e.image ?: s.cover, live = false, seriesId = s.id, episodeId = e.id,
            startPosition = if (fromStart) 0L else progress[key]?.position ?: 0L,
        )
    }

    /** Reprendre depuis la rangée « Reprendre » ou l'historique. */
    fun playProgress(p: Progress, fromStart: Boolean = false) {
        resume = null
        playing = PlayItem(
            key = p.key, url = p.url, title = p.title, subtitle = p.subtitle, image = p.image, live = false,
            seriesId = p.seriesId, episodeId = p.episodeId, startPosition = if (fromStart) 0L else p.position,
        )
    }

    fun askResume(p: Progress) {
        resume = p
    }

    fun closeResume() {
        resume = null
        focusTick++
    }

    fun replay(h: HistoryEntry) {
        if (h.live) {
            val id = h.key.removePrefix("live:").toIntOrNull() ?: return
            view.channelById[id]?.let { playChannel(it) } ?: showToast("Cette chaîne n’est plus disponible")
            return
        }
        val p = progress[h.key]
        if (p != null && p.position > 60_000) askResume(p)
        else playing = PlayItem(h.key, h.url, h.title, h.subtitle, h.image, false, seriesId = h.seriesId, episodeId = h.episodeId)
    }

    fun stopPlayback() {
        playing = null
        focusTick++
    }

    fun nextEpisodeOf(item: PlayItem): Pair<Series, Episode>? {
        if (item.seriesId < 0) return null
        val info = seriesInfo[item.seriesId] ?: return null
        val s = catalog?.series?.firstOrNull { it.id == item.seriesId } ?: return null
        val all = info.seasons.values.flatten()
        val i = all.indexOfFirst { it.id == item.episodeId }
        val n = all.getOrNull(i + 1) ?: return null
        return s to n
    }

    fun onEnded(item: PlayItem) {
        profile?.let { p ->
            progress = progress - item.key
            store.saveProgress(p.id, progress)
        }
        val next = nextEpisodeOf(item)
        if (next != null) playEpisode(next.first, next.second, fromStart = true) else stopPlayback()
    }

    fun saveProgress(item: PlayItem, position: Long, duration: Long) {
        val p = profile ?: return
        if (item.live || duration <= 0) return
        progress = when {
            position > duration * 0.95 -> progress - item.key
            position < 20_000 -> return
            else -> progress + (item.key to Progress(
                item.key, item.url, item.title, item.subtitle, item.image, position, duration,
                System.currentTimeMillis(), item.seriesId, item.episodeId,
            ))
        }
        store.saveProgress(p.id, progress)
    }

    fun addHistory(item: PlayItem, watchedSec: Long) {
        val p = profile ?: return
        if (!historyOn || watchedSec < 120) return
        val now = System.currentTimeMillis()
        val first = history.firstOrNull()
        val subtitle = if (item.live) nowProgram(item.channelId)?.title ?: "Direct" else item.subtitle
        history = if (first != null && first.key == item.key && now - first.time < 30 * 60 * 1000L) {
            listOf(first.copy(time = now, watchedSec = first.watchedSec + watchedSec)) + history.drop(1)
        } else {
            listOf(HistoryEntry(item.key, item.url, item.title, subtitle, item.image, item.live, now, watchedSec, item.seriesId, item.episodeId)) + history
        }.take(300)
        store.saveHistory(p.id, history)
    }

    fun removeHistory(h: HistoryEntry) {
        val p = profile ?: return
        history = history.filter { it !== h }
        store.saveHistory(p.id, history)
    }

    fun clearHistory() {
        val p = profile ?: return
        history = emptyList()
        store.saveHistory(p.id, history)
        showToast("Historique effacé")
    }
}
