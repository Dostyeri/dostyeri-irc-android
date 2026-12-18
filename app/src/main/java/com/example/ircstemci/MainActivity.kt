package com.example.ircstemci

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.widget.Toast
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.PowerManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ircstemci.irc.DostYeriVarsayilan
import com.example.ircstemci.irc.IrcClient

private val Mavi = Color(0xFF1479A8)
private object RadyoTutucu { var player: MediaPlayer? = null; var caliyor = false }
private val Pembe = Color(0xFFE91E63)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    IrcTamEkran(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

private val mircRenkleri = listOf(
    Color.White, Color.Black, Color(0xFF00007F), Color(0xFF009300),
    Color.Red, Color(0xFF7F0000), Color(0xFF9C009C), Color(0xFFFC7F00),
    Color.Yellow, Color(0xFF00FC00), Color(0xFF009393), Color(0xFF00FFFF),
    Color.Blue, Color(0xFFFF00FF), Color(0xFF7F7F7F), Color(0xFFD2D2D2)
)

fun mircRengi(kod: Int): Color? = when {
    kod in 0..15 -> mircRenkleri[kod]
    kod in 16..98 -> Color.hsl(((kod - 16) * 47 % 360).toFloat(), 0.85f, 0.45f)
    kod == 99 -> Color.Transparent
    else -> null
}

// mIRC renk/kalın kodlarını gerçek renklere çevirir.
fun renkliMetin(ham: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    var on: Color? = null
    var arka: Color? = null
    var kalin = false
    var italik = false
    var altiCizili = false
    fun stil() = SpanStyle(
        color = on ?: Color.Unspecified,
        background = arka ?: Color.Unspecified,
        fontWeight = if (kalin) FontWeight.Bold else null,
        fontStyle = if (italik) FontStyle.Italic else null,
        textDecoration = if (altiCizili) TextDecoration.Underline else null
    )
    while (i < ham.length) {
        when (ham[i]) {
            '\u0003' -> {
                i++
                var sayi = ""
                while (i < ham.length && sayi.length < 2 && ham[i].isDigit()) { sayi += ham[i]; i++ }
                if (sayi.isEmpty()) { on = null; arka = null }
                else {
                    on = mircRengi(sayi.toInt())
                    if (i < ham.length && ham[i] == ',' && i + 1 < ham.length && ham[i + 1].isDigit()) {
                        i++
                        var arkaSayi = ""
                        while (i < ham.length && arkaSayi.length < 2 && ham[i].isDigit()) { arkaSayi += ham[i]; i++ }
                        arka = mircRengi(arkaSayi.toInt())
                    }
                }
            }
            '\u0002' -> { kalin = !kalin; i++ }
            '\u001D' -> { italik = !italik; i++ }
            '\u001F' -> { altiCizili = !altiCizili; i++ }
            '\u000F' -> { on = null; arka = null; kalin = false; italik = false; altiCizili = false; i++ }
            '\u0016' -> i++
            else -> {
                var j = i
                while (j < ham.length && ham[j] !in "\u0003\u0002\u001D\u001F\u000F\u0016") j++
                withStyle(stil()) { append(ham.substring(i, j)) }
                i = j
            }
        }
    }
}

private val nickRenkleri = listOf(
    Color(0xFFB03030), Color(0xFF1E6FB8), Color(0xFF2E8B57), Color(0xFF8E44AD),
    Color(0xFFD35400), Color(0xFF00838F), Color(0xFFAD1457), Color(0xFF5D4037),
    Color(0xFF3949AB), Color(0xFF6A8E00)
)

// [saat] gri, (nick) nicke özel renk, ** sistem mesajı mavi/yeşil.
// gmNickler: aktif kanalda halfop (%) olanlarin kucuk harfli nickleri;
// onlarin mesajlarinda nickten sonra sari [SM] etiketi cikar.
fun mesajMetni(satir: String, saatGoster: Boolean, kendiNick: String = "",
               gmNickler: Set<String> = emptySet(), geceModu: Boolean = false): AnnotatedString {
    val saatSonu = if (satir.startsWith("[") && satir.length > 7) 7 else 0
    val govde = satir.substring(saatSonu).trimStart()
    val vurgula = kendiNick.isNotBlank() && govde.contains(kendiNick, ignoreCase = true) &&
        !govde.startsWith("($kendiNick)") && !govde.startsWith("**")
    return buildAnnotatedString {
        if (vurgula) {
            withStyle(SpanStyle(background = Color(0xFFFFF59D), color = Color(0xFFB71C1C),
                fontWeight = FontWeight.Bold)) {
                append(satir)
            }
            return@buildAnnotatedString
        }
        if (saatGoster && saatSonu > 0) {
            withStyle(SpanStyle(color = Color(0xFF757575))) { append(satir.substring(0, saatSonu) + " ") }
        }
        when {
            govde.startsWith("**") -> {
                val renk = when {
                    govde.contains("kanalına katıldı") -> Color(0xFFB8860B)
                    govde.contains("çıktı") || govde.contains("ayrıldı") -> Color(0xFFB03030)
                    govde.contains("modunu ayarladı") -> Color(0xFF2E7D32)
                    govde.contains("takma adını") && govde.contains("değiştirdi") -> Color(0xFFB8860B)
                    else -> Color(0xFF2F5D7C)
                }
                withStyle(SpanStyle(color = renk)) { append(renkliMetin(govde)) }
            }
            govde.startsWith("* ") -> {
                withStyle(SpanStyle(color = Color(0xFF4527A0), fontStyle = FontStyle.Italic)) {
                    append(renkliMetin(govde))
                }
            }
            govde.startsWith("(") && govde.contains(") ") -> {
                val nick = govde.substring(1, govde.indexOf(") "))
                val renk = nickRenkleri[kotlin.math.abs(nick.lowercase().hashCode()) % nickRenkleri.size]
                withStyle(SpanStyle(color = renk, fontWeight = FontWeight.Bold)) { append("($nick) ") }
                if (nick.lowercase() in gmNickler) {
                    withStyle(SpanStyle(
                        color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFD4A017),
                        fontWeight = FontWeight.Bold)) { append("[SM] ") }
                }
                append(renkliMetin(govde.substring(govde.indexOf(") ") + 2)))
            }
            govde.startsWith("-") && govde.contains("- ") -> {
                val gonderen = govde.substring(1, govde.indexOf("- "))
                withStyle(SpanStyle(color = Color(0xFFB03030), fontWeight = FontWeight.Bold)) { append("-$gonderen- ") }
                append(renkliMetin(govde.substring(govde.indexOf("- ") + 2)))
            }
            else -> append(renkliMetin(govde))
        }
    }
}

@Composable
fun AyarBaslik(metin: String) {
    Text(metin, color = Pembe, fontWeight = FontWeight.Bold, fontSize = 17.sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}

@Composable
fun AyarAlan(etiket: String, deger: String, gece: Boolean = false, degisti: (String) -> Unit) {
    OutlinedTextField(value = deger, onValueChange = degisti,
        label = { Text(etiket, color = if (gece) Color(0xFFB0B0B0) else Color.Gray) }, singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = if (gece) Color.White else Color.Black,
            unfocusedTextColor = if (gece) Color.White else Color.Black,
            cursorColor = if (gece) Color.White else Color.Black,
            focusedContainerColor = if (gece) Color(0xFF222222) else Color.White,
            unfocusedContainerColor = if (gece) Color(0xFF222222) else Color.White),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
}

@Composable
fun AyarAnahtar(etiket: String, deger: Boolean, gece: Boolean = false, degisti: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(etiket, modifier = Modifier.weight(1f), fontSize = 17.sp, color = if (gece) Color.White else Color.Black)
        Switch(checked = deger, onCheckedChange = degisti)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IrcTamEkran(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val uygulamaContext = androidx.compose.ui.platform.LocalContext.current
    val client = remember {
        com.example.ircstemci.irc.IrcClientTutucu.ornek
            ?: IrcClient(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
                uygulamaContext.applicationContext).also {
                com.example.ircstemci.irc.IrcClientTutucu.ornek = it
            }
    }
    val context = LocalContext.current
    fun ikonNotYeriYap(notYeri: Boolean) {
        try {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                ComponentName(context, "com.example.ircstemci.GeceSimgesi"),
                if (notYeri) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(
                ComponentName(context, "com.example.ircstemci.GunduzSimgesi"),
                if (notYeri) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP)
        } catch (_: Exception) { }
    }

    val durum by client.baglantiDurumu.collectAsState()
    val ping by client.pingMs.collectAsState()
    val pencereler by client.pencereler.collectAsState()
    val pencereMesajlari by client.pencereMesajlari.collectAsState()
    val kanalKullanicilari by client.kanalKullanicilari.collectAsState()
    val okunmamis by client.okunmamis.collectAsState()
    val vurgulu by client.vurgulu.collectAsState()
    val girisler by client.girisler.collectAsState()

    var girisEkrani by remember { mutableStateOf(!client.bagliMi) }
    val prefs = remember { context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE) }
    var nick by remember { mutableStateOf(prefs.getString("nick", DostYeriVarsayilan.VARSAYILAN_NICK)!!) }
    var sunucuAdres by remember { mutableStateOf(prefs.getString("adres", DostYeriVarsayilan.HOST)!!) }
    var sunucuPort by remember { mutableStateOf(prefs.getString("port", "6667")!!) }
    var sunucuSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("sunucuSifre", "")!!)) }
    var nickServSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("nickServSifre", "")!!)) }
    var operSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("operSifre", "")!!)) }
    var radyoCaliyor by remember { mutableStateOf(RadyoTutucu.caliyor) }
    var radyoPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var radyoSes by remember { mutableStateOf(0.7f) }
    var ozelKomutlar by remember { mutableStateOf(prefs.getString("komutlar", "")!!) }
    var otoKanallar by remember { mutableStateOf(prefs.getString("kanallar", "#Sohbet")!!) }
    var sslKullan by remember { mutableStateOf(prefs.getBoolean("ssl", false)) }
    var titresim by remember { mutableStateOf(true) }
    var bildirimlerAcik by remember { mutableStateOf(prefs.getBoolean("bildirimler", true)) }
    var girisCikisGoster by remember { mutableStateOf(true) }
    var aktifPencere by remember { mutableStateOf("Sunucu") }
    var yazilanMesaj by remember { mutableStateOf(TextFieldValue("")) }
    var seciliKullanici by remember { mutableStateOf<String?>(null) }
    var menuAcik by remember { mutableStateOf(false) }
    var kullanicilarAcik by remember { mutableStateOf(false) }
    var kullaniciGenislik by remember { mutableStateOf(prefs.getInt("kullaniciGenislik", 170)) }
    // Klavye acilinca kullanici listesi gecici gizlenir, kapaninca eski
    // genisligiyle geri gelir. kullanicilarAcik tercihi degismez; kullanici
    // listeyi menuden kapattiysa klavye kapaninca kendiliginden acilmaz.
    val yogunluk = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val klavyeAcik by remember { derivedStateOf { imeInsets.getBottom(yogunluk) > 0 } }
    val kullaniciPaneliGorunur = kullanicilarAcik && !klavyeAcik
    var pencerelerAcik by remember { mutableStateOf(false) }
    var kanalEkleAcik by remember { mutableStateOf(false) }
    var hakkindaAcik by remember { mutableStateOf(false) }
    var guncellemeBaglanti by remember { mutableStateOf("") }
    var nickSifreKutusu by remember { mutableStateOf(false) }
    var girilenNickSifre by remember { mutableStateOf("") }
    var ayarlarAcik by remember { mutableStateOf(false) }
    var ayarKategori by remember { mutableStateOf("secim") }
    var temaRengi by remember { mutableStateOf(Color(prefs.getLong("temaRengi", 0xFF1479A8))) }
    var kilitSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("kilitSifre", "") ?: "")) }
    var kilitAcik by remember { mutableStateOf(prefs.getBoolean("kilitAcik", false)) }
    var geceModu by remember { mutableStateOf(prefs.getBoolean("gece", false)) }
    var kanalLoglari by remember { mutableStateOf(prefs.getBoolean("kanalLoglari", true)) }
    var ozelLoglari by remember { mutableStateOf(prefs.getBoolean("ozelLoglari", true)) }
    var kilitli by remember { mutableStateOf(
        (prefs.getBoolean("kilitAcik", false) || prefs.getBoolean("gece", false)) &&
        !(Guvenlik.coz(prefs.getString("kilitSifre", "") ?: "")).isBlank()) }
    var girilenKilit by remember { mutableStateOf("") }
    var yeniKilit by remember { mutableStateOf("") }
    val yasamDongusu = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(yasamDongusu, kilitAcik, kilitSifre, geceModu) {
        val gozlemci = androidx.lifecycle.LifecycleEventObserver { _, olay ->
            if (olay == androidx.lifecycle.Lifecycle.Event.ON_STOP &&
                (kilitAcik || geceModu) && kilitSifre.isNotBlank()) kilitli = true
        }
        yasamDongusu.addObserver(gozlemci)
        onDispose { yasamDongusu.removeObserver(gozlemci) }
    }
    var saatGoster by remember { mutableStateOf(true) }
    var yaziBoyutu by remember { mutableStateOf(prefs.getInt("yaziBoyutu", 13)) }
    var yeniKanalText by remember { mutableStateOf("") }
    var paletAcik by remember { mutableStateOf(false) }
    var emojiAcik by remember { mutableStateOf(false) }
    var hazirAcik by remember { mutableStateOf(false) }
    var seciliOnRenk by remember { mutableStateOf<Int?>(null) }
    var seciliArkaRenk by remember { mutableStateOf<Int?>(null) }
    var tabOnEk by remember { mutableStateOf("") }
    var tabSira by remember { mutableStateOf(0) }
    var sunucuDialog by remember { mutableStateOf(false) }
    var girilenSunucu by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            val metin = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                java.net.URL("https://raw.githubusercontent.com/Dostyeri/dostyeri-irc-android/main/surum.json")
                    .openStream().bufferedReader().readText()
            }
            val surum = Regex("\"surum\"\\s*:\\s*(\\d+)").find(metin)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (surum > 10) {
                guncellemeBaglanti = Regex("\"baglanti\"\\s*:\\s*\"([^\"]+)\"")
                    .find(metin)?.groupValues?.get(1) ?: ""
            }
        } catch (_: Exception) { }
    }
    LaunchedEffect(nick, sunucuAdres, sunucuPort, sunucuSifre, nickServSifre, operSifre,
        ozelKomutlar, otoKanallar, sslKullan) {
        prefs.edit()
            .putString("nick", nick).putString("adres", sunucuAdres)
            .putString("port", sunucuPort).putString("sunucuSifre", Guvenlik.sifrele(sunucuSifre))
            .putString("nickServSifre", Guvenlik.sifrele(nickServSifre)).putString("operSifre", Guvenlik.sifrele(operSifre))
            .putString("komutlar", ozelKomutlar).putString("kanallar", otoKanallar)
            .putBoolean("ssl", sslKullan).apply()
    }

    fun radyoAc() {
        if (RadyoTutucu.caliyor && RadyoTutucu.player != null) { radyoCaliyor = true; return }
        radyoCaliyor = true
        RadyoTutucu.caliyor = true
        Thread {
            try {
                val pls = java.net.URL("http://dinle.dostfm.org:8948/listen.pls")
                    .openStream().bufferedReader().readText()
                val yayin = pls.lines().firstOrNull { it.startsWith("File1=") }
                    ?.removePrefix("File1=")?.trim()
                    ?: "http://dinle.dostfm.org:8948/"
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                player.setVolume(radyoSes, radyoSes)
                player.setDataSource(yayin)
                player.setOnPreparedListener { it.start() }
                player.setOnErrorListener { mp, _, _ ->
                    try { mp.release() } catch (_: Exception) { }
                    radyoCaliyor = false; RadyoTutucu.caliyor = false; RadyoTutucu.player = null
                    true
                }
                player.prepareAsync()
                radyoPlayer = player
                RadyoTutucu.player = player
            } catch (_: Exception) {
                radyoCaliyor = false; RadyoTutucu.caliyor = false
            }
        }.start()
    }
    fun radyoKapat() {
        try { RadyoTutucu.player?.stop(); RadyoTutucu.player?.release() } catch (_: Exception) { }
        try { if (radyoPlayer !== RadyoTutucu.player) { radyoPlayer?.stop(); radyoPlayer?.release() } } catch (_: Exception) { }
        RadyoTutucu.player = null; RadyoTutucu.caliyor = false
        radyoPlayer = null
        radyoCaliyor = false
    }

    LaunchedEffect(aktifPencere) { client.pencereOkundu(aktifPencere) }
    LaunchedEffect(pencereler) {
        if (!pencereler.contains(aktifPencere) && pencereler.isNotEmpty()) {
            aktifPencere = pencereler.last()
        }
    }
    val aktifMesajlar = pencereMesajlari[aktifPencere].orEmpty()
    val aktifKullanicilar = if (aktifPencere.startsWith("#")) kanalKullanicilari[aktifPencere].orEmpty() else emptyList()
    // Halfop (%) kullanicilarin nickleri: mesajlarda [SM] etiketi icin.
    // Herhangi bir kanalda % olanlar: ozel pencere sekmesi/mesaji icin.
    val tumHalfopNickler: Set<String> = kanalKullanicilari.values.flatten()
        .filter { it.startsWith("%") }
        .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
        .toSet()
    fun gmNickleri(pencere: String): Set<String> =
        if (pencere.startsWith("#") || pencere.startsWith("&"))
            kanalKullanicilari[pencere].orEmpty()
                .filter { it.startsWith("%") }
                .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
                .toSet()
        else if (pencere != "Sunucu" && pencere.lowercase() in tumHalfopNickler)
            setOf(pencere.lowercase())
        else emptySet()
    val aktifGmNickler = gmNickleri(aktifPencere)
    val listState = rememberLazyListState()
    // Sayfa kaydirma hissi: ekran parmagi takip eder, birakinca ya
    // yumusakca yeni pencereye gecer ya da yerine geri doner.
    var kayma by remember { mutableFloatStateOf(0f) }
    var mesajAlaniGenisligi by remember { mutableStateOf(0) }
    var kaymaAnimasyonu by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(aktifMesajlar.size, aktifPencere) {
        if (aktifMesajlar.isNotEmpty()) listState.animateScrollToItem(aktifMesajlar.size - 1)
    }

    val sonOzel by client.sonOzelMesaj.collectAsState()
    val globalMesaj by client.globalMesaj.collectAsState()
    val nickSifreIstegi by client.nickSifreIstegi.collectAsState()
    LaunchedEffect(nickSifreIstegi) {
        if (nickSifreIstegi > 0 && nickServSifre.isBlank()) nickSifreKutusu = true
    }
    var globalBanner by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(globalMesaj) {
        val gm = globalMesaj
        if (gm != null) {
            globalBanner = gm.second
            kotlinx.coroutines.delay(90_000)
            globalBanner = null
        }
    }
    LaunchedEffect(sonOzel, geceModu, bildirimlerAcik) {
        val mesaj = sonOzel
        if (mesaj != null && !geceModu && bildirimlerAcik) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel("mesajlar", "Mesajlar", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val acIntent = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val bildirim = Notification.Builder(context, "mesajlar")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(mesaj.first)
                .setContentText(mesaj.second)
                .setContentIntent(acIntent)
                .setAutoCancel(true)
                .build()
            try { nm.notify(mesaj.first.hashCode(), bildirim) } catch (_: SecurityException) { }
        }
    }
    LaunchedEffect(geceModu, durum) {
        if (geceModu || durum.contains("Bağlı")) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val kilit = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DostyeriRC:gece")
            kilit.acquire(12 * 60 * 60 * 1000L)
        }
    }

    if (seciliKullanici != null) {
        val hareketler = listOf("Whois", "Kick", "Kick/ban", "Ping", "PV", "Op ver (+o)", "Halfop ver (+h)", "Voice ver (+v)", "Op al (-o)", "Halfop al (-h)", "Voice al (-v)")
        AlertDialog(
            onDismissRequest = { seciliKullanici = null },
            title = { Text("Hareketler") },
            text = {
                LazyColumn {
                    items(hareketler) { hareket ->
                        Text(hareket, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable {
                                val hedef = seciliKullanici!!
                                client.kullaniciHareketiGonder(aktifPencere, hedef, hareket)
                                if (hareket == "PV") {
                                    aktifPencere = hedef.trim().trimStart('~', '&', '@', '%', '+')
                                }
                                seciliKullanici = null
                            }.padding(vertical = 10.dp, horizontal = 4.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { seciliKullanici = null }) { Text("Kapat") } }
        )
    }
    if (pencerelerAcik) {
        AlertDialog(
            onDismissRequest = { pencerelerAcik = false },
            title = { Text("Pencereler") },
            text = {
                Column {
                    pencereler.forEach { pencere ->
                        Text(pencere, style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().clickable {
                                aktifPencere = pencere; pencerelerAcik = false
                            }.padding(vertical = 10.dp, horizontal = 4.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pencerelerAcik = false }) { Text("Kapat") } }
        )
    }
    if (kanalEkleAcik) {
        AlertDialog(
            onDismissRequest = { kanalEkleAcik = false },
            title = { Text("Kanala Gir") },
            text = {
                OutlinedTextField(value = yeniKanalText, onValueChange = { yeniKanalText = it },
                    placeholder = { Text("#Radyo") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (yeniKanalText.isNotBlank()) {
                        client.kanalaKatil(yeniKanalText)
                        val temiz = yeniKanalText.trim()
                        aktifPencere = if (temiz.startsWith("#")) temiz else "#$temiz"
                        yeniKanalText = ""
                    }
                    kanalEkleAcik = false
                }) { Text("Gir") }
            },
            dismissButton = { TextButton(onClick = { kanalEkleAcik = false }) { Text("Vazgeç") } }
        )
    }
    if (hakkindaAcik) {
        AlertDialog(
            onDismissRequest = { hakkindaAcik = false },
            title = { Text("DostyeriRC") },
            text = { Text("DostYeri.Org sohbet uygulaması\nirc.dostyeri.org") },
            confirmButton = { TextButton(onClick = { hakkindaAcik = false }) { Text("Kapat") } }
        )
    }

    if (paletAcik) {
        AlertDialog(
            onDismissRequest = { paletAcik = false },
            title = { Text("Metin düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Önplan rengi")
                    mircRenkleri.chunked(8).forEach { satirRenkler ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            satirRenkler.forEach { renk ->
                                val kod = mircRenkleri.indexOf(renk)
                                Box(modifier = Modifier.size(34.dp)
                                    .background(renk)
                                    .clickable { seciliOnRenk = kod })
                            }
                        }
                    }
                    Text("Arkaplan rengi")
                    mircRenkleri.chunked(8).forEach { satirRenkler ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            satirRenkler.forEach { renk ->
                                val kod = mircRenkleri.indexOf(renk)
                                Box(modifier = Modifier.size(34.dp)
                                    .background(renk)
                                    .clickable { seciliArkaRenk = kod })
                            }
                        }
                    }
                    TextButton(onClick = { seciliOnRenk = null; seciliArkaRenk = null }) {
                        Text("Renkleri temizle")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { paletAcik = false }) { Text("Tamam") } }
        )
    }

    if (nickSifreKutusu) {
        AlertDialog(onDismissRequest = { nickSifreKutusu = false },
            title = { Text("Kayıtlı nick") },
            text = { Column {
                Text("Bu nick kayıtlı bir nicktir, lütfen şifrenizi girin.")
                OutlinedTextField(value = girilenNickSifre,
                    onValueChange = { girilenNickSifre = it },
                    label = { Text("Nick şifresi") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            } },
            confirmButton = { TextButton(onClick = {
                client.nickSifresiGonder(girilenNickSifre)
                nickServSifre = girilenNickSifre
                girilenNickSifre = ""; nickSifreKutusu = false
            }) { Text("Gönder") } },
            dismissButton = { TextButton(onClick = { nickSifreKutusu = false }) { Text("Sonra") } })
    }
    if (guncellemeBaglanti.isNotBlank()) {
        AlertDialog(onDismissRequest = { guncellemeBaglanti = "" },
            title = { Text("Yeni sürüm var") },
            text = { Text("DostyeriRC'nin yeni sürümü çıktı. Güncellensin mi?") },
            confirmButton = { TextButton(onClick = {
                try { context.startActivity(android.content.Intent(
                    android.content.Intent.ACTION_VIEW, android.net.Uri.parse(guncellemeBaglanti))) }
                catch (_: Exception) { }
                guncellemeBaglanti = ""
            }) { Text("Güncelle") } },
            dismissButton = { TextButton(onClick = { guncellemeBaglanti = "" }) { Text("Sonra") } })
    }
    if (kilitli) {
        Column(modifier = modifier.fillMaxSize().background(Color.Black).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("🔒", fontSize = 56.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Text("DostyeriRC kilitli", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(value = girilenKilit, onValueChange = { girilenKilit = it },
                label = { Text("Şifre", color = Color(0xFFB0B0B0)) }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                    focusedContainerColor = Color(0xFF222222),
                    unfocusedContainerColor = Color(0xFF222222)),
                modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                if (girilenKilit == kilitSifre) { kilitli = false; girilenKilit = "" }
            }, modifier = Modifier.fillMaxWidth()) { Text("Kilidi Aç") }
        }
        return
    }

    if (ayarlarAcik) {
        Column(modifier = modifier.fillMaxSize()
            .background(if (geceModu) Color.Black else Color.White)) {
            Row(modifier = Modifier.fillMaxWidth()
                .background(if (geceModu) Color(0xFF10222E) else temaRengi)
                .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("←", color = Color.White, fontSize = 24.sp,
                    modifier = Modifier.clickable { if (ayarKategori == "secim") ayarlarAcik = false else ayarKategori = "secim" }.padding(end = 16.dp))
                Text(when (ayarKategori) {
                    "gorunum" -> "Görünüm Ayarları"
                    "gizlilik" -> "Gizlilik Ayarları"
                    "bildirim" -> "Bildirim Ayarları"
                    "irc" -> "IRC Ayarları"
                    else -> "Ayarlar"
                }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                if (ayarKategori == "secim") {
                    listOf("gorunum" to "🎨  Görünüm Ayarları",
                        "gizlilik" to "🔒  Gizlilik Ayarları",
                        "irc" to "💬  IRC Ayarları",
                        "cikis" to "🚪  Çıkış").forEach { (anahtar, baslik) ->
                        item {
                            Text(baslik, fontSize = 19.sp,
                                color = if (geceModu) Color.White else Color.Black,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        if (anahtar == "cikis") {
                                            radyoKapat()
                                            client.cikisYap()
                                            (context as? Activity)?.finishAffinity()
                                        } else ayarKategori = anahtar
                                    }
                                    .padding(vertical = 18.dp))
                        }
                    }
                }
                if (ayarKategori == "gizlilik") {
                    item { AyarBaslik("Uygulama kilidi") }
                    item { AyarAnahtar("Uygulama kilidi açık", kilitAcik, geceModu) {
                        kilitAcik = it
                        prefs.edit().putBoolean("kilitAcik", it).apply()
                        ikonNotYeriYap(it || geceModu)
                    } }
                    item { AyarAlan("Kilit şifresi (yeni)", yeniKilit, geceModu) { yeniKilit = it } }
                    item { Button(onClick = {
                        if (yeniKilit.isNotBlank()) {
                            kilitSifre = yeniKilit
                            kilitAcik = true
                            prefs.edit().putString("kilitSifre", Guvenlik.sifrele(yeniKilit))
                                .putBoolean("kilitAcik", true).apply()
                            ikonNotYeriYap(true)
                            yeniKilit = ""
                        }
                    }) { Text("Şifreyi Kaydet") } }
                    item { AyarBaslik("Bildirimler") }
                    item { AyarAnahtar("Bildirimler açık", bildirimlerAcik, geceModu) {
                        bildirimlerAcik = it
                        prefs.edit().putBoolean("bildirimler", it).apply()
                        if (!it) {
                            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                            nm.cancelAll()
                        }
                    } }
                    item { AyarAnahtar("Titreşim", titresim, geceModu) { titresim = it } }
                }
                if (ayarKategori == "irc") {
                item { AyarBaslik("Takma isim") }
                item { AyarAlan("Takma isim", nick, geceModu) { nick = it } }
                item { AyarBaslik("Sunucular") }
                item { AyarAlan("Adres", sunucuAdres, geceModu) { sunucuAdres = it } }
                item { AyarAlan("Port", sunucuPort, geceModu) { sunucuPort = it.filter { c -> c.isDigit() } } }
                item { AyarAlan("Şifre (sunucu)", sunucuSifre, geceModu) { sunucuSifre = it } }
                item { AyarAnahtar("Güvenli bağlantı (SSL)", sslKullan, geceModu) { sslKullan = it } }
                item { AyarBaslik("Kimlik doğrulama") }
                item { AyarAlan("NickServ şifresi", nickServSifre, geceModu) { nickServSifre = it } }
                item { AyarAlan("Oper şifresi", operSifre, geceModu) { operSifre = it } }
                item { AyarAlan("Özel IRC komutları (satır satır)", ozelKomutlar, geceModu) { ozelKomutlar = it } }
                item { AyarBaslik("Kanallar") }
                item { AyarAlan("Otomatik girilecek kanallar (virgülle)", otoKanallar, geceModu) { otoKanallar = it } }
                item { AyarBaslik("IRC") }
                item { AyarAnahtar("Giriş, ayrılma ve çıkış mesajlarını göster", girisCikisGoster, geceModu) { girisCikisGoster = it } }
                item { AyarAnahtar("Zaman damgası göster", saatGoster, geceModu) { saatGoster = it } }
                }
                if (ayarKategori == "gorunum") {
                item { AyarBaslik("Görünüm") }
                item { Text("Renk teması", fontSize = 17.sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 8.dp)) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)) {
                        listOf(0xFF1479A8L, 0xFF2E7D32L, 0xFF6A1B9AL, 0xFFC62828L,
                            0xFFEF6C00L, 0xFF00838FL, 0xFF283593L, 0xFF4E342EL).forEach { kod ->
                            Box(modifier = Modifier.size(36.dp).background(Color(kod))
                                .clickable {
                                    temaRengi = Color(kod)
                                    prefs.edit().putLong("temaRengi", kod).apply()
                                })
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Gece modu (gizli, bildirimsiz)", modifier = Modifier.weight(1f),
                            color = if (geceModu) Color.White else Color.Black, fontSize = 17.sp)
                        Switch(checked = geceModu, onCheckedChange = { acik ->
                            geceModu = acik
                            prefs.edit().putBoolean("gece", acik).apply()
                            val pm2 = context.packageManager
                            pm2.setComponentEnabledSetting(
                                ComponentName(context, "com.example.ircstemci.GeceSimgesi"),
                                if (acik) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP)
                            pm2.setComponentEnabledSetting(
                                ComponentName(context, "com.example.ircstemci.GunduzSimgesi"),
                                if (acik) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP)
                        })
                    }
                }
                item { AyarAnahtar("Kullanıcı listesi açık", kullanicilarAcik, geceModu) { kullanicilarAcik = it } }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Yazı tipi boyutu: $yaziBoyutu", modifier = Modifier.weight(1f),
                            color = if (geceModu) Color.White else Color.Black, fontSize = 17.sp)
                        TextButton(onClick = { if (yaziBoyutu > 10) { yaziBoyutu--; prefs.edit().putInt("yaziBoyutu", yaziBoyutu).apply() } }) { Text("A-") }
                        TextButton(onClick = { if (yaziBoyutu < 22) { yaziBoyutu++; prefs.edit().putInt("yaziBoyutu", yaziBoyutu).apply() } }) { Text("A+") }
                    }
                }
                item { AyarBaslik("Log ayarları") }
                item { AyarAnahtar("Kanal logları", kanalLoglari, geceModu) {
                    kanalLoglari = it
                    prefs.edit().putBoolean("kanalLoglari", it).apply()
                } }
                item { AyarAnahtar("Özel mesaj logları", ozelLoglari, geceModu) {
                    ozelLoglari = it
                    prefs.edit().putBoolean("ozelLoglari", it).apply()
                } }
                }
                if (ayarKategori == "gizlilik2") {
                item { AyarBaslik("Bildirimler") }
                item { AyarAnahtar("Bildirimler açık", bildirimlerAcik, geceModu) {
                    bildirimlerAcik = it
                    prefs.edit().putBoolean("bildirimler", it).apply()
                    if (!it) {
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancelAll()
                    }
                } }
                item { AyarAnahtar("Titreşim", titresim, geceModu) { titresim = it } }
                }
                if (ayarKategori == "irc") {
                item { AyarBaslik("Ağ") }
                item { Text("Otomatik yeniden bağlanma açık", fontSize = 17.sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 10.dp)) }
                item { AyarBaslik("Dosya transferi") }
                item { Text("Henüz desteklenmiyor", fontSize = 17.sp, color = Color.Gray,
                    modifier = Modifier.padding(vertical = 10.dp)) }
                }
            }
        }
        return
    }

    if (sunucuDialog) {
        AlertDialog(
            onDismissRequest = { sunucuDialog = false },
            title = { Text("Sunucu adresi") },
            text = {
                OutlinedTextField(value = girilenSunucu, onValueChange = { girilenSunucu = it },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    if (girilenSunucu.isNotBlank()) sunucuAdres = girilenSunucu.trim()
                    sunucuDialog = false
                }) { Text("BAĞLAN") }
            },
            dismissButton = {
                TextButton(onClick = { sunucuDialog = false }) { Text("İPTAL") }
            }
        )
    }

    if (girisEkrani) {
        Column(modifier = modifier.fillMaxSize().background(if (geceModu) Color.Black else Color.White), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth().background(if (geceModu) Color(0xFF10222E) else temaRengi)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DostyeriRC", color = Color.White,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                Text(if (geceModu) "☀" else "🌙", color = Color.White, fontSize = 22.sp,
                    modifier = Modifier.clickable {
                        val acik = !geceModu
                        geceModu = acik
                        prefs.edit().putBoolean("gece", acik).apply()
                        val pm2 = context.packageManager
                        pm2.setComponentEnabledSetting(
                            ComponentName(context, "com.example.ircstemci.GeceSimgesi"),
                            if (acik) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP)
                        pm2.setComponentEnabledSetting(
                            ComponentName(context, "com.example.ircstemci.GunduzSimgesi"),
                            if (acik) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                            else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP)
                    }.padding(horizontal = 10.dp))
                Text("⚙", color = Color.White, fontSize = 24.sp,
                    modifier = Modifier.clickable { ayarKategori = "secim"; ayarlarAcik = true }.padding(horizontal = 6.dp))
            }
            Spacer(modifier = Modifier.height(36.dp))
            Image(painter = painterResource(R.drawable.ic_dostyeri),
                contentDescription = "DostyeriRC",
                modifier = Modifier.height(150.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Row {
                Text("Dostyeri", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = if (geceModu) Color.White else Color.Black)
                Text("RC", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = temaRengi)
            }
            Spacer(modifier = Modifier.height(40.dp))
            OutlinedTextField(value = nick, onValueChange = { nick = it },
                label = { Text("Takma İsim", color = if (geceModu) Color(0xFFB0B0B0) else Color.Gray) }, singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = if (geceModu) Color.White else Color.Black,
                    unfocusedTextColor = if (geceModu) Color.White else Color.Black,
                    cursorColor = if (geceModu) Color.White else Color.Black,
                    focusedContainerColor = if (geceModu) Color(0xFF222222) else Color.White,
                    unfocusedContainerColor = if (geceModu) Color(0xFF222222) else Color.White),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (nick.isNotBlank()) {
                        aktifPencere = "Sunucu"
                        if (!geceModu && Build.VERSION.SDK_INT >= 33) {
                            (context as? Activity)?.requestPermissions(
                                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1
                            )
                        }
                        client.baglan(
                            host = sunucuAdres.ifBlank { DostYeriVarsayilan.HOST },
                            port = sunucuPort.toIntOrNull() ?: 6667,
                            nick = nick,
                            ilkKanal = otoKanallar,
                            useTls = sslKullan,
                            sunucuSifresi = sunucuSifre,
                            nickServSifresi = nickServSifre,
                            ozelKomutlar = ozelKomutlar,
                            operSifresi = operSifre
                        )
                        girisEkrani = false
                        if (!geceModu) {
                            try {
                                val servis = android.content.Intent(context, BaglantiServisi::class.java)
                                if (android.os.Build.VERSION.SDK_INT >= 26)
                                    context.startForegroundService(servis)
                                else context.startService(servis)
                            } catch (_: Exception) { }
                        }
                        radyoAc()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
            ) { Text("Bağlan") }
            Spacer(modifier = Modifier.height(12.dp))
            Text(durum, style = MaterialTheme.typography.bodyMedium, color = if (geceModu) Color(0xFFB0B0B0) else Color.Gray)
            Spacer(modifier = Modifier.height(24.dp))
            Text("Farklı bir sunucuya bağlan", fontSize = 17.sp, color = temaRengi,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { girilenSunucu = ""; sunucuDialog = true }
                    .padding(vertical = 8.dp))
            if (!sunucuAdres.contains("dostyeri", true)) {
                Text("Seçilen sunucu: $sunucuAdres", fontSize = 15.sp, color = Color.Gray)
                Text("DostYeri.Org'a dön", fontSize = 15.sp, color = temaRengi,
                    modifier = Modifier.clickable { sunucuAdres = DostYeriVarsayilan.HOST }
                        .padding(vertical = 4.dp))
            }
            Spacer(modifier = Modifier.height(24.dp))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
                    .background(if (geceModu) Color(0xFF1A1A1A) else Color(0xFFFFF3E0))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Biliyor muydunuz?", fontWeight = FontWeight.Bold, color = Pembe, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "DostYeri.Org sohbet sunucusuna DostyeriRC ile bağlanın!\n" +
                    "Radyomuz: DostFM - dinle.dostfm.org\n" +
                    "Reklam ve duyurularınız için: #Sohbet kanalına bekleriz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (geceModu) Color.White else Color.Black
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize().background(if (geceModu) Color.Black else Color.White)) {
        // Üst bar
        Row(
            modifier = Modifier.fillMaxWidth().background(if (geceModu) Color(0xFF10222E) else temaRengi)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DostYeri.Org", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (ping != null) "Ping: ${ping}.0 ms" else durum,
                    color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
            }
            Text("+", color = Color.White, fontSize = 28.sp,
                modifier = Modifier.clickable { kanalEkleAcik = true }.padding(horizontal = 14.dp, vertical = 6.dp))
            Box {
                Text("⋮", color = Color.White, fontSize = 26.sp,
                    modifier = Modifier.clickable { menuAcik = true }.padding(horizontal = 12.dp, vertical = 6.dp))
                DropdownMenu(expanded = menuAcik, onDismissRequest = { menuAcik = false }) {
                    DropdownMenuItem(text = { Text(if (radyoCaliyor) "Radyo Kapat" else "Radyo Aç") }, onClick = {
                        if (radyoCaliyor) radyoKapat() else radyoAc(); menuAcik = false
                    })
                    if (radyoCaliyor) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text("🔊 Radyo sesi", fontSize = 14.sp)
                            Slider(value = radyoSes, onValueChange = {
                                radyoSes = it
                                try { radyoPlayer?.setVolume(it, it) } catch (_: Exception) { }
                            }, modifier = Modifier.width(200.dp))
                        }
                    }
                    DropdownMenuItem(text = { Text("Kullanıcılar") }, onClick = {
                        kullanicilarAcik = !kullanicilarAcik; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Pencereler") }, onClick = {
                        pencerelerAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Tüm Bağlantıları Kes") }, onClick = {
                        client.baglantiyiKes(); girisEkrani = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Ayarlar") }, onClick = {
                        ayarKategori = "secim"; ayarlarAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Hakkında...") }, onClick = {
                        hakkindaAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Çıkış") }, onClick = {
                        menuAcik = false
                        radyoKapat()
                        client.cikisYap()
                        (context as? Activity)?.finishAffinity()
                    })
                }
            }
        }
        // Kanal sekmeleri; aktif pencere degisince (kaydirma, dokunma,
        // Pencereler listesi vb.) sekme sirasi aktif sekmeyi ortalayarak
        // gorunur alana kayar.
        val sekmeDurumu = rememberLazyListState()
        var sonKaydirilanSekme by remember { mutableStateOf<String?>(null) }
        // Sekme cubugu senkronu: ortadan kaydirirken ustteki sekme sirasi
        // (pembe gosterge dahil) alttaki ekranla ayni anda, orantili kayar.
        // Surukleme basinda aktif sekmenin konumu ve komsu sekmelere
        // mesafesi yakalanir; kayma degistikce cubuk o oranda kaydirilir.
        var sekmeBasX by remember { mutableStateOf<Float?>(null) }
        var sekmeMesafeIleri by remember { mutableFloatStateOf(0f) }
        var sekmeMesafeGeri by remember { mutableFloatStateOf(0f) }
        var kaydirmaIleGecis by remember { mutableStateOf(false) }
        LaunchedEffect(kayma, aktifPencere) {
            val basX = sekmeBasX
            val sira = pencereler.indexOf(aktifPencere)
            if (kayma != 0f && basX != null && sira >= 0 && mesajAlaniGenisligi > 0) {
                val mesafe = if (kayma < 0) sekmeMesafeIleri else sekmeMesafeGeri
                if (mesafe > 0f) {
                    val hedefX = basX + kayma / mesajAlaniGenisligi * mesafe
                    sekmeDurumu.scrollToItem(sira, -hedefX.toInt())
                }
            }
        }
        LaunchedEffect(aktifPencere, pencereler) {
            val sira = pencereler.indexOf(aktifPencere)
            if (kaydirmaIleGecis) {
                // Kaydirma ile geciste cubuk zaten ekranla birlikte kaydi;
                // sonradan tekrar kaydirip ziplatma.
                kaydirmaIleGecis = false
                sonKaydirilanSekme = aktifPencere
            } else if (sira >= 0 && sonKaydirilanSekme != aktifPencere) {
                sonKaydirilanSekme = aktifPencere
                val goruntuGenisligi = sekmeDurumu.layoutInfo.viewportSize.width
                val sekmeGenisligi = sekmeDurumu.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == sira }?.size ?: 0
                val ortaKayma = if (goruntuGenisligi > 0)
                    -((goruntuGenisligi - sekmeGenisligi) / 2) else 0
                sekmeDurumu.animateScrollToItem(sira, ortaKayma)
            }
        }
        LazyRow(state = sekmeDurumu, modifier = Modifier.fillMaxWidth().background(if (geceModu) Color(0xFF10222E) else temaRengi)) {
            items(pencereler, key = { it }) { pencere ->
                Column(
                    modifier = Modifier.combinedClickable(onClick = { aktifPencere = pencere }, onLongClick = { if (pencere != "Sunucu") { client.pencereKapat(pencere); aktifPencere = "Sunucu" } })
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Seth sekmesi: afilli egik altin yazi; vurgu/okunmamis
                    // renkleri oncelikli kalir.
                    val sethSekmesi = pencere.equals("Seth", ignoreCase = true)
                    // Ozel penceresi olan halfop (%) kullaniciya sekmede
                    // sari [SM] eki (herhangi bir kanalda % ise).
                    val smSekmesi = !pencere.startsWith("#") &&
                        !pencere.startsWith("&") && pencere != "Sunucu" &&
                        pencere.lowercase() in tumHalfopNickler
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pencere, fontWeight = FontWeight.Bold,
                        fontSize = if (sethSekmesi) 18.sp else 16.sp,
                        fontFamily = if (sethSekmesi) FontFamily.Cursive else null,
                        fontStyle = if (sethSekmesi) FontStyle.Italic else null,
                        color = when {
                                vurgulu.contains(pencere) -> Color(0xFF76FF03)
                                okunmamis.contains(pencere) -> Color(0xFFBCAAA4)
                                girisler.contains(pencere) -> Color(0xFFFFC107)
                                sethSekmesi -> Color(0xFFFFD778)
                                else -> Color.White
                            })
                    if (smSekmesi) {
                        Text("[SM]", fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFFFD54F))
                    }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(modifier = Modifier.width(48.dp).height(3.dp)
                        .background(if (pencere == aktifPencere) Pembe else Color.Transparent))
                }
            }
        }
        if (globalBanner != null) {
            val gecis2 = rememberInfiniteTransition(label = "kayanGlobal")
            val globalUzunluk = (globalBanner ?: "").length
            val kayma2 by gecis2.animateFloat(
                initialValue = 1200f, targetValue = -(globalUzunluk * 30f + 200f),
                animationSpec = infiniteRepeatable(
                    tween((globalUzunluk * 160).coerceIn(8000, 40000), easing = LinearEasing),
                    RepeatMode.Restart),
                label = "kaymaGlobal"
            )
            Box(modifier = Modifier.fillMaxWidth().height(30.dp)
                .background(Color(0xFF1A237E)),
                contentAlignment = Alignment.CenterStart) {
                Text("📢 " + renkliMetin(globalBanner ?: "").text,
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    maxLines = 1, softWrap = false,
                    modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true).offset { IntOffset(kayma2.toInt(), 0) })
            }
        }
        // Mesajlar + kullanıcılar
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds()
                .onSizeChanged { mesajAlaniGenisligi = it.width }
                .pointerInput(pencereler, aktifPencere) {
                    var toplamKayma = 0f
                    var sonZaman = 0L
                    var sonKonum = 0f
                    var hiz = 0f
                    fun yerineDon() {
                        val baslangic = kayma
                        kaymaAnimasyonu?.cancel()
                        kaymaAnimasyonu = scope.launch {
                            Animatable(baslangic).animateTo(0f, tween(250)) { kayma = value }
                            kayma = 0f
                        }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { baslangic ->
                            kaymaAnimasyonu?.cancel()
                            toplamKayma = kayma
                            sonZaman = 0L; hiz = 0f; sonKonum = baslangic.x
                            // Sekme cubugu senkronu icin aktif sekmenin
                            // konumunu ve komsulara mesafesini yakala.
                            val siraBas = pencereler.indexOf(aktifPencere)
                            val gorunenler = sekmeDurumu.layoutInfo.visibleItemsInfo
                            val aktifOge = gorunenler.firstOrNull { it.index == siraBas }
                            if (aktifOge != null) {
                                fun mesafe(komsuSira: Int): Float {
                                    val komsuOge = gorunenler.firstOrNull { it.index == komsuSira }
                                    return if (komsuOge != null)
                                        kotlin.math.abs(
                                            (komsuOge.offset + komsuOge.size / 2f) -
                                                (aktifOge.offset + aktifOge.size / 2f))
                                    else aktifOge.size.toFloat()
                                }
                                sekmeMesafeIleri = mesafe(siraBas + 1)
                                sekmeMesafeGeri = mesafe(siraBas - 1)
                                val mevcutMesafe =
                                    if (kayma < 0) sekmeMesafeIleri else sekmeMesafeGeri
                                sekmeBasX = aktifOge.offset.toFloat() -
                                    if (mesajAlaniGenisligi > 0)
                                        kayma / mesajAlaniGenisligi * mevcutMesafe else 0f
                            } else {
                                sekmeBasX = null
                            }
                        },
                        onDragEnd = {
                            val genislik = mesajAlaniGenisligi.toFloat()
                            val esik = if (genislik > 0) genislik * 0.3f else 100.dp.toPx()
                            val sira = pencereler.indexOf(aktifPencere)
                            val hedef = when {
                                sira >= 0 && sira < pencereler.lastIndex &&
                                    (kayma < -esik || (kayma < -40.dp.toPx() && hiz < -800f)) -> sira + 1
                                sira > 0 &&
                                    (kayma > esik || (kayma > 40.dp.toPx() && hiz > 800f)) -> sira - 1
                                else -> -1
                            }
                            if (hedef >= 0 && genislik > 0) {
                                val baslangic = kayma
                                val bitis = if (hedef > sira) -genislik else genislik
                                kaymaAnimasyonu?.cancel()
                                kaymaAnimasyonu = scope.launch {
                                    Animatable(baslangic).animateTo(bitis, tween(220)) { kayma = value }
                                    kaydirmaIleGecis = true
                                    aktifPencere = pencereler[hedef]
                                    kayma = 0f
                                }
                            } else {
                                yerineDon()
                            }
                            toplamKayma = 0f
                        },
                        onDragCancel = { yerineDon(); toplamKayma = 0f }
                    ) { degisim, surukle ->
                        toplamKayma += surukle
                        val simdi = degisim.uptimeMillis
                        if (sonZaman > 0 && simdi > sonZaman) {
                            hiz = (degisim.position.x - sonKonum) * 1000f / (simdi - sonZaman)
                        }
                        sonZaman = simdi; sonKonum = degisim.position.x
                        val sira = pencereler.indexOf(aktifPencere)
                        val komsuVar = if (toplamKayma < 0)
                            sira >= 0 && sira < pencereler.lastIndex else sira > 0
                        // Ilk/son pencerede o yone kaydirma direncli olur.
                        kayma = if (komsuVar) toplamKayma
                            else (toplamKayma * 0.3f).coerceIn(-120.dp.toPx(), 120.dp.toPx())
                        degisim.consume()
                    }
                }) {
                // Kenardan gorunen komsu pencere (icerigiyle birlikte).
                val siraSimdi = pencereler.indexOf(aktifPencere)
                val komsu = when {
                    kayma < -1f && siraSimdi >= 0 && siraSimdi < pencereler.lastIndex ->
                        pencereler[siraSimdi + 1]
                    kayma > 1f && siraSimdi > 0 -> pencereler[siraSimdi - 1]
                    else -> null
                }
                if (komsu != null && mesajAlaniGenisligi > 0) {
                    Box(modifier = Modifier.fillMaxSize()
                        .offset { IntOffset((kayma + if (kayma < 0) mesajAlaniGenisligi else -mesajAlaniGenisligi).toInt(), 0) }
                        .background(if (geceModu) Color(0xFF1A1A1A) else Color(0xFFF5F5F5))
                        .padding(horizontal = 8.dp)) {
                        Text(komsu, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                            color = if (geceModu) Color.White else Color.Black,
                            modifier = Modifier.align(Alignment.TopStart).padding(vertical = 4.dp))
                        Column(modifier = Modifier.align(Alignment.BottomStart)
                            .padding(bottom = 4.dp)) {
                            pencereMesajlari[komsu].orEmpty().takeLast(40).forEach { satir ->
                                Text(mesajMetni(satir, saatGoster, nick, gmNickleri(komsu), geceModu), fontSize = yaziBoyutu.sp,
                                    color = if (geceModu) Color(0xFFE0E0E0) else Color.Black,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            Box(modifier = Modifier.fillMaxSize()
                .offset { IntOffset(kayma.toInt(), 0) }
                .background(if (geceModu) Color.Black else Color.White)) {
            // Silik suslu Seth filigrani SADECE Seth ozel penceresinde;
            // kanallarda ve diger ozel pencerelerde asla gorunmez.
            if (aktifPencere.equals("Seth", ignoreCase = true)) {
                val filigranRengi = (if (geceModu) Color.White else temaRengi)
                    .copy(alpha = 0.10f)
                Column(modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("❧ ── ❦ ── ❧", fontSize = 16.sp, color = filigranRengi)
                    Text("Seth", fontSize = 72.sp, fontFamily = FontFamily.Cursive,
                        fontStyle = FontStyle.Italic, color = filigranRengi)
                    Text("❧ ── ❦ ── ❧", fontSize = 16.sp, color = filigranRengi)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                items(aktifMesajlar) { satir ->
                    Text(mesajMetni(satir, saatGoster, nick, aktifGmNickler, geceModu), fontSize = yaziBoyutu.sp, color = if (geceModu) Color(0xFFE0E0E0) else Color.Black,
                        modifier = Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { }, onLongClick = {
                                val panoya = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                panoya.setPrimaryClip(ClipData.newPlainText("DostyeriRC", renkliMetin(satir).text))
                                Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
                            })
                            .padding(vertical = 2.dp))
                }
            }
            }
            }
            if (kullaniciPaneliGorunur && aktifKullanicilar.isNotEmpty()) {
                Box(modifier = Modifier.width(22.dp).fillMaxHeight()
                    .background(if (geceModu) Color(0xFF333333) else Color(0xFFDDDDDD))
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = { prefs.edit().putInt("kullaniciGenislik", kullaniciGenislik).apply() }
                        ) { _, surukle ->
                            kullaniciGenislik = (kullaniciGenislik - (surukle / density).toInt())
                                .coerceIn(80, 260)
                        }
                    },
                    contentAlignment = Alignment.Center) {
                    Text("⋮", fontSize = 22.sp, color = Color.Gray)
                }
                LazyColumn(
                    modifier = Modifier.width(kullaniciGenislik.dp).fillMaxHeight()
                        .background(if (geceModu) Color(0xFF1A1A1A) else Color(0xFFF5F5F5)).padding(6.dp)
                ) {
                    items(aktifKullanicilar) { uye ->
                        // Seth: kirmizi, egik/cursive, kalin (prefix korunur)
                        val sethUye = uye.trimStart('~', '&', '@', '%', '+')
                            .equals("Seth", ignoreCase = true)
                        // Halfop (%) kullanicilara sari [SM] etiketi
                        val uyeMetni = buildAnnotatedString {
                            append(uye)
                            if (uye.startsWith("%")) {
                                withStyle(SpanStyle(
                                    color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFD4A017),
                                    fontWeight = FontWeight.Bold)) { append("[SM]") }
                            }
                        }
                        Text(uyeMetni, fontSize = if (sethUye) 18.sp else 16.sp,
                            fontFamily = if (sethUye) FontFamily.Cursive else null,
                            fontStyle = if (sethUye) FontStyle.Italic else null,
                            fontWeight = if (sethUye ||
                                uye.startsWith("~") || uye.startsWith("&") || uye.startsWith("@"))
                                FontWeight.ExtraBold else FontWeight.Normal,
                            color = when {
                                sethUye -> if (geceModu) Color(0xFFFF8A80) else Color(0xFFB71C1C)
                                uye.startsWith("~") || uye.startsWith("&") || uye.startsWith("@") -> if (geceModu) Color(0xFFFF8A80) else Color(0xFF8B3A3A)
                                uye.startsWith("%") -> if (geceModu) Color(0xFF90CAF9) else Color(0xFF2F4F6F)
                                uye.startsWith("+") -> if (geceModu) Color(0xFFA5D6A7) else Color(0xFF4E7A51)
                                else -> if (geceModu) Color.White else Color.Black
                            },
                            modifier = Modifier.fillMaxWidth()
                                .clickable { seciliKullanici = uye }
                                .padding(vertical = 8.dp, horizontal = 4.dp))
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 0.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("A", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                color = if (geceModu) Color.White else Color.DarkGray,
                modifier = Modifier.clickable { paletAcik = true }.padding(6.dp))
            Text("😊", fontSize = 22.sp,
                modifier = Modifier.clickable { emojiAcik = true }.padding(6.dp))
            Text("⚡", fontSize = 22.sp,
                modifier = Modifier.clickable { hazirAcik = true }.padding(6.dp))
        }
        if (emojiAcik) {
            AlertDialog(onDismissRequest = { emojiAcik = false },
                title = { Text("İfadeler") },
                text = {
                    LazyColumn {
                        val emojiler = listOf("😀","😁","😂","😊","😍","😎","😢","😡","👍","👎","👏","🙏","❤️","💔","🔥","🎉","🌹","☕","🇹🇷","⭐","😴","🤔","😜","🥰","💯","🎵","⚽","🌙","☀️","🍀")
                        items(emojiler.chunked(6)) { sira ->
                            Row {
                                sira.forEach { e ->
                                    Text(e, fontSize = 28.sp, modifier = Modifier.clickable {
                                        val yeni = yazilanMesaj.text + e
                                        yazilanMesaj = TextFieldValue(yeni, TextRange(yeni.length))
                                        emojiAcik = false
                                    }.padding(6.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { emojiAcik = false }) { Text("KAPAT") } })
        }
        if (hazirAcik) {
            AlertDialog(onDismissRequest = { hazirAcik = false },
                title = { Text("⚡ Hazır Mesajlar") },
                text = {
                    LazyColumn {
                        val hazirlar = listOf(
                            "Günaydın herkese, güzel bir gün olsun!",
                            "İyi akşamlar herkese!",
                            "İyi geceler, keyifli sohbetler!",
                            "Hoş geldin, sefalar getirdin :)",
                            "Merhabalar, aranıza yeni katıldım :)",
                            "Herkese kucak dolusu selamlar!",
                            "Nasılsınız, keyifler nasıl?",
                            "Ellerine sağlık, çok güzel olmuş!",
                            "Teşekkür ederim :)")
                        items(hazirlar) { h ->
                            Text(h, fontSize = 16.sp, modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    client.mesajVeyaKomutGonder(aktifPencere, h)
                                    hazirAcik = false
                                }.padding(vertical = 10.dp))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { hazirAcik = false }) { Text("KAPAT") } })
        }
        // Mesaj girişi
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔍", fontSize = 22.sp,
                modifier = Modifier.clickable {
                    val uyeler = kanalKullanicilari[aktifPencere].orEmpty()
                        .map { it.trimStart('~', '&', '@', '%', '+') }
                        .sortedBy { it.lowercase() }
                    val sonKelime = yazilanMesaj.text.trimEnd().substringAfterLast(' ')
                    val onEk = if (tabOnEk.isNotBlank() &&
                        uyeler.any { it.equals(sonKelime.removeSuffix(":"), true) }) tabOnEk
                        else sonKelime
                    val eslesen = uyeler.filter { it.startsWith(onEk, true) }
                    if (eslesen.isNotEmpty()) {
                        val secilen = eslesen[tabSira % eslesen.size]
                        tabOnEk = onEk
                        tabSira++
                        val onceki = yazilanMesaj.text.trimEnd().removeSuffix(sonKelime)
                        val yeniMetin = onceki + secilen + if (onceki.isBlank()) ": " else " "
                        yazilanMesaj = TextFieldValue(yeniMetin, TextRange(yeniMetin.length))
                    }
                }.padding(horizontal = 6.dp, vertical = 8.dp))
            Box(modifier = Modifier.weight(1f).height(42.dp)
                .background(if (geceModu) Color(0xFF222222) else Color.White,
                    androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart) {
                if (yazilanMesaj.text.isEmpty()) {
                    Text("Bir mesaj girin", fontSize = 15.sp,
                        color = if (geceModu) Color(0xFFB0B0B0) else Color.Gray)
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = yazilanMesaj,
                    onValueChange = { yazilanMesaj = it; tabSira = 0 },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 15.sp,
                        color = if (geceModu) Color.White else Color.Black),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(
                        if (geceModu) Color.White else Color.Black),
                    modifier = Modifier.fillMaxWidth())
            }
            Text("🎨", fontSize = 24.sp,
                modifier = Modifier.clickable { paletAcik = true }
                    .padding(horizontal = 8.dp, vertical = 8.dp))
            Text("➤", fontSize = 26.sp, color = Color.Gray,
                modifier = Modifier.clickable {
                    val on = seciliOnRenk
                    val arka = seciliArkaRenk
                    val renkKodu = when {
                        on != null && arka != null ->
                            "\u0003" + on.toString().padStart(2, '0') + "," +
                                arka.toString().padStart(2, '0')
                        on != null -> "\u0003" + on.toString().padStart(2, '0')
                        arka != null -> "\u000301," + arka.toString().padStart(2, '0')
                        else -> ""
                    }
                    client.mesajVeyaKomutGonder(aktifPencere, renkKodu + yazilanMesaj.text)
                    yazilanMesaj = TextFieldValue("")
                }.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
}
