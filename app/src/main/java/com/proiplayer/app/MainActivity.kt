package com.proiplayer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

private val Bg = Color(0xFF090D16)
private val Panel = Color(0xFF151C2B)
private val Accent = Color(0xFF42D6B5)
private val Muted = Color(0xFF9AA6BA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ProIplayerApp() }
    }
}

@Composable
fun ProIplayerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var playlistUrl by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf(emptyList<TvChannel>()) }
    var selected by remember { mutableStateOf<TvChannel?>(null) }
    var status by remember { mutableStateOf("M3U bağlantınızı ekleyin veya örnek listeyi deneyin.") }
    var loading by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("Tümü") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Bg).padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pro", color = Accent, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Text("İplayer", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Text("LIVE TV", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = playlistUrl, onValueChange = { playlistUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("M3U / M3U8 bağlantısı") },
                placeholder = { Text("https://.../playlist.m3u") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent, unfocusedBorderColor = Muted,
                    focusedLabelColor = Accent, cursorColor = Accent
                )
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val link = playlistUrl.trim()
                        if (!link.startsWith("https://")) {
                            status = "Güvenli bir https:// M3U bağlantısı girin."
                        } else {
                            loading = true
                            status = "Oynatma listesi yükleniyor…"
                            scope.launch {
                                try {
                                    val parsed = withContext(Dispatchers.IO) {
                                        M3uParser.parse(URL(link).readText())
                                    }
                                    channels = parsed
                                    selected = null
                                    status = "${parsed.size} kanal yüklendi."
                                } catch (e: Exception) {
                                    status = "Liste yüklenemedi: ${e.localizedMessage ?: "Bağlantıyı kontrol edin"}"
                                } finally { loading = false }
                            }
                        }
                    },
                    enabled = !loading,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
                ) { Text(if (loading) "Yükleniyor…" else "Listeyi yükle") }
                OutlinedButton(onClick = {
                    playlistUrl = ""
                    channels = emptyList()
                    selected = null
                    status = "Liste temizlendi."
                }) { Text("Temizle") }
            }
            Text(status, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp, bottom = 10.dp))

            selected?.let { channel ->
                Text(channel.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(7.dp))
                val player = remember(channel.url) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(channel.url))
                        prepare()
                        playWhenReady = true
                    }
                }
                DisposableEffect(player) { onDispose { player.release() } }
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 190.dp, max = 260.dp)
                )
                TextButton(onClick = { selected = null }) { Text("Kanal listesine dön", color = Accent) }
            } ?: run {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Kanal ara") }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, cursorColor = Accent)
                )
                val groups = listOf("Tümü") + channels.map { it.group }.distinct().sorted()
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    groups.take(5).forEach { item ->
                        FilterChip(
                            selected = group == item, onClick = { group = item }, label = { Text(item, maxLines = 1) }
                        )
                    }
                }
                val filtered = channels.filter {
                    (group == "Tümü" || it.group == group) &&
                        it.name.contains(search, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Henüz kanal yok. M3U listenizi yükleyin.", color = Muted)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 145.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered) { channel ->
                            Surface(
                                color = Panel, shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().clickable { selected = channel }.focusable()
                            ) {
                                Column(Modifier.padding(13.dp)) {
                                    Text(channel.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                    Text(channel.group, color = Muted, fontSize = 11.sp)
                                    Text("▶ İzle", color = Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
