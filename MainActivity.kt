package de.nitro.iptv

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private val Night = Color(0xFF090B12)
private val Panel = Color(0xFF171B28)
private val Accent = Color(0xFF8065FF)
private val Muted = Color(0xFF9AA3B7)

data class MediaEntry(
    val id: String,
    val name: String,
    val url: String,
    val icon: String = "",
    val group: String = "",
    val kind: String = "live"
)

class MainActivity : ComponentActivity() {
    private val http = OkHttpClient()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var server by remember { mutableStateOf("") }
            var username by remember { mutableStateOf("") }
            var password by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf("") }
            var loggedIn by remember { mutableStateOf(false) }
            var activeTab by remember { mutableStateOf("Live") }
            var live by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
            var movies by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
            var series by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
            var favorites by remember { mutableStateOf<Set<String>>(emptySet()) }
            var selected by remember { mutableStateOf<MediaEntry?>(null) }
            var selectedSeries by remember { mutableStateOf<MediaEntry?>(null) }
            var seriesEpisodes by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
            var guideText by remember { mutableStateOf("Programmübersicht wird geladen, sobald ein Sender gewählt wird.") }
            var player by remember { mutableStateOf<ExoPlayer?>(null) }

            DisposableEffect(Unit) {
                onDispose { player?.release() }
            }

            MaterialTheme(colorScheme = darkColorScheme(
                background = Night, surface = Panel, primary = Accent,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Surface(Modifier.fillMaxSize(), color = Night) {
                    if (!loggedIn) {
                        LoginScreen(
                            server, { server = it }, username, { username = it },
                            password, { password = it }, busy, error,
                            onLogin = {
                                busy = true; error = ""
                                lifecycleScope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            authenticate(server, username, password)
                                        }
                                        live = result.first
                                        movies = result.second
                                        series = result.third
                                        loggedIn = true
                                    } catch (e: Exception) {
                                        error = e.message ?: "Anmeldung fehlgeschlagen."
                                    } finally { busy = false }
                                }
                            }
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            Header()
                            if (selected != null) {
                                PlayerPanel(
                                    entry = selected!!,
                                    player = player,
                                    onPlayerReady = { player = it },
                                    guide = guideText,
                                    onClose = { player?.pause(); selected = null }
                                )
                            }
                            if (selectedSeries != null) {
                                SeriesDetail(
                                    title = selectedSeries!!.name,
                                    episodes = seriesEpisodes,
                                    onBack = { selectedSeries = null },
                                    onEpisode = { selected = it; selectedSeries = null }
                                )
                            } else {
                                TabRow(
                                    selectedTabIndex = listOf("Live", "Filme", "Serien", "Favoriten", "EPG").indexOf(activeTab).coerceAtLeast(0),
                                    containerColor = Night,
                                    contentColor = Accent
                                ) {
                                    listOf("Live", "Filme", "Serien", "Favoriten", "EPG").forEach { tab ->
                                        Tab(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            text = { Text(tab, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                val shown = when (activeTab) {
                                    "Live" -> live
                                    "Filme" -> movies
                                    "Serien" -> series
                                    "Favoriten" -> (live + movies + series).filter { favorites.contains(it.id) }
                                    else -> emptyList()
                                }
                                if (activeTab == "EPG") {
                                    Column(Modifier.padding(20.dp)) {
                                        Text("Elektronischer Programmführer", color = Color.White, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(8.dp))
                                        Text(guideText, color = Muted)
                                        Text("Wähle einen Live-Sender, um verfügbare Programminformationen abzurufen.",
                                            color = Muted, fontSize = 12.sp)
                                    }
                                } else {
                                    LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        items(shown) { item ->
                                            MediaRow(
                                                item = item,
                                                favorite = favorites.contains(item.id),
                                                onClick = {
                                                    if (item.kind == "series") {
                                                        selectedSeries = item
                                                        lifecycleScope.launch {
                                                            seriesEpisodes = withContext(Dispatchers.IO) {
                                                                getSeriesEpisodes(server, username, password, item.id)
                                                            }
                                                        }
                                                    } else {
                                                        selected = item
                                                        if (item.kind == "live") {
                                                            lifecycleScope.launch {
                                                                guideText = withContext(Dispatchers.IO) {
                                                                    getEpg(server, username, password, item.id)
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                onFavorite = {
                                                    favorites = if (favorites.contains(item.id)) favorites - item.id else favorites + item.id
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun api(base: String, user: String, pass: String, action: String? = null): String {
        val u = URLEncoder.encode(user, "UTF-8")
        val p = URLEncoder.encode(pass, "UTF-8")
        val a = if (action == null) "" else "&action=$action"
        val url = "${base.trim().trimEnd('/')}/player_api.php?username=$u&password=$p$a"
        val request = Request.Builder().url(url).get().build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Server antwortet mit HTTP ${response.code}.")
            return response.body?.string() ?: error("Leere Serverantwort.")
        }
    }

    private fun authenticate(baseInput: String, user: String, pass: String): Triple<List<MediaEntry>, List<MediaEntry>, List<MediaEntry>> {
        val base = baseInput.trim().trimEnd('/')
        require(base.startsWith("http://") || base.startsWith("https://")) {
            "Bitte Serveradresse mit http:// oder https:// eingeben."
        }
        val auth = JSONObject(api(base, user, pass))
        if (auth.has("user_info") && auth.getJSONObject("user_info").optInt("auth", 1) == 0) {
            error("Zugangsdaten wurden vom Anbieter abgelehnt.")
        }
        val live = parseList(api(base, user, pass, "get_live_streams"), base, user, pass, "live")
        val vod = parseList(api(base, user, pass, "get_vod_streams"), base, user, pass, "movie")
        val shows = parseList(api(base, user, pass, "get_series"), base, user, pass, "series")
        return Triple(live, vod, shows)
    }

    private fun parseList(json: String, base: String, user: String, pass: String, kind: String): List<MediaEntry> {
        val arr = JSONArray(json)
        val u = URLEncoder.encode(user, "UTF-8")
        val p = URLEncoder.encode(pass, "UTF-8")
        val result = mutableListOf<MediaEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString(if (kind == "series") "series_id" else "stream_id")
            if (id.isBlank()) continue
            val name = o.optString("name", "Unbenannt")
            val ext = o.optString("container_extension", if (kind == "live") "ts" else "mp4").ifBlank { if (kind == "live") "ts" else "mp4" }
            val path = when (kind) {
                "live" -> "live"
                "movie" -> "movie"
                else -> "series"
            }
            val url = if (kind == "series") "" else "$base/$path/$u/$p/$id.$ext"
            result.add(MediaEntry(
                id = id, name = name, url = url,
                icon = o.optString("stream_icon", o.optString("cover", "")),
                group = o.optString("category_name", ""),
                kind = kind
            ))
        }
        return result
    }

    private fun getSeriesEpisodes(base: String, user: String, pass: String, seriesId: String): List<MediaEntry> {
        val obj = JSONObject(api(base, user, pass, "get_series_info&series_id=$seriesId"))
        val episodes = obj.optJSONObject("episodes") ?: return emptyList()
        val out = mutableListOf<MediaEntry>()
        val seasons = episodes.keys()
        while (seasons.hasNext()) {
            val season = episodes.optJSONArray(seasons.next()) ?: continue
            for (i in 0 until season.length()) {
                val ep = season.optJSONObject(i) ?: continue
                val id = ep.optString("id")
                if (id.isBlank()) continue
                val ext = ep.optString("container_extension", "mp4").ifBlank { "mp4" }
                val u = URLEncoder.encode(user, "UTF-8")
                val p = URLEncoder.encode(pass, "UTF-8")
                out.add(MediaEntry(id, ep.optString("title", "Episode"), "${base.trimEnd('/')}/series/$u/$p/$id.$ext", kind = "episode"))
            }
        }
        return out
    }

    private fun getEpg(base: String, user: String, pass: String, streamId: String): String {
        return try {
            val obj = JSONObject(api(base, user, pass, "get_short_epg&stream_id=$streamId&limit=5"))
            val arr = obj.optJSONArray("epg_listings") ?: JSONArray()
            if (arr.length() == 0) "Für diesen Sender sind keine Programmdaten verfügbar."
            else (0 until arr.length()).joinToString("\n") { i ->
                val e = arr.getJSONObject(i)
                val title = android.util.Base64.decode(e.optString("title", ""), android.util.Base64.DEFAULT)
                    .toString(Charsets.UTF_8)
                "• $title"
            }
        } catch (_: Exception) { "EPG-Daten konnten nicht geladen werden." }
    }
}

@Composable
private fun LoginScreen(
    server: String, onServer: (String) -> Unit,
    username: String, onUsername: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    busy: Boolean, error: String, onLogin: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("NITRO", color = Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("IPTV", color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Black)
        Text("Dein Player. Deine Sender.", color = Muted)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(server, onServer, label = { Text("Server-URL") },
            placeholder = { Text("https://server.example:8080") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(username, onUsername, label = { Text("Benutzername") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, onPassword, label = { Text("Passwort") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        Button(onClick = onLogin, enabled = !busy && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text(if (busy) "Verbinde …" else "Anmelden")
        }
        if (error.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Color(0xFFFF7777), fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        Text("Bitte nur Zugangsdaten für Inhalte verwenden, zu deren Nutzung du berechtigt bist.",
            color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("NITRO", color = Accent, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text(" IPTV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.weight(1f))
        Text("S23 EDITION", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun MediaRow(item: MediaEntry, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .background(Panel, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(9.dp).background(Accent, RoundedCornerShape(50)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color.White, fontWeight = FontWeight.Medium)
            if (item.group.isNotBlank()) Text(item.group, color = Muted, fontSize = 11.sp)
        }
        TextButton(onClick = onFavorite) { Text(if (favorite) "★" else "☆", color = Accent, fontSize = 20.sp) }
    }
}

@Composable
private fun PlayerPanel(entry: MediaEntry, player: ExoPlayer?, onPlayerReady: (ExoPlayer) -> Unit,
                        guide: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.Black)) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    useController = true
                    val exo = ExoPlayer.Builder(context).build()
                    exo.setMediaItem(MediaItem.fromUri(Uri.parse(entry.url)))
                    exo.prepare()
                    exo.playWhenReady = true
                    onPlayerReady(exo)
                    this.player = exo
                }
            },
            update = { view ->
                if (view.player?.currentMediaItem?.localConfiguration?.uri?.toString() != entry.url) {
                    view.player?.setMediaItem(MediaItem.fromUri(Uri.parse(entry.url)))
                    view.player?.prepare()
                    view.player?.play()
                }
            },
            modifier = Modifier.fillMaxWidth().height(220.dp)
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(entry.name, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Schließen") }
        }
        Text(guide, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
    }
}

@Composable
private fun SeriesDetail(title: String, episodes: List<MediaEntry>, onBack: () -> Unit, onEpisode: (MediaEntry) -> Unit) {
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Zurück") }
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Text("Episoden", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(episodes) { ep ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(Panel, RoundedCornerShape(10.dp)).clickable { onEpisode(ep) }.padding(15.dp)) {
                    Text(ep.name, color = Color.White)
                }
            }
        }
    }
}
