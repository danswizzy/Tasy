package com.tasy.music

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val Ink = Color(0xFF101012)
private val Panel = Color(0xFF1C1B20)
private val Muted = Color(0xFFA9A6B0)
private val Rose = Color(0xFFFF5277)
private val Cream = Color(0xFFF9F5F2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(16, 16, 18)
        window.navigationBarColor = android.graphics.Color.rgb(16, 16, 18)
        setContent { TasyApp() }
    }
}

@Composable
private fun TasyApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selected by remember { mutableStateOf<Track?>(null) }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var lyricsLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lyricError by remember { mutableStateOf<String?>(null) }
    var playbackSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selected?.id) {
        val track = selected ?: return@LaunchedEffect
        lyrics = emptyList()
        lyricError = null
        lyricsLoading = true
        try {
            lyrics = LyricsApi.fetch(track)
            if (lyrics.isEmpty()) lyricError = "No synced lyrics found for this track."
        } catch (_: Exception) {
            lyricError = "Couldn't load lyrics. Check your connection and try again."
        } finally {
            lyricsLoading = false
        }
    }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Ink) {
            Column {
                TopBar(onAccount = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/")))
                    }
                })
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column {
                            Text("YOUR MUSIC,\nIN FULL COLOR.", color = Cream, fontSize = 31.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(8.dp))
                            Text("Find a track. Let the lyrics take over.", color = Muted, fontSize = 14.sp)
                            Spacer(Modifier.height(20.dp))
                            SearchBox(
                                value = query,
                                onValueChange = { query = it },
                                onSearch = {
                                    if (query.isBlank()) return@SearchBox
                                    scope.launch {
                                        loading = true
                                        error = null
                                        try {
                                            tracks = YouTubeApi.search(query.trim())
                                            if (tracks.isEmpty()) error = "No tracks found. Try another search."
                                        } catch (e: Exception) {
                                            error = e.message ?: "Search failed. Check your API key and connection."
                                        } finally {
                                            loading = false
                                        }
                                    }
                                }
                            )
                            if (BuildConfig.YOUTUBE_API_KEY.isBlank()) {
                                Text("Add a YouTube Data API key in local.properties to search.", color = Color(0xFFFFC56D), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                    if (selected != null) {
                        item {
                            PlayerAndLyrics(
                                track = selected!!,
                                lyrics = lyrics,
                                loading = lyricsLoading,
                                error = lyricError,
                                currentSeconds = playbackSeconds,
                                onPlaybackTime = { playbackSeconds = it }
                            )
                        }
                    }
                    if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Rose) } }
                    error?.let { message -> item { Text(message, color = Color(0xFFFFA2AE), fontSize = 13.sp) } }
                    if (tracks.isNotEmpty()) item { Text("SEARCH RESULTS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp) }
                    items(tracks, key = { it.id }) { track ->
                        TrackRow(track = track, selected = track.id == selected?.id) {
                            selected = track
                            playbackSeconds = 0f
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(onAccount: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().background(Ink).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(35.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Rose, Color(0xFFFFA461)))), contentAlignment = Alignment.Center) {
                Text("T", color = Ink, fontWeight = FontWeight.Black, fontSize = 21.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text("tasy", color = Cream, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
        }
        Button(onClick = onAccount, colors = ButtonDefaults.buttonColors(containerColor = Panel), shape = RoundedCornerShape(50)) {
            Text("Open YouTube Music", color = Cream, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SearchBox(value: String, onValueChange: (String) -> Unit, onSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(horizontal = 15.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⌕", color = Rose, fontSize = 26.sp, modifier = Modifier.padding(end = 10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Cream, fontSize = 15.sp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Artists, songs, albums", color = Muted, fontSize = 15.sp)
                    inner()
                }
            }
        )
        Button(onClick = onSearch, colors = ButtonDefaults.buttonColors(containerColor = Rose), shape = RoundedCornerShape(12.dp)) {
            Text("Search", color = Ink, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackRow(track: Track, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (selected) Color(0xFF302128) else Panel).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(model = track.thumbnail, contentDescription = "Artwork for ${track.title}", modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, color = Cream, fontSize = 14.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
        }
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = if (selected) Rose else Color(0xFF37343B)), shape = CircleShape) {
            Text(if (selected) "Playing" else "Play", color = Cream, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PlayerAndLyrics(
    track: Track,
    lyrics: List<LyricLine>,
    loading: Boolean,
    error: String?,
    currentSeconds: Float,
    onPlaybackTime: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color(0xFF3A202D), Panel))).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(model = track.thumbnail, contentDescription = null, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text("NOW PLAYING", color = Rose, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(3.dp))
                Text(track.title, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1)
            }
            Text("♪", color = Rose, fontSize = 25.sp)
        }
        Spacer(Modifier.height(14.dp))
        YouTubeEmbed(videoId = track.id, onPlaybackTime = onPlaybackTime)
        Spacer(Modifier.height(18.dp))
        Text("LYRICS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(8.dp))
        when {
            loading -> CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Rose, strokeWidth = 2.dp)
            error != null -> Text(error, color = Muted, fontSize = 13.sp)
            lyrics.isEmpty() -> Text("Synced lyrics will appear here.", color = Muted, fontSize = 13.sp)
            else -> {
                val activeIndex = lyrics.indexOfLast { it.timeMs / 1000f <= currentSeconds }
                lyrics.take(8).forEachIndexed { index, line ->
                    Text(
                        line.text.ifBlank { "♪" },
                        color = if (index == activeIndex) Cream else Muted,
                        fontSize = if (index == activeIndex) 19.sp else 15.sp,
                        fontWeight = if (index == activeIndex) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                }
                if (lyrics.size > 8) Text("Lyrics continue…", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeEmbed(videoId: String, onPlaybackTime: (Float) -> Unit) {
    val html = remember(videoId) { playerHtml(videoId) }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(16.dp)),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                addJavascriptInterface(object {
                    @JavascriptInterface fun onTime(seconds: Double) {
                        if (seconds.isFinite()) onPlaybackTime(seconds.toFloat())
                    }
                }, "TasyBridge")
                loadDataWithBaseURL("https://www.youtube.com/", html, "text/html", "UTF-8", null)
            }
        },
        update = { }
    )
}

private fun playerHtml(id: String): String {
    // Search results provide IDs from YouTube's API; validate before interpolation into HTML.
    val safeId = id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
    return """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
        <style>*{margin:0;padding:0}html,body,#player{width:100%;height:100%;background:#000}</style></head>
        <body><div id="player"></div><script src="https://www.youtube.com/iframe_api"></script><script>
        let player; function onYouTubeIframeAPIReady(){player=new YT.Player('player',{width:'100%',height:'100%',videoId:'$safeId',
        playerVars:{playsinline:1,rel:0},events:{onReady:function(){setInterval(function(){try{TasyBridge.onTime(player.getCurrentTime())}catch(e){}},500)}}});}
        </script></body></html>
    """.trimIndent()
}
