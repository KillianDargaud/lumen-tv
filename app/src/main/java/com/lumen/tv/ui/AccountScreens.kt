package com.lumen.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.tv.data.Profile
import kotlinx.coroutines.delay

@Composable
fun lumenFieldColors() = LocalColors.current.let { c ->
    OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedBorderColor = c.ink,
        unfocusedBorderColor = c.card2,
        cursorColor = c.ink,
        focusedLabelColor = c.ink,
        unfocusedLabelColor = c.mute,
        focusedContainerColor = c.card2,
        unfocusedContainerColor = c.card,
    )
}

@Composable
fun LoginScreen(state: AppState) {
    val c = LocalColors.current
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    val userFr = remember { FocusRequester() }
    val passFr = remember { FocusRequester() }
    val btnFr = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submit() {
        keyboard?.hide()
        if (!state.loggingIn) state.login(server, user, pass)
    }
    InitialFocus(fr)
    Row(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1.15f)
                .fillMaxHeight()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF2B1A3A), Color(0xFF0B0B10), Color(0xFF13202E))),
                ),
            contentAlignment = Alignment.BottomStart,
        ) {
            Column(Modifier.padding(56.dp)) {
                Text("Lumen", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Toutes tes chaînes,\nau même endroit.",
                    color = Color.White,
                    fontSize = 46.sp,
                    lineHeight = 48.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 56.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Connexion", color = c.ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Text("Les identifiants Xtream Codes de ton abonnement.", color = c.mute, fontSize = 15.sp)
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = server, onValueChange = { server = it }, singleLine = true,
                label = { Text("Adresse du serveur (ex. http://exemple.tv:8080)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { userFr.requestFocus() }),
                colors = lumenFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fr)
                    .dpadNav(down = { userFr.requestFocus() }),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = user, onValueChange = { user = it }, singleLine = true,
                label = { Text("Identifiant") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { passFr.requestFocus() }),
                colors = lumenFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(userFr)
                    .dpadNav(up = { fr.requestFocus() }, down = { passFr.requestFocus() }),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pass, onValueChange = { pass = it }, singleLine = true,
                label = { Text("Mot de passe") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                colors = lumenFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passFr)
                    .dpadNav(up = { userFr.requestFocus() }, down = { btnFr.requestFocus() }),
            )
            state.loginError?.let {
                Text(it, color = Color(0xFFFF6B6B), fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
            }
            Spacer(Modifier.height(18.dp))
            ActionButton(
                text = if (state.loggingIn) "Connexion…" else "Se connecter",
                onClick = { submit() },
                primary = true,
                focusRequester = btnFr,
            )
            Text(
                "Astuce : après le mot de passe, appuie sur OK sur le clavier pour te connecter directement.",
                color = c.mute, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
fun ProfilesScreen(state: AppState) {
    val c = LocalColors.current
    val first = remember { FocusRequester() }
    InitialFocus(first)
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.card2, c.bg, c.bg))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(if (state.manageProfiles) "Gérer les profils" else "Qui regarde ?", color = c.ink, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
        if (state.loading && state.catalog == null) {
            Text("Chargement de ton catalogue…", color = c.mute, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(40.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            state.profiles.forEachIndexed { i, p ->
                ProfileTile(
                    name = p.name, color = p.color, index = i, kid = p.kid, manage = state.manageProfiles,
                    focusRequester = if (i == 0) first else null,
                    onClick = { if (state.manageProfiles) state.go(Screen.EditProfile(p)) else state.selectProfile(p) },
                )
            }
            if (state.profiles.size < 6) {
                AddTile(index = state.profiles.size, focusRequester = if (state.profiles.isEmpty()) first else null) {
                    state.go(Screen.EditProfile(null))
                }
            }
        }
        Spacer(Modifier.height(40.dp))
        Chip(if (state.manageProfiles) "Terminé" else "Gérer les profils", state.manageProfiles, { state.manageProfiles = !state.manageProfiles })
    }
}

@Composable
private fun ProfileTile(
    name: String, color: Long, index: Int, kid: Boolean, manage: Boolean,
    focusRequester: FocusRequester?, onClick: () -> Unit,
) {
    val c = LocalColors.current
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(90L * index)
        a.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            scaleX = 0.6f + 0.4f * a.value
            scaleY = 0.6f + 0.4f * a.value
            alpha = a.value.coerceIn(0f, 1f)
        },
    ) {
        Focusable(onClick = onClick, shape = CircleShape, focusedScale = 1.12f, focusRequester = focusRequester) {
            Box(contentAlignment = Alignment.Center) {
                Avatar(name, color, 130.dp, 52)
                if (manage) {
                    Box(
                        Modifier
                            .size(130.dp)
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center,
                    ) { Text("Modifier", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(name, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (kid) Text("Profil enfant", color = c.highlight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AddTile(index: Int, focusRequester: FocusRequester?, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Focusable(onClick = onClick, shape = CircleShape, focusedScale = 1.12f, focusRequester = focusRequester) {
            Box(
                Modifier
                    .size(130.dp)
                    .background(c.card2),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, null, tint = c.mute, modifier = Modifier.size(48.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        Text("Ajouter", color = c.mute, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun EditProfileScreen(state: AppState, profile: Profile?) {
    val c = LocalColors.current
    var name by remember { mutableStateOf(profile?.name ?: "") }
    var color by remember { mutableStateOf(profile?.color ?: ProfileColors[state.profiles.size % ProfileColors.size]) }
    var kid by remember { mutableStateOf(profile?.kid ?: false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    val fm = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    InitialFocus(fr)
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(if (profile == null) "Nouveau profil" else "Modifier le profil", color = c.ink, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(20.dp))
        Avatar(name.ifBlank { "?" }, color, 110.dp, 44)
        Spacer(Modifier.height(20.dp))
        Column(Modifier.width(460.dp)) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(14) }, singleLine = true,
                label = { Text("Prénom") }, colors = lumenFieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { keyboard?.hide(); fm.down() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fr)
                    .dpadNav(down = { fm.down() }),
            )
            Spacer(Modifier.height(16.dp))
            Text("Couleur", color = c.mute, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileColors.forEach { col ->
                    Focusable(onClick = { color = col }, shape = CircleShape, focusedScale = 1.15f) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .background(Color(col)),
                            contentAlignment = Alignment.Center,
                        ) { if (col == color) Icon(Icons.Filled.Check, null, tint = Color.White) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Toggle(
                title = "Profil enfant",
                subtitle = "Seulement les catégories jeunesse et animation",
                checked = kid,
                onToggle = { kid = !kid },
            )
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("Enregistrer", primary = true, onClick = {
                    if (name.isBlank()) state.showToast("Donne un prénom au profil")
                    else state.saveProfile(Profile(profile?.id ?: "p${System.currentTimeMillis()}", name.trim(), color, kid))
                })
                ActionButton("Annuler", onClick = { state.back() })
                if (profile != null && state.profiles.size > 1) {
                    ActionButton(
                        if (confirmDelete) "Confirmer la suppression" else "Supprimer",
                        icon = Icons.Filled.Delete,
                        onClick = { if (confirmDelete) state.deleteProfile(profile) else confirmDelete = true },
                    )
                }
            }
        }
    }
}

@Composable
fun Toggle(title: String, subtitle: String?, checked: Boolean, onToggle: () -> Unit, focusRequester: FocusRequester? = null) {
    val c = LocalColors.current
    Focusable(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        focusedScale = 1.02f,
        focusRequester = focusRequester,
    ) { f ->
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (f) c.card2 else c.card)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) Text(subtitle, color = c.mute, fontSize = 13.sp)
            }
            Box(
                Modifier
                    .width(52.dp)
                    .height(31.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (checked) Color(0xFF30D158) else Color(0x5C78787F))
                    .padding(2.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(
                    Modifier
                        .size(27.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}
