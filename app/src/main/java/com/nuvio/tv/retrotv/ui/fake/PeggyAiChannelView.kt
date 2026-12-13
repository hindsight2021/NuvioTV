package com.nuvio.tv.retrotv.ui.fake

import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.tv.retrotv.RetroBridgeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private suspend fun askPeggyBackend(question: String): Triple<String, String, String> = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    runCatching {
        val conn = (URL("$base/api/lan/retrotv/peggy/ask").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 25000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        val body = JSONObject().put("question", question).toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val resp = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val reply = resp.optString("reply")
        val audioPath = resp.optString("audio_url")
        val fullAudio = if (audioPath.startsWith("http")) audioPath else if (audioPath.isNotBlank()) "$base$audioPath" else ""
        Triple(question, reply, fullAudio)
    }.getOrElse {
        Triple(question, "Oh dear, the Kingsclear mainframe is busy rewinding your cable box. Try again in 1995!", "")
    }
}

@Composable
fun PeggyAiChannelView(
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    var lastQuestion by remember { mutableStateOf("") }
    var peggyReply by remember {
        mutableStateOf(
            "Good day, Kingsclear! I am P.E.G.G.Y. — Personal Electronic Guardian and Guidance for You. " +
                "Press OK or click the red dot above to speak with me via your remote. Everything in 1995 is completely under control."
        )
    }
    var thinking by remember { mutableStateOf(false) }
    var pulse by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
        }
    }

    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) runCatching { focusRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(700L)
            pulse = (pulse + 1) % 2
        }
    }

    fun playPeggyAudio(url: String) {
        if (url.isBlank()) return
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
            mediaPlayer = mp
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                lastQuestion = spoken
                thinking = true
                scope.launch {
                    val (_, reply, audioUrl) = askPeggyBackend(spoken)
                    peggyReply = reply
                    thinking = false
                    playPeggyAudio(audioUrl)
                }
            }
        }
    }

    fun launchVoicePrompt() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to P.E.G.G.Y. (1995 Cable Help Desk)...")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            thinking = true
            scope.launch {
                val (_, reply, audioUrl) = askPeggyBackend("Hello Peggy, what year is it?")
                peggyReply = reply
                thinking = false
                playPeggyAudio(audioUrl)
            }
        }
    }

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1931), Color(0xFF0E2954), Color(0xFF061124))))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER)
                ) {
                    launchVoicePrompt()
                    true
                } else {
                    false
                }
            }
            .padding(18.dp)
    ) {
        // Benign 1995 Municipal Cable Help Desk Layout
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar with Glowing RED DOT in Top Right!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF133B70), RoundedCornerShape(4.dp))
                    .border(1.5.dp, Color(0xFF90CAF9), RoundedCornerShape(4.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "KINGSCLEAR CABLE HELP DESK • CH 84",
                        color = Color(0xFFFFE082),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "P.E.G.G.Y. v1.95 • Personal Electronic Guardian & Guidance for You",
                        color = Color(0xFFBBDEFB),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }

                // Glowing Red Voice Input Dot (Top Right)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0x55000000))
                        .border(1.5.dp, Color(0xFFFF1744), RoundedCornerShape(20.dp))
                        .clickable { launchVoicePrompt() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (pulse == 0 || thinking) Color(0xFFFF1744) else Color(0x88FF1744))
                    )
                    Text(
                        text = if (thinking) "LISTENING..." else "VOICE (OK)",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }

            // Center Benign 1995 CRT Terminal
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp)
                    .background(Color(0xCC040D1A), RoundedCornerShape(6.dp))
                    .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (lastQuestion.isNotBlank()) {
                    Text(
                        text = "YOU SAID: \"$lastQuestion\"",
                        color = Color(0xFF80DEEA),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Text(
                    text = if (thinking) "P.E.G.G.Y. IS CONSULTING THE 1995 MAINFRAME..." else "P.E.G.G.Y.:",
                    color = Color(0xFFFFD54F),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp
                )
                Text(
                    text = peggyReply,
                    color = Color(0xFFE0F7FA),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 17.sp,
                    lineHeight = 24.sp
                )
            }

            // Subtle Nefarious Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "DATE: DEC 13, 1995  •  KINGSCLEAR MUNICIPAL CABLEVISION",
                    color = Color(0xFF90CAF9),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                )
                Text(
                    text = "HOUSEHOLD COMPLIANCE: 98.4% • ALL NODES NOMINAL",
                    color = Color(0xFFFF5252).copy(alpha = 0.78f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }
    }
}
