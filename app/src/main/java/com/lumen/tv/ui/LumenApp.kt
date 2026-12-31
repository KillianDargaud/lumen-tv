package com.lumen.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

val LocalState = staticCompositionLocalOf<AppState> { error("AppState manquant") }

/** Donne le focus à un élément à l'ouverture d'un écran (et au retour du lecteur). */
@Composable
fun InitialFocus(fr: FocusRequester, key: Any? = Unit) {
    val state = LocalState.current
    val tick = state.focusTick
    LaunchedEffect(key, tick) {
        delay(140)
        val ok = runCatching { fr.requestFocus() }.isSuccess
        if (!ok) runCatching { state.topFocus.requestFocus() }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LumenApp(state: AppState) {
    val colors = Themes[state.theme] ?: Themes.getValue("nuit")
    val density = LocalDensity.current
    BackHandler(enabled = state.canGoBack) { state.back() }
    CompositionLocalProvider(
        LocalColors provides colors,
        LocalState provides state,
        LocalDensity provides Density(density.density, density.fontScale * (if (state.bigText) 1.18f else 1f)),
        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides MinimalBringIntoView,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.bg),
        ) {
            val screen = state.screen
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    (fadeIn(tween(380)) + slideInVertically(tween(420)) { it / 18 }) togetherWith fadeOut(tween(160))
                },
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.Login -> LoginScreen(state)
                    Screen.Profiles -> ProfilesScreen(state)
                    is Screen.EditProfile -> EditProfileScreen(state, s.profile)
                    Screen.Home -> HomeScreen(state)
                    Screen.Guide -> GuideScreen(state)
                    Screen.Movies -> MoviesScreen(state)
                    Screen.SeriesList -> SeriesListScreen(state)
                    Screen.Search -> SearchScreen(state)
                    Screen.Settings -> SettingsScreen(state)
                    Screen.History -> HistoryScreen(state)
                    is Screen.MovieDetail -> MovieDetailScreen(state, s.movie)
                    is Screen.SeriesDetail -> SeriesDetailScreen(state, s.series)
                }
            }
            val showBar = state.profile != null && screen !is Screen.Login && screen !is Screen.Profiles && screen !is Screen.EditProfile
            if (showBar) TopBar(state)

            state.playing?.let { item -> key(item.key) { PlayerScreen(state, item) } }
            state.resume?.let { ResumeDialog(state, it) }
            ToastHost(state)
        }
    }
}

@Composable
private fun LogoRing(size: Int) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.minDimension * 0.24f
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(Color(0xFFFF9F6B), Color(0xFFFF5E7E), Color(0xFF8B7BFF), Color(0xFF4FC3FF), Color(0xFFFF9F6B)),
                center = Offset(this.size.width / 2, this.size.height / 2),
            ),
            radius = (this.size.minDimension - w) / 2,
            style = Stroke(width = w),
        )
    }
}

@Composable
fun TopBar(state: AppState) {
    val c = LocalColors.current
    val now = rememberNow()
    val current = state.screen
    val tabs = listOf(Screen.Home to "Accueil", Screen.Guide to "Guide TV", Screen.Movies to "Films", Screen.SeriesList to "Séries")
    fun isOn(s: Screen): Boolean = when (s) {
        Screen.Movies -> current == Screen.Movies || current is Screen.MovieDetail
        Screen.SeriesList -> current == Screen.SeriesList || current is Screen.SeriesDetail
        Screen.Settings -> current == Screen.Settings || current == Screen.History
        else -> current == s
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(c.glass)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LogoRing(22)
        Spacer(Modifier.width(10.dp))
        Text("Lumen", color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.forEach { (s, label) ->
                Focusable(
                    onClick = { state.tab(s) },
                    shape = RoundedCornerShape(11.dp),
                    focusedScale = 1.08f,
                    outline = false,
                    focusRequester = if (s == Screen.Home) state.topFocus else null,
                ) { f ->
                    Text(
                        label,
                        color = if (f) c.bg else if (isOn(s)) c.ink else c.mute,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .background(if (f) c.ink else if (isOn(s)) c.card2 else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        listOf(Screen.Search to Icons.Filled.Search, Screen.Settings to Icons.Filled.Settings).forEach { (s, icon) ->
            Focusable(onClick = { state.tab(s) }, shape = RoundedCornerShape(11.dp), focusedScale = 1.1f, outline = false) { f ->
                Box(
                    Modifier
                        .background(if (f) c.ink else if (isOn(s)) c.card2 else Color.Transparent)
                        .padding(9.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = if (f) c.bg else c.mute, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(hhmm(now), color = c.mute, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp))
        state.profile?.let { p ->
            Focusable(onClick = { state.go(Screen.Profiles) }, shape = CircleShape, focusedScale = 1.12f) {
                Avatar(p.name, p.color, 36.dp, 15)
            }
        }
    }
}

@Composable
fun ToastHost(state: AppState) {
    val c = LocalColors.current
    val t = state.toast
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(t) {
        if (t != null) {
            visible = true
            delay(2600)
            visible = false
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = visible && t != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            Text(
                t?.second ?: "",
                color = c.ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier
                    .padding(bottom = 40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.bg.copy(alpha = 0.92f))
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            )
        }
    }
}

/** « Reprendre à 52:00 ? » — navigation manuelle pour ne pas perdre le focus. */
@Composable
fun ResumeDialog(state: AppState, p: com.lumen.tv.data.Progress) {
    val c = LocalColors.current
    val fr = remember { FocusRequester() }
    var sel by remember { mutableIntStateOf(0) }
    val options = listOf("Reprendre à ${clock(p.position)}", "Depuis le début", "Annuler")
    fun choose(i: Int) {
        when (i) {
            0 -> state.playProgress(p)
            1 -> state.playProgress(p, fromStart = true)
            else -> state.closeResume()
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching { fr.requestFocus() }
    }
    BackHandler { state.closeResume() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .focusRequester(fr)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent e.key != Key.Back
                when (e.key) {
                    Key.DirectionUp -> sel = (sel - 1).coerceAtLeast(0)
                    Key.DirectionDown -> sel = (sel + 1).coerceAtMost(options.lastIndex)
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> choose(sel)
                    Key.Back -> return@onPreviewKeyEvent false
                    else -> {}
                }
                true
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
            Column(
                Modifier
                    .width(460.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(c.bg),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                ) {
                    Artwork(p.title, p.image, Modifier.fillMaxSize())
                    ProgressLine(p.position.toFloat() / p.duration.coerceAtLeast(1), Modifier.align(Alignment.BottomCenter).padding(12.dp))
                }
                Column(Modifier.padding(22.dp)) {
                    Text(p.subtitle, color = c.mute, fontSize = 13.sp)
                    Text(p.title, color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tu t’es arrêté à ${clock(p.position)}, il reste ${remaining(p.duration - p.position)}.",
                        color = c.mute,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    )
                    options.forEachIndexed { i, label ->
                        val on = i == sel
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (on) c.ink else c.card2)
                                .height(50.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (i == 0) {
                                Icon(Icons.Filled.PlayArrow, null, tint = if (on) c.bg else c.ink)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(label, color = if (on) c.bg else c.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
