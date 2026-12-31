package com.lumen.tv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumen.tv.data.Channel
import com.lumen.tv.data.Movie
import kotlinx.coroutines.delay

private const val DAY = 24 * 3600 * 1000L

fun isNewMovie(m: Movie, now: Long = System.currentTimeMillis()) = m.added * 1000 > now - 3 * DAY

@Composable
fun HomeScreen(state: AppState) {
    val v = state.view
    val heroFocus = remember { FocusRequester() }
    InitialFocus(heroFocus)
    val now = System.currentTimeMillis()
    val featured = remember(v.recentMovies) { v.recentMovies.take(5) }
    val cont = state.progress.values.sortedByDescending { it.updated }.take(20)
    val favChannels = state.favorites.mapNotNull { k -> k.removePrefix("live:").toIntOrNull()?.takeIf { k.startsWith("live:") }?.let { v.channelById[it] } }
    val favMovies = v.movies.filter { "movie:${it.id}" in state.favorites }
    val favSeries = v.series.filter { "series:${it.id}" in state.favorites }
    val recentlyWatched = state.history.distinctBy { it.key }.take(14)
    val newCount = state.store.newMovies + state.store.newSeries

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 60.dp)) {
        item {
            if (featured.isNotEmpty()) Hero(state, featured, heroFocus) else Spacer(Modifier.height(100.dp))
        }
        if (state.catalog == null) {
            item {
                Text(
                    if (state.loading) "Chargement du catalogue…" else "Catalogue indisponible. Vérifie ta connexion dans Réglages.",
                    color = LocalColors.current.mute, fontSize = 18.sp, modifier = Modifier.padding(EDGE.dp),
                )
            }
        }
        var idx = 0
        if (cont.isNotEmpty()) {
            val i = idx++
            item {
                RowSection("Reprendre", i) {
                    items(cont, key = { it.key }) { p ->
                        WideCard(
                            title = p.title,
                            subtitle = (if (p.seriesId >= 0) p.subtitle + " · " else "") + "reste " + remaining(p.duration - p.position),
                            image = p.image,
                            progress = p.position.toFloat() / p.duration.coerceAtLeast(1),
                            onClick = { state.playProgress(p) },
                        )
                    }
                }
            }
        }
        val recent = v.recentMovies.take(20)
        if (recent.isNotEmpty() || v.recentSeries.isNotEmpty()) {
            val i = idx++
            item {
                RowSection(
                    "Ajouté récemment", i,
                    trailing = if (newCount > 0) "$newCount nouveautés depuis la dernière mise à jour" else "Catalogue mis à jour chaque nuit",
                ) {
                    items(recent, key = { "m${it.id}" }) { m ->
                        PosterCard(m.name, m.poster, onClick = { state.go(Screen.MovieDetail(m)) }, badge = if (isNewMovie(m, now)) "Nouveau" else null)
                    }
                    items(v.recentSeries.take(12), key = { "s${it.id}" }) { s ->
                        PosterCard(
                            s.name, s.cover, onClick = { state.go(Screen.SeriesDetail(s)) },
                            badge = if (s.lastModified * 1000 > now - 3 * DAY) "Nouvel épisode" else null,
                        )
                    }
                }
            }
        }
        if (favChannels.isNotEmpty()) {
            val i = idx++
            item { ChannelRow(state, "Mes chaînes", i, favChannels) }
        }
        if (favMovies.isNotEmpty() || favSeries.isNotEmpty()) {
            val i = idx++
            item {
                RowSection("Ma liste", i) {
                    items(favMovies, key = { "fm${it.id}" }) { m -> PosterCard(m.name, m.poster, onClick = { state.go(Screen.MovieDetail(m)) }) }
                    items(favSeries, key = { "fs${it.id}" }) { s -> PosterCard(s.name, s.cover, onClick = { state.go(Screen.SeriesDetail(s)) }) }
                }
            }
        }
        if (favChannels.isEmpty() && v.channels.isNotEmpty()) {
            val i = idx++
            item { ChannelRow(state, "En direct", i, v.channels.take(20)) }
        }
        v.vodCats.filter { (v.moviesByCat[it.id]?.size ?: 0) > 0 }.take(5).forEach { cat ->
            val i = idx++
            item(key = "vc${cat.id}") {
                RowSection(cat.name, i) {
                    items(v.moviesByCat[cat.id].orEmpty().take(30), key = { it.id }) { m ->
                        PosterCard(m.name, m.poster, onClick = { state.go(Screen.MovieDetail(m)) })
                    }
                }
            }
        }
        v.seriesCats.filter { (v.seriesByCat[it.id]?.size ?: 0) > 0 }.take(3).forEach { cat ->
            val i = idx++
            item(key = "sc${cat.id}") {
                RowSection(cat.name, i) {
                    items(v.seriesByCat[cat.id].orEmpty().take(30), key = { it.id }) { s ->
                        PosterCard(s.name, s.cover, onClick = { state.go(Screen.SeriesDetail(s)) })
                    }
                }
            }
        }
        if (state.historyOn && recentlyWatched.isNotEmpty()) {
            val i = idx++
            item {
                RowSection("Regardé récemment", i) {
                    items(recentlyWatched, key = { it.key }) { h ->
                        WideCard(
                            title = h.title, subtitle = h.subtitle, image = h.image, logo = h.live,
                            tag = if (h.live) "DIRECT" else null,
                            onClick = { state.replay(h) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChannelRow(state: AppState, title: String, index: Int, channels: List<Channel>) {
    RowSection(title, index) {
        items(channels, key = { it.id }) { ch -> ChannelCard(state, ch) }
    }
}

@Composable
fun ChannelCard(state: AppState, ch: Channel) {
    LaunchedEffect(ch.id) { state.loadEpg(ch.id) }
    val now = rememberNow()
    val p = state.nowProgram(ch.id, now)
    WideCard(
        title = p?.title ?: ch.name,
        subtitle = if (p != null) "${ch.name} · jusqu’à ${hhmm(p.end)}" else ch.name,
        image = ch.logo,
        logo = true,
        tag = "EN DIRECT",
        width = 240.dp,
        progress = p?.let { (now - it.start).toFloat() / (it.end - it.start) },
        onClick = { state.playChannel(ch) },
        onLongClick = { state.toggleFav("live:${ch.id}") },
    )
}

@Composable
private fun Hero(state: AppState, featured: List<Movie>, focus: FocusRequester) {
    val c = LocalColors.current
    var index by remember { mutableIntStateOf(0) }
    var heroFocused by remember { mutableStateOf(false) }
    LaunchedEffect(featured, heroFocused) {
        while (!heroFocused) {
            delay(9000)
            index = (index + 1) % featured.size
        }
    }
    val m = featured[index.coerceIn(0, featured.lastIndex)]
    LaunchedEffect(m.id) { state.loadVodInfo(m.id) }
    val kb = rememberInfiniteTransition(label = "kenburns")
    val zoom by kb.animateFloat(1f, 1.12f, infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Reverse), label = "zoom")

    Box(
        Modifier
            .fillMaxWidth()
            .height(470.dp),
    ) {
        AnimatedContent(
            targetState = m,
            transitionSpec = { fadeIn(tween(1200)) togetherWith fadeOut(tween(1200)) },
            label = "hero",
        ) { movie ->
            val info = state.vodInfo[movie.id]
            Box(Modifier.fillMaxSize()) {
                AsyncImage(
                    model = info?.backdrop ?: movie.poster,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                        },
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Black.copy(alpha = 0.1f)))),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to c.bg)),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = EDGE.dp, bottom = 118.dp)
                        .width(600.dp),
                ) {
                    Text("Film à la une", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        movie.name, color = Color.White, fontSize = 50.sp, lineHeight = 52.sp,
                        fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(info?.year, info?.genre?.split(",")?.firstOrNull()?.trim(), info?.durationSec?.takeIf { it > 0 }?.let { remaining(it * 1000L) }, movie.rating?.let { "★ $it" })
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, modifier = Modifier.padding(vertical = 6.dp))
                    info?.plot?.let { Text(it, color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = EDGE.dp, bottom = 40.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    "Lecture", icon = Icons.Filled.PlayArrow, primary = true, onImage = true, focusRequester = focus,
                    onFocusChange = { heroFocused = it }, up = state.topFocus,
                    onClick = {
                        val p = state.progress["movie:${m.id}"]
                        if (p != null && p.position > 60_000) state.askResume(p) else state.playMovie(m)
                    },
                )
                ActionButton(
                    "Détails", icon = Icons.Filled.Info, onImage = true,
                    onFocusChange = { heroFocused = it }, up = state.topFocus,
                    onClick = { state.go(Screen.MovieDetail(m)) },
                )
            }
            Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                featured.indices.forEach { i ->
                    Box(
                        Modifier
                            .width(if (i == index) 26.dp else 7.dp)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = if (i == index) 1f else 0.35f)),
                    )
                }
            }
        }
    }
}
