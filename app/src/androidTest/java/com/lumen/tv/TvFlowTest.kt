package com.lumen.tv

import android.util.Base64
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Faux serveur Xtream Codes pour les tests. */
class FakeXtream : Dispatcher() {
    private fun b64(s: String) = Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)

    override fun dispatch(request: RecordedRequest): MockResponse {
        val url = request.requestUrl ?: return MockResponse().setResponseCode(404)
        if (url.encodedPath != "/player_api.php") return MockResponse().setResponseCode(404)
        val now = System.currentTimeMillis() / 1000
        val body: String = when (url.queryParameter("action")) {
            null -> JSONObject().put(
                "user_info",
                JSONObject().put("auth", 1).put("status", "Active").put("exp_date", (now + 90 * 86400).toString()),
            ).put("server_info", JSONObject()).toString()
            "get_live_categories" -> JSONArray()
                .put(JSONObject().put("category_id", "1").put("category_name", "Général"))
                .put(JSONObject().put("category_id", "2").put("category_name", "Sport")).toString()
            "get_live_streams" -> JSONArray().also { a ->
                listOf("Horizon Info", "Le Fil 24", "Ciné Club", "Terra Docs", "Stade Plus", "Arène").forEachIndexed { i, n ->
                    a.put(JSONObject().put("stream_id", 100 + i).put("num", i + 1).put("name", n).put("stream_icon", "")
                        .put("category_id", if (i < 4) "1" else "2").put("epg_channel_id", "c$i").put("tv_archive", 0))
                }
            }.toString()
            "get_vod_categories" -> JSONArray()
                .put(JSONObject().put("category_id", "10").put("category_name", "Nouveautés"))
                .put(JSONObject().put("category_id", "11").put("category_name", "Comédies")).toString()
            "get_vod_streams" -> JSONArray().also { a ->
                listOf("Le Dernier Phare", "Minuit à Lisbonne", "Orbite basse", "Grand Froid", "Petit Robot", "Double Jeu", "Été 1999", "Nébuleuse")
                    .forEachIndexed { i, n ->
                        a.put(JSONObject().put("stream_id", 200 + i).put("name", n).put("stream_icon", "").put("category_id", if (i % 2 == 0) "10" else "11")
                            .put("rating", "7.${i}").put("added", (now - i * 86400L).toString()).put("container_extension", "mp4"))
                    }
            }.toString()
            "get_series_categories" -> JSONArray().put(JSONObject().put("category_id", "20").put("category_name", "Séries")).toString()
            "get_series" -> JSONArray().also { a ->
                listOf("Enquêtes à Brest", "Colocs", "Station Polaris").forEachIndexed { i, n ->
                    a.put(JSONObject().put("series_id", 300 + i).put("name", n).put("cover", "").put("category_id", "20")
                        .put("plot", "Résumé de $n").put("genre", "Drame").put("releaseDate", "2024-01-01").put("last_modified", (now - i * 86400L).toString()))
                }
            }.toString()
            "get_short_epg" -> {
                val start = now - (now % 1800)
                JSONObject().put("epg_listings", JSONArray().also { a ->
                    for (k in 0 until 6) {
                        a.put(JSONObject().put("title", b64("Programme ${k + 1}")).put("description", b64("Description"))
                            .put("start_timestamp", (start + k * 1800).toString()).put("stop_timestamp", (start + (k + 1) * 1800).toString()))
                    }
                }).toString()
            }
            "get_vod_info" -> JSONObject().put("info", JSONObject().put("plot", "Un film de test.").put("genre", "Drame").put("releasedate", "2024-05-01").put("duration_secs", 6000)).toString()
            "get_series_info" -> JSONObject()
                .put("info", JSONObject().put("plot", "Une série de test."))
                .put("episodes", JSONObject().put("1", JSONArray().also { a ->
                    for (e in 1..4) a.put(JSONObject().put("id", "9$e").put("episode_num", e).put("title", "Épisode $e").put("container_extension", "mp4").put("season", 1)
                        .put("info", JSONObject().put("duration_secs", 2500)))
                })).toString()
            else -> "[]"
        }
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }
}

@RunWith(AndroidJUnit4::class)
class TvFlowTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var server: MockWebServer
    private val problems = mutableListOf<String>()
    private var shotIndex = 0

    @Before
    fun setUp() {
        val ctx = inst.targetContext
        listOf("lumen", "lumen_secure", "lumen_secure_fallback").forEach { ctx.deleteSharedPreferences(it) }
        File(ctx.filesDir, "catalog.json").delete()
        server = MockWebServer()
        server.dispatcher = FakeXtream()
        server.start()
        shell("mkdir -p /data/local/tmp/shots")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun shell(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).use { pfd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
        }
    }

    private fun log(msg: String) = Log.i("LUMENTEST", msg)

    private fun shot(name: String) {
        Thread.sleep(700)
        shotIndex++
        shell("screencap -p /data/local/tmp/shots/%02d_%s.png".format(shotIndex, name))
        log("capture $shotIndex $name")
    }

    private fun press(code: Int, times: Int = 1) {
        repeat(times) {
            inst.sendKeyDownUpSync(code)
            Thread.sleep(350)
        }
        compose.waitForIdle()
    }

    private val kb = listOf("1234567890", "azertyuiop", "qsdfghjklm", "#wxcvbn./:", "-_@#&?=!+*")

    /** Tape un texte avec les flèches et OK sur le clavier de l'appli (part de « a »). */
    private fun typeOnScreen(text: String) {
        var r = 1
        var c = 0
        for (ch in text) {
            val tr = kb.indexOfFirst { it.indexOf(ch) >= 0 && !(it.startsWith("#") && ch == '#') }
            val tc = kb[tr].indexOf(ch)
            while (r < tr) { press(KeyEvent.KEYCODE_DPAD_DOWN); r++ }
            while (r > tr) { press(KeyEvent.KEYCODE_DPAD_UP); r-- }
            while (c < tc) { press(KeyEvent.KEYCODE_DPAD_RIGHT); c++ }
            while (c > tc) { press(KeyEvent.KEYCODE_DPAD_LEFT); c-- }
            press(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        // retour sur la ligne du bas, touche OK (colonne 4)
        while (r < 5) { press(KeyEvent.KEYCODE_DPAD_DOWN); r++ }
        c = c.coerceAtMost(3)
        while (c < 3) { press(KeyEvent.KEYCODE_DPAD_RIGHT); c++ }
    }

    private fun focused(): String = try {
        compose.onAllNodes(isFocused()).fetchSemanticsNodes().joinToString(" | ") { n ->
            val t = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text } ?: ""
            val d = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: ""
            "$t $d".trim()
        }.ifBlank { "(élément sans texte)" }
    } catch (e: Throwable) {
        "(aucun)"
    }

    private fun expectFocus(step: String, contains: String) {
        val f = focused()
        val ok = f.contains(contains, ignoreCase = true)
        log("${if (ok) "OK " else "ÉCHEC"} $step → focus sur « $f » (attendu : $contains)")
        if (!ok) problems.add("$step : focus sur « $f » au lieu de « $contains »")
    }

    private fun screenTexts(): String = try {
        compose.onAllNodes(androidx.compose.ui.test.hasText("", substring = true)).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { t -> t.text } }
            .joinToString(" / ")
    } catch (e: Throwable) {
        "(illisible: ${e.message})"
    }

    private fun goToTab(name: String) {
        repeat(6) {
            if (focused().contains("Accueil") || focused().contains("Guide TV") || focused().contains("Films") || focused().contains("Séries")) return@repeat
            press(KeyEvent.KEYCODE_DPAD_UP)
        }
        repeat(5) {
            if (focused().startsWith(name)) return
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    private fun waitText(text: String, timeout: Long = 20_000): Boolean = try {
        compose.waitUntil(timeout) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        true
    } catch (e: Throwable) {
        log("ÉCHEC attente du texte « $text » — à l’écran : ${screenTexts()}")
        problems.add("Texte « $text » jamais affiché")
        false
    }

    @Test
    fun parcoursTelecommande() {
        ActivityScenario.launch(MainActivity::class.java)
        waitText("Connexion")
        Thread.sleep(1500)
        shot("connexion")

        // 1. Navigation entre les champs
        expectFocus("Ouverture", "Adresse du serveur")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        expectFocus("Bas 1", "Identifiant")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        expectFocus("Bas 2", "Mot de passe")
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        expectFocus("Bas 3", "Se connecter")
        press(KeyEvent.KEYCODE_DPAD_UP, 3)
        expectFocus("Haut x3", "Adresse du serveur")

        // 2. Saisie avec le clavier de l'appli
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        waitText("Flèches : choisir")
        compose.waitForIdle()
        shot("clavier")
        typeOnScreen("http://127.0.0.1:${server.port}")
        compose.waitForIdle()
        shot("clavier_serveur")
        log("Clavier serveur → ${screenTexts()}")
        press(KeyEvent.KEYCODE_DPAD_CENTER) // OK
        // Le clavier se rouvre pour l'identifiant
        waitText("Identifiant")
        typeOnScreen("demo")
        press(KeyEvent.KEYCODE_DPAD_CENTER) // OK
        Thread.sleep(800)
        typeOnScreen("demo")
        shot("clavier_motdepasse")
        log("Clavier mot de passe → ${screenTexts()}")
        press(KeyEvent.KEYCODE_DPAD_CENTER) // OK → connexion

        // 3. Profils
        val profiles = waitText("Qui regarde", 30_000)
        Thread.sleep(3000)
        shot("profils")
        if (profiles) {
            expectFocus("Profils", "M")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            expectFocus("Profil suivant", "E")
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
        }

        // 4. Accueil
        val home = waitText("Ajouté récemment", 30_000)
        Thread.sleep(2500)
        shot("accueil")
        if (home) {
            expectFocus("Accueil", "Lecture")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            expectFocus("Accueil droite", "Détails")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            val r1 = focused()
            log("Accueil bas → $r1")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            val r2 = focused()
            log("Accueil rangée droite → $r2")
            if (r1 == r2) problems.add("Accueil : Droite ne bouge pas dans la rangée ($r1)")
            shot("accueil_rangee")
            press(KeyEvent.KEYCODE_DPAD_DOWN, 2)
            log("Accueil plus bas → ${focused()}")
            shot("accueil_bas")
            press(KeyEvent.KEYCODE_DPAD_UP, 3)
            val hero = focused()
            log("Remonter sur l'image à la une → $hero")
            if (!hero.contains("Lecture") && !hero.contains("Détails")) problems.add("Remonter vers l'image à la une : $hero")
            press(KeyEvent.KEYCODE_DPAD_UP)
            expectFocus("Remonter aux onglets", "Accueil")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            expectFocus("Onglet suivant", "Guide TV")

            // 5. Guide TV
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitText("Toutes")
            Thread.sleep(2000)
            shot("guide")
            expectFocus("Guide", "Horizon Info")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            expectFocus("Guide bas", "Le Fil 24")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            expectFocus("Guide programme", "Programme")
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            press(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_CENTER) // ouvre Horizon Info
            waitText("DIRECT", 10_000)
            Thread.sleep(2000)
            shot("lecteur_direct")
            press(KeyEvent.KEYCODE_DPAD_DOWN) // zapping
            waitText("·  Le Fil 24", 10_000)
            Thread.sleep(2000)
            shot("lecteur_zap")
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            shot("lecteur_controles")
            press(KeyEvent.KEYCODE_BACK) // quitte (pas de vidéo réelle : le bandeau reste affiché)
            Thread.sleep(1500)
            log("Après lecteur → ${focused()}")
            shot("apres_lecteur")
            if (!waitText("Toutes", 5000)) problems.add("Le lecteur ne revient pas au Guide TV")

            // 6. Films → fiche → lecture
            goToTab("Films")
            expectFocus("Onglet Films", "Films")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitText("Ajouts récents")
            Thread.sleep(1500)
            shot("films")
            expectFocus("Grille films", "Le Dernier Phare")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            expectFocus("Films droite", "Minuit")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            Thread.sleep(2500)
            shot("fiche_film")
            expectFocus("Fiche film", "Lecture")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            Thread.sleep(2500)
            shot("lecteur_film")
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            shot("lecteur_film_controles")
            press(KeyEvent.KEYCODE_BACK)
            Thread.sleep(1500)
            expectFocus("Retour sur la fiche", "Lecture")
            press(KeyEvent.KEYCODE_BACK)
            Thread.sleep(1500)

            // 7. Séries → fiche
            goToTab("Séries")
            expectFocus("Onglet Séries", "Séries")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            Thread.sleep(1500)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            waitText("Épisode 1", 10_000)
            Thread.sleep(1500)
            shot("fiche_serie")
            expectFocus("Fiche série", "Regarder")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            log("Série bas → ${focused()}")
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            log("Série bas 2 → ${focused()}")
            shot("fiche_serie_episodes")
            press(KeyEvent.KEYCODE_BACK)
            Thread.sleep(1500)

            // 8. Réglages
            repeat(6) { if (!focused().contains("Séries")) press(KeyEvent.KEYCODE_DPAD_UP) }
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
            log("Icône → ${focused()}")
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            Thread.sleep(2000)
            shot("reglages")
            log("Réglages → ${focused()}")
            press(KeyEvent.KEYCODE_DPAD_DOWN, 3)
            shot("reglages_bas")
        }

        log("RÉSUMÉ : ${if (problems.isEmpty()) "tout fonctionne" else problems.joinToString(" ; ")}")
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
