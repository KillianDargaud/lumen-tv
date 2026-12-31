package com.lumen.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lumen.tv.data.Channel
import com.lumen.tv.data.Program

private const val SPAN_MIN = 150
private const val DP_PER_MIN = 3.8f
private const val CHANNEL_W = 230

@Composable
fun GuideScreen(state: AppState) {
    val c = LocalColors.current
    val v = state.view
    val now = rememberNow()
    val windowStart = (now / (30 * 60_000L)) * (30 * 60_000L)
    val windowEnd = windowStart + SPAN_MIN * 60_000L
    val first = remember { FocusRequester() }
    InitialFocus(first, state.guideCat)

    val favIds = state.favorites.filter { it.startsWith("live:") }.mapNotNull { it.removePrefix("live:").toIntOrNull() }.toSet()
    val cat = if (state.guideCat == "fav" && favIds.isEmpty()) "all" else state.guideCat
    val channels: List<Channel> = when (cat) {
        "fav" -> v.channels.filter { it.id in favIds }
        "all" -> v.channels
        else -> v.channelsByCat[state.guideCat].orEmpty()
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 92.dp),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = EDGE.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Chip("Favoris", cat == "fav", { state.guideCat = "fav" }, if (channels.isEmpty()) first else null, up = state.topFocus) }
            item { Chip("Toutes", cat == "all", { state.guideCat = "all" }, up = state.topFocus) }
            items(v.liveCats, key = { it.id }) { lc ->
                Chip(lc.name, cat == lc.id, { state.guideCat = lc.id }, up = state.topFocus)
            }
        }
        // Heures
        Row(
            Modifier
                .padding(start = (EDGE + CHANNEL_W).dp, top = 6.dp)
                .height(26.dp),
        ) {
            Box(Modifier.width((SPAN_MIN * DP_PER_MIN).dp)) {
                for (k in 0 until SPAN_MIN / 30) {
                    Text(
                        hhmm(windowStart + k * 30 * 60_000L),
                        color = c.mute, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.offset(x = (k * 30 * DP_PER_MIN).dp),
                    )
                }
            }
        }
        if (channels.isEmpty()) {
            Text(
                if (cat == "fav") "Aucune chaîne favorite. Dans une catégorie, fais un appui long sur OK pour ajouter une chaîne."
                else "Aucune chaîne dans cette catégorie.",
                color = c.mute, fontSize = 17.sp, modifier = Modifier.padding(EDGE.dp),
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(start = EDGE.dp, end = EDGE.dp, bottom = 48.dp)) {
                items(channels, key = { it.id }) { ch ->
                    GuideRow(state, ch, windowStart, windowEnd, now, if (ch.id == channels.first().id) first else null)
                }
            }
        }
    }
}

@Composable
private fun GuideRow(state: AppState, ch: Channel, start: Long, end: Long, now: Long, fr: FocusRequester?) {
    val c = LocalColors.current
    LaunchedEffect(ch.id) { state.loadEpg(ch.id) }
    val programs: List<Program> = state.epg[ch.id].orEmpty().filter { it.end > start && it.start < end }
    val fav = state.isFav("live:${ch.id}")
    Row(
        Modifier
            .fillMaxWidth()
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Focusable(
            onClick = { state.playChannel(ch) },
            onLongClick = { state.toggleFav("live:${ch.id}") },
            modifier = Modifier
                .width((CHANNEL_W - 10).dp)
                .height(62.dp),
            shape = RoundedCornerShape(12.dp),
            focusedScale = 1.04f,
            focusRequester = fr,
        ) { f ->
            Row(
                Modifier
                    .fillMaxSize()
                    .background(if (f) c.card2 else Color.Transparent)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.channelNumber(ch)}", color = c.mute, fontSize = 13.sp, modifier = Modifier.width(30.dp))
                Box(
                    Modifier
                        .size(width = 58.dp, height = 38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorFor(ch.name)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(ch.name.take(4), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    if (!ch.logo.isNullOrBlank()) {
                        AsyncImage(ch.logo, null, contentScale = ContentScale.Fit, modifier = Modifier
                            .fillMaxSize()
                            .background(colorFor(ch.name))
                            .padding(4.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(ch.name, color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (fav) Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF453A), modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .width((SPAN_MIN * DP_PER_MIN).dp)
                .fillMaxHeight(),
        ) {
            if (programs.isEmpty()) {
                ProgramBlock(
                    title = "Pas de guide pour cette chaîne", time = "", current = true, past = false,
                    x = 0f, w = SPAN_MIN * DP_PER_MIN - 4f, onClick = { state.playChannel(ch) },
                )
            } else {
                programs.forEach { p ->
                    val s = maxOf(p.start, start)
                    val e = minOf(p.end, end)
                    val x = (s - start) / 60_000f * DP_PER_MIN
                    val w = ((e - s) / 60_000f * DP_PER_MIN - 4f).coerceAtLeast(18f)
                    val current = p.start <= now && now < p.end
                    ProgramBlock(
                        title = p.title, time = "${hhmm(p.start)} – ${hhmm(p.end)}", current = current, past = p.end <= now,
                        x = x, w = w,
                        onClick = {
                            if (current) state.playChannel(ch)
                            else state.showToast(if (p.end <= now) "${p.title} est terminé" else "${p.title} commence à ${hhmm(p.start)}")
                        },
                    )
                }
            }
            val nowX = (now - start) / 60_000f * DP_PER_MIN
            Box(
                Modifier
                    .offset(x = nowX.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color(0xFFFF453A)),
            )
        }
    }
}

@Composable
private fun ProgramBlock(title: String, time: String, current: Boolean, past: Boolean, x: Float, w: Float, onClick: () -> Unit) {
    val c = LocalColors.current
    Focusable(
        onClick = onClick,
        modifier = Modifier
            .offset(x = x.dp)
            .padding(vertical = 5.dp)
            .width(w.dp)
            .fillMaxHeight(),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.04f,
        outline = false,
    ) { f ->
        Column(
            Modifier
                .fillMaxSize()
                .background(if (f) c.ink else if (current) c.card2 else c.card)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                title, color = if (f) c.bg else c.ink.copy(alpha = if (past) 0.5f else 1f),
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (time.isNotEmpty()) Text(time, color = if (f) c.bg.copy(alpha = 0.7f) else c.mute, fontSize = 12.sp, maxLines = 1)
        }
    }
}
