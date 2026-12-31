package com.lumen.tv.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.lumen.tv.data.Category
import com.lumen.tv.data.Episode
import com.lumen.tv.data.Movie
import com.lumen.tv.data.Series

// ---------------- Grilles Films / Séries ----------------

@Composable
private fun <T> CatalogGrid(
    cats: List<Category>,
    selected: String,
    onSelect: (String) -> Unit,
    entries: List<T>,
    title: (T) -> String,
    image: (T) -> String?,
    badge: (T) -> String?,
    progress: (T) -> Float?,
    onOpen: (T) -> Unit,
) {
    val c = LocalColors.current
    val first = remember { FocusRequester() }
    InitialFocus(first, selected)
    val top = LocalState.current.topFocus
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 92.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = EDGE.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Chip("Ajouts récents", selected == "recent", { onSelect("recent") }, if (entries.isEmpty()) first else null, up = top) }
            items(cats, key = { it.id }) { cat -> Chip(cat.name, selected == cat.id, { onSelect(cat.id) }, up = top) }
        }
        if (entries.isEmpty()) {
            Text("Rien à afficher ici.", color = c.mute, fontSize = 17.sp, modifier = Modifier.padding(EDGE.dp))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(138.dp),
                contentPadding = PaddingValues(start = EDGE.dp, end = EDGE.dp, top = 12.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                itemsIndexed(entries) { i, item ->
                    PosterCard(
                        title = title(item), image = image(item), width = 138.dp,
                        badge = badge(item), progress = progress(item),
                        focusRequester = if (i == 0) first else null,
                        onClick = { onOpen(item) },
                    )
                }
            }
        }
    }
}

@Composable
fun MoviesScreen(state: AppState) {
    val v = state.view
    val now = System.currentTimeMillis()
    val list = if (state.movieCat == "recent") v.recentMovies else v.moviesByCat[state.movieCat].orEmpty()
    CatalogGrid(
        cats = v.vodCats.filter { (v.moviesByCat[it.id]?.size ?: 0) > 0 },
        selected = state.movieCat,
        onSelect = { state.movieCat = it },
        entries = list,
        title = { it.name },
        image = { it.poster },
        badge = { if (isNewMovie(it, now)) "Nouveau" else null },
        progress = { m -> state.progress["movie:${m.id}"]?.let { it.position.toFloat() / it.duration.coerceAtLeast(1) } },
        onOpen = { state.go(Screen.MovieDetail(it)) },
    )
}

@Composable
fun SeriesListScreen(state: AppState) {
    val v = state.view
    val now = System.currentTimeMillis()
    val list = if (state.seriesCat == "recent") v.recentSeries else v.seriesByCat[state.seriesCat].orEmpty()
    CatalogGrid(
        cats = v.seriesCats.filter { (v.seriesByCat[it.id]?.size ?: 0) > 0 },
        selected = state.seriesCat,
        onSelect = { state.seriesCat = it },
        entries = list,
        title = { it.name },
        image = { it.cover },
        badge = { if (it.lastModified * 1000 > now - 3 * 24 * 3600 * 1000L) "Nouvel épisode" else null },
        progress = { null },
        onOpen = { state.go(Screen.SeriesDetail(it)) },
    )
}

// ---------------- Fiches ----------------

@Composable
private fun Backdrop(image: String?, title: String) {
    val c = LocalColors.current
    val kb = rememberInfiniteTransition(label = "kb")
    val zoom by kb.animateFloat(1f, 1.1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "z")
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(colorFor(title), Color.Black))),
        )
        if (!image.isNullOrBlank()) {
            AsyncImage(
                image, null, contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                    },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.15f)))),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to c.bg)),
        )
    }
}

@Composable
fun MovieDetailScreen(state: AppState, m: Movie) {
    LaunchedEffect(m.id) { state.loadVodInfo(m.id) }
    val info = state.vodInfo[m.id]
    val key = "movie:${m.id}"
    val p = state.progress[key]
    val fav = state.isFav(key)
    val playFocus = remember { FocusRequester() }
    InitialFocus(playFocus)
    Box(Modifier.fillMaxSize()) {
        Backdrop(info?.backdrop ?: m.poster, m.name)
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = EDGE.dp, bottom = 56.dp)
                .width(680.dp),
        ) {
            Text(
                "Film" + if (isNewMovie(m)) " · Nouveauté" else "",
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
            Text(m.name, color = Color.White, fontSize = 48.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(info?.year, info?.genre, info?.durationSec?.takeIf { it > 0 }?.let { remaining(it * 1000L) }, m.rating?.let { "★ $it" })
            if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
            Text(info?.plot ?: "Chargement du résumé…", color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            info?.cast?.let { Text("Avec $it", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)) }
            if (p != null) {
                Column(Modifier.padding(top = 14.dp).width(320.dp)) {
                    ProgressLine(p.position.toFloat() / p.duration.coerceAtLeast(1))
                    Text("Reste ${remaining(p.duration - p.position)}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    if (p != null) "Reprendre à ${clock(p.position)}" else "Lecture",
                    icon = Icons.Filled.PlayArrow, primary = true, onImage = true, focusRequester = playFocus,
                    onClick = { state.playMovie(m) }, up = state.topFocus,
                )
                if (p != null) ActionButton("Depuis le début", icon = Icons.Filled.Refresh, onImage = true, onClick = { state.playMovie(m, fromStart = true) }, up = state.topFocus)
                ActionButton(
                    if (fav) "Dans ma liste" else "Ma liste",
                    icon = if (fav) Icons.Filled.Check else Icons.Filled.FavoriteBorder, onImage = true,
                    onClick = { state.toggleFav(key) }, up = state.topFocus,
                )
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(state: AppState, s: Series) {
    val c = LocalColors.current
    LaunchedEffect(s.id) {
        state.season = 1
        state.loadSeriesInfo(s)
    }
    val info = state.seriesInfo[s.id]
    val key = "series:${s.id}"
    val fav = state.isFav(key)
    val playFocus = remember { FocusRequester() }
    InitialFocus(playFocus)

    val allEpisodes: List<Episode> = info?.seasons?.values?.flatten().orEmpty()
    val inProgress = allEpisodes.firstOrNull { state.progress["ep:${s.id}:${it.id}"] != null }
    val target = inProgress ?: allEpisodes.firstOrNull()
    val seasons = info?.seasons?.keys?.toList().orEmpty()
    val season = if (state.season in seasons) state.season else seasons.firstOrNull() ?: 1
    val episodes = info?.seasons?.get(season).orEmpty()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(520.dp),
        ) { Backdrop(info?.backdrop ?: s.cover, s.name) }
        LazyColumn(contentPadding = PaddingValues(top = 150.dp, bottom = 48.dp)) {
            item {
                Column(
                    Modifier
                        .padding(start = EDGE.dp)
                        .width(680.dp),
                ) {
                    Text("Série", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(s.name, color = Color.White, fontSize = 48.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(s.year, s.genre, if (seasons.isNotEmpty()) "${seasons.size} saison${if (seasons.size > 1) "s" else ""}" else null, s.rating?.let { "★ $it" })
                    if (meta.isNotEmpty()) Text(meta.joinToString("  ·  "), color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
                    Text(info?.plot ?: s.plot ?: "", color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val tp = target?.let { state.progress["ep:${s.id}:${it.id}"] }
                        ActionButton(
                            when {
                                target == null -> if (info == null) "Chargement…" else "Aucun épisode"
                                tp != null -> "Reprendre S${target.season} É${target.num} à ${clock(tp.position)}"
                                else -> "Regarder S${target.season} É${target.num}"
                            },
                            icon = Icons.Filled.PlayArrow, primary = true, onImage = true, focusRequester = playFocus,
                            onClick = { target?.let { state.playEpisode(s, it) } }, up = state.topFocus,
                        )
                        ActionButton(
                            if (fav) "Dans ma liste" else "Ma liste",
                            icon = if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, onImage = true,
                            onClick = { state.toggleFav(key) }, up = state.topFocus,
                        )
                    }
                }
            }
            if (seasons.size > 1) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = EDGE.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(seasons) { n -> Chip("Saison $n", n == season, { state.season = n }) }
                    }
                }
            } else item { Spacer(Modifier.height(18.dp)) }
            items(episodes, key = { it.id }) { e -> EpisodeRow(state, s, e) }
        }
    }
}

@Composable
private fun EpisodeRow(state: AppState, s: Series, e: Episode) {
    val c = LocalColors.current
    val p = state.progress["ep:${s.id}:${e.id}"]
    Focusable(
        onClick = { state.playEpisode(s, e) },
        modifier = Modifier
            .padding(horizontal = EDGE.dp, vertical = 4.dp)
            .width(900.dp)
            .height(100.dp),
        shape = RoundedCornerShape(14.dp),
        focusedScale = 1.03f,
    ) { f ->
        Row(
            Modifier
                .fillMaxSize()
                .background(if (f) c.card2 else Color.Transparent)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(142.dp)
                    .height(80.dp)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                Artwork(s.name, e.image ?: s.cover, Modifier.fillMaxSize())
                if (p != null) ProgressLine(p.position.toFloat() / p.duration.coerceAtLeast(1), Modifier.align(Alignment.BottomCenter).padding(6.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("${e.num}. ${e.title}", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val d = if (e.durationSec > 0) remaining(e.durationSec * 1000L) else ""
                Text(listOf(d, p?.let { "reste " + remaining(it.duration - it.position) } ?: "").filter { it.isNotBlank() }.joinToString(" · "), color = c.mute, fontSize = 13.sp)
                e.plot?.let { Text(it, color = c.mute, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            Box(Modifier.size(8.dp))
        }
    }
}
