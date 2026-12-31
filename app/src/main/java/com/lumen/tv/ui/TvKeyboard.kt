package com.lumen.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val SHIFT = "⇧"
private const val BACK = "⌫"
private const val SPACE = "Espace"
private const val CLEAR = "Effacer"
private const val OK = "OK"

private val layout = listOf(
    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
    listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
    listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
    listOf(SHIFT, "w", "x", "c", "v", "b", "n", ".", "/", ":"),
    listOf("-", "_", "@", "#", "&", "?", "=", "!", "+", "*"),
    listOf(BACK, SPACE, CLEAR, OK),
)

/**
 * Champ de saisie pour la télécommande : un bouton qui ouvre le clavier de l'appli.
 * Évite les champs Android standard qui se bloquent sur certaines box.
 */
@Composable
fun TvField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val c = LocalColors.current
    Focusable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.03f,
        focusRequester = focusRequester,
    ) { f ->
        Column(
            Modifier
                .fillMaxWidth()
                .background(if (f) c.card2 else c.card)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(label, color = c.mute, fontSize = 13.sp)
            Text(
                when {
                    value.isEmpty() -> if (f) "Appuie sur OK pour écrire" else "—"
                    secret -> "•".repeat(value.length)
                    else -> value
                },
                color = if (value.isEmpty()) c.mute else c.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

/** Clavier plein écran piloté aux flèches. onDone reçoit le texte final. */
@Composable
fun TvKeyboard(
    title: String,
    initial: String,
    secret: Boolean = false,
    onChange: (String) -> Unit = {},
    onDone: (String) -> Unit,
    onClose: () -> Unit,
) {
    val c = LocalColors.current
    var text by remember { mutableStateOf(initial) }
    var row by remember { mutableIntStateOf(1) }
    var col by remember { mutableIntStateOf(0) }
    var upper by remember { mutableStateOf(false) }
    var reveal by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        val r = runCatching { fr.requestFocus() }
        android.util.Log.d("LUMENKEY", "clavier '$title' focus demandé : ${r.isSuccess} ${r.exceptionOrNull()?.message ?: ""}")
    }
    BackHandler { onClose() }

    fun set(t: String) {
        text = t
        onChange(t)
    }

    fun press(k: String) {
        when (k) {
            SHIFT -> upper = !upper
            BACK -> if (text.isNotEmpty()) set(text.dropLast(1))
            SPACE -> set("$text ")
            CLEAR -> set("")
            OK -> onDone(text)
            else -> set(text + if (upper) k.uppercase() else k)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .focusRequester(fr)
            .onFocusChanged { android.util.Log.d("LUMENKEY", "clavier '$title' focus=${it.isFocused}") }
            .focusable()
            .onPreviewKeyEvent { e ->
                android.util.Log.d("LUMENKEY", "clavier '$title' ${e.type} ${e.key} avant=($row,$col)")
                if (e.key == Key.Back) return@onPreviewKeyEvent false
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                when (e.key) {
                    Key.DirectionUp -> {
                        if (row > 0) {
                            row--
                            col = col.coerceAtMost(layout[row].lastIndex)
                        }
                    }
                    Key.DirectionDown -> {
                        if (row < layout.lastIndex) {
                            row++
                            col = col.coerceAtMost(layout[row].lastIndex)
                        }
                    }
                    Key.DirectionLeft -> col = if (col > 0) col - 1 else layout[row].lastIndex
                    Key.DirectionRight -> col = if (col < layout[row].lastIndex) col + 1 else 0
                    Key.DirectionCenter, Key.NumPadEnter -> press(layout[row][col])
                    Key.Enter -> onDone(text)
                    Key.Backspace, Key.Delete -> press(BACK)
                    Key.MediaPlayPause -> reveal = !reveal
                    else -> {
                        // Clavier physique ou chiffres de la télécommande
                        val cp = e.utf16CodePoint
                        if (cp in 32..126) set(text + cp.toChar())
                    }
                }
                true
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(c.bg)
                .padding(horizontal = 60.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = c.mute, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Box(
                Modifier
                    .padding(top = 8.dp, bottom = 18.dp)
                    .width(760.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.card2)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    (if (secret && !reveal) "•".repeat(text.length) else text) + "▏",
                    color = c.ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
            }
            layout.forEachIndexed { r, keys ->
                Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    keys.forEachIndexed { k, key ->
                        val on = r == row && k == col
                        val wide = key.length > 1
                        val label = when {
                            key == SHIFT -> if (upper) "abc" else "ABC"
                            !wide && upper -> key.uppercase()
                            else -> key
                        }
                        Box(
                            Modifier
                                .width(if (r == layout.lastIndex) 170.dp else if (wide) 64.dp else 64.dp)
                                .height(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        on -> c.ink
                                        key == OK -> c.highlight.copy(alpha = 0.35f)
                                        key == SHIFT && upper -> c.card2
                                        else -> c.card
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (on) c.bg else c.ink, fontSize = if (wide) 16.sp else 20.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Text(
                "Flèches : choisir  ·  OK : taper  ·  Retour : fermer" + if (secret) "  ·  Lecture/Pause : afficher le mot de passe" else "",
                color = c.mute, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
