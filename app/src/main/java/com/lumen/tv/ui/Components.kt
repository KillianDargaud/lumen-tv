package com.lumen.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

const val EDGE = 48

/** Élément sélectionnable à la télécommande : zoom élastique, ombre et contour au focus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Focusable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    focusedScale: Float = 1.08f,
    outline: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    up: FocusRequester? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) focusedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "focusScale",
    )
    val c = LocalColors.current
    val interaction = remember { MutableInteractionSource() }
    var downAt by remember { mutableLongStateOf(0L) }
    var longFired by remember { mutableStateOf(false) }
    Box(
        modifier
            .zIndex(if (focused) 2f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(if (focused) 22.dp else 0.dp, shape, clip = false)
            .clip(shape)
            .then(if (outline && focused) Modifier.border(3.dp, c.ink.copy(alpha = 0.9f), shape) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (up != null) Modifier.focusProperties { this.up = up } else Modifier)
            .onFocusChanged {
                if (focused != it.isFocused) {
                    focused = it.isFocused
                    onFocusChange?.invoke(it.isFocused)
                }
            }
            .onPreviewKeyEvent { e ->
                if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                val now = System.currentTimeMillis()
                when (e.type) {
                    KeyEventType.KeyDown -> {
                        if (downAt == 0L) {
                            downAt = now
                            longFired = false
                        } else if (!longFired && onLongClick != null && now - downAt > 600) {
                            longFired = true
                            onLongClick()
                        }
                    }
                    KeyEventType.KeyUp -> {
                        val held = if (downAt == 0L) 0L else now - downAt
                        downAt = 0L
                        if (!longFired) {
                            if (onLongClick != null && held > 600) onLongClick() else onClick()
                        }
                        longFired = false
                    }
                    else -> {}
                }
                true
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) { content(focused) }
}

/** Reflet lumineux qui traverse une carte quand elle prend le focus. */
@Composable
fun BoxScope.Shine(focused: Boolean) {
    val x = remember { Animatable(-1f) }
    LaunchedEffect(focused) {
        if (focused) {
            x.snapTo(-1f)
            x.animateTo(1.6f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    if (focused) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { translationX = x.value * size.width }
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Transparent, 0.45f to Color.White.copy(alpha = 0.28f), 0.6f to Color.Transparent,
                    ),
                ),
        )
    }
}

private val placeholderColors = listOf(
    Color(0xFF2C5A86), Color(0xFF6E4580), Color(0xFF1D7650), Color(0xFFA33A3A),
    Color(0xFFC0632B), Color(0xFF26465A), Color(0xFF675742), Color(0xFF463B86),
)

fun colorFor(text: String): Color = placeholderColors[abs(text.hashCode()) % placeholderColors.size]

/** Image d'affiche avec un fond de remplacement tant qu'elle charge ou si elle manque. */
@Composable
fun Artwork(title: String, image: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val base = colorFor(title)
    Box(
        modifier.background(Brush.linearGradient(listOf(base.copy(alpha = 0.95f), Color(0xFF111114)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title.take(28),
            color = Color.White.copy(alpha = 0.85f),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 3,
            modifier = Modifier.padding(12.dp),
        )
        if (!image.isNullOrBlank()) {
            AsyncImage(model = image, contentDescription = null, contentScale = contentScale, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
fun ProgressLine(value: Float, modifier: Modifier = Modifier, color: Color = Color.White, track: Color = Color.White.copy(alpha = 0.28f)) {
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color),
        )
    }
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.Black,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun PosterCard(
    title: String,
    image: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 140.dp,
    progress: Float? = null,
    badge: String? = null,
    focusRequester: FocusRequester? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val c = LocalColors.current
    Column(modifier.width(width)) {
        Focusable(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            focusRequester = focusRequester,
            onLongClick = onLongClick,
        ) { f ->
            Artwork(title, image, Modifier.fillMaxSize())
            Shine(f)
            if (badge != null) Badge(badge, Modifier.align(Alignment.TopStart).padding(8.dp))
            if (progress != null) {
                ProgressLine(progress, Modifier.align(Alignment.BottomCenter).padding(10.dp))
            }
        }
        Text(
            title,
            color = c.mute,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun WideCard(
    title: String,
    subtitle: String,
    image: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 260.dp,
    progress: Float? = null,
    logo: Boolean = false,
    tag: String? = null,
    focusRequester: FocusRequester? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val c = LocalColors.current
    Column(modifier.width(width)) {
        Focusable(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            focusRequester = focusRequester,
            onLongClick = onLongClick,
        ) { f ->
            if (logo) {
                val base = colorFor(title)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(listOf(base, base.copy(alpha = 0.55f), Color(0xFF0B0B0D)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(title.take(14), color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 1)
                    if (!image.isNullOrBlank()) {
                        AsyncImage(
                            model = image,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .matchParentSize()
                                .background(base)
                                .padding(22.dp),
                        )
                    }
                }
            } else {
                Artwork(title, image, Modifier.fillMaxSize())
            }
            Shine(f)
            if (tag != null) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF453A)),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(tag, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (progress != null) ProgressLine(progress, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        Text(
            title,
            color = c.ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        if (subtitle.isNotBlank()) {
            Text(subtitle, color = c.mute, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, focusRequester: FocusRequester? = null, up: FocusRequester? = null) {
    val c = LocalColors.current
    Focusable(onClick = onClick, shape = RoundedCornerShape(11.dp), focusedScale = 1.07f, outline = false, focusRequester = focusRequester, up = up) { f ->
        Text(
            text,
            color = if (f || selected) (if (f) c.bg else c.ink) else c.mute,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1,
            modifier = Modifier
                .background(if (f) c.ink else if (selected) c.card2 else c.card)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

/** Bouton d'action. onImage = posé sur une image (toujours sombre). */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    onImage: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
    up: FocusRequester? = null,
) {
    val c = LocalColors.current
    Focusable(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.07f,
        outline = false,
        focusRequester = focusRequester,
        onFocusChange = onFocusChange,
        up = up,
    ) { f ->
        val bg = when {
            f -> if (onImage) Color.White else c.ink
            primary -> if (onImage) Color.White.copy(alpha = 0.92f) else c.accent
            else -> if (onImage) Color.White.copy(alpha = 0.18f) else c.card2
        }
        val fg = when {
            f -> if (onImage) Color.Black else c.bg
            primary -> if (onImage) Color.Black else c.onAccent
            else -> if (onImage) Color.White else c.ink
        }
        Row(
            Modifier
                .background(bg)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
        }
    }
}

/** Rangée horizontale avec titre, qui apparaît en glissant. */
@Composable
fun RowSection(
    title: String,
    index: Int,
    trailing: String? = null,
    content: LazyListScope.() -> Unit,
) {
    val c = LocalColors.current
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(70L * index.coerceAtMost(6))
        a.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
    }
    Column(
        Modifier
            .padding(top = 18.dp)
            .graphicsLayer {
                alpha = a.value
                translationY = (1f - a.value) * 70f
            },
    ) {
        Row(Modifier.padding(horizontal = EDGE.dp), verticalAlignment = Alignment.Bottom) {
            Text(title, color = c.ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            if (trailing != null) Text(trailing, color = c.mute, fontSize = 13.sp)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = EDGE.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}

@Composable
fun rememberNow(periodMs: Long = 30_000L): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(periodMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

fun hhmm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(ms))

fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val x = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, x) else "%02d:%02d".format(m, x)
}

fun remaining(ms: Long): String {
    val m = (ms / 60000).coerceAtLeast(1)
    return if (m >= 60) "${m / 60} h ${"%02d".format(m % 60)}" else "$m min"
}

@Composable
fun Avatar(name: String, color: Long, size: Dp, fontSize: Int) {
    val base = Color(color)
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(base.copy(alpha = 0.75f), base, Color.Black.copy(alpha = 0.6f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontSize = fontSize.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val c = LocalColors.current
    Text(text, color = c.ink, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, modifier = modifier)
}

/** Les flèches Haut/Bas sortent d'un champ de texte au lieu d'y rester bloquées. */
fun Modifier.dpadNav(up: (() -> Unit)? = null, down: (() -> Unit)? = null): Modifier = onPreviewKeyEvent { e ->
    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (e.key) {
        Key.DirectionDown -> if (down != null) { down(); true } else false
        Key.DirectionUp -> if (up != null) { up(); true } else false
        else -> false
    }
}

fun FocusManager.down() { moveFocus(FocusDirection.Down) }
fun FocusManager.up() { moveFocus(FocusDirection.Up) }

/** Défilement minimal : la liste ne bouge que si l'élément sélectionné sort de l'écran. */
@OptIn(ExperimentalFoundationApi::class)
val MinimalBringIntoView = object : androidx.compose.foundation.gestures.BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val margin = 48f
        val trailing = offset + size
        return when {
            offset >= 0f && trailing <= containerSize -> 0f
            size > containerSize -> offset
            offset < 0f -> offset - margin
            else -> trailing - containerSize + margin
        }
    }
}
