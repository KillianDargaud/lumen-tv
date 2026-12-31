package com.lumen.tv.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lumen.tv.data.PlayItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val digitKeys = listOf(
    Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine,
)
private val numpadKeys = listOf(
    Key.NumPad0, Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5, Key.NumPad6, Key.NumPad7, Key.NumPad8, Key.NumPad9,
)

private class Control(val label: String, val action: () -> Unit)

private fun cycleTrack(player: ExoPlayer, type: Int): String {
    val groups = player.currentTracks.groups.filter { it.type == type && it.isSupported }
    val kind = if (type == C.TRACK_TYPE_AUDIO) "Audio" else "Sous-titres"
    if (groups.isEmpty()) return "$kind : aucune autre piste"
    val cur = groups.indexOfFirst { it.isSelected }
    val params = player.trackSelectionParameters.buildUpon()
    if (type == C.TRACK_TYPE_TEXT && cur == groups.lastIndex) {
        player.trackSelectionParameters = params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        return "Sous-titres désactivés"
    }
    val next = groups[(cur + 1).mod(groups.size)]
    player.trackSelectionParameters = params
        .setTrackTypeDisabled(type, false)
        .setOverrideForType(TrackSelectionOverride(next.mediaTrackGroup, 0))
        .build()
    val f = next.getTrackFormat(0)
    val name = f.label ?: f.language?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale.FRANCE) } ?: "piste ${(cur + 1).mod(groups.size) + 1}"
    return "$kind : $name"
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(state: AppState, item: PlayItem) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = LocalColors.current
    val exo = remember {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("LumenTV/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
        ExoPlayer.Builder(ctx).setMediaSourceFactory(DefaultMediaSourceFactory(http)).build()
    }
    val fr = remember { FocusRequester() }
    var overlay by remember { mutableStateOf(true) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var sel by remember { mutableIntStateOf(1) }
    var guide by remember { mutableStateOf(false) }
    var guideSel by remember { mutableIntStateOf(0) }
    var digits by remember { mutableStateOf("") }
    var buffering by remember { mutableStateOf(true) }
    var playingNow by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retries by remember { mutableIntStateOf(0) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var watchedMs by remember { mutableLongStateOf(0L) }
    var info by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playingNow = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    error = null
                    retries = 0
                }
                if (playbackState == Player.STATE_ENDED && !item.live) state.onEnded(item)
            }

            override fun onPlayerError(e: PlaybackException) {
                if (retries < 6) {
                    retries++
                    error = "Reconnexion… ($retries)"
                    scope.launch {
                        delay(1500L * retries)
                        exo.prepare()
                        exo.play()
                    }
                } else {
                    error = "Impossible de lire ce flux (${e.errorCodeName}). Essaie le format HLS dans Réglages."
                }
            }
        }
        exo.addListener(listener)
        exo.setMediaItem(MediaItem.fromUri(item.url))
        exo.prepare()
        if (!item.live && item.startPosition > 0) exo.seekTo(item.startPosition)
        exo.playWhenReady = true
        onDispose {
            if (!item.live) state.saveProgress(item, exo.currentPosition, exo.duration)
            state.addHistory(item, watchedMs / 1000)
            exo.removeListener(listener)
            exo.release()
        }
    }

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { fr.requestFocus() }
        if (item.seriesId >= 0) {
            state.catalog?.series?.firstOrNull { it.id == item.seriesId }?.let { state.loadSeriesInfo(it) }
        }
        var lastSave = System.currentTimeMillis()
        while (true) {
            delay(500)
            position = exo.currentPosition
            duration = exo.duration.coerceAtLeast(0L)
            if (exo.isPlaying) watchedMs += 500
            val idle = System.currentTimeMillis() - lastTouch
            if (overlay && !guide && idle > 5000 && exo.isPlaying) overlay = false
            if (info != null && idle > 2500) info = null
            if (digits.isNotEmpty() && idle > 1600) {
                digits.toIntOrNull()?.let { state.zapToNumber(it) }
                digits = ""
            }
            if (!item.live && System.currentTimeMillis() - lastSave > 5000) {
                lastSave = System.currentTimeMillis()
                state.saveProgress(item, position, duration)
            }
        }
    }

    val zapList = remember(item.key) { state.zapList() }
    val currentIndex = zapList.indexOfFirst { it.id == item.channelId }.coerceAtLeast(0)
    val next = state.nextEpisodeOf(item)


    fun seek(delta: Long) {
        exo.seekTo((exo.currentPosition + delta).coerceIn(0L, if (exo.duration > 0) exo.duration else Long.MAX_VALUE))
        overlay = true
    }

    val controls: List<Control> = if (item.live) listOf(
        Control("▲  Chaîne préc.") { state.zap(-1) },
        Control(if (state.isFav(item.key)) "♥  Favorite" else "♡  Favori") { state.toggleFav(item.key) },
        Control("▼  Chaîne suiv.") { state.zap(1) },
        Control("Mini-guide") { guide = true; guideSel = currentIndex },
        Control("Dernière chaîne") { state.previousChannel() },
        Control("Audio") { info = cycleTrack(exo, C.TRACK_TYPE_AUDIO) },
        Control("Sous-titres") { info = cycleTrack(exo, C.TRACK_TYPE_TEXT) },
        Control("Quitter") { state.stopPlayback() },
    ) else listOfNotNull(
        Control("−10 s") { seek(-10_000) },
        Control(if (playingNow) "❚❚  Pause" else "▶  Lecture") { if (exo.isPlaying) exo.pause() else exo.play() },
        Control("+30 s") { seek(30_000) },
        next?.let { (s, e) -> Control("Épisode suivant") { state.playEpisode(s, e, fromStart = true) } },
        Control("Audio") { info = cycleTrack(exo, C.TRACK_TYPE_AUDIO) },
        Control("Sous-titres") { info = cycleTrack(exo, C.TRACK_TYPE_TEXT) },
        Control("Quitter") { state.stopPlayback() },
    )
    if (sel > controls.lastIndex) sel = controls.lastIndex

    BackHandler {
        when {
            guide -> guide = false
            overlay && playingNow -> overlay = false
            else -> state.stopPlayback()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(fr)
            .focusable()
            .onPreviewKeyEvent { e ->
                val k = e.key
                if (e.type == KeyEventType.KeyDown) android.util.Log.d("LUMENKEY", "lecteur ${item.key} touche $k overlay=$overlay guide=$guide")
                if (k == Key.Back) return@onPreviewKeyEvent false
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                lastTouch = System.currentTimeMillis()
                if (guide) {
                    when (k) {
                        Key.DirectionUp -> guideSel = (guideSel - 1).coerceAtLeast(0)
                        Key.DirectionDown -> guideSel = (guideSel + 1).coerceAtMost(zapList.lastIndex)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            zapList.getOrNull(guideSel)?.let { state.playChannel(it) }
                            guide = false
                        }
                        Key.DirectionLeft, Key.DirectionRight -> guide = false
                        else -> {}
                    }
                    return@onPreviewKeyEvent true
                }
                val d = digitKeys.indexOf(k).takeIf { it >= 0 } ?: numpadKeys.indexOf(k).takeIf { it >= 0 }
                if (item.live && d != null) {
                    digits = (digits + d).takeLast(4)
                    return@onPreviewKeyEvent true
                }
                when (k) {
                    Key.DirectionUp, Key.ChannelUp -> if (item.live) state.zap(-1) else overlay = true
                    Key.DirectionDown, Key.ChannelDown -> if (item.live) state.zap(1) else overlay = true
                    Key.DirectionLeft -> when {
                        overlay -> sel = (sel - 1).coerceAtLeast(0)
                        item.live -> { guide = true; guideSel = currentIndex }
                        else -> seek(-10_000)
                    }
                    Key.DirectionRight -> when {
                        overlay -> sel = (sel + 1).coerceAtMost(controls.lastIndex)
                        item.live -> overlay = true
                        else -> seek(30_000)
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (overlay) controls.getOrNull(sel)?.action?.invoke() else overlay = true
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        if (exo.isPlaying) exo.pause() else exo.play()
                        overlay = true
                    }
                    Key.MediaFastForward -> if (!item.live) seek(30_000)
                    Key.MediaRewind -> if (!item.live) seek(-10_000)
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    player = exo
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        val err = error
        if (buffering || err != null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                if (err == null || err.startsWith("Reconnexion")) CircularProgressIndicator(color = Color.White)
                if (err != null) Text(err, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(top = 14.dp))
            }
        }

        if (digits.isNotEmpty()) {
            Text(
                digits, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(40.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }

        info?.let {
            Text(
                it, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = overlay,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(horizontal = EDGE.dp, vertical = 28.dp),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xCC1E1E22))
                        .padding(24.dp),
                ) {
                    if (item.live) {
                        val now = rememberNow(15_000)
                        val p = state.nowProgram(item.channelId, now)
                        val n = state.nextProgram(item.channelId, now)
                        val ch = state.view.channelById[item.channelId]
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "DIRECT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFFFF453A))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("${ch?.let { state.channelNumber(it) } ?: ""}  ·  ${item.title}", color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp)
                            Spacer(Modifier.weight(1f))
                            Text(hhmm(now), color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
                        }
                        Text(p?.title ?: item.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(
                            listOfNotNull(p?.let { "${hhmm(it.start)} – ${hhmm(it.end)}" }, n?.let { "Ensuite : ${it.title} à ${hhmm(it.start)}" }).joinToString("  ·  ").ifBlank { "Pas de guide des programmes" },
                            color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(14.dp))
                        ProgressLine(p?.let { (now - it.start).toFloat() / (it.end - it.start) } ?: 0f)
                    } else {
                        Text(item.subtitle, color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(item.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${clock(position)} / ${clock(duration)}", color = Color.White.copy(alpha = 0.75f), fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(14.dp))
                        ProgressLine(if (duration > 0) position.toFloat() / duration else 0f)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        controls.forEachIndexed { i, ctl ->
                            val on = i == sel
                            Text(
                                ctl.label,
                                color = if (on) Color.Black else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (on) Color.White else Color.White.copy(alpha = 0.13f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }
                    Text(
                        if (item.live) "Haut / Bas : zapper  ·  Gauche : mini-guide  ·  Chiffres : numéro de chaîne  ·  Retour : masquer"
                        else "Gauche / Droite : choisir  ·  OK : valider  ·  Retour : masquer puis quitter",
                        color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = guide,
            enter = fadeIn() + slideInHorizontally { -it },
            exit = fadeOut() + slideOutHorizontally { -it },
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(guideSel) { listState.animateScrollToItem((guideSel - 3).coerceAtLeast(0)) }
            val now = rememberNow(30_000)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(420.dp)
                    .background(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.6f)))),
                contentPadding = PaddingValues(vertical = 40.dp, horizontal = 20.dp),
            ) {
                itemsIndexed(zapList, key = { _, ch -> ch.id }) { i, ch ->
                    LaunchedEffect(ch.id) { state.loadEpg(ch.id) }
                    val on = i == guideSel
                    val p = state.nowProgram(ch.id, now)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Color.White else Color.Transparent)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${state.channelNumber(ch)}", color = if (on) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.5f), fontSize = 14.sp, modifier = Modifier.width(40.dp))
                        Column(Modifier.weight(1f)) {
                            Text(ch.name, color = if (on) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(p?.title ?: "", color = if (on) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.55f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (ch.id == item.channelId) Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFF453A)))
                    }
                }
            }
        }
    }
}
