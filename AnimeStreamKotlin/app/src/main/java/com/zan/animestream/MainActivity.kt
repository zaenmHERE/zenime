package com.zan.animestream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val JIKAN_BASE = "https://api.jikan.moe/v4"
private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).build()

data class Anime(val id: Int, val title: String, val cover: String, val banner: String, val description: String, val score: Int, val episodes: Int?)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("anime_stream", MODE_PRIVATE)
        setContent {
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
            AnimeTheme(dark) {
                AnimeApp(
                    dark = dark,
                    onTheme = { dark = it; prefs.edit().putBoolean("dark", it).apply() }
                )
            }
        }
    }
}

@Composable
private fun AnimeTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFF83B9FF), background = Color(0xFF090B10),
        surface = Color(0xFF151922), onBackground = Color(0xFFF4F7FC),
        onSurface = Color(0xFFF4F7FC), secondary = Color(0xFF9AA7B8)
    ) else lightColorScheme(
        primary = Color(0xFF398BE8), background = Color(0xFFF3F8FF),
        surface = Color.White, onBackground = Color(0xFF142033),
        onSurface = Color(0xFF142033), secondary = Color(0xFF65758B)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun AnimeApp(dark: Boolean, onTheme: (Boolean) -> Unit) {
    var tab by remember { mutableStateOf("Home") }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Anime?>(null) }
    var watchlist by remember { mutableStateOf(setOf<Int>()) }
    var streamUrl by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        loading = true
        try { results = fetchAnime("TRENDING") } catch (e: Exception) { error = e.message ?: "Gagal memuat anime" }
        loading = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .88f),
                tonalElevation = 0.dp
            ) {
                listOf("Home", "Explore", "Watchlist", "Settings").forEach { item ->
                    NavigationBarItem(
                        selected = tab == item, onClick = { tab = item; selected = null },
                        icon = { Icon(when(item) {
                            "Home" -> Icons.Default.Home
                            "Explore" -> Icons.Default.Explore
                            "Watchlist" -> Icons.Default.Bookmark
                            else -> Icons.Default.Settings
                        }, contentDescription = item) },
                        label = { Text(item) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (selected != null) {
                DetailScreen(selected!!, watchlist.contains(selected!!.id),
                    onSave = { watchlist = if (watchlist.contains(selected!!.id)) watchlist - selected!!.id else watchlist + selected!!.id },
                    onBack = { selected = null }, onWatch = { selected = null; tab = "Player" })
            } else when (tab) {
                "Home" -> HomeScreen(results, loading, error, onSelect = { selected = it }, onExplore = { tab = "Explore" })
                "Explore" -> {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Text("Explore anime", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            placeholder = { Text("Cari judul anime...") }, singleLine = true,
                            trailingIcon = { IconButton(onClick = {
                                loading = true
                                kotlinx.coroutines.GlobalScope.launch(Dispatchers.Main) {
                                    try { results = fetchAnime("SEARCH", query); error = "" }
                                    catch (e: Exception) { error = e.message ?: "Search gagal" }
                                    loading = false
                                }
                            }) { Icon(Icons.Default.Search, null) })
                        )
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                        AnimeGrid(results, onSelect = { selected = it })
                    }
                }
                "Watchlist" -> {
                    Column(Modifier.fillMaxSize().padding(18.dp)) {
                        Text("Watchlist", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                        val saved = results.filter { it.id in watchlist }
                        if (saved.isEmpty()) Text("Anime yang kamu simpan akan muncul di sini.", Modifier.padding(top = 20.dp))
                        AnimeGrid(saved, onSelect = { selected = it })
                    }
                }
                "Settings" -> {
                    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Dark mode", fontWeight = FontWeight.SemiBold)
                                Text("Hitam dan abu-abu", color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp)
                            }
                            Switch(checked = dark, onCheckedChange = onTheme)
                        }
                        Text("Anime data: Jikan REST API v4", color = MaterialTheme.colorScheme.secondary)
                        Text("Streaming: membutuhkan URL backend Consumet/Aniwatch milikmu.", color = MaterialTheme.colorScheme.secondary)
                    }
                }
                else -> PlayerScreen(streamUrl, { streamUrl = it }, { tab = "Home" })
            }
        }
    }
}

@Composable
private fun HomeScreen(items: List<Anime>, loading: Boolean, error: String, onSelect: (Anime) -> Unit, onExplore: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ZENIME", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Temukan anime favoritmu", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(42.dp)) {
                Icon(Icons.Default.Person, null, Modifier.padding(10.dp))
            }
        }
        val featured = items.firstOrNull()
        if (featured != null) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(210.dp).clip(RoundedCornerShape(24.dp)).clickable { onSelect(featured) }) {
                AsyncImage(featured.banner.ifBlank { featured.cover }, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000)))))
                Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
                    Text("FEATURED ANIME", color = Color(0xFFBBD9FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(featured.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text("Lihat detail  →", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Trending sekarang", Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onExplore) { Text("Lihat semua") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        if (error.isNotBlank()) Text(error, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.error)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items) { anime -> AnimeCard(anime, onSelect) }
        }
        Text("Anime pilihan", Modifier.padding(start = 20.dp, top = 24.dp, bottom = 12.dp), fontSize = 19.sp, fontWeight = FontWeight.Bold)
        AnimeGrid(items.drop(5), onSelect)
    }
}

@Composable
private fun AnimeCard(anime: Anime, onSelect: (Anime) -> Unit) {
    Column(Modifier.width(132.dp).clickable { onSelect(anime) }) {
        AsyncImage(anime.cover, anime.title, Modifier.fillMaxWidth().height(178.dp).clip(RoundedCornerShape(16.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        Text(anime.title, Modifier.padding(top = 8.dp), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2)
        Text("★ ${anime.score}  •  ${anime.episodes ?: "?"} eps", color = MaterialTheme.colorScheme.secondary, fontSize = 11.sp)
    }
}

@Composable
private fun AnimeGrid(items: List<Anime>, onSelect: (Anime) -> Unit) {
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth().heightIn(min = 0.dp, max = 2000.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) { items(items) { AnimeCard(it, onSelect) } }
}

@Composable
private fun DetailScreen(anime: Anime, saved: Boolean, onSave: () -> Unit, onBack: () -> Unit, onWatch: () -> Unit) {
    var fullInfo by remember(anime.id) { mutableStateOf<JSONObject?>(null) }
    var episodeItems by remember(anime.id) { mutableStateOf<List<String>>(emptyList()) }
    var extraError by remember(anime.id) { mutableStateOf("") }
    LaunchedEffect(anime.id) {
        try {
            val detail = JikanApi.animeFull(anime.id).optJSONObject("data")
            fullInfo = detail
            val eps = JikanApi.episodes(anime.id).optJSONArray("data")
            episodeItems = buildList {
                if (eps != null) for (i in 0 until eps.length()) {
                    val ep = eps.optJSONObject(i) ?: continue
                    add("Episode ${ep.optInt("mal_id")} · ${ep.optString("title", "Untitled")}")
                }
            }
        } catch (e: Exception) {
            extraError = e.message ?: "Gagal memuat detail"
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(260.dp)) {
            AsyncImage(anime.banner.ifBlank { anime.cover }, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))))
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(12.dp).background(Color.Black.copy(.35f), RoundedCornerShape(50))) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(anime.title, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("★ ${anime.score}  •  ${anime.episodes ?: "?"} episode", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onWatch, modifier = Modifier.weight(1f)) { Icon(Icons.Default.PlayArrow, null); Text(" Tonton") }
                OutlinedButton(onClick = onSave) { Icon(if (saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, null); Text(if (saved) " Tersimpan" else " Simpan") }
            }
            Text("Sinopsis", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                (fullInfo?.optString("synopsis")?.takeIf { !it.isNullOrBlank() && it != "null" } ?: anime.description)
                    .replace(Regex("<[^>]*>"), ""),
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.secondary,
                lineHeight = 21.sp
            )
            Spacer(Modifier.height(18.dp))
            Text("Informasi anime", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Status: ${fullInfo?.optString("status") ?: "Memuat..."}\n" +
                "Season: ${fullInfo?.optString("season") ?: "-"} ${fullInfo?.optInt("year")?.takeIf { it > 0 } ?: ""}\n" +
                "Rating: ${fullInfo?.optString("rating") ?: "-"}",
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(18.dp))
            Text("Episode", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (extraError.isNotBlank()) Text(extraError, color = MaterialTheme.colorScheme.error)
            if (episodeItems.isEmpty()) Text("Daftar episode belum tersedia.", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 8.dp))
            episodeItems.forEach { ep ->
                ListItem(
                    headlineContent = { Text(ep) },
                    leadingContent = { Icon(Icons.Default.PlayCircleOutline, null) },
                    supportingContent = { Text("Metadata episode dari Jikan") }
                )
                HorizontalDivider()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlayerScreen(url: String, onUrl: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    var submittedUrl by remember { mutableStateOf("") }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
        Text("Zenime Player", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Putar direct HLS (.m3u8) atau MP4 dari backend streaming yang kamu konfigurasi.", color = MaterialTheme.colorScheme.secondary)
        AndroidView(
            factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp))
        )
        OutlinedTextField(url, onUrl, Modifier.fillMaxWidth(), label = { Text("Video URL (HTTPS)") }, singleLine = true)
        Button(
            onClick = {
                if (url.startsWith("https://")) {
                    submittedUrl = url
                    player.setMediaItem(MediaItem.fromUri(url))
                    player.prepare()
                    player.playWhenReady = true
                }
            },
            enabled = url.startsWith("https://"),
            modifier = Modifier.fillMaxWidth()
        ) { Icon(Icons.Default.PlayArrow, null); Text("  Putar video") }
        if (submittedUrl.isNotBlank()) Text("Sedang memuat sumber video...", color = MaterialTheme.colorScheme.primary)
    }
}



private suspend fun fetchAnime(mode: String, search: String = ""): List<Anime> {
    val root = if (mode == "SEARCH") {
        JikanApi.anime(query = search, limit = 25, orderBy = "popularity", sort = "asc")
    } else {
        JikanApi.anime(limit = 25, orderBy = "score", sort = "desc")
    }
    val list = root.optJSONArray("data") ?: return emptyList()
    return buildList {
        for (i in 0 until list.length()) {
            val a = list.optJSONObject(i) ?: continue
            val images = a.optJSONObject("images")
            val cover = images?.optJSONObject("webp")?.optString("large_image_url")
                ?.takeIf { !it.isNullOrBlank() }
                ?: images?.optJSONObject("jpg")?.optString("large_image_url").orEmpty()
            add(
                Anime(
                    id = a.optInt("mal_id"),
                    title = a.optString("title_english").takeIf { it.isNotBlank() && it != "null" }
                        ?: a.optString("title", "Untitled"),
                    cover = cover,
                    banner = cover,
                    description = a.optString("synopsis").takeIf { it != "null" }.orEmpty(),
                    score = (a.optDouble("score", 0.0) * 10).toInt(),
                    episodes = if (a.isNull("episodes")) null else a.optInt("episodes")
                )
            )
        }
    }
}
