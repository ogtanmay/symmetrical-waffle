package com.neondistrict.game

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

private val Ink = Color(0xFF071018)
private val Panel = Color(0xCC0B1822)
private val Cyan = Color(0xFF56F2E3)
private val Coral = Color(0xFFFF755F)
private val White = Color(0xFFF2F7F9)

class MainActivity : ComponentActivity() {
    private val dao by lazy { GameDatabase.get(applicationContext).playerProfileDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        lifecycleScope.launch(Dispatchers.IO) { dao.insertInitial(PlayerProfile()) }
        setContent {
            MaterialTheme {
                NeonDistrictApp(
                    dao = dao,
                    profileFlow = dao.observe().flowOn(Dispatchers.IO)
                )
            }
        }
    }
}

@Composable
private fun NeonDistrictApp(
    dao: PlayerProfileDao,
    profileFlow: kotlinx.coroutines.flow.Flow<PlayerProfile?>
) {
    val profile by profileFlow.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    var started by remember { mutableStateOf(false) }
    var selectedMode by remember { mutableStateOf("FREE ROAM") }
    var showSettings by remember { mutableStateOf(false) }
    var showGarage by remember { mutableStateOf(false) }
    var recoveryKey by remember { mutableIntStateOf(0) }
    var gameStats by remember { mutableStateOf(GameStats()) }
    val quality = profile?.graphicsQuality ?: "Medium"
    val chapter = profile?.unlockedChapter ?: 1

    BackHandler(enabled = started || showSettings || showGarage) {
        when {
            showGarage -> showGarage = false
            showSettings -> showSettings = false
            else -> started = false
        }
    }

    Box(Modifier.fillMaxSize().background(Ink)) {
        CityWebView(
            quality = quality,
            mode = selectedMode,
            chapter = chapter,
            recoveryKey = recoveryKey,
            onRecovery = { recoveryKey++ },
            onStats = { gameStats = it },
            onChapterComplete = { score, reward, chapter, stars ->
                scope.launch(Dispatchers.IO) {
                    dao.completeChapter(score, reward, chapter, stars)
                }
            },
            onRunComplete = { score, reward ->
                scope.launch(Dispatchers.IO) { dao.bankRun(score, reward) }
            }
        )

        if (!started) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x66040A10), Color(0xB3071118), Color(0xED071018))))
                    .padding(horizontal = 30.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NEON DISTRICT", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text("THE CITY IS YOURS.", color = White, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                    StatChip("CASH", "\$${profile?.cash ?: 2500}")
                    Spacer(Modifier.size(10.dp))
                    StatChip("BEST CHAOS", "${profile?.highScore ?: 0}")
                    Spacer(Modifier.size(10.dp))
                    Button(
                        onClick = { showGarage = true },
                        enabled = profile != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Panel),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("GARAGE", color = White, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { showSettings = true },
                        enabled = profile != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Panel),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Settings, null, tint = Cyan)
                    }
                }

                Column(Modifier.fillMaxWidth()) {
                    Text("PICK YOUR PLAY", color = Color(0xFF9BB0BC), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("FREE ROAM", "STORY", "STREET RACE", "RAMPAGE", "GANG BRAWL").forEach { mode ->
                            ModeCard(
                                mode = mode,
                                selected = selectedMode == mode,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedMode = mode }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DISTRICTS // 04", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text(
                                if (selectedMode == "STORY") "CHAPTER $chapter / 5  ·  ${chapterBriefing(chapter)}"
                                else "Downtown  ·  Coast  ·  Harbor  ·  Industrial",
                                color = White,
                                fontSize = 13.sp
                            )
                        }
                        Button(
                            onClick = { started = true },
                            enabled = profile != null,
                            colors = ButtonDefaults.buttonColors(containerColor = Coral),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Ink)
                            Text("  ENTER CITY", color = Ink, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        } else {
            GameHud(
                stats = gameStats,
                mode = selectedMode,
                onBack = { started = false },
                onControl = { control, down ->
                    val viewCommand = "window.game&&window.game.input('$control',$down)"
                    webControl(recoveryKey, viewCommand)
                }
            )
        }

        if (showSettings) {
            SettingsPanel(
                quality = quality,
                onQuality = { value -> scope.launch(Dispatchers.IO) { dao.setGraphicsQuality(value) } },
                onClose = { showSettings = false }
            )
        }
        if (showGarage) {
            GaragePanel(
                cash = profile?.cash ?: 2500,
                vehicles = profile?.ownedVehicles ?: "Coupe",
                weapons = profile?.ownedWeapons ?: "Pistol",
                onBuyVehicle = { item, cost -> scope.launch(Dispatchers.IO) { dao.buyVehicle(item, cost) } },
                onBuyWeapon = { item, cost -> scope.launch(Dispatchers.IO) { dao.buyWeapon(item, cost) } },
                onClose = { showGarage = false }
            )
        }
    }
}

private fun webControl(recoveryKey: Int, command: String) {
    GameWebViewRegistry.send(recoveryKey, command)
}

private fun chapterBriefing(chapter: Int): String = when (chapter.coerceIn(1, 5)) {
    1 -> "Cut through Downtown and reach the first getaway."
    2 -> "Lose the tail along the Coastal Boulevard."
    3 -> "Cross the Harbor before the docks close."
    4 -> "Survive the Industrial Yard ambush."
    else -> "Take the city back from the rival boss."
}

@Composable
private fun CityWebView(
    quality: String,
    mode: String,
    chapter: Int,
    recoveryKey: Int,
    onRecovery: () -> Unit,
    onStats: (GameStats) -> Unit,
    onChapterComplete: (Int, Int, Int, Int) -> Unit,
    onRunComplete: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val currentQuality by rememberUpdatedState(quality)
    val currentMode by rememberUpdatedState(mode)
    val currentChapter by rememberUpdatedState(chapter)
    key(recoveryKey) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                createGameWebView(
                    context = context,
                    recoveryKey = recoveryKey,
                    initialQuality = quality,
                    initialMode = mode,
                    initialChapter = chapter,
                    onRecovery = onRecovery,
                    onStats = onStats,
                    onChapterComplete = onChapterComplete,
                    onRunComplete = onRunComplete
                )
            },
            update = { webView ->
                webView.evaluateJavascript("window.game&&window.game.setQuality('${currentQuality.lowercase()}')", null)
                webView.evaluateJavascript("window.game&&window.game.setMode('${currentMode.lowercase().replace(" ", "")}')", null)
                webView.evaluateJavascript("window.game&&window.game.setChapter($currentChapter)", null)
            },
            onRelease = { webView ->
                if (!GameWebViewRegistry.isDestroyed(recoveryKey)) {
                    webView.evaluateJavascript("window.game&&window.game.dispose()", null)
                    webView.removeJavascriptInterface("NativeGame")
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.destroy()
                }
                GameWebViewRegistry.clear(recoveryKey)
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createGameWebView(
    context: android.content.Context,
    recoveryKey: Int,
    initialQuality: String,
    initialMode: String,
    initialChapter: Int,
    onRecovery: () -> Unit,
    onStats: (GameStats) -> Unit,
    onChapterComplete: (Int, Int, Int, Int) -> Unit,
    onRunComplete: (Int, Int) -> Unit
): WebView {
    val webView = WebView(context)
    webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    webView.settings.javaScriptEnabled = true
    webView.settings.domStorageEnabled = false
    webView.settings.allowFileAccess = true
    webView.settings.allowContentAccess = false
    webView.settings.allowFileAccessFromFileURLs = true
    webView.settings.allowUniversalAccessFromFileURLs = false
    webView.settings.setSupportMultipleWindows(false)
    webView.webChromeClient = WebChromeClient()
    webView.addJavascriptInterface(object {
        @JavascriptInterface
        fun stats(health: Int, armor: Int, wanted: Int, chaos: Int, district: String, inVehicle: Boolean) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onStats(GameStats(health, armor, wanted, chaos, district, inVehicle))
            }
        }

        @JavascriptInterface
        fun chapterComplete(score: Int, reward: Int, nextChapter: Int, stars: Int) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onChapterComplete(score, reward, nextChapter, stars)
            }
        }

        @JavascriptInterface
        fun runComplete(score: Int, reward: Int) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                onRunComplete(score, reward)
            }
        }
    }, "NativeGame")
    webView.webViewClient = object : WebViewClient() {
        override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
            GameWebViewRegistry.clear(recoveryKey)
            GameWebViewRegistry.markDestroyed(recoveryKey)
            view.removeJavascriptInterface("NativeGame")
            view.destroy()
            onRecovery()
            return true
        }
    }
    GameWebViewRegistry.attach(recoveryKey, webView)
    webView.loadUrl("file:///android_asset/index.html?quality=${initialQuality.lowercase()}&mode=${initialMode.lowercase().replace(" ", "")}&chapter=$initialChapter")
    return webView
}

private object GameWebViewRegistry {
    private var key: Int = -1
    private var webView: WebView? = null
    private var destroyedKey: Int = -1

    fun attach(recoveryKey: Int, view: WebView) {
        key = recoveryKey
        destroyedKey = -1
        webView = view
    }

    fun markDestroyed(recoveryKey: Int) {
        destroyedKey = recoveryKey
    }

    fun isDestroyed(recoveryKey: Int): Boolean = destroyedKey == recoveryKey

    fun clear(recoveryKey: Int) {
        if (key == recoveryKey) webView = null
    }

    fun send(recoveryKey: Int, command: String) {
        if (key == recoveryKey) webView?.post { webView?.evaluateJavascript(command, null) }
    }
}

private data class GameStats(
    val health: Int = 100,
    val armor: Int = 75,
    val wanted: Int = 1,
    val chaos: Int = 0,
    val district: String = "DOWNTOWN",
    val inVehicle: Boolean = true
)

@Composable
private fun GameHud(
    stats: GameStats,
    mode: String,
    onBack: () -> Unit,
    onControl: (String, Boolean) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier.align(Alignment.TopStart).padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = Panel),
                shape = CircleShape,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                modifier = Modifier.size(42.dp)
            ) { Icon(Icons.Default.ArrowBack, "Back", tint = White) }
            Column(Modifier.background(Panel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(stats.district.uppercase(), color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                Text(mode, color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.background(Panel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                HudBar("HP", stats.health, Coral)
                HudBar("ARM", stats.armor, Cyan)
            }
            Text("★".repeat(stats.wanted.coerceIn(0, 5)), Modifier.background(Panel, RoundedCornerShape(12.dp)).padding(10.dp), color = Color(0xFFFFD166), fontWeight = FontWeight.Black)
            Text("CHAOS  ${stats.chaos}", Modifier.background(Panel, RoundedCornerShape(12.dp)).padding(10.dp), color = White, fontSize = 12.sp, fontWeight = FontWeight.Black)
        }

        MiniRadar(Modifier.align(Alignment.TopEnd).padding(14.dp))

        HoldButton(
            label = "MOVE",
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 22.dp).size(116.dp),
            onPress = { onControl("forward", true) },
            onRelease = { onControl("forward", false) }
        )
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton("JUMP", Modifier.size(64.dp), { onControl("jump", true) }, { onControl("jump", false) })
                HoldButton("FIRE", Modifier.size(72.dp), { onControl("fire", true) }, { onControl("fire", false) }, accent = Coral)
                HoldButton("NITRO", Modifier.size(64.dp), { onControl("nitro", true) }, { onControl("nitro", false) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton("◀", Modifier.size(56.dp), { onControl("left", true) }, { onControl("left", false) })
                HoldButton(if (stats.inVehicle) "EXIT" else "HIJACK", Modifier.size(width = 96.dp, height = 50.dp), { onControl("hijack", true) }, { onControl("hijack", false) })
                HoldButton("▶", Modifier.size(56.dp), { onControl("right", true) }, { onControl("right", false) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton("BRAKE", Modifier.size(width = 76.dp, height = 42.dp), { onControl("brake", true) }, { onControl("brake", false) }, accent = Coral)
                HoldButton("GAS", Modifier.size(width = 76.dp, height = 42.dp), { onControl("gas", true) }, { onControl("gas", false) })
            }
        }
    }
}

@Composable
private fun HudBar(label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = White, fontSize = 9.sp, fontWeight = FontWeight.Black)
        Box(Modifier.size(width = 56.dp, height = 5.dp).background(Color(0xFF33434A), CircleShape)) {
            Box(Modifier.fillMaxWidth(value.coerceIn(0, 100) / 100f).height(5.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun MiniRadar(modifier: Modifier = Modifier) {
    Box(modifier.size(90.dp).background(Panel, CircleShape).border(1.dp, Color(0x7756F2E3), CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(60.dp).border(1.dp, Color(0x3356F2E3), CircleShape))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x3356F2E3)))
        Box(Modifier.size(8.dp).background(Cyan, CircleShape))
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(5.dp).background(Coral, CircleShape))
        Icon(Icons.Default.MyLocation, null, tint = Color(0x884DE0D1), modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun HoldButton(
    label: String,
    modifier: Modifier,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    accent: Color = Cyan
) {
    Box(
        modifier
            .background(Brush.verticalGradient(listOf(Color(0xBB122632), Color(0xDD071018))), CircleShape)
            .border(1.dp, accent.copy(alpha = 0.65f), CircleShape)
            .androidxPointerHold(onPress, onRelease),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = White, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.7.sp)
    }
}

@Composable
private fun ModeCard(mode: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val icon = when (mode) {
        "STORY" -> Icons.Default.LocalFireDepartment
        "STREET RACE" -> Icons.Default.DirectionsCar
        "RAMPAGE" -> Icons.Default.Bolt
        "GANG BRAWL" -> Icons.Default.Shield
        else -> Icons.Default.SportsEsports
    }
    Surface(
        onClick = onClick,
        modifier = modifier.height(58.dp),
        color = if (selected) Color(0xD91B3B42) else Color(0xAA0B1822),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Cyan else Color(0x333C535D))
    ) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = if (selected) Cyan else Color(0xFF9BB0BC), modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(6.dp))
            Text(mode, color = White, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp)
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(Modifier.background(Panel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(label, color = Color(0xFF9BB0BC), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(value, color = White, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun SettingsPanel(quality: String, onQuality: (String) -> Unit, onClose: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99030A10)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth(0.55f).background(Color(0xF00B1822), RoundedCornerShape(22.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("GRAPHICS & PLAY", color = White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text("Select a preset for your device. Auto uses Medium.", color = Color(0xFF9BB0BC), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Low", "Medium", "High").forEach { level ->
                    Button(
                        onClick = { onQuality(level) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (quality == level) Cyan else Color(0xFF182A33)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(level, color = if (quality == level) Ink else White, fontWeight = FontWeight.Bold) }
                }
            }
            Text("LOW: 1× render scale · no shadows · short view distance", color = Color(0xFFB7C7CF), fontSize = 12.sp)
            Text("MEDIUM / HIGH: capped 1.35× scale · soft shadows", color = Color(0xFFB7C7CF), fontSize = 12.sp)
            Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = Coral), shape = RoundedCornerShape(12.dp)) {
                Text("DONE", color = Ink, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun GaragePanel(
    cash: Int,
    vehicles: String,
    weapons: String,
    onBuyVehicle: (String, Int) -> Unit,
    onBuyWeapon: (String, Int) -> Unit,
    onClose: () -> Unit
) {
    val ownedVehicles = vehicles.split(",").toSet()
    val ownedWeapons = weapons.split(",").toSet()
    val cars = listOf("Muscle" to 900, "Armored Truck" to 1800, "Buggy" to 1200, "Interceptor" to 2400)
    val arsenal = listOf("Dual SMG" to 700, "Shotgun" to 1100, "RPG" to 2200, "Grenades" to 500)
    Box(Modifier.fillMaxSize().background(Color(0x99030A10)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth(0.82f).background(Color(0xF00B1822), RoundedCornerShape(22.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("GARAGE  /  ARMORY", Modifier.weight(1f), color = White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                Text("CASH  \$${cash}", color = Cyan, fontWeight = FontWeight.Black)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("VEHICLES", color = Cyan, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    cars.forEach { (item, cost) ->
                        PurchaseRow(item, cost, item in ownedVehicles, cash >= cost) { onBuyVehicle(item, cost) }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("WEAPONS", color = Coral, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    arsenal.forEach { (item, cost) ->
                        PurchaseRow(item, cost, item in ownedWeapons, cash >= cost) { onBuyWeapon(item, cost) }
                    }
                }
            }
            Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = Coral), shape = RoundedCornerShape(12.dp)) {
                Text("DONE", color = Ink, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun PurchaseRow(item: String, cost: Int, owned: Boolean, affordable: Boolean, onBuy: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(item, Modifier.weight(1f), color = White, fontSize = 12.sp)
        Button(
            onClick = onBuy,
            enabled = !owned && affordable,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (owned) Color(0xFF25363D) else Cyan,
                disabledContainerColor = Color(0xFF25363D)
            ),
            shape = RoundedCornerShape(9.dp)
        ) {
            Text(if (owned) "OWNED" else "\$$cost", color = if (owned || !affordable) White else Ink, fontSize = 10.sp, fontWeight = FontWeight.Black)
        }
    }
}

private fun Modifier.androidxPointerHold(onPress: () -> Unit, onRelease: () -> Unit): Modifier =
    pointerInput(onPress, onRelease) {
        detectTapGestures(
            onPress = {
                onPress()
                tryAwaitRelease()
                onRelease()
            }
        )
    }
