package com.lumen.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.tv.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------- Recherche ----------------

@Composable
fun SearchScreen(state: AppState) {
    val c = LocalColors.current
    val v = state.view
    val fr = remember { FocusRequester() }
    var typing by remember { mutableStateOf(false) }
    InitialFocus(fr)
    val q = state.searchQuery.trim().lowercase()
    val chans = if (q.length < 2) emptyList() else v.channels.filter { it.name.lowercase().contains(q) }.take(40)
    val movies = if (q.length < 2) emptyList() else v.movies.filter { it.name.lowercase().contains(q) }.take(60)
    val series = if (q.length < 2) emptyList() else v.series.filter { it.name.lowercase().contains(q) }.take(60)
    Box(Modifier.fillMaxSize()) {
    LazyColumn(contentPadding = PaddingValues(top = 96.dp, bottom = 48.dp)) {
        item {
            TvField(
                "Chaîne, film ou série",
                state.searchQuery,
                { typing = true },
                modifier = Modifier.padding(horizontal = EDGE.dp),
                focusRequester = fr,
                up = state.topFocus,
            )
        }
        if (q.length >= 2 && chans.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            item { Text("Aucun résultat pour « ${state.searchQuery} ».", color = c.mute, fontSize = 17.sp, modifier = Modifier.padding(EDGE.dp)) }
        }
        if (chans.isNotEmpty()) item { ChannelRow(state, "Chaînes", 0, chans) }
        if (movies.isNotEmpty()) item {
            RowSection("Films", 1) {
                items(movies, key = { it.id }) { m -> PosterCard(m.name, m.poster, onClick = { state.go(Screen.MovieDetail(m)) }) }
            }
        }
        if (series.isNotEmpty()) item {
            RowSection("Séries", 2) {
                items(series, key = { it.id }) { s -> PosterCard(s.name, s.cover, onClick = { state.go(Screen.SeriesDetail(s)) }) }
            }
        }
    }
    if (typing) {
        TvKeyboard(
            title = "Rechercher",
            initial = state.searchQuery,
            onChange = { state.searchQuery = it },
            onDone = { t ->
                state.searchQuery = t
                typing = false
                runCatching { fr.requestFocus() }
            },
            onClose = {
                typing = false
                runCatching { fr.requestFocus() }
            },
        )
    }
    }
}

// ---------------- Réglages ----------------

@Composable
private fun SettingsBlock(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    val c = LocalColors.current
    Row(
        Modifier
            .padding(horizontal = EDGE.dp, vertical = 7.dp)
            .width(980.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.card)
            .padding(22.dp),
    ) {
        Column(Modifier.width(250.dp)) {
            Text(title, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, color = c.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, end = 16.dp))
        }
        Column(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun Options(vararg opts: Triple<String, Boolean, () -> Unit>, first: FocusRequester? = null) {
    val top = LocalState.current.topFocus
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEachIndexed { i, (label, on, action) -> Chip(label, on, action, if (i == 0) first else null, up = if (first != null) top else null) }
    }
}

@Composable
fun SettingsScreen(state: AppState) {
    val c = LocalColors.current
    val kid = state.profile?.kid == true
    val first = remember { FocusRequester() }
    InitialFocus(first)
    var confirmLogout by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRANCE) }
    val dayFmt = remember { SimpleDateFormat("d MMMM yyyy", Locale.FRANCE) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0" }
    LazyColumn(contentPadding = PaddingValues(top = 96.dp, bottom = 60.dp)) {
        item { SectionTitle("Réglages", Modifier.padding(horizontal = EDGE.dp, vertical = 8.dp)) }
        item {
            SettingsBlock("Profil", "Favoris, reprises, historique et thème sont propres à chaque profil.") {
                Options(Triple("Changer de profil (${state.profile?.name ?: ""})", false) { state.go(Screen.Profiles) }, first = first)
            }
        }
        item {
            SettingsBlock("Thème") {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Themes.forEach { (key, t) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Focusable(onClick = { state.setThemeName(key) }, shape = RoundedCornerShape(12.dp), focusedScale = 1.08f) {
                                Row(
                                    Modifier
                                        .size(width = 110.dp, height = 70.dp)
                                        .background(t.bg)
                                        .then(if (state.theme == key) Modifier.border(3.dp, c.ink, RoundedCornerShape(12.dp)) else Modifier)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    listOf(t.card2 to 30, t.ink to 44, t.highlight to 30).forEach { (col, h) ->
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(h.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(col),
                                        )
                                    }
                                }
                            }
                            Text(ThemeNames[key] ?: key, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
        item {
            SettingsBlock("Taille du texte", "Grande si tu regardes de loin.") {
                Options(Triple("Normale", !state.bigText) { state.setBig(false) }, Triple("Grande", state.bigText) { state.setBig(true) })
            }
        }
        if (!kid) {
            item {
                SettingsBlock("Au démarrage") {
                    Options(
                        Triple("Accueil", !state.startLast) { state.setStartLastChannel(false) },
                        Triple("Dernière chaîne regardée", state.startLast) { state.setStartLastChannel(true) },
                    )
                }
            }
            item {
                SettingsBlock("Historique", "Gardé uniquement sur ta box. Rien n’est envoyé ailleurs.") {
                    Toggle("Enregistrer ce que je regarde", "Au-delà de 2 minutes de visionnage", state.historyOn, { state.setHistoryEnabled(!state.historyOn) })
                    Spacer(Modifier.height(10.dp))
                    Options(Triple("Voir l’historique (${state.history.size})", false) { state.go(Screen.History) })
                }
            }
            item {
                SettingsBlock("Contrôle parental", "Masque les catégories dont le nom évoque du contenu adulte.") {
                    Toggle("Masquer les catégories adultes", null, state.hideAdult, { state.setHideAdultContent(!state.hideAdult) })
                }
            }
            item {
                SettingsBlock("Lecture du direct", "Essaie HLS si certaines chaînes coupent ou ne démarrent pas.") {
                    Options(
                        Triple("MPEG-TS (conseillé)", !state.liveHls) { state.setLiveFormatHls(false) },
                        Triple("HLS (m3u8)", state.liveHls) { state.setLiveFormatHls(true) },
                    )
                }
            }
            item {
                val cat = state.catalog
                SettingsBlock("Catalogue", "Lumen interroge ton serveur chaque nuit à 04:00 pour récupérer les nouveaux films, séries et épisodes.") {
                    Text(
                        if (state.loading) "Mise à jour en cours…" else if (state.lastSync > 0) "Dernière mise à jour : ${dateFmt.format(Date(state.lastSync))}" else "Jamais mis à jour",
                        color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    if (cat != null) Text("${cat.channels.size} chaînes · ${cat.movies.size} films · ${cat.series.size} séries", color = c.mute, fontSize = 14.sp)
                    Text("Nouveautés à la dernière mise à jour : ${state.store.newMovies} films, ${state.store.newSeries} séries", color = c.mute, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    Options(Triple(if (state.loading) "Mise à jour…" else "Actualiser maintenant", false) { state.refresh(silent = false) })
                }
            }
            item {
                SettingsBlock("Compte") {
                    val acc = state.account
                    Text(acc?.server ?: "", color = c.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Identifiant : ${acc?.user ?: ""}", color = c.mute, fontSize = 14.sp)
                    Text(
                        if (state.expiry > 0) "Abonnement valable jusqu’au ${dayFmt.format(Date(state.expiry))}" else "Date d’expiration non communiquée par le serveur",
                        color = c.mute, fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Options(Triple(if (confirmLogout) "Confirmer la déconnexion" else "Se déconnecter", confirmLogout) {
                        if (confirmLogout) state.logout() else confirmLogout = true
                    })
                }
            }
        }
        item { Text("Lumen TV · version $version", color = c.mute, fontSize = 13.sp, modifier = Modifier.padding(EDGE.dp)) }
    }
}

// ---------------- Historique ----------------

private fun dayLabel(t: Long): String {
    val d = Calendar.getInstance().apply { timeInMillis = t }
    val today = Calendar.getInstance()
    fun sameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (sameDay(d, today)) return "Aujourd’hui"
    today.add(Calendar.DAY_OF_YEAR, -1)
    if (sameDay(d, today)) return "Hier"
    return SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(Date(t)).replaceFirstChar { it.uppercase() }
}

@Composable
fun HistoryScreen(state: AppState) {
    val c = LocalColors.current
    val first = remember { FocusRequester() }
    InitialFocus(first)
    var confirm by remember { mutableStateOf(false) }
    val grouped: List<Pair<String, List<HistoryEntry>>> = state.history.groupBy { dayLabel(it.time) }.toList()
    LazyColumn(contentPadding = PaddingValues(top = 96.dp, bottom = 60.dp)) {
        item { SectionTitle("Historique", Modifier.padding(horizontal = EDGE.dp, vertical = 6.dp)) }
        item {
            Text(
                if (state.historyOn) "Tout ce que tu regardes plus de 2 minutes est noté ici, sur ta box uniquement." else "L’enregistrement est en pause.",
                color = c.mute, fontSize = 15.sp, modifier = Modifier.padding(horizontal = EDGE.dp),
            )
        }
        item {
            Row(Modifier.padding(horizontal = EDGE.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(if (state.historyOn) "Mettre en pause" else "Reprendre l’enregistrement", !state.historyOn, { state.setHistoryEnabled(!state.historyOn) }, first, up = state.topFocus)
                if (state.history.isNotEmpty()) {
                    Chip(if (confirm) "Confirmer : tout effacer" else "Tout effacer", confirm, {
                        if (confirm) {
                            state.clearHistory()
                            confirm = false
                        } else confirm = true
                    }, up = state.topFocus)
                }
            }
        }
        if (state.history.isEmpty()) item { Text("Ton historique est vide.", color = c.mute, fontSize = 17.sp, modifier = Modifier.padding(EDGE.dp)) }
        grouped.forEach { (day, entries) ->
            item(key = "d$day") { Text(day, color = c.mute, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = EDGE.dp, top = 18.dp, bottom = 6.dp)) }
            items(entries, key = { "${it.key}-${it.time}" }) { h -> HistoryRow(state, h) }
        }
    }
}

@Composable
private fun HistoryRow(state: AppState, h: HistoryEntry) {
    val c = LocalColors.current
    Row(Modifier.padding(horizontal = EDGE.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Focusable(
            onClick = { state.replay(h) },
            modifier = Modifier
                .width(860.dp)
                .height(78.dp),
            shape = RoundedCornerShape(14.dp),
            focusedScale = 1.02f,
        ) { f ->
            Row(
                Modifier
                    .fillMaxSize()
                    .background(if (f) c.card2 else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(hhmm(h.time), color = c.mute, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(56.dp))
                Box(
                    Modifier
                        .width(108.dp)
                        .height(60.dp)
                        .clip(RoundedCornerShape(8.dp)),
                ) { Artwork(h.title, h.image, Modifier.fillMaxSize(), contentScale = if (h.live) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (h.live) h.subtitle else h.title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (h.live) "Direct · ${h.title}" else h.subtitle, color = c.mute, fontSize = 13.sp, maxLines = 1)
                }
                Text("${remaining(h.watchedSec * 1000)} regardé", color = c.mute, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Focusable(onClick = { state.removeHistory(h) }, shape = CircleShape, focusedScale = 1.12f, outline = false) { f ->
            Box(
                Modifier
                    .size(44.dp)
                    .background(if (f) c.ink else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = "Retirer", tint = if (f) c.bg else c.mute, modifier = Modifier.size(18.dp)) }
        }
    }
}
