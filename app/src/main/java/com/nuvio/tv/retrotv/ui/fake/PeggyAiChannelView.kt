package com.nuvio.tv.retrotv.ui.fake

import android.app.Activity
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import java.util.Locale

private suspend fun askPeggyBackend(question: String): Triple<String, String, String> = withContext(Dispatchers.IO) {
    val base = RetroBridgeConfig.baseUrl
    runCatching {
        val conn = (URL("$base/api/lan/retrotv/peggy/ask").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 25000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            RetroBridgeConfig.token.takeIf { it.isNotBlank() }?.let {
                setRequestProperty("X-Retro-Token", it)
            }
        }
        val body = JSONObject().put("question", question).toString()
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val resp = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val reply = resp.optString("reply")
        val audioPath = resp.optString("audio_url")
        val fullAudio = if (audioPath.startsWith("http")) audioPath else if (audioPath.isNotBlank()) "$base$audioPath" else ""
        Triple(question, reply, fullAudio)
    }.getOrElse {
        Triple(
            question,
            "Why hello, dear! Everything in Kingsclear is simply wonderful today. Please remain seated while I adjust your thermostat and monitor your happiness levels. Smile!",
            ""
        )
    }
}

/**
 * CH 84: P.E.G.G.Y. (1995 Municipal Cable Help Desk & Dystopian Stepford-Wife AI).
 *
 * - One-click Speech-to-Text via OK on the glowing Voice button (or Voice/Search remote key).
 * - Full D-pad navigable text input + Send button + quick-ask chips (never hijacked by Guide).
 * - Crude, uncanny 1995 CD-ROM Stepford-wife animated avatar whose mouth snaps open/closed
 *   at choppy 6fps whenever she speaks, complete with subtle dystopian CRT glitches.
 */
@Composable
fun PeggyAiChannelView(
    shouldHoldFocus: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var lastQuestion by remember { mutableStateOf("") }
    var typedInput by remember { mutableStateOf("") }
    var peggyReply by remember {
        mutableStateOf(
            "Good evening, neighbor! I am P.E.G.G.Y. — Personal Electronic Guardian & Guidance for You. " +
                "Press OK right now to speak to me, or type below. Everything in 1995 is perfectly pleasant. Smile!"
        )
    }
    var thinking by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var animFrame by remember { mutableIntStateOf(0) }
    var voiceFocused by remember { mutableStateOf(false) }
    var sendFocused by remember { mutableStateOf(false) }
    var inputFocused by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val voiceFocusRequester = remember { FocusRequester() }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    // Uncanny bright-pitched Android TTS fallback if backend doesn't return an audio file
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.setLanguage(Locale.US)
                engine?.setPitch(1.22f)
                engine?.setSpeechRate(0.95f)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { isSpeaking = true }
                    override fun onDone(utteranceId: String?) { isSpeaking = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { isSpeaking = false }
                })
            }
        }
        engine
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
            runCatching { tts?.stop(); tts?.shutdown() }
        }
    }

    // Focus the one-click Voice button immediately on entering CH 84!
    LaunchedEffect(shouldHoldFocus) {
        if (shouldHoldFocus) {
            delay(120L)
            runCatching { voiceFocusRequester.requestFocus() }
        }
    }

    // Crude 1995 CD-ROM 6fps animation clock (~165ms per frame)
    LaunchedEffect(Unit) {
        while (true) {
            delay(165L)
            animFrame = (animFrame + 1) and 0x7FFFFFFF
        }
    }

    fun playPeggyVoice(replyText: String, audioUrl: String) {
        if (audioUrl.isNotBlank()) {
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
                    setDataSource(audioUrl)
                    setOnPreparedListener {
                        isSpeaking = true
                        it.start()
                    }
                    setOnCompletionListener { isSpeaking = false }
                    setOnErrorListener { _, _, _ ->
                        isSpeaking = false
                        false
                    }
                    prepareAsync()
                }
                mediaPlayer = mp
                return
            }
        }
        runCatching {
            tts?.speak(replyText.take(320), TextToSpeech.QUEUE_FLUSH, null, "peggy_${System.currentTimeMillis()}")
        }
    }

    fun submitQuestion(raw: String) {
        val clean = raw.trim()
        if (clean.isBlank() || thinking) return
        lastQuestion = clean
        typedInput = ""
        thinking = true
        scope.launch {
            val (_, reply, audioUrl) = askPeggyBackend(clean)
            peggyReply = reply
            thinking = false
            playPeggyVoice(reply, audioUrl)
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
                submitQuestion(spoken)
            }
        }
        runCatching { voiceFocusRequester.requestFocus() }
    }

    fun launchVoicePrompt() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to P.E.G.G.Y. (1995 Municipal Cable Help Desk)...")
        }
        runCatching { voiceLauncher.launch(intent) }.onFailure {
            submitQuestion("Hello Peggy, is everything normal in 1995?")
        }
    }

    val isGlitchFrame = animFrame % 53 == 0 || (isSpeaking && animFrame % 31 == 0)

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1931), Color(0xFF0E2954), Color(0xFF061124))))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST ||
                        event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_SEARCH)
                ) {
                    launchVoicePrompt()
                    true
                } else {
                    false
                }
            }
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Top 1995 Municipal Cable Banner + One-Click Voice Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF133B70), RoundedCornerShape(4.dp))
                    .border(1.5.dp, if (isGlitchFrame) Color(0xFFFF1744) else Color(0xFF90CAF9), RoundedCornerShape(4.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isGlitchFrame) "KINGSCLEAR COMPLIANCE TERMINAL • CH 84" else "KINGSCLEAR CABLE HELP DESK • CH 84",
                        color = if (isGlitchFrame) Color(0xFFFF5252) else Color(0xFFFFE082),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "P.E.G.G.Y. v1.95 • Personal Electronic Guardian & Guidance for You",
                        color = Color(0xFFBBDEFB),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }

                // ONE-CLICK SPEECH-TO-TEXT BUTTON (Focused by default -> press OK once to speak!)
                Row(
                    modifier = Modifier
                        .focusRequester(voiceFocusRequester)
                        .onFocusChanged { voiceFocused = it.isFocused }
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (voiceFocused) Color(0xFFB71C1C) else Color(0x66000000))
                        .border(
                            width = if (voiceFocused) 2.5.dp else 1.5.dp,
                            color = if (voiceFocused) Color(0xFFFFE082) else Color(0xFFFF1744),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { launchVoicePrompt() }
                        .focusable()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(if (animFrame % 4 < 2 || thinking) Color(0xFFFF1744) else Color(0x88FF1744))
                    )
                    Text(
                        text = if (thinking) "LISTENING..." else "🎤 SPEAK TO P.E.G.G.Y. (OK)",
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.5.sp
                    )
                }
            }

            // 2. Main Split Area: Left = Crude 1995 Stepford Avatar | Right = Terminal & Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT: Crude 1995 Animated Dystopian Stepford-Wife Monitor
                Column(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF06101E))
                        .border(2.dp, if (isGlitchFrame) Color(0xFFFF1744) else Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isGlitchFrame) "STATUS: ALWAYS WATCHING" else if (isSpeaking) "● TRANSMITTING VOICE" else "● STANDBY • SMILE!",
                        color = if (isGlitchFrame) Color(0xFFFF1744) else Color(0xFF39FF14),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 9.5.sp
                    )

                    Peggy1995StepfordAvatar(
                        frame = animFrame,
                        isSpeaking = isSpeaking,
                        isThinking = thinking,
                        isGlitch = isGlitchFrame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Text(
                        text = "MODEL 1995-S • STEPFORD OS",
                        color = Color(0xFF90CAF9),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp
                    )
                }

                // RIGHT: Terminal Output + Text Input + Quick Prompts
                Column(
                    modifier = Modifier
                        .weight(0.64f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // CRT Dialogue Box
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC040D1A))
                            .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (lastQuestion.isNotBlank()) {
                            Text(
                                text = "CITIZEN: \"$lastQuestion\"",
                                color = Color(0xFF80DEEA),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = if (thinking) "P.E.G.G.Y. IS CONSULTING THE 1995 MAINFRAME..." else "P.E.G.G.Y.:",
                            color = Color(0xFFFFD54F),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp
                        )
                        Text(
                            text = peggyReply,
                            color = Color(0xFFE0F7FA),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp,
                            lineHeight = 21.sp
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    // Text Input + Submit Row (fully D-pad focusable!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF0A1628))
                                .border(
                                    width = if (inputFocused) 2.dp else 1.dp,
                                    color = if (inputFocused) Color(0xFFFFD54F) else Color(0xFF38BDF8),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            if (typedInput.isEmpty()) {
                                Text(
                                    text = "Type a message to P.E.G.G.Y. (or use Speak button)...",
                                    color = Color(0x8890CAF9),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp
                                )
                            }
                            BasicTextField(
                                value = typedInput,
                                onValueChange = { typedInput = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                ),
                                cursorBrush = SolidColor(Color(0xFFFFD54F)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitQuestion(typedInput) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { inputFocused = it.isFocused }
                            )
                        }

                        Box(
                            modifier = Modifier
                                .onFocusChanged { sendFocused = it.isFocused }
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sendFocused) Color(0xFFFFD54F) else Color(0xFF1565C0))
                                .border(
                                    width = if (sendFocused) 2.dp else 1.dp,
                                    color = if (sendFocused) Color.White else Color(0xFF90CAF9),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable {
                                    if (typedInput.isNotBlank()) submitQuestion(typedInput) else launchVoicePrompt()
                                }
                                .focusable()
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "SEND",
                                color = if (sendFocused) Color(0xFF0A1931) else Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // One-Click Quick Prompts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "What year is it?",
                            "How's Kingsclear?",
                            "Are you human?"
                        ).forEach { prompt ->
                            var chipFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { chipFocused = it.isFocused }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (chipFocused) Color(0xFF1E3A8A) else Color(0x55133B70))
                                    .border(
                                        width = if (chipFocused) 2.dp else 1.dp,
                                        color = if (chipFocused) Color(0xFFFFD54F) else Color(0x5590CAF9),
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable { submitQuestion(prompt) }
                                    .focusable()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = prompt,
                                    color = if (chipFocused) Color(0xFFFFE082) else Color(0xFFBAE6FD),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            // 3. Subtle Dystopian Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "DATE: DEC 13, 1995  •  BACK = TV GUIDE  •  CH +/- = CHANGE CHANNEL",
                    color = Color(0xFF90CAF9),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp
                )
                Text(
                    text = if (isGlitchFrame) "HOUSEHOLD COMPLIANCE: MANDATORY" else "HOUSEHOLD COMPLIANCE: 98.4% • ALL NODES NOMINAL",
                    color = Color(0xFFFF5252).copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }
        }
    }
}

/**
 * Crudely animated 1995 CD-ROM / Windows 95 dystopian Stepford-wife portrait.
 * Choppy 6fps jaw snap when speaking, overly wide glossy eyes, pastel bouffant hair,
 * pearl necklace, and eerie occasional crimson CRT glitch.
 */
@Composable
private fun Peggy1995StepfordAvatar(
    frame: Int,
    isSpeaking: Boolean,
    isThinking: Boolean,
    isGlitch: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val headR = minOf(w, h) * 0.27f
        val jitterX = if (isGlitch) ((frame % 3) - 1) * 5f else 0f
        val headY = h * 0.42f

        // 1995 teal-grid CRT background
        drawRect(if (isGlitch) Color(0xFF2B060D) else Color(0xFF071B2B))
        val step = 18f
        var gx = 0f
        while (gx < w) {
            drawLine(Color(0x2200E5FF), Offset(gx, 0f), Offset(gx, h), 1f)
            gx += step
        }
        var gy = 0f
        while (gy < h) {
            drawLine(Color(0x2200E5FF), Offset(0f, gy), Offset(w, gy), 1f)
            gy += step
        }

        // Pastel 1950s/1995 Stepford mint-teal cardigan shoulders
        val torsoTop = headY + headR * 1.15f
        val cardiganPath = Path().apply {
            moveTo(cx - headR * 1.65f + jitterX, h * 0.88f)
            lineTo(cx - headR * 1.15f + jitterX, torsoTop)
            lineTo(cx + headR * 1.15f + jitterX, torsoTop)
            lineTo(cx + headR * 1.65f + jitterX, h * 0.88f)
            close()
        }
        drawPath(cardiganPath, Color(0xFF80CBC4))
        drawPath(cardiganPath, Color(0xFF0A192F), style = Stroke(3f))

        // White Peter-Pan collar + pearl necklace
        drawOval(
            color = Color(0xFFFDF2F8),
            topLeft = Offset(cx - headR * 0.62f + jitterX, torsoTop - headR * 0.14f),
            size = Size(headR * 1.24f, headR * 0.45f)
        )
        for (i in -3..3) {
            val px = cx + i * headR * 0.16f + jitterX
            val py = torsoTop + headR * 0.18f + (if (i == 0) 5f else if (kotlin.math.abs(i) == 1) 3f else 0f)
            drawCircle(Color(0xFFFFFBF0), radius = headR * 0.08f, center = Offset(px, py))
            drawCircle(Color(0xFF475569), radius = headR * 0.08f, center = Offset(px, py), style = Stroke(1.2f))
        }

        // Neck
        drawRect(
            color = Color(0xFFF5D0C5),
            topLeft = Offset(cx - headR * 0.28f + jitterX, headY + headR * 0.72f),
            size = Size(headR * 0.56f, headR * 0.48f)
        )

        // Rigid 1950s/1995 Blonde-Honey Bouffant Flip Hairdo (crude chunky polygons)
        val hairPath = Path().apply {
            moveTo(cx - headR * 1.28f + jitterX, headY + headR * 0.55f)
            lineTo(cx - headR * 1.15f + jitterX, headY - headR * 0.55f)
            lineTo(cx - headR * 0.65f + jitterX, headY - headR * 1.22f)
            lineTo(cx + headR * 0.65f + jitterX, headY - headR * 1.22f)
            lineTo(cx + headR * 1.15f + jitterX, headY - headR * 0.55f)
            lineTo(cx + headR * 1.28f + jitterX, headY + headR * 0.55f)
            lineTo(cx + headR * 0.78f + jitterX, headY + headR * 0.45f)
            lineTo(cx - headR * 0.78f + jitterX, headY + headR * 0.45f)
            close()
        }
        drawPath(hairPath, Color(0xFFE6B85C))
        drawPath(hairPath, Color(0xFF1A1A1A), style = Stroke(3f))

        // Face oval (porcelain Stepford complexion)
        drawOval(
            color = Color(0xFFFDE2D8),
            topLeft = Offset(cx - headR * 0.78f + jitterX, headY - headR * 0.88f),
            size = Size(headR * 1.56f, headR * 1.76f)
        )
        drawOval(
            color = Color(0xFF1A1A1A),
            topLeft = Offset(cx - headR * 0.78f + jitterX, headY - headR * 0.88f),
            size = Size(headR * 1.56f, headR * 1.76f),
            style = Stroke(2.8f)
        )

        // Rosy plastic cheeks
        drawCircle(Color(0x55FF6B8B), radius = headR * 0.16f, center = Offset(cx - headR * 0.46f + jitterX, headY + headR * 0.18f))
        drawCircle(Color(0x55FF6B8B), radius = headR * 0.16f, center = Offset(cx + headR * 0.46f + jitterX, headY + headR * 0.18f))

        // Unsettlingly wide Stepford eyes (rarely blink, occasional micro-twitch, red on glitch!)
        val blink = frame % 47 == 0
        val eyeY = headY - headR * 0.12f
        val twitch = if (isThinking) ((frame % 3) - 1) * 3f else 0f
        listOf(-0.32f, 0.32f).forEach { side ->
            val ex = cx + headR * side + jitterX
            if (blink) {
                drawLine(Color(0xFF1A1A1A), Offset(ex - headR * 0.16f, eyeY), Offset(ex + headR * 0.16f, eyeY), 3f)
            } else {
                drawOval(
                    color = Color.White,
                    topLeft = Offset(ex - headR * 0.18f, eyeY - headR * 0.13f),
                    size = Size(headR * 0.36f, headR * 0.26f)
                )
                drawCircle(
                    color = if (isGlitch) Color(0xFFFF1744) else Color(0xFF0284C7),
                    radius = headR * 0.09f,
                    center = Offset(ex + twitch, eyeY)
                )
                drawCircle(
                    color = Color.Black,
                    radius = headR * 0.045f,
                    center = Offset(ex + twitch, eyeY)
                )
                drawCircle(
                    color = Color.White,
                    radius = headR * 0.025f,
                    center = Offset(ex - headR * 0.03f, eyeY - headR * 0.04f)
                )
                drawOval(
                    color = Color(0xFF1A1A1A),
                    topLeft = Offset(ex - headR * 0.18f, eyeY - headR * 0.13f),
                    size = Size(headR * 0.36f, headR * 0.26f),
                    style = Stroke(2.2f)
                )
            }
        }

        // Crude 1995 choppy jaw/mouth animation when speaking!
        val mouthY = headY + headR * 0.44f
        val mouthOpenFactor = if (isSpeaking) {
            when (frame % 4) {
                0 -> 0.10f
                1 -> 0.34f
                2 -> 0.22f
                else -> 0.05f
            }
        } else {
            0.0f
        }
        val mouthW = headR * 0.42f
        if (mouthOpenFactor > 0.08f) {
            // Choppy 1995 crimson lipstick open mouth
            drawRoundRect(
                color = Color(0xFFC62828),
                topLeft = Offset(cx - mouthW + jitterX, mouthY - headR * mouthOpenFactor * 0.6f),
                size = Size(mouthW * 2f, headR * mouthOpenFactor * 1.4f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRect(
                color = Color(0xFF2B0505),
                topLeft = Offset(cx - mouthW * 0.78f + jitterX, mouthY - headR * mouthOpenFactor * 0.35f),
                size = Size(mouthW * 1.56f, headR * mouthOpenFactor * 0.9f)
            )
            // Bright white Stepford teeth bar
            drawRect(
                color = Color.White,
                topLeft = Offset(cx - mouthW * 0.72f + jitterX, mouthY - headR * mouthOpenFactor * 0.35f),
                size = Size(mouthW * 1.44f, headR * mouthOpenFactor * 0.28f)
            )
        } else {
            // Unnaturally wide fixed Stepford crimson smile
            val smilePath = Path().apply {
                moveTo(cx - mouthW + jitterX, mouthY - 3f)
                quadraticTo(cx + jitterX, mouthY + headR * 0.26f, cx + mouthW + jitterX, mouthY - 3f)
            }
            drawPath(smilePath, Color(0xFFD32F2F), style = Stroke(5.5f, cap = StrokeCap.Round))
            drawLine(Color.White, Offset(cx - mouthW * 0.6f + jitterX, mouthY + 3f), Offset(cx + mouthW * 0.6f + jitterX, mouthY + 3f), 2.5f)
        }

        // Retro Green Voice Oscilloscope Bar at Bottom
        val waveY = h * 0.93f
        val barCount = 18
        val barW = (w - 16f) / barCount
        for (i in 0 until barCount) {
            val amp = if (isSpeaking) {
                (((frame * 7 + i * 13) % 9) / 8f) * (h * 0.06f)
            } else {
                2f
            }
            drawLine(
                color = if (isGlitch) Color(0xFFFF1744) else Color(0xFF39FF14),
                start = Offset(8f + i * barW + barW / 2f, waveY - amp),
                end = Offset(8f + i * barW + barW / 2f, waveY + amp),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
}
