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
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.ircstemci.irc.DostYeriVarsayilan
import com.example.ircstemci.irc.GulenYuzler
import com.example.ircstemci.irc.IrcClient
import com.example.ircstemci.irc.LogBilgisi

private val Mavi = Color(0xFF1479A8)

// Ag cevabi sinirli okunur: bozuk/kotu niyetli cevap bellegi
// dolduramaz. Guncelleme kontrolu ve radyo listesi bunu kullanir.
private fun sinirliOku(girdi: java.io.InputStream, enCokBayt: Int): String {
    val tampon = java.io.ByteArrayOutputStream()
    val parca = ByteArray(4096)
    while (tampon.size() < enCokBayt) {
        val okunan = girdi.read(parca, 0,
            minOf(parca.size, enCokBayt - tampon.size()))
        if (okunan <= 0) break
        tampon.write(parca, 0, okunan)
    }
    return String(tampon.toByteArray(), Charsets.UTF_8)
}
private object RadyoTutucu {
    var player: MediaPlayer? = null
    var caliyor = false
    var yukleniyor = false
    var nesil = 0
    // Kullanici radyoyu acik istiyorsa yayin kopsa bile kendiliginden
    // yeniden baglanilir; Radyo Kapat/gece modu/cikis bunu kapatir.
    var isteniyor = false
    var deneme = 0
    var baslamaZamani = 0L
    var tamponBaslama = 0L
}
private val Pembe = Color(0xFFE91E63)
// Ayar yazilari da yazi boyutu ayarini takip etsin diye (varsayilan 13).
private val YerelYaziBoyutu = androidx.compose.runtime.compositionLocalOf { 13 }

class MainActivity : ComponentActivity() {
    companion object {
        // Bildirime dokununca acilacak pencere (kanal/ozel nick).
        // onCreate (uygulama kapaliydi) ve onNewIntent (uygulama
        // acikti, singleTask) buraya yazar; arayuz dinleyip o
        // pencereyi aktif yapar.
        val acilacakPencere =
            kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        const val EK_PENCERE = "acilacakPencere"
        // Mesaj girisi odakliyken ses tuslari gonderilen mesaj
        // gecmisinde gezinir (Ali, 2026-12-20): ses ac (yon +1) bir
        // eski mesaj, ses kis (yon -1) bir yeni mesaj. Arayuz
        // isleyiciyi buraya yazar; true donerse tus yutulur, ses
        // degismez. Giris odakli degilse ya da gecmis bossa false
        // doner ve tuslar normal ses isini yapar.
        var mesajGecmisiTusu: ((Int) -> Boolean)? = null
    }

    // Gecmis gezinmesinde yutulan ses tusunun birakilmasi da
    // yutulsun diye son yutulan tus saklanir.
    private var gecmisTusuYutuldu = 0

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        val yon = when (keyCode) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP -> 1
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> -1
            else -> 0
        }
        // Tus basili tutulunca gelen tekrar olaylari gecmisi
        // hizla taramasin; ilk basma gezinir, tekrarlar yutulur.
        if (yon != 0 && event != null && event.repeatCount > 0 &&
            gecmisTusuYutuldu == keyCode) return true
        if (yon != 0 && mesajGecmisiTusu?.invoke(yon) == true) {
            gecmisTusuYutuldu = keyCode
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode != 0 && keyCode == gecmisTusuYutuldu) {
            gecmisTusuYutuldu = 0
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun bildirimPenceresiniAl(intent: Intent?) {
        intent?.getStringExtra(EK_PENCERE)?.takeIf { it.isNotBlank() }
            ?.let { acilacakPencere.value = it }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bildirimPenceresiniAl(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bildirimPenceresiniAl(intent)
        // Alt gezinti cubugu siyah (Ali, 2026-12-20: eski
        // uygulamadaki gibi alt taraf siyah).
        enableEdgeToEdge(
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(
                android.graphics.Color.BLACK))
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    IrcTamEkran(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

// Ping/baglanti durumu yazisi: akislar sadece bu kucuk
// bilesende toplanir; ping her degistiginde tum sohbet ekrani
// degil, sadece bu satir yeniden cizilir.
@Composable
private fun BaglantiDurumYazisi(client: IrcClient, geceModu: Boolean,
                                pingli: Boolean) {
    val durum by client.baglantiDurumu.collectAsStateWithLifecycle()
    val ping by client.pingMs.collectAsStateWithLifecycle()
    if (pingli) {
        Text(if (ping != null) "Ping: ${ping}.0 ms" else durum,
            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
    } else {
        Text(durum, style = MaterialTheme.typography.bodyMedium,
            color = if (geceModu) Color(0xFFB0B0B0) else Color.Gray)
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

// Emoji yaziyla ayni boyutta cizilirse yazidan buyuk durur;
// mesajlarda emoji, yazi boyutunun %85'i kadar gosterilir
// (Ali, 2026-12-19). em birimi, satirin yazi boyutu ayarina
// gore kendiliginden olceklenir.
private fun emojiKoduMu(kod: Int): Boolean =
    kod >= 0x1F000 || kod in 0x2600..0x27BF || kod in 0x2B00..0x2BFF ||
        kod == 0x203C || kod == 0x2049 || kod == 0x3030 ||
        kod == 0x303D || kod == 0x3297 || kod == 0x3299

private fun AnnotatedString.Builder.kucukEmojiliEkle(
    metin: String, stil: SpanStyle
) {
    var i = 0
    while (i < metin.length) {
        if (emojiKoduMu(Character.codePointAt(metin, i))) {
            var j = i
            while (j < metin.length) {
                val kod = Character.codePointAt(metin, j)
                // Ten rengi, bayrak, secim isareti ve ZWJ ile
                // birlesen emojiler tek parca kucultulur.
                if (emojiKoduMu(kod) || kod == 0xFE0F ||
                    kod == 0x20E3 || kod == 0x200D) {
                    j += Character.charCount(kod)
                } else break
            }
            withStyle(stil.copy(fontSize = 0.85.em)) {
                append(metin.substring(i, j))
            }
            i = j
        } else {
            var j = i
            while (j < metin.length &&
                !emojiKoduMu(Character.codePointAt(metin, j))) {
                j += Character.charCount(
                    Character.codePointAt(metin, j))
            }
            withStyle(stil) { append(metin.substring(i, j)) }
            i = j
        }
    }
}

// mIRC renk/kalın kodlarını gerçek renklere çevirir.
fun renkliMetin(ham: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    var on: Color? = null
    var arka: Color? = null
    var kalin = false
    var italik = false
    var altiCizili = false
    var ustuCizili = false
    fun stil() = SpanStyle(
        color = on ?: Color.Unspecified,
        background = arka ?: Color.Unspecified,
        fontWeight = if (kalin) FontWeight.Bold else null,
        fontStyle = if (italik) FontStyle.Italic else null,
        textDecoration = TextDecoration.combine(listOfNotNull(
            if (altiCizili) TextDecoration.Underline else null,
            if (ustuCizili) TextDecoration.LineThrough else null
        )).takeIf { altiCizili || ustuCizili }
    )
    while (i < ham.length) {
        when (ham[i]) {
            '\u0003' -> {
                i++
                var sayi = ""
                while (i < ham.length && sayi.length < 2 && ham[i].isDigit()) { sayi += ham[i]; i++ }
                if (sayi.isEmpty() && i < ham.length && ham[i] == ',' &&
                    i + 1 < ham.length && ham[i + 1].isDigit()) {
                    // Sadece zemin: \u0003,11 (rakamlar metne karismasin)
                    i++
                    var arkaSayi = ""
                    while (i < ham.length && arkaSayi.length < 2 && ham[i].isDigit()) { arkaSayi += ham[i]; i++ }
                    arka = mircRengi(arkaSayi.toInt())
                } else if (sayi.isEmpty()) { on = null; arka = null }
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
            '\u0004' -> {
                // Hex renk kodu: \u0004RRGGBB veya \u0004RRGGBB,RRGGBB.
                // Islenmezse hex rakamlari metinde sayi gibi gorunur.
                i++
                fun hexRenk(): Color? {
                    if (i + 6 > ham.length) return null
                    val hex = ham.substring(i, i + 6)
                    if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
                    i += 6
                    return Color(0xFF000000 or hex.toLong(16))
                }
                val onHex = hexRenk()
                if (onHex == null && i < ham.length && ham[i] == ',') {
                    // Sadece zemin: \u0004,RRGGBB
                    val virgul = i
                    i++
                    val arkaHex = hexRenk()
                    if (arkaHex != null) arka = arkaHex
                    else { i = virgul; on = null; arka = null }
                } else if (onHex == null) { on = null; arka = null }
                else {
                    on = onHex
                    if (i < ham.length && ham[i] == ',') {
                        val virgul = i
                        i++
                        val arkaHex = hexRenk()
                        if (arkaHex != null) arka = arkaHex else i = virgul
                    }
                }
            }
            '\u0002' -> { kalin = !kalin; i++ }
            '\u001D' -> { italik = !italik; i++ }
            '\u001F' -> { altiCizili = !altiCizili; i++ }
            '\u001E' -> { ustuCizili = !ustuCizili; i++ }
            '\u000F' -> { on = null; arka = null; kalin = false; italik = false; altiCizili = false; ustuCizili = false; i++ }
            '\u0016', '\u0011' -> i++
            else -> {
                var j = i
                while (j < ham.length && ham[j] !in "\u0003\u0004\u0002\u001D\u001F\u000F\u0016\u0011\u001E") j++
                // :d :( ;) gibi isaretler sadece ekranda emoji olur;
                // saklanan satir/log isaret haliyle kalir. Emoji
                // yazidan biraz kucuk cizilir.
                kucukEmojiliEkle(
                    GulenYuzler.emojiyeCevir(ham.substring(i, j)), stil())
                i = j
            }
        }
    }
}

// LazyColumn ogelerine kararli anahtar: icerik + ayni icerigin
// kacinci tekrari. Mesajlarin benzersiz kimligi yok; icerik
// anahtari, 400 sinirinda en eski satir dusunce kalan satirlarin
// kaydirma/ayristirma onbellegini korur (anahtarsizken tum gorunen
// satirlar kayip yeniden isleniyordu). Yinelenen ayni satirlar
// tekrar sayisiyla ayrilir, anahtar cakismasi olmaz.
private fun <T> anahtarliListe(liste: List<T>): List<Pair<String, T>> {
    val sayac = HashMap<String, Int>()
    return liste.map { oge ->
        val temel = oge.toString()
        val sira = sayac.getOrPut(temel) { 0 }
        sayac[temel] = sira + 1
        "$sira\u0000$temel" to oge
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
// djNickler: #Radyo kanalinda op (@ ve ustu) olanlar; kulaklik 🎧
// eki mesajlarda sadece #Radyo kanalinda ve ozel mesajlarda cikar,
// diger kanallarin (#Sohbet dahil) mesajlarinda cikmaz. Kullanici
// listesinde ise her kanalda cikar.
// tacNickler: bakilan kanalda ~ (kanal sahibi/kurucu) olanlar; 👑
// sadece o kanalin mesajlarinda cikar, baska kanalda/ozelde cikmaz.
// VIP/Gold ⭐ yildizi mesajlarda cikmaz; sadece kanal kullanici
// listesinde gorunur (Ali, 2026-12-19).
// kalkanNickler: ozel penceresinde 🛡️ kalkan alanlar (G-Bot;
// Ali, 2026-12-19). Kalkan ozelde 🎧/[SM] yerine tek isaret
// olarak cikar; kanal mesajlarinda bu kume bos gonderilir.
private var mentionDeseniOnbellegi: Pair<String, Regex>? = null

private fun mentionDeseni(nick: String): Regex {
    val mevcut = mentionDeseniOnbellegi
    if (mevcut != null && mevcut.first == nick) return mevcut.second
    val desen = Regex("(?i)(?<![\\p{L}\\p{N}_\\-\\[\\]\\\\`^{|}])" +
        Regex.escape(nick) + "(?![\\p{L}\\p{N}_\\-\\[\\]\\\\`^{|}])")
    mentionDeseniOnbellegi = nick to desen
    return desen
}

fun mesajMetni(satir: String, saatGoster: Boolean, kendiNick: String = "",
               gmNickler: Set<String> = emptySet(), geceModu: Boolean = false,
               djNickler: Set<String> = emptySet(),
               tacNickler: Set<String> = emptySet(),
               kalkanNickler: Set<String> = emptySet()): AnnotatedString {
    val saatSonu = if (satir.startsWith("[") && satir.length > 7) 7 else 0
    val govde = satir.substring(saatSonu).trimStart()
    // Vurgu sadece nick kelime olarak gecince (baska kelimenin parcasiysa degil).
    // Kendi mesajimiz (buyuk/kucuk harf farkli olsa da) ve ** sistem
    // satirlari ("** X, #kanal kanalinda takma adinizi soyledi" dahil)
    // vurgulanmaz; o uyari satiri asagida normal sistem rengiyle cizilir.
    // Once ucuz kontroller: satirda nick hic gecmiyorsa (ve renk
    // kodu gibi kontrol karakteri de yoksa, yani nick kodlarin
    // arasinda gizlenmis olamaz) regex kurup satiri ikinci kez
    // ayristirmaya gerek yok. Regex nick basina onbellekte.
    val vurgula = kendiNick.isNotBlank() &&
        !govde.startsWith("($kendiNick)", ignoreCase = true) &&
        !govde.startsWith("* $kendiNick ", ignoreCase = true) &&
        !govde.startsWith("**") &&
        (govde.contains(kendiNick, ignoreCase = true) ||
            govde.any { it.code < 32 }) &&
        mentionDeseni(kendiNick)
            .containsMatchIn(renkliMetin(govde).text)
    // Once satir her zamanki gibi cizilir: saat, (nick) rengi,
    // [SM]/🎧/🛡️ eki ve mesajin kendi mIRC renkleri (renkliMetin
    // kodlari isler, rakamlar metne karismaz). Mention ise sonra
    // bunun ustune sadece sari zemin bindirilir.
    val normal = buildAnnotatedString {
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
                val kalkanli = nick.lowercase() in kalkanNickler
                if (kalkanli) {
                    withStyle(SpanStyle(fontSize = 0.85.em)) {
                        append("🛡️ ")
                    }
                }
                if (!kalkanli && nick.lowercase() in tacNickler) {
                    withStyle(SpanStyle(fontSize = 0.85.em)) {
                        append("👑 ")
                    }
                }
                if (!kalkanli && nick.lowercase() in gmNickler) {
                    withStyle(SpanStyle(
                        color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFD4A017),
                        fontWeight = FontWeight.Bold)) { append("[SM] ") }
                }
                if (!kalkanli && nick.lowercase() in djNickler) {
                    withStyle(SpanStyle(
                        color = if (geceModu) Color(0xFFF48FB1) else Color(0xFF8E24AA),
                        fontWeight = FontWeight.Bold,
                        fontSize = 0.85.em)) { append("🎧 ") }
                }
                append(renkliMetin(govde.substring(govde.indexOf(") ") + 2)))
            }
            govde.startsWith("-") && govde.contains("- ") -> {
                val gonderen = govde.substring(1, govde.indexOf("- "))
                withStyle(SpanStyle(color = Color(0xFFB03030), fontWeight = FontWeight.Bold)) { append("-$gonderen- ") }
                if (gonderen.lowercase() in kalkanNickler) {
                    withStyle(SpanStyle(fontSize = 0.85.em)) {
                        append("🛡️ ")
                    }
                }
                append(renkliMetin(govde.substring(govde.indexOf("- ") + 2)))
            }
            else -> append(renkliMetin(govde))
        }
    }
    if (!vurgula || normal.length == 0) return normal
    // Mention vurgusu: acik sari zemin (gece modunda da ayni; koyu
    // yazi ustunde okunakli) tum satira bindirilir. Mesajin kendi
    // yazi rengi varsa o gorunur; sadece sari zeminde kaybolacak
    // acik renkler (beyaz/sari/acik yesil/camgobegi vb.) ayni
    // tonun koyusuna cevrilir. Mesajin kendi zemin rengi vurgu
    // zeminine birakilir, renksiz kisimlar koyu kirmizi kalin olur.
    val zemin = Color(0xFFFFF59D)
    val varsayilanYazi = Color(0xFFB71C1C)
    fun okunakli(renk: Color): Color {
        if (renk == Color.Unspecified) return renk
        if (renk == Color.Transparent) return varsayilanYazi
        val parlaklik = 0.2126f * renk.red + 0.7152f * renk.green + 0.0722f * renk.blue
        if (parlaklik <= 0.45f) return renk
        val oran = 0.42f / parlaklik
        return Color(renk.red * oran, renk.green * oran, renk.blue * oran, renk.alpha)
    }
    val stiller = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    stiller += AnnotatedString.Range(
        SpanStyle(color = varsayilanYazi, fontWeight = FontWeight.Bold),
        0, normal.length)
    normal.spanStyles.forEach { aralik ->
        stiller += AnnotatedString.Range(
            aralik.item.copy(
                color = okunakli(aralik.item.color),
                background = Color.Unspecified),
            aralik.start, aralik.end)
    }
    stiller += AnnotatedString.Range(
        SpanStyle(background = zemin), 0, normal.length)
    return AnnotatedString(normal.text, stiller, normal.paragraphStyles)
}

@Composable
fun AyarBaslik(metin: String) {
    Text(metin, color = Pembe, fontWeight = FontWeight.Bold,
        fontSize = (YerelYaziBoyutu.current + 4).sp,
        modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
}

// Cok satirli gizli alanlarda satir sonlari korunur, geri kalan
// her karakter nokta olur; boylece komutlar gizliyken de satir
// yapisi bozulmaz.
private object CokSatirliSifreDonusumu : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val gizli = buildString(text.length) {
            text.text.forEach { append(if (it == '\n') '\n' else '•') }
        }
        return TransformedText(AnnotatedString(gizli), OffsetMapping.Identity)
    }
}

@Composable
fun AyarAlan(etiket: String, deger: String, gece: Boolean = false,
             sifre: Boolean = false, cokSatirli: Boolean = false,
             degisti: (String) -> Unit) {
    // Sifre alanlari varsayilan maskeli; goz simgesiyle gecici
    // gosterilebilir. Ozel komutlar gibi cok satirli alanlar tek
    // satira sikistirilmaz.
    var sifreGorunur by remember { mutableStateOf(false) }
    OutlinedTextField(value = deger, onValueChange = degisti,
        textStyle = androidx.compose.ui.text.TextStyle(
            fontSize = (YerelYaziBoyutu.current + 3).sp),
        label = { Text(etiket, fontSize = (YerelYaziBoyutu.current + 3).sp,
            color = if (gece) Color(0xFFB0B0B0) else Color.Gray) },
        singleLine = !cokSatirli,
        minLines = if (cokSatirli) 4 else 1,
        maxLines = if (cokSatirli) 8 else 1,
        visualTransformation = if (sifre && !sifreGorunur) {
            if (cokSatirli) CokSatirliSifreDonusumu
            else PasswordVisualTransformation()
        } else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            // Cok satirli gizli alanda Enter satir sonu ekleyebilsin
            // diye klavye tipi metin kalir; gizleme gorsel donusumle olur.
            keyboardType = if (sifre && !cokSatirli)
                KeyboardType.Password else KeyboardType.Text),
        trailingIcon = if (sifre) {
            {
                Text(if (sifreGorunur) "🙈" else "👁",
                    fontSize = (YerelYaziBoyutu.current + 5).sp,
                    modifier = Modifier.clickable { sifreGorunur = !sifreGorunur }
                        .padding(horizontal = 12.dp, vertical = 8.dp))
            }
        } else null,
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
        Text(etiket, modifier = Modifier.weight(1f),
            fontSize = (YerelYaziBoyutu.current + 4).sp,
            color = if (gece) Color.White else Color.Black)
        Switch(checked = deger, onCheckedChange = degisti)
    }
}

// Diyalog icindeki metin alanlari gece modunda da okunakli olsun.
@Composable
fun diyalogAlanRenkleri(gece: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = if (gece) Color.White else Color.Black,
    unfocusedTextColor = if (gece) Color.White else Color.Black,
    cursorColor = if (gece) Color.White else Color.Black,
    focusedContainerColor = if (gece) Color(0xFF222222) else Color.White,
    unfocusedContainerColor = if (gece) Color(0xFF222222) else Color.White,
    focusedPlaceholderColor = Color.Gray,
    unfocusedPlaceholderColor = Color.Gray,
    focusedLabelColor = if (gece) Color(0xFFB0B0B0) else Color.Gray,
    unfocusedLabelColor = if (gece) Color(0xFFB0B0B0) else Color.Gray)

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
            val acilacak = ComponentName(context,
                if (notYeri) "com.example.ircstemci.GeceSimgesi"
                else "com.example.ircstemci.GunduzSimgesi")
            val kapatilacak = ComponentName(context,
                if (notYeri) "com.example.ircstemci.GunduzSimgesi"
                else "com.example.ircstemci.GeceSimgesi")
            // Zaten istenen simgedeyse hic dokunma: gereksiz alias
            // degisimi bazi telefonlarda uygulamayi kapatiyordu
            // (kilit acikken simge zaten NotYeri idi, sorun
            // sifresizken cikiyordu).
            val acikDurum = pm.getComponentEnabledSetting(acilacak)
            val kapaliDurum = pm.getComponentEnabledSetting(kapatilacak)
            if (acikDurum == PackageManager.COMPONENT_ENABLED_STATE_ENABLED &&
                kapaliDurum == PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                return
            // Once yeni simge acilir, sonra eski kapatilir: gecis
            // yarida kesilse bile en az bir simge kalir, uygulama
            // baslaticidan kaybolmaz.
            if (acikDurum != PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                pm.setComponentEnabledSetting(acilacak,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP)
            if (kapaliDurum != PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                pm.setComponentEnabledSetting(kapatilacak,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP)
        } catch (_: Exception) { }
    }

    val baglantiIstegi by client.baglantiIstegi.collectAsState()
    // Ping/durum burada toplanmaz: her ping degisimi tum ekrani
    // yeniden cizdiriyordu. Ikisi de kucuk BaglantiDurumYazisi
    // bileseninde toplanir, sadece o yazi yenilenir.
    val pencereler by client.pencereler.collectAsState()
    val pencereMesajlari by client.pencereMesajlari.collectAsStateWithLifecycle()
    val kanalKullanicilari by client.kanalKullanicilari.collectAsStateWithLifecycle()
    val ekSirasi by client.ekSirasi.collectAsStateWithLifecycle()
    val vipNickler by client.vipNickler.collectAsStateWithLifecycle()
    val okunmamis by client.okunmamis.collectAsStateWithLifecycle()
    val vurgulu by client.vurgulu.collectAsStateWithLifecycle()
    val girisler by client.girisler.collectAsStateWithLifecycle()
    // Mention vurgusu ayar nickine degil gecerli nicke bakar.
    val gecerliNick by client.gecerliNickAkisi.collectAsState()

    var girisEkrani by remember { mutableStateOf(!client.bagliMi) }
    val prefs = remember { context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE) }
    var nick by remember { mutableStateOf(prefs.getString("nick", DostYeriVarsayilan.VARSAYILAN_NICK)!!) }
    var sunucuAdres by remember { mutableStateOf(prefs.getString("adres", DostYeriVarsayilan.HOST)!!) }
    var sunucuPort by remember { mutableStateOf(prefs.getString("port", "6667")!!) }
    var sunucuSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("sunucuSifre", "")!!)) }
    var nickServSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("nickServSifre", "")!!)) }
    var operNick by remember { mutableStateOf(prefs.getString("operNick", "")!!) }
    var operSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("operSifre", "")!!)) }
    var radyoCaliyor by remember { mutableStateOf(RadyoTutucu.caliyor) }
    var radyoYukleniyor by remember { mutableStateOf(RadyoTutucu.yukleniyor) }
    var radyoPlayer by remember { mutableStateOf<MediaPlayer?>(RadyoTutucu.player) }
    var radyoSes by remember {
        mutableStateOf(prefs.getFloat("radyoSes", 0.7f).coerceIn(0f, 1f))
    }
    // Ozel komutlar sifreli saklanir (icinde IDENTIFY/OPER olabilir);
    // eski duz metin kayit ilk kayitta sifreliye cevrilir.
    var ozelKomutlar by remember { mutableStateOf(Guvenlik.coz(prefs.getString("komutlar", "")!!)) }
    var otoKanallar by remember { mutableStateOf(prefs.getString("kanallar", "#Sohbet")!!) }
    var sslKullan by remember { mutableStateOf(prefs.getBoolean("ssl", false)) }
    var titresim by remember { mutableStateOf(prefs.getBoolean("titresim", true)) }
    var bildirimlerAcik by remember { mutableStateOf(prefs.getBoolean("bildirimler", true)) }
    var girisCikisGoster by remember { mutableStateOf(prefs.getBoolean("girisCikisGoster", true)) }
    var aktifPencere by remember { mutableStateOf("Sunucu") }
    // Aktif pencere kapanirsa komsusuna gecmek icin onceki sira
    // saklanir (Ali, 2026-12-19: en sagdan kapatinca Sunucu'ya
    // donmesin, yanindaki pencereye gitsin).
    var oncekiPencereler by remember { mutableStateOf(pencereler) }
    var yazilanMesaj by remember { mutableStateOf(TextFieldValue("")) }
    // Mesaj kutusu tek satir kalir ama uzun metinde yatay kayar.
    // Tek basina singleLine BasicTextField, klavyede bosluk tusuna
    // basili tutup imleci kaydirirken de ekrandan imlec tutamacini
    // suruklerken de metni imlecin arkasindan kaydirmiyordu; imlec
    // kutunun gorunen kenarina gelince basa/sona ulasilamiyordu
    // (Ali, 2026-12-25). Bu yuzden kaydirma disaridan yapilir ve
    // imlec her zaman gorunen alanda tutulur (asagidaki etki).
    val mesajKaydirmaDurumu = rememberScrollState()
    var mesajKutusuGenislikPx by remember { mutableIntStateOf(0) }
    var aktifImlecX by remember { mutableFloatStateOf(0f) }
    var oncekiSecim by remember { mutableStateOf(TextRange(0)) }
    // Imlec tutamaci suruklenirken parmagin kutu icindeki yeri.
    // Parmak kenarda bekleyince secim degismedigi icin yukaridaki
    // etki calismaz ve basa/sona ulasilamaz; bu yuzden kenarda
    // bekleyen suruklemede imlec adim adim ilerletilir, yazi da
    // imlecle birlikte kayar (Ali, 2026-12-27). Surukleme
    // sirasinda buyutec balonu imlecin yerini gosterir.
    var imlecParmakBasili by remember { mutableStateOf(false) }
    var imlecParmakX by remember { mutableFloatStateOf(0f) }
    var imlecParmakBaslangicX by remember { mutableFloatStateOf(0f) }
    var imlecParmakBaslangicZamani by remember { mutableStateOf(0L) }
    // Tutamac suruklemesi ayri pencerede (popup) oldugu icin
    // parmak izleme onu gormez; tutamacla secim degisimi
    // onValueChange'den anlasilir. Kenar kaydirma ve balon bu
    // sinyalle de calisir (Ali, 2026-12-28: yazi kaymiyor,
    // balon kesiliyor).
    var sonSecimYonu by remember { mutableIntStateOf(0) }
    var balonSonZaman by remember { mutableStateOf(0L) }
    var balonAcik by remember { mutableStateOf(false) }
    LaunchedEffect(balonSonZaman) {
        if (balonSonZaman == 0L) return@LaunchedEffect
        balonAcik = true
        delay(600)
        balonAcik = false
    }
    var seciliKullanici by remember { mutableStateOf<String?>(null) }
    // Kick/ban onayi bekleyen hareket: (hareket, hedef kullanici)
    var onayHareket by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Davet edilecek kullanici: kanal secimi diyalogu acilir.
    var davetHedefi by remember { mutableStateOf<String?>(null) }
    // Bildirilecek kullanici ve sebebi (Play bildirme sarti).
    var bildirHedefi by remember { mutableStateOf<String?>(null) }
    var bildirSebebi by remember { mutableStateOf("") }
    var menuAcik by remember { mutableStateOf(false) }
    var kullanicilarAcik by remember { mutableStateOf(prefs.getBoolean("kullanicilarAcik", false)) }
    var kullaniciGenislik by remember { mutableStateOf(prefs.getInt("kullaniciGenislik", 170)) }
    // Klavye acilinca kullanici listesi gecici gizlenir, kapaninca eski
    // genisligiyle geri gelir. kullanicilarAcik tercihi degismez; kullanici
    // listeyi menuden kapattiysa klavye kapaninca kendiliginden acilmaz.
    val yogunluk = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val klavyeAcik by remember { derivedStateOf { imeInsets.getBottom(yogunluk) > 0 } }
    // Imlec (yazarken, bosluk tusuyla kaydirirken, tutamactan
    // suruklerken, nick tamamlama/emoji/gecmisle programatik
    // tasinirken) gorunen alanin kenarina yaklasinca kutu imleci
    // takip ederek kayar; boylece uzun mesajda da imlec metnin
    // basina ve sonuna ulasabilir. Secim araliginda hangi ucun
    // suruklendigi onceki secimle karsilastirilarak bulunur.
    // Kullanici metni parmagiyla elle kaydirirsa secim degismedigi
    // icin bu etki calismaz ve kaydirma oldugu yerde kalir.
    // Kaydirma yalnizca duzen (layout) yeni imlec konumunu
    // bildirdikten sonra yapilir. Onceki hali secim degisiminde
    // eski konumla kaydirip ardindan yeni konumla geri
    // kaydiriyordu; imlec basa/sona zipliyor gorunuyordu
    // (Ali, 2026-12-27). Imlec gorunen alanin icindeyken hic
    // kaydirilmaz, yalnizca disari cikinca en az miktarda kayar.
    // maxValue da anahtar: metin uzayinca kaydirilabilir alan
    // buyur; hedef onceki karede eski maxValue ile kisilmis
    // olabilir, alan buyuyunce etki yeniden calisip tamamlar.
    LaunchedEffect(aktifImlecX, mesajKutusuGenislikPx,
        mesajKaydirmaDurumu.maxValue) {
        if (mesajKutusuGenislikPx <= 0) return@LaunchedEffect
        // Titreme (Ali, 2026-12-28): onceki hali her tusta
        // imleci tam kenar payina oturtuyordu; yazi once eski
        // kaydirma ile cizilip sonraki karede kaydirma
        // uygulaninca imlec ve yazi titriyordu. Cozum
        // hysteresis: tetik payi ile hedef payi farkli.
        // Imlec kenara 48dp yaklasinca kaydirilir ama 96dp
        // payla oturtulur; boylece her tusta degil, arada
        // bir toplu kayar. Kutu darsa hedef payi kutunun
        // ucte birini gecmez (iki yon birbirini tetiklemez).
        // Kenar payi buyuk tutulur; yalnizca disari cikinca
        // kaydirinca imlec sonda kutunun yuvarlak
        // kosesinin/pedinin altinda kayboluyordu (Ali,
        // 2026-12-27 video). Altta metin alaninin sonuna
        // tetik payi kadar bosluk eklenir, yoksa kaydirma
        // en sona dayaninca pay birakilamiyordu.
        val tetik = with(yogunluk) { 48.dp.toPx() }
        val hedefPay = minOf(with(yogunluk) { 96.dp.toPx() },
            mesajKutusuGenislikPx / 3f)
        val gorunenBas = mesajKaydirmaDurumu.value.toFloat()
        val gorunenSon = gorunenBas + mesajKutusuGenislikPx
        val hedef = when {
            aktifImlecX < gorunenBas + tetik ->
                (aktifImlecX - hedefPay).toInt()
            aktifImlecX > gorunenSon - tetik ->
                (aktifImlecX - mesajKutusuGenislikPx + hedefPay).toInt()
            else -> mesajKaydirmaDurumu.value
        }.coerceIn(0, mesajKaydirmaDurumu.maxValue)
        // Olu bant: kucuk farklarda (alt piksel/duzen
        // dalgalanmasi) ayni hedefe tekrar kaydirma yapilmaz;
        // imlec gorunen alanin tamamen disindaysa bant
        // uygulanmaz, mutlaka kaydirilir.
        val imlecGorunur = aktifImlecX >= gorunenBas &&
            aktifImlecX <= gorunenSon
        val oluBant = with(yogunluk) { 6.dp.toPx() }.toInt()
        if (hedef != mesajKaydirmaDurumu.value &&
            (!imlecGorunur ||
                kotlin.math.abs(hedef - mesajKaydirmaDurumu.value) >= oluBant)) {
            // Anlik kaydirma (animasyon yok): animasyon
            // yazarken imlecin gerisinde kalip titreme
            // hissi veriyordu.
            mesajKaydirmaDurumu.scrollTo(hedef)
        }
    }
    // Kenarda bekleyen surukleme: parmak kutunun kenarina yakin
    // tutuldukca imlec o yone adim adim gider, yazi da yukaridaki
    // etkiyle imlecin arkasindan kayar; boylece tutamac birakilmadan
    // metnin basina/sonuna ulasilir ve imlecin durdugu yer hep
    // gorunur. Yanlislikla calismamasi icin parmagin once
    // suruklenmis (yer degistirmis) ve kisa bir sure basili
    // kalmis olmasi gerekir; kenara tek dokunus imleci tasimaz.
    // Kenarda bekleyen surukleme: parmak/tutamac kutunun
    // kenarina yakin tutuldukca imlec o yone adim adim gider,
    // yazi da yukaridaki etkiyle imlecin arkasindan kayar;
    // boylece birakilmadan metnin basina/sonuna ulasilir ve
    // imlecin durdugu yer hep gorunur. Iki sinyal var: kutu
    // uzerinde parmak (izlenir) ve tutamacla secim degisimi
    // (onValueChange; tutamac ayri pencerede oldugu icin
    // parmak izleme onu gormez, Ali 2026-12-28 yazi
    // kaymiyordu). Sartlar gevsek: kisa surukleme yeter,
    // bekleme suresi yok. Tutamac yolu, son kullanici secim
    // degisiminden 1,2 sn sonrasina kadar ilerler; programatik
    // ilerleme bu sureyi uzatmaz, birakinca kendiliginden durur.
    LaunchedEffect(Unit) {
        val kenar = with(yogunluk) { 64.dp.toPx() }
        val suruklemeEsigi = with(yogunluk) { 6.dp.toPx() }
        while (true) {
            delay(45)
            if (mesajKutusuGenislikPx <= 0) continue
            var yon = 0
            if (imlecParmakBasili &&
                kotlin.math.abs(imlecParmakX - imlecParmakBaslangicX) >= suruklemeEsigi) {
                val suruklemeYonu =
                    if (imlecParmakX > imlecParmakBaslangicX) 1 else -1
                yon = when {
                    suruklemeYonu < 0 && imlecParmakX < kenar -> -1
                    suruklemeYonu > 0 &&
                        imlecParmakX > mesajKutusuGenislikPx - kenar -> 1
                    else -> 0
                }
            }
            // Tutamac (popup) yolu kaldirildi (Ali, 2026-12-28:
            // imlec kendi kendine saga gidiyor): biraktiktan
            // sonra da 1,2 sn ilerletiyordu. Artik yalnizca
            // parmak kutunun ustunde basili ve kenarda iken
            // ilerler, birakinca aninda durur. Tutamac
            // suruklemesinde yazi, imlec konumu etkisiyla
            // imlecin arkasindan kayar.
            if (yon == 0) continue
            val secim = yazilanMesaj.selection
            val uzunluk = yazilanMesaj.text.length
            val yeniSecim = if (secim.collapsed) {
                val yeni = (secim.start + yon).coerceIn(0, uzunluk)
                TextRange(yeni)
            } else if (yon > 0) {
                TextRange(secim.start,
                    (secim.end + 1).coerceIn(secim.start, uzunluk))
            } else {
                TextRange((secim.start - 1).coerceIn(0, secim.end), secim.end)
            }
            if (yeniSecim != secim) {
                yazilanMesaj = yazilanMesaj.copy(selection = yeniSecim)
            }
        }
    }
    val kullaniciPaneliGorunur = kullanicilarAcik && !klavyeAcik
    // Kullanici listesi cekmecesi: surukleme/animasyon sirasinda
    // panelin gorunen toplam genisligi (tutamac + liste, dp).
    // null ise panel tercih durumuna gore ya tam acik ya kapalidir.
    // Tercih genisligi (kullaniciGenislik) kapatip acmakla kaybolmaz.
    var kullaniciPanelGorselGenislik by remember {
        mutableStateOf<Float?>(null)
    }
    var kullaniciPanelAnimasyonu by remember { mutableStateOf<Job?>(null) }
    // Tutamacla boyutlandirirken liste canli daralip genisler;
    // govdeden/kenardan cekerken cekmece gibi kayar.
    var kullaniciPanelBoyutlandiriyor by remember { mutableStateOf(false) }
    fun kullaniciPaneliniAyarla(acik: Boolean) {
        kullaniciPanelAnimasyonu?.cancel()
        kullaniciPanelBoyutlandiriyor = false
        kullaniciPanelGorselGenislik = null
        kullanicilarAcik = acik
        prefs.edit().putBoolean("kullanicilarAcik", acik).apply()
    }
    // Surukleme birakilinca panel en yakin duruma oturur: yarisindan
    // fazla aciksa tam acilir, degilse tamamen kapanir.
    fun kullaniciPaneliniOturt() {
        val toplamGenislik = kullaniciGenislik + 22f
        val baslangic = kullaniciPanelGorselGenislik
            ?: if (kullanicilarAcik) toplamGenislik else 0f
        val acik = baslangic > toplamGenislik / 2f
        val hedef = if (acik) toplamGenislik else 0f
        kullaniciPanelAnimasyonu?.cancel()
        kullaniciPanelAnimasyonu = scope.launch {
            Animatable(baslangic).animateTo(hedef, tween(220)) {
                kullaniciPanelGorselGenislik = value
            }
            kullanicilarAcik = acik
            prefs.edit().putBoolean("kullanicilarAcik", acik).apply()
            kullaniciPanelGorselGenislik = null
        }
    }
    var pencerelerAcik by remember { mutableStateOf(false) }
    var kanalEkleAcik by remember { mutableStateOf(false) }
    var hakkindaAcik by remember { mutableStateOf(false) }
    var guncellemeBaglanti by remember { mutableStateOf("") }
    var nickSifreKutusu by remember { mutableStateOf(false) }
    var girilenNickSifre by remember { mutableStateOf("") }
    var ayarlarAcik by remember { mutableStateOf(false) }
    var ayarKategori by remember { mutableStateOf("secim") }
    var temaRengi by remember { mutableStateOf(Color(prefs.getLong("temaRengi", 0xFF1479A8))) }
    // Sohbet/ozel mesaj arka plani ve kullanici listesi arka plani
    // (Görünüm > Renk teması altından seçilir, kalıcı).
    var sohbetArkaRengi by remember { mutableStateOf(Color(prefs.getLong("sohbetArkaRengi", 0xFFFFFFFF))) }
    var kullaniciArkaRengi by remember { mutableStateOf(Color(prefs.getLong("kullaniciArkaRengi", 0xFFF5F5F5))) }
    var kilitSifre by remember { mutableStateOf(Guvenlik.coz(prefs.getString("kilitSifre", "") ?: "")) }
    var kilitAcik by remember { mutableStateOf(prefs.getBoolean("kilitAcik", false)) }
    var geceModu by remember { mutableStateOf(prefs.getBoolean("gece", false)) }
    var pilIzniDiyalogu by remember { mutableStateOf(false) }
    var yedekNick by remember { mutableStateOf(prefs.getString("yedekNick", "")!!) }
    var nickGeriAlAcik by remember { mutableStateOf(prefs.getBoolean("nickGeriAl", true)) }
    var otoAwayAcik by remember { mutableStateOf(prefs.getBoolean("otoAway", true)) }
    var otoAwayDakika by remember { mutableStateOf(prefs.getInt("otoAwayDakika", 10)) }
    var notifyNickler by remember { mutableStateOf(prefs.getString("notifyNickler", "")!!) }
    var kickGeriGirAcik by remember { mutableStateOf(prefs.getBoolean("kickGeriGir", true)) }
    var kanalAyarlariAcik by remember { mutableStateOf(false) }
    var banListesiAcik by remember { mutableStateOf(false) }
    var banKaldirOnay by remember { mutableStateOf<String?>(null) }
    var modSifre by remember { mutableStateOf("") }
    var modLimit by remember { mutableStateOf("") }
    // Hazir mesajlar: ilk acilista varsayilanlar, sonra kullanicinin
    // listesi (satir satir kalici). Hepsini silerse bos liste kalir.
    var hazirMesajlar by remember { mutableStateOf(
        if (prefs.contains("hazirMesajlar"))
            prefs.getString("hazirMesajlar", "")!!.lines()
                .map { it.trim() }.filter { it.isNotBlank() }
        else listOf(
            "Günaydın herkese, güzel bir gün olsun!",
            "İyi akşamlar herkese!",
            "İyi geceler, keyifli sohbetler!",
            "Hoş geldin, sefalar getirdin :)",
            "Merhabalar, aranıza yeni katıldım :)",
            "Herkese kucak dolusu selamlar!",
            "Nasılsınız, keyifler nasıl?",
            "Ellerine sağlık, çok güzel olmuş!",
            "Teşekkür ederim :)")) }
    var yeniHazirMesaj by remember { mutableStateOf("") }
    var hazirSilOnay by remember { mutableStateOf<String?>(null) }
    fun hazirMesajlariKaydet(liste: List<String>) {
        hazirMesajlar = liste
        prefs.edit().putString("hazirMesajlar", liste.joinToString("\n")).apply()
    }
    var kanallarAcik by remember { mutableStateOf(false) }
    var kanalArama by remember { mutableStateOf("") }
    var aramaAcik by remember { mutableStateOf(false) }
    var aramaMetni by remember { mutableStateOf("") }
    var kanalLoglari by remember { mutableStateOf(prefs.getBoolean("kanalLoglari", false)) }
    var ozelLoglari by remember { mutableStateOf(prefs.getBoolean("ozelLoglari", false)) }
    var sunucuLoglari by remember { mutableStateOf(prefs.getBoolean("sunucuLoglari", false)) }
    var loglarAcik by remember { mutableStateOf(false) }
    var seciliLog by remember { mutableStateOf<String?>(null) }
    var logArama by remember { mutableStateOf("") }
    var logSilOnay by remember { mutableStateOf<String?>(null) }
    var logTazeleme by remember { mutableStateOf(0) }
    var kilitli by remember { mutableStateOf(
        (prefs.getBoolean("kilitAcik", false) || prefs.getBoolean("gece", false)) &&
        !(Guvenlik.coz(prefs.getString("kilitSifre", "") ?: "")).isBlank()) }
    var sifreKayitHatasiBildirildi by remember { mutableStateOf(false) }
    var girilenKilit by remember { mutableStateOf("") }
    var kilitHata by remember { mutableStateOf(false) }
    var yeniKilit by remember { mutableStateOf("") }
    // Uygulama onde mi: aktif penceredeyken bildirim gelmesin diye.
    var uygulamaOnde by remember { mutableStateOf(true) }
    val yasamDongusu = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(yasamDongusu) {
        val ondeGozlemci = androidx.lifecycle.LifecycleEventObserver { _, olay ->
            when (olay) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> uygulamaOnde = true
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> uygulamaOnde = false
                else -> { }
            }
        }
        yasamDongusu.addObserver(ondeGozlemci)
        onDispose { yasamDongusu.removeObserver(ondeGozlemci) }
    }
    androidx.compose.runtime.DisposableEffect(yasamDongusu, kilitAcik, kilitSifre, geceModu) {
        val gozlemci = androidx.lifecycle.LifecycleEventObserver { _, olay ->
            if (olay == androidx.lifecycle.Lifecycle.Event.ON_STOP &&
                (kilitAcik || geceModu) && kilitSifre.isNotBlank()) kilitli = true
        }
        yasamDongusu.addObserver(gozlemci)
        onDispose { yasamDongusu.removeObserver(gozlemci) }
    }
    var saatGoster by remember { mutableStateOf(prefs.getBoolean("saatGoster", true)) }
    var yaziBoyutu by remember { mutableStateOf(prefs.getInt("yaziBoyutu", 13)) }
    var yeniKanalText by remember { mutableStateOf("") }
    var paletAcik by remember { mutableStateOf(false) }
    var emojiAcik by remember { mutableStateOf(false) }
    var hazirAcik by remember { mutableStateOf(false) }
    var seciliOnRenk by remember { mutableStateOf<Int?>(null) }
    var seciliArkaRenk by remember { mutableStateOf<Int?>(null) }
    var seciliKalin by remember { mutableStateOf(false) }
    var seciliAltiCizili by remember { mutableStateOf(false) }
    var seciliItalik by remember { mutableStateOf(false) }
    var seciliUstuCizili by remember { mutableStateOf(false) }
    var tabOnEk by remember { mutableStateOf("") }
    var tabSira by remember { mutableStateOf(0) }
    // Gonderilen mesaj gecmisi (pencere basina son 50): imlec
    // mesaj girisindeyken ses ac/kis tuslariyla eski mesajlara
    // donulur (Ali, 2026-12-20), uzun yazi tekrar yazilmadan
    // hatasi duzeltilir. Gecmis pencere bazlidir (Ali,
    // 2026-12-22): her kanal/ozel/Sunucu penceresi yalnizca kendi
    // penceresinde gonderilenleri hatirlar; bir kanalda yazilan
    // son mesaj baska kanalda son mesaj olarak gelmez. Anahtar
    // pencere adinin kucuk harfli hali. Gecmis yalnizca bellekte
    // tutulur, diske yazilmaz.
    // gecmisSira null ise gezinilmiyor demektir; gezinmeye
    // baslarken o anki taslak saklanir, ses kis ile en yeninin
    // otesine gecince taslak geri gelir. Gezinme durumu hangi
    // pencereye aitse gecmisPencere onu tutar; baska pencerede
    // ses tusuna basilirsa gezinme o pencerenin gecmisinden
    // bastan baslar, onceki pencerenin sirasi/taslagi karismaz.
    var gonderilenGecmisler by remember {
        mutableStateOf<Map<String, List<String>>>(emptyMap())
    }
    var gecmisSira by remember { mutableStateOf<Int?>(null) }
    var gecmisTaslak by remember { mutableStateOf("") }
    var gecmisPencere by remember { mutableStateOf<String?>(null) }
    // Ozel pencere karsi tarafin nick degisimiyle yeniden
    // adlandirilirsa o pencerenin gecmisi yeni ada tasinir.
    // Yeni adla acik baska pencere varsa gecmisler birlesir
    // (eski pencereninkiler once, mesaj birlestirmesiyle ayni
    // sira), ust uste ayni yazi iki kez kalmaz, son 50 tutulur.
    // Birlesmede gezinme sifirlanir; salt ad degisiminde
    // gezinme yeni adla surer.
    fun gecmisiTasi(eskiAd: String, yeniAd: String) {
        val eskiAnahtar = eskiAd.lowercase()
        val yeniAnahtar = yeniAd.lowercase()
        if (eskiAnahtar == yeniAnahtar) return
        val eskiListe = gonderilenGecmisler[eskiAnahtar]
        if (eskiListe == null) {
            if (gecmisPencere == eskiAnahtar) gecmisPencere = yeniAnahtar
            return
        }
        val hedefListe = gonderilenGecmisler[yeniAnahtar].orEmpty()
        val birlesik = (eskiListe + hedefListe)
            .fold(mutableListOf<String>()) { liste, metin ->
                if (liste.lastOrNull() != metin) liste.add(metin)
                liste
            }.takeLast(50)
        gonderilenGecmisler = gonderilenGecmisler - eskiAnahtar +
            (yeniAnahtar to birlesik)
        if (hedefListe.isEmpty()) {
            if (gecmisPencere == eskiAnahtar) gecmisPencere = yeniAnahtar
        } else if (gecmisPencere == eskiAnahtar ||
            gecmisPencere == yeniAnahtar) {
            gecmisSira = null
            gecmisTaslak = ""
            gecmisPencere = null
        }
    }
    var mesajGirisiOdakli by remember { mutableStateOf(false) }
    fun gecmisteGezin(yon: Int): Boolean {
        // Ayarlar ya da herhangi bir diyalog/menu acikken ses
        // tuslari gecmiste gezinmez, normal ses isini yapar;
        // gorunmez taslak degismez.
        val diyalogAcik = ayarlarAcik || menuAcik || pencerelerAcik ||
            kanalEkleAcik || hakkindaAcik || nickSifreKutusu ||
            pilIzniDiyalogu || kanalAyarlariAcik || banListesiAcik ||
            kanallarAcik || aramaAcik || loglarAcik || paletAcik ||
            emojiAcik || hazirAcik || seciliKullanici != null ||
            onayHareket != null || davetHedefi != null || bildirHedefi != null ||
            banKaldirOnay != null || hazirSilOnay != null ||
            logSilOnay != null || guncellemeBaglanti.isNotBlank()
        // Yalnizca aktif pencerenin gecmisi: o pencerede hic
        // mesaj gonderilmemisse ses tusu normal ses isini yapar.
        val anahtar = aktifPencere.lowercase()
        val gecmis = gonderilenGecmisler[anahtar].orEmpty()
        if (!mesajGirisiOdakli || kilitli || girisEkrani || diyalogAcik ||
            gecmis.isEmpty()) return false
        // Gezinme baska pencerede basladiysa bu pencerede
        // gezinilmiyor sayilir; ses ac bu pencerenin son
        // gonderileninden baslar, ses kis normal isini yapar.
        val sira = if (gecmisPencere == anahtar) gecmisSira else null
        if (yon > 0) {
            // Ses ac: bir eski mesaj (en eskide durur).
            val yeniSira = if (sira == null) {
                gecmisTaslak = yazilanMesaj.text
                gecmisPencere = anahtar
                gecmis.lastIndex
            } else (sira - 1).coerceAtLeast(0)
            gecmisSira = yeniSira
            val metin = gecmis[yeniSira]
            yazilanMesaj = TextFieldValue(metin, TextRange(metin.length))
        } else {
            // Ses kis: bir yeni mesaj. Gezinmiyorsak tus serbest,
            // normal ses kisma isini yapar.
            if (sira == null) return false
            if (sira >= gecmis.lastIndex) {
                gecmisSira = null
                gecmisPencere = null
                yazilanMesaj = TextFieldValue(gecmisTaslak,
                    TextRange(gecmisTaslak.length))
                gecmisTaslak = ""
            } else {
                val yeniSira = sira + 1
                gecmisSira = yeniSira
                val metin = gecmis[yeniSira]
                yazilanMesaj = TextFieldValue(metin, TextRange(metin.length))
            }
        }
        tabSira = 0
        return true
    }
    // Ses tuslari activity'ye gelir; isleyici her cizimde guncel
    // durumla yenilenir, ekran kapaninca kaldirilir.
    androidx.compose.runtime.SideEffect {
        MainActivity.mesajGecmisiTusu = { yon -> gecmisteGezin(yon) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { MainActivity.mesajGecmisiTusu = null }
    }
    var sunucuDialog by remember { mutableStateOf(false) }
    var girilenSunucu by remember { mutableStateOf("") }
    // "Farkli bir sunucuya baglan" ile secilen gecici adres;
    // kayitli ana adresi (sunucuAdres) degistirmez.
    var geciciSunucu by remember { mutableStateOf("") }
    // Son baglanilan sunucu kayitli ana sunucu mu (sifre kapsami)
    // istemcide tutulur (client.bagliSunucuAnaMi): activity
    // yenilenince sifirlanip yabanci sifre kayitliyi ezemez.

    LaunchedEffect(Unit) {
        // Play surumunde GitHub guncelleme uyarisi yok;
        // guncellemeler Play uzerinden gelir.
        if (BuildConfig.PLAY_SURUMU) return@LaunchedEffect
        try {
            val metin = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val baglanti = java.net.URL(
                    "https://raw.githubusercontent.com/Dostyeri/dostyeri-irc-android/main/surum.json")
                    .openConnection() as java.net.HttpURLConnection
                baglanti.connectTimeout = 10_000
                baglanti.readTimeout = 10_000
                baglanti.inputStream.use { sinirliOku(it, 16_384) }
            }
            val surum = Regex("\"surum\"\\s*:\\s*(\\d+)").find(metin)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (surum > 17) {
                guncellemeBaglanti = Regex("\"baglanti\"\\s*:\\s*\"([^\"]+)\"")
                    .find(metin)?.groupValues?.get(1) ?: ""
            }
        } catch (_: Exception) { }
    }
    fun ircAyarlariniKaydet(senkron: Boolean = false): Boolean {
        val editor = prefs.edit()
            .putString("nick", nick).putString("yedekNick", yedekNick)
            .putBoolean("nickGeriAl", nickGeriAlAcik)
            .putString("operNick", operNick)
            .putString("adres", sunucuAdres)
            .putString("port", sunucuPort)
            .putString("kanallar", otoKanallar)
            .putBoolean("ssl", sslKullan)
            .putString("notifyNickler", notifyNickler)
            .putBoolean("kickGeriGir", kickGeriGirAcik)
            .putBoolean("otoAway", otoAwayAcik)
            .putInt("otoAwayDakika", otoAwayDakika)
            .putBoolean("girisCikisGoster", girisCikisGoster)
            .putBoolean("saatGoster", saatGoster)
        // Sifreleme basarisiz olursa sifre DUZ METIN kaydedilmez;
        // eski kayit sifreliyse o kalir, duz metinse o da silinir.
        var sifreHatasi = false
        listOf("sunucuSifre" to sunucuSifre,
            "nickServSifre" to nickServSifre,
            "operSifre" to operSifre,
            "komutlar" to ozelKomutlar).forEach { (anahtar, deger) ->
            val sifreli = Guvenlik.sifrele(deger)
            if (sifreli != null) {
                editor.putString(anahtar, sifreli)
            } else {
                sifreHatasi = true
                val eski = prefs.getString(anahtar, "") ?: ""
                if (!eski.startsWith("enc:")) editor.remove(anahtar)
            }
        }
        val kaydedildi = if (senkron) editor.commit() else {
            editor.apply()
            true
        }
        return kaydedildi && !sifreHatasi
    }
    LaunchedEffect(nick, yedekNick, sunucuAdres, sunucuPort, sunucuSifre, nickServSifre, operNick,
        operSifre, ozelKomutlar, otoKanallar, sslKullan) {
        val sifreHatasi = !ircAyarlariniKaydet()
        if (sifreHatasi && !sifreKayitHatasiBildirildi) {
            sifreKayitHatasiBildirildi = true
            Toast.makeText(context,
                "Şifre güvenli kaydedilemedi; düz metin olarak da saklanmadı.",
                Toast.LENGTH_LONG).show()
        } else if (!sifreHatasi) {
            sifreKayitHatasiBildirildi = false
        }
    }

    // Notify listesi yazildikca kaydet, kisa bekleyip hemen yokla.
    LaunchedEffect(notifyNickler) {
        prefs.edit().putString("notifyNickler", notifyNickler).apply()
        kotlinx.coroutines.delay(1000)
        client.notifySorgula()
    }

    fun radyoDurumunuSifirla(nesil: Int? = null) {
        if (nesil != null && nesil != RadyoTutucu.nesil) return
        RadyoTutucu.player = null
        RadyoTutucu.caliyor = false
        RadyoTutucu.yukleniyor = false
        RadyoTutucu.baslamaZamani = 0L
        RadyoTutucu.tamponBaslama = 0L
        radyoPlayer = null
        radyoCaliyor = false
        radyoYukleniyor = false
    }

    // Yayin koparsa bekleme 2/4/8/16/32 saniye, sonra 30 saniyede
    // bir; bir dakikadan uzun sorunsuz caldiysa sayac basa doner.
    fun radyoTekrarBeklemesi(): Long {
        if (RadyoTutucu.baslamaZamani > 0L &&
            System.currentTimeMillis() - RadyoTutucu.baslamaZamani > 60_000L) {
            RadyoTutucu.deneme = 0
        }
        RadyoTutucu.baslamaZamani = 0L
        val sure = when (RadyoTutucu.deneme) {
            0 -> 2_000L
            1 -> 4_000L
            2 -> 8_000L
            3 -> 16_000L
            4 -> 32_000L
            else -> 30_000L
        }
        RadyoTutucu.deneme++
        return sure
    }

    // Kopan yayinda durumu "yukleniyor"a cevirir ve yeniden
    // baglanma beklemesini doner; radyo istenmiyorsa null doner.
    // Bekleme sirasinda menu "Radyo Yukleniyor... (iptal)"
    // gosterir; kullanici kapatirsa nesil ilerledigi icin
    // bekleyen tekrar acilis calismaz.
    fun radyoKoptu(nesil: Int, caliyordu: Boolean): Long? {
        if (!RadyoTutucu.isteniyor || nesil != RadyoTutucu.nesil) {
            radyoDurumunuSifirla(nesil)
            return null
        }
        RadyoTutucu.player = null
        RadyoTutucu.caliyor = false
        RadyoTutucu.yukleniyor = true
        radyoPlayer = null
        radyoCaliyor = false
        radyoYukleniyor = true
        if (caliyordu) {
            Toast.makeText(context,
                "Radyo kesildi, yeniden bağlanılıyor",
                Toast.LENGTH_SHORT).show()
        }
        return radyoTekrarBeklemesi()
    }

    fun radyoAc(otomatikTekrar: Boolean = false) {
        if (!otomatikTekrar) {
            RadyoTutucu.isteniyor = true
            RadyoTutucu.deneme = 0
        }
        if (RadyoTutucu.caliyor && RadyoTutucu.player != null) {
            radyoCaliyor = true
            radyoYukleniyor = false
            radyoPlayer = RadyoTutucu.player
            return
        }
        if (RadyoTutucu.yukleniyor && !otomatikTekrar) {
            radyoYukleniyor = true
            return
        }

        val nesil = ++RadyoTutucu.nesil
        RadyoTutucu.caliyor = false
        RadyoTutucu.yukleniyor = true
        radyoCaliyor = false
        radyoYukleniyor = true

        Thread {
            try {
                val baglanti = java.net.URL(
                    "http://dinle.dostfm.org:8948/listen.pls")
                    .openConnection() as java.net.HttpURLConnection
                baglanti.connectTimeout = 10_000
                baglanti.readTimeout = 10_000
                val pls = baglanti.inputStream.use { sinirliOku(it, 65_536) }
                if (nesil != RadyoTutucu.nesil) return@Thread
                val yayin = pls.lines().firstOrNull { it.startsWith("File1=") }
                    ?.removePrefix("File1=")?.trim()
                    ?: "http://dinle.dostfm.org:8948/"

                scope.launch {
                    if (nesil != RadyoTutucu.nesil) return@launch
                    try {
                        val player = MediaPlayer()
                        RadyoTutucu.player = player
                        radyoPlayer = player
                        player.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        player.setVolume(radyoSes, radyoSes)
                        // Ekran kapaninca islemci uyuyup yayini
                        // kesmesin (WAKE_LOCK izni zaten var).
                        player.setWakeMode(context,
                            android.os.PowerManager.PARTIAL_WAKE_LOCK)
                        player.setDataSource(yayin)
                        player.setOnPreparedListener { mp ->
                            if (nesil != RadyoTutucu.nesil ||
                                RadyoTutucu.player !== mp) {
                                try { mp.release() } catch (_: Exception) { }
                                return@setOnPreparedListener
                            }
                            try {
                                mp.start()
                                RadyoTutucu.caliyor = true
                                RadyoTutucu.yukleniyor = false
                                RadyoTutucu.baslamaZamani =
                                    System.currentTimeMillis()
                                RadyoTutucu.tamponBaslama = 0L
                                radyoCaliyor = true
                                radyoYukleniyor = false
                            } catch (_: Exception) {
                                try { mp.release() } catch (_: Exception) { }
                                val bekleme = radyoKoptu(nesil, false)
                                if (bekleme != null) {
                                    scope.launch {
                                        kotlinx.coroutines.delay(bekleme)
                                        if (RadyoTutucu.isteniyor &&
                                            nesil == RadyoTutucu.nesil) {
                                            radyoAc(otomatikTekrar = true)
                                        }
                                    }
                                }
                            }
                        }
                        player.setOnErrorListener { mp, _, _ ->
                            val guncel = nesil == RadyoTutucu.nesil &&
                                RadyoTutucu.player === mp
                            val caliyordu = guncel && RadyoTutucu.caliyor
                            try { mp.release() } catch (_: Exception) { }
                            if (guncel) {
                                val bekleme = radyoKoptu(nesil, caliyordu)
                                if (bekleme != null) {
                                    scope.launch {
                                        kotlinx.coroutines.delay(bekleme)
                                        if (RadyoTutucu.isteniyor &&
                                            nesil == RadyoTutucu.nesil) {
                                            radyoAc(otomatikTekrar = true)
                                        }
                                    }
                                }
                            }
                            true
                        }
                        player.setOnCompletionListener { mp ->
                            val guncel = nesil == RadyoTutucu.nesil &&
                                RadyoTutucu.player === mp
                            val caliyordu = guncel && RadyoTutucu.caliyor
                            try { mp.release() } catch (_: Exception) { }
                            if (guncel) {
                                val bekleme = radyoKoptu(nesil, caliyordu)
                                if (bekleme != null) {
                                    scope.launch {
                                        kotlinx.coroutines.delay(bekleme)
                                        if (RadyoTutucu.isteniyor &&
                                            nesil == RadyoTutucu.nesil) {
                                            radyoAc(otomatikTekrar = true)
                                        }
                                    }
                                }
                            }
                        }
                        // Yayin hata vermeden donarsa (tampon 20
                        // saniyeden uzun surerse) baglantiyi tazele;
                        // yoksa ses kesik kalir, radyo acik sanilir.
                        player.setOnInfoListener { mp, ne, _ ->
                            if (nesil == RadyoTutucu.nesil &&
                                RadyoTutucu.player === mp) {
                                when (ne) {
                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                        if (RadyoTutucu.tamponBaslama == 0L) {
                                            RadyoTutucu.tamponBaslama =
                                                System.currentTimeMillis()
                                            scope.launch {
                                                kotlinx.coroutines.delay(20_000L)
                                                if (RadyoTutucu.isteniyor &&
                                                    nesil == RadyoTutucu.nesil &&
                                                    RadyoTutucu.player === mp &&
                                                    RadyoTutucu.tamponBaslama > 0L &&
                                                    System.currentTimeMillis() -
                                                        RadyoTutucu.tamponBaslama >= 20_000L) {
                                                    val caliyordu =
                                                        RadyoTutucu.caliyor
                                                    try { mp.release() }
                                                    catch (_: Exception) { }
                                                    RadyoTutucu.tamponBaslama = 0L
                                                    val bekleme =
                                                        radyoKoptu(nesil, caliyordu)
                                                    if (bekleme != null) {
                                                        kotlinx.coroutines.delay(bekleme)
                                                        if (RadyoTutucu.isteniyor &&
                                                            nesil == RadyoTutucu.nesil) {
                                                            radyoAc(otomatikTekrar = true)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    MediaPlayer.MEDIA_INFO_BUFFERING_END ->
                                        RadyoTutucu.tamponBaslama = 0L
                                }
                            }
                            true
                        }
                        player.prepareAsync()
                    } catch (_: Exception) {
                        if (nesil == RadyoTutucu.nesil) {
                            try { RadyoTutucu.player?.release() }
                            catch (_: Exception) { }
                            val bekleme = radyoKoptu(nesil, false)
                            if (bekleme != null) {
                                scope.launch {
                                    kotlinx.coroutines.delay(bekleme)
                                    if (RadyoTutucu.isteniyor &&
                                        nesil == RadyoTutucu.nesil) {
                                        radyoAc(otomatikTekrar = true)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                scope.launch {
                    if (nesil == RadyoTutucu.nesil) {
                        val bekleme = radyoKoptu(nesil, false)
                        if (bekleme != null) {
                            kotlinx.coroutines.delay(bekleme)
                            if (RadyoTutucu.isteniyor &&
                                nesil == RadyoTutucu.nesil) {
                                radyoAc(otomatikTekrar = true)
                            }
                        }
                    }
                }
            }
        }.start()
    }

    fun radyoKapat() {
        // Nesli ilerlet: devam eden PLS/MediaPlayer acilisi ve
        // bekleyen otomatik yeniden baglanma gec kalirsa radyoyu
        // kendiliginden tekrar baslatamaz.
        RadyoTutucu.isteniyor = false
        RadyoTutucu.deneme = 0
        RadyoTutucu.nesil++
        try { RadyoTutucu.player?.stop(); RadyoTutucu.player?.release() }
        catch (_: Exception) { }
        try {
            if (radyoPlayer !== RadyoTutucu.player) {
                radyoPlayer?.stop(); radyoPlayer?.release()
            }
        } catch (_: Exception) { }
        radyoDurumunuSifirla()
    }

    // Servis + wake lock tek kapidan (BaglantiYasamDongusu) yonetilir;
    // buradaki kisayollar gece/gunduz gecisi gibi mevcut cagrilar icin.
    fun baglantiServisiniBaslat() {
        BaglantiYasamDongusu.servisBaslat(context)
    }

    fun baglantiServisiniDurdur() {
        BaglantiYasamDongusu.servisDurdur(context)
    }

    // Gece modunda servis bildirimsiz surer (surec/baglanti
    // kopmasin); bagli degilse servis gerekmez, durdurulur.
    fun geceServisiniBaslat() {
        if (baglantiIstegi) {
            BaglantiYasamDongusu.wakeLockAl(context)
            BaglantiYasamDongusu.geceServisiBaslat(context)
        } else {
            BaglantiYasamDongusu.servisDurdur(context)
        }
    }

    // Giris ekrani Baglan butonu ve "Farkli bir sunucuya baglan"
    // diyaloğu ayni yolu kullanir; ikisi de gercekten baglanir.
    // Nick bossa sessiz kalinmaz, uyari gosterilir.
    // Cikis / tum baglantilari kes: bekleyen mention/ozel
    // bildirimleri de kalksin, dokununca giris ekrani acilmasin.
    fun bildirimleriTemizle() {
        try {
            val nm = context.getSystemService(
                Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancelAll()
        } catch (_: Exception) { }
    }

    fun baglanmayaBasla(hedefAdres: String) {
        if (nick.isBlank()) {
            Toast.makeText(context, "Önce takma adınızı yazın",
                Toast.LENGTH_SHORT).show()
            return
        }
        aktifPencere = "Sunucu"
        if (!geceModu && Build.VERSION.SDK_INT >= 33) {
            (context as? Activity)?.requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1
            )
        }
        val hedef = hedefAdres.trim().ifBlank { DostYeriVarsayilan.HOST }
        // Sifreler ve ozel komutlar SADECE kayitli ana sunucuya
        // (irc.dostyeri.org / ayarlardaki adres) gonderilir; farkli
        // sunucuya DostYeri sifreleri gitmez.
        val anaSunucuMu = hedef.equals(DostYeriVarsayilan.HOST, true) ||
            hedef.equals(sunucuAdres.trim(), true)
        client.bagliSunucuAnaMi = anaSunucuMu
        // SSL acikken port bos/gecersiz (veya duz 6667 kalmissa)
        // 6697 kullanilir, 6667'ye dusulmez.
        val port = sunucuPort.toIntOrNull()?.takeIf { it in 1..65535 }
            ?.takeUnless { sslKullan && it == DostYeriVarsayilan.PORT_TCP }
            ?: if (sslKullan) DostYeriVarsayilan.PORT_TLS
               else DostYeriVarsayilan.PORT_TCP
        client.baglan(
            host = hedef,
            port = port,
            nick = nick,
            ilkKanal = otoKanallar,
            useTls = sslKullan,
            sunucuSifresi = if (anaSunucuMu) sunucuSifre else "",
            nickServSifresi = if (anaSunucuMu) nickServSifre else "",
            ozelKomutlar = if (anaSunucuMu) ozelKomutlar else "",
            alternatifNick = yedekNick,
            operNicki = if (anaSunucuMu) operNick else "",
            operSifresi = if (anaSunucuMu) operSifre else ""
        )
        girisEkrani = false
        if (!geceModu) {
            baglantiServisiniBaslat()
            // Radyo sadece gunduz modunda otomatik acilir;
            // gece modunda kullanici menuden acarsa acilir.
            radyoAc()
        }
    }

    // Gece/gunduz gecisinin tek kapisi: bildirim, on plan
    // servisi ve radyo davranisi her yerden ayni olsun.
    // Simge gece moduna bagli degil: NotYeri yalnizca uygulama
    // kilidi aktifken (kilit acik + sifre var) kullanilir.
    fun geceModuDegistir(acik: Boolean) {
        geceModu = acik
        prefs.edit().putBoolean("gece", acik).apply()
        // Sira onemli: once wake lock + (geceyse bildirimsiz)
        // servis ayakta tutulur. Gece gecisinde simgeye hic
        // dokunulmaz; alias degisimi bazi telefonlarda sureci
        // oldurup uygulamayi kapatiyordu.
        if (acik) geceServisiniBaslat()
        else if (baglantiIstegi) baglantiServisiniBaslat()
        if (acik && kilitSifre.isBlank()) {
            // Gece modu tek basina kilit degil: kullanici
            // korundugunu sanmasin.
            Toast.makeText(context,
                "Kilit şifresi yok; gece modunda uygulama şifresiz açılır. " +
                "Gizlilik ayarlarından kilit şifresi belirleyin.",
                Toast.LENGTH_LONG).show()
        }
        if (acik) {
            // Pil kisitlamasi muafiyeti: gece modunda bildirim
            // olmadigi icin telefon (ozellikle pil dusukken)
            // uygulamayi uyutup baglantiyi dusurebilir. Muafiyet
            // yoksa bir kez sorulur; kabul ederse sistem izin
            // ekranina gidilir. Bildirim/titresim eklenmez.
            try {
                val pm = context.getSystemService(Context.POWER_SERVICE)
                    as android.os.PowerManager
                if (Build.VERSION.SDK_INT >= 23 &&
                        !pm.isIgnoringBatteryOptimizations(context.packageName) &&
                        !prefs.getBoolean("pilIzniSoruldu", false)) {
                    prefs.edit().putBoolean("pilIzniSoruldu", true).apply()
                    pilIzniDiyalogu = true
                }
            } catch (_: Exception) { }
            // Gizlilik: eski bildirimler ve baglanti bildirimi
            // kalmasin; calan/yuklenen radyo da kapansin. Servis
            // yukarida bildirimsiz moda alindi, durdurulmadi.
            try {
                val nm = context.getSystemService(
                    Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancelAll()
            } catch (_: Exception) { }
            radyoKapat()
        } else if (baglantiIstegi) {
            // Gunduze donunce baglanti servisi geri gelir; radyo
            // kendiliginden baslamaz, kullanici acarsa baslar.
            baglantiServisiniBaslat()
        }
    }

    // Uygulama gece modunda acilirsa onceki oturumdan kalan
    // bildirim/servis/radyo da temizlensin. Gunduzde bagliysa
    // servis durumu tazelenir; radyo otomatik baslatilmaz.
    // Gece modunda veya uygulama kilidi aktifken son
    // uygulamalar onizlemesinde sohbet gorunmesin
    // (FLAG_SECURE); ikisi de kapaliysa normal davranis.
    LaunchedEffect(geceModu, kilitAcik, kilitSifre) {
        try {
            val pencere = (context as? Activity)?.window
            if (geceModu || (kilitAcik && kilitSifre.isNotBlank()))
                pencere?.addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_SECURE)
            else pencere?.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } catch (_: Exception) { }
    }

    LaunchedEffect(geceModu) {
        if (geceModu) {
            geceServisiniBaslat()
            try {
                val nm = context.getSystemService(
                    Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancelAll()
            } catch (_: Exception) { }
            if (RadyoTutucu.caliyor || RadyoTutucu.yukleniyor) radyoKapat()
        } else if (baglantiIstegi) {
            baglantiServisiniBaslat()
        }
    }

    // Simgeyi kilit durumuyla esitle: eski kuraldan (gece modu)
    // NotYeri kalmissa acilista DostyeriRC'ye doner; zaten
    // dogruysa ikonNotYeriYap hicbir seye dokunmaz.
    LaunchedEffect(kilitAcik, kilitSifre) {
        ikonNotYeriYap(kilitAcik && kilitSifre.isNotBlank())
    }

    // Geri tusu hiyerarsisi: once en ustteki diyalog/menü, sonra
    // ayar kategorisi/ayarlar. Ana ve giris ekraninda uygulama
    // kapanmaz; en fazla arka plana atilir. Cikis menuden yapilir.
    BackHandler {
        when {
            kilitli -> { /* Kilit ekrani geri tusuyla asilamaz. */ }
            hazirSilOnay != null -> hazirSilOnay = null
            logSilOnay != null -> logSilOnay = null
            banKaldirOnay != null -> banKaldirOnay = null
            bildirHedefi != null -> bildirHedefi = null
            davetHedefi != null -> davetHedefi = null
            onayHareket != null -> onayHareket = null
            seciliKullanici != null -> seciliKullanici = null
            seciliLog != null -> seciliLog = null
            loglarAcik -> loglarAcik = false
            kanalAyarlariAcik -> kanalAyarlariAcik = false
            banListesiAcik -> banListesiAcik = false
            kanallarAcik -> kanallarAcik = false
            aramaAcik -> aramaAcik = false
            pencerelerAcik -> pencerelerAcik = false
            kanalEkleAcik -> kanalEkleAcik = false
            hakkindaAcik -> hakkindaAcik = false
            paletAcik -> paletAcik = false
            emojiAcik -> emojiAcik = false
            hazirAcik -> hazirAcik = false
            nickSifreKutusu -> nickSifreKutusu = false
            guncellemeBaglanti.isNotBlank() -> guncellemeBaglanti = ""
            sunucuDialog -> sunucuDialog = false
            menuAcik -> menuAcik = false
            ayarlarAcik && ayarKategori != "secim" -> ayarKategori = "secim"
            ayarlarAcik -> ayarlarAcik = false
            else -> (context as? Activity)?.moveTaskToBack(true)
        }
    }

    // Secili pencere goz onunde mi: kilit/ayarlar/giris ekrani
    // acikken veya uygulama arka plandayken degildir; o sirada
    // gelen mention sekme isareti + uyari satiri birakir.
    LaunchedEffect(aktifPencere, kilitli, ayarlarAcik, girisEkrani,
        uygulamaOnde) {
        client.aktifPencereyiBildir(aktifPencere,
            gorunur = !kilitli && !ayarlarAcik && !girisEkrani &&
                uygulamaOnde)
    }
    LaunchedEffect(pencereler) {
        // Aktif pencere kapandiysa (uzun basma, /part, /close)
        // Sunucu'ya donulmez; kapatilanin yanindaki pencereye
        // gecilir: once soldaki komsu, yoksa sagdaki, hicbiri
        // yoksa Sunucu. Aktif olmayan pencere kapanirsa ekran
        // degismez (aktifPencere listede kaldigi icin buraya
        // girilmez).
        // Aktif ozel pencere karsi tarafin nick degisimiyle
        // yeniden adlandirildiysa kapanmis sayilmaz: zincir
        // takip edilip yeni ad aktif kalir.
        val yenidenAdlandirilan = if (pencereler.contains(aktifPencere))
            null else run {
            var ad = aktifPencere
            val ziyaretEdilen = mutableSetOf<String>()
            while (ziyaretEdilen.add(ad.lowercase())) {
                ad = client.pencereAdiDegisimHaritasi()[ad.lowercase()]
                    ?: break
            }
            pencereler.firstOrNull { it.equals(ad, true) }
                ?.takeIf { it != aktifPencere }
        }
        // Kaybolan her pencere adini zincirden takip et:
        // yeniden adlandirilan ozel pencerenin (aktif olsun
        // olmasin) gonderilen mesaj gecmisi yeni ada tasinir.
        // Zincirde karsiligi olmayan kaybolma kapanmadir,
        // gecmisine dokunulmaz (ayni adla yeniden acilirsa
        // kendi gecmisiyle gelir).
        for (oncekiAd in oncekiPencereler) {
            if (pencereler.any { it.equals(oncekiAd, true) }) continue
            var ad = oncekiAd
            val ziyaretEdilen = mutableSetOf<String>()
            while (ziyaretEdilen.add(ad.lowercase())) {
                ad = client.pencereAdiDegisimHaritasi()[ad.lowercase()]
                    ?: break
            }
            val hedef = pencereler.firstOrNull { it.equals(ad, true) }
            if (hedef != null && !hedef.equals(oncekiAd, true)) {
                gecmisiTasi(oncekiAd, hedef)
            }
        }
        if (yenidenAdlandirilan != null) {
            aktifPencere = yenidenAdlandirilan
        } else if (pencereler.none { it.equals(aktifPencere, true) } &&
            pencereler.isNotEmpty()) {
            val onceki = oncekiPencereler
            val eskiSira = onceki.indexOfFirst {
                it.equals(aktifPencere, true)
            }
            fun halaAcik(ad: String): Boolean =
                pencereler.any { it.equals(ad, true) }
            val solKomsu = if (eskiSira > 0)
                onceki.subList(0, eskiSira).lastOrNull { halaAcik(it) }
                else null
            val sagKomsu = if (eskiSira >= 0 &&
                eskiSira < onceki.lastIndex)
                onceki.subList(eskiSira + 1, onceki.size)
                    .firstOrNull { halaAcik(it) }
                else null
            val hedef = solKomsu ?: sagKomsu
            aktifPencere = hedef?.let { h ->
                pencereler.first { it.equals(h, true) }
            } ?: pencereler.firstOrNull { it == "Sunucu" }
                ?: pencereler.first()
        }
        oncekiPencereler = pencereler
    }
    val aktifMesajlar = pencereMesajlari[aktifPencere].orEmpty()
    val aktifKullanicilar = if (aktifPencere.startsWith("#") || aktifPencere.startsWith("&")) kanalKullanicilari[aktifPencere].orEmpty() else emptyList()
    // Multi-prefix NAMES: uye "~@%nick" gibi birden cok on ekle
    // gelebilir; yetki, on eklerin icinde aranir (sadece basta degil).
    fun onEkler(uye: String): String = uye.takeWhile { it in "~&@%+" }
    fun halfopMu(uye: String): Boolean = '%' in onEkler(uye)
    fun kurucuMu(uye: String): Boolean = '~' in onEkler(uye)
    fun radyoOpMu(uye: String): Boolean = onEkler(uye).any { it in "~&@" }
    // Halfop (%) kullanicilarin nickleri: mesajlarda [SM] etiketi icin.
    // Herhangi bir kanalda % olanlar: ozel pencere sekmesi/mesaji icin.
    // Rozet kumeleri her cizimde tum kanallardan bastan
    // kurulmasin: kullanici listeleri degismedikce aynisi kullanilir.
    val tumHalfopNickler: Set<String> = remember(kanalKullanicilari) {
        kanalKullanicilari.values.flatten()
            .filter { halfopMu(it) }
            .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
            .toSet()
    }
    // Radyo op'lari: #Radyo kanalinda op (@ ve ustu) olanlarin kulaklik
    // 🎧 eki tum kanallarin kullanici listelerinde, ozel pencere
    // sekmesinde ve ozel mesajlarda gorunur; kanal mesajlarinda ise
    // sadece #Radyo'da gorunur, #Sohbet dahil diger kanallarin
    // mesajlarinda gorunmez (Ali, 2026-12-19). #Radyo'ya girilmemisse
    // liste bilinmez, ek cikmaz; op'luk giderse/kisi cikarsa ek
    // kendiliginden kalkar.
    fun radyoKanaliMi(pencere: String): Boolean =
        pencere.equals("#Radyo", ignoreCase = true) ||
            pencere.equals("&Radyo", ignoreCase = true)
    val radyoListeleri = kanalKullanicilari.entries
        .filter { radyoKanaliMi(it.key) }
    val radyoOpNickler: Set<String> = remember(radyoListeleri) {
        radyoListeleri
            .flatMap { it.value }
            .filter { radyoOpMu(it) }
            .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
            .toSet()
    }
    // Ek kurali: [SM] ve kulakliktan sadece SON alinan yetkinin eki
    // gorunur, digeri kaybolur. Secim, BAKILAN BAGLAMDA gosterilebilir
    // ekler arasindan yapilir: kisi baska kanalda halfop ama bu
    // kanalda % degilse [SM] burada gosterilemez; o zaman 🎧
    // bastirilmaz, gorunur olan ek gosterilir, hicbiri kaybolmaz.
    // Iki yetki ayni anda ilk kez gorulurse sira esit yazilir ve
    // beraberlikte 🎧 kazanir (tutarlidir, onceki davranisin aynisi).
    // Donus: ([SM] goster, 🎧 goster).
    fun ekSecimi(nick: String, smVar: Boolean, djVar: Boolean): Pair<Boolean, Boolean> {
        if (!smVar && !djVar) return false to false
        if (smVar && !djVar) return true to false
        if (!smVar && djVar) return false to true
        val sira = ekSirasi[nick.lowercase()]
        val h = sira?.first; val r = sira?.second
        return when {
            h != null && r == null -> true to false
            r != null && h == null -> false to true
            h != null && r != null && h > r -> true to false
            else -> false to true
        }
    }
    // Baglamda gosterilebilir [SM] adaylari: kanalda o kanalda % olanlar,
    // ozelde herhangi bir kanalda % olan pencere sahibi.
    fun smAdaylari(pencere: String): Set<String> =
        if (pencere.startsWith("#") || pencere.startsWith("&"))
            kanalKullanicilari[pencere].orEmpty()
                .filter { halfopMu(it) }
                .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
                .toSet()
        else if (pencere != "Sunucu" && pencere.lowercase() in tumHalfopNickler)
            setOf(pencere.lowercase())
        else emptySet()
    // Mesajlarda gosterilebilir 🎧 adaylari: kanal mesajlarinda
    // SADECE #Radyo'da tum radyo op'lari (#Sohbet dahil diger
    // kanallarin mesajlarinda kulaklik cikmaz; Ali, 2026-12-19),
    // ozel mesajlarda radyo op olan pencere sahibi. Kullanici
    // listesinde 🎧 her kanalda ayrica gosterilir (asagida).
    // 🎧 bastirilan kanalda kisinin [SM]'si varsa o gorunur,
    // cunku gmNickleri secimi bu adaylara gore yapar.
    fun djAdaylari(pencere: String): Set<String> =
        if (radyoKanaliMi(pencere))
            radyoOpNickler
        else if (pencere.startsWith("#") || pencere.startsWith("&"))
            emptySet()
        else if (pencere != "Sunucu" && pencere.lowercase() in radyoOpNickler)
            setOf(pencere.lowercase())
        else emptySet()
    // 🛡️ kalkan adaylari: sadece G-Bot'un ozel penceresi.
    // Kanal mesajlarinda kalkan cikmaz (orada mevcut isaret
    // kurali aynen kalir); kullanici listesindeki kalkan
    // asagida ayrica gosterilir (Ali, 2026-12-19).
    fun kalkanNickleri(pencere: String): Set<String> =
        if (!pencere.startsWith("#") && !pencere.startsWith("&") &&
            pencere != "Sunucu" &&
            pencere.equals("G-Bot", ignoreCase = true))
            setOf(pencere.lowercase())
        else emptySet()
    fun gmNickleri(pencere: String): Set<String> {
        val djler = djAdaylari(pencere)
        return smAdaylari(pencere)
            .filter { it !in kalkanNickleri(pencere) }
            .filter { ekSecimi(it, true, it in djler).first }.toSet()
    }
    // 👑 adaylari: sadece bakilan kanalda ~ (kanal sahibi/kurucu)
    // olanlar. Baska kanalda, ozel pencerede/sekmede tac cikmaz.
    fun tacNickleri(pencere: String): Set<String> =
        if (pencere.startsWith("#") || pencere.startsWith("&"))
            kanalKullanicilari[pencere].orEmpty()
                .filter { kurucuMu(it) }
                .map { it.trimStart('~', '&', '@', '%', '+').lowercase() }
                .toSet()
        else emptySet()
    fun djNickleri(pencere: String): Set<String> {
        val smler = smAdaylari(pencere)
        // #Radyo'da ~ olan kisi 🎧 yerine 👑 alir (tac oncelikli);
        // & admin ve @ op 🎧 almaya devam eder. Baska baglamlarda
        // 🎧 kurali ve [SM]/🎧 son-ek secimi aynen korunur.
        val taclar = if (radyoKanaliMi(pencere)) tacNickleri(pencere)
            else emptySet()
        return djAdaylari(pencere)
            .filter { it !in kalkanNickleri(pencere) }
            .filter { it !in taclar }
            .filter { ekSecimi(it, it in smler, true).second }.toSet()
    }
    // VIP ⭐ yildizi sadece kanal kullanici listesinde cikar;
    // mesajlarda, ozel sekmede/mesajlarda, arama/onizleme ve
    // Hareketler basliginda cikmaz (Ali, 2026-12-19).
    val aktifGmNickler = remember(aktifKullanicilar, tumHalfopNickler,
        radyoOpNickler, ekSirasi, aktifPencere) {
        gmNickleri(aktifPencere) }
    val aktifDjNickler = remember(aktifKullanicilar, tumHalfopNickler,
        radyoOpNickler, ekSirasi, aktifPencere) {
        djNickleri(aktifPencere) }
    val aktifTacNickler = remember(aktifKullanicilar, aktifPencere) {
        tacNickleri(aktifPencere) }
    val aktifKalkanNickler = remember(aktifPencere) {
        kalkanNickleri(aktifPencere) }
    val listState = rememberLazyListState()
    // Sayfa kaydirma hissi: ekran parmagi takip eder, birakinca ya
    // yumusakca yeni pencereye gecer ya da yerine geri doner.
    var kayma by remember { mutableFloatStateOf(0f) }
    var kaymaAnimasyonu by remember { mutableStateOf<Job?>(null) }
    var toplamGenisligi by remember { mutableStateOf(0) }
    // Pencere degisince liste animasyonla yukari/asagi ziplamasin:
    // yeni pencere dogrudan en son mesajda (en altta) acilir.
    // Ayni pencerede yeni mesaj gelince yumusak kayma surer.
    var oncekiPencere by remember { mutableStateOf<String?>(null) }
    var oncekiMesajSayisi by remember { mutableStateOf(0) }
    LaunchedEffect(aktifMesajlar.size, aktifPencere,
        aktifMesajlar.lastOrNull()) {
        val oncekiSayi = oncekiMesajSayisi
        oncekiMesajSayisi = aktifMesajlar.size
        if (aktifMesajlar.isEmpty()) {
            oncekiPencere = aktifPencere
        } else if (oncekiPencere != aktifPencere) {
            oncekiPencere = aktifPencere
            listState.scrollToItem(aktifMesajlar.size - 1, Int.MAX_VALUE)
        } else {
            // Gecmis okunurken yeni mesaj listeyi zorla dibe
            // cekmesin: sadece zaten dibe yakinsak (son birkac
            // satir gorunuyorsa) takip edilir. Kendi gonderdigimiz
            // mesajda her zaman dibe gidilir.
            val gorunenSon = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()?.index ?: -1
            val dibeYakin = gorunenSon >= oncekiSayi - 3 ||
                gorunenSon >= aktifMesajlar.size - 4
            // Kendi mesajimiz satir basindaki "(nick) " veya
            // "* nick " biciminden taninir; baskasi mesajin icinde
            // "(nick)" yazarsa liste dibe cekilmez.
            val sonGovde = aktifMesajlar.lastOrNull()
                ?.substringAfter("] ", "") ?: ""
            val kendiMesajim = gecerliNick.isNotBlank() &&
                (sonGovde.startsWith("($gecerliNick) ", ignoreCase = true) ||
                    sonGovde.startsWith("* $gecerliNick ", ignoreCase = true))
            if (dibeYakin || kendiMesajim) {
                listState.animateScrollToItem(aktifMesajlar.size - 1)
            }
        }
    }
    // Klavye acilip kapaninca alan yuksekligi ve kullanici paneli
    // genisligi degisir; satirlar yeniden sarilir ve liste birkac
    // satir kayar. Dibe yakinsak son mesaj altta sabitlenir,
    // gecmis okunuyorsa konuma dokunulmaz.
    LaunchedEffect(klavyeAcik, aktifPencere) {
        if (aktifMesajlar.isEmpty()) return@LaunchedEffect
        val gorunenSon = listState.layoutInfo.visibleItemsInfo
            .lastOrNull()?.index ?: -1
        if (gorunenSon >= aktifMesajlar.size - 4 ||
            !listState.canScrollForward) {
            listState.scrollToItem(aktifMesajlar.size - 1, Int.MAX_VALUE)
            kotlinx.coroutines.delay(350)
            if (aktifMesajlar.isNotEmpty())
                listState.scrollToItem(aktifMesajlar.size - 1, Int.MAX_VALUE)
        }
    }

    val kanalModlari by client.kanalModlari.collectAsState()
    val banListesi by client.banListesi.collectAsState()
    val banListesiYukleniyor by client.banListesiYukleniyor.collectAsState()
    val kanalModHatasi by client.kanalModHatasi.collectAsState()
    val kanalListesi by client.kanalListesi.collectAsState()
    val kanalListesiYukleniyor by client.kanalListesiYukleniyor.collectAsState()
    val kanalListesiHata by client.kanalListesiHata.collectAsState()
    // /list komutu da ⋮ -> Kanallar ile ayni diyalogu acar.
    LaunchedEffect(client) {
        client.kanalListesiAcIstekleri.collect {
            kanalArama = ""
            kanallarAcik = true
        }
    }
    // /q nick: dogrudan o nickin penceresine gec.
    LaunchedEffect(client) {
        client.pencereGecisIstekleri.collect { hedef ->
            aktifPencere = hedef
        }
    }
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
    // Bildirimler: ozel mesaj + kanalda nick mention. Gece modunda
    // hic bildirim yok, bildirimler anahtari kapaliysa da yok.
    // O pencere aktifken ve uygulama ondeyken bildirim gelmez.
    // Bildirimde mesaj metni gorunmez; ozelde gonderen nick,
    // mention'da kanal ve gonderen belli olur. Titreşim anahtari
    // aciksa bildirim titrer (kanal ayari degisebilsin diye
    // titresimli/titresimsiz iki kanal kullanilir).
    // Bildirim kuyrugu sirayla islenir; hizli ard arda mesajlarda
    // olay kaybolmaz. Guncel ayar/aktif pencere degerleri
    // rememberUpdatedState ile okunur.
    val guncelGeceModu by androidx.compose.runtime.rememberUpdatedState(geceModu)
    val guncelBildirimlerAcik by
        androidx.compose.runtime.rememberUpdatedState(bildirimlerAcik)
    val guncelTitresim by androidx.compose.runtime.rememberUpdatedState(titresim)
    val guncelAktifPencere by
        androidx.compose.runtime.rememberUpdatedState(aktifPencere)
    val guncelUygulamaOnde by
        androidx.compose.runtime.rememberUpdatedState(uygulamaOnde)
    val guncelKilitli by
        androidx.compose.runtime.rememberUpdatedState(kilitli)
    val guncelAyarlarAcik by
        androidx.compose.runtime.rememberUpdatedState(ayarlarAcik)
    val guncelGirisEkrani by
        androidx.compose.runtime.rememberUpdatedState(girisEkrani)
    LaunchedEffect(client) {
      client.bildirimler.collect { olay ->
        val geceModu = guncelGeceModu
        val bildirimlerAcik = guncelBildirimlerAcik
        // Gece modunda bildirim de titresim de yok. Kullanicinin
        // titresim ayari degismez; gunduze donunce aynen geri gelir.
        val titresim = guncelTitresim && !geceModu
        if (geceModu || !bildirimlerAcik) return@collect
        // Kilit/ayarlar/giris ekranindayken pencere goz onunde
        // degil: bildirim bastirilmaz (gece kurali yukarida).
        if (guncelUygulamaOnde && !guncelKilitli &&
            !guncelAyarlarAcik && !guncelGirisEkrani &&
            olay.pencere.equals(guncelAktifPencere, ignoreCase = true))
            return@collect
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val kanalId = if (titresim) "mesajlar_titresimli" else "mesajlar"
        if (Build.VERSION.SDK_INT >= 26) {
            val kanal = NotificationChannel(kanalId, "Mesajlar",
                NotificationManager.IMPORTANCE_DEFAULT)
            kanal.enableVibration(titresim)
            if (titresim) kanal.vibrationPattern = longArrayOf(0, 200, 100, 200)
            nm.createNotificationChannel(kanal)
        }
        val bildirimId = when {
            olay.notify -> "notify:" + olay.gonderen.lowercase()
            olay.mention -> "mention:" + olay.pencere.lowercase()
            else -> "ozel:" + olay.pencere.lowercase()
        }
        // Dokununca ilgili pencere acilsin: pencere adi intent
        // ekine konur, her pencere icin ayri istek kodu kullanilir
        // ki ekler birbirini ezmesin.
        val acIntent = PendingIntent.getActivity(
            context, bildirimId.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EK_PENCERE, olay.pencere)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val baslik = if (olay.mention) olay.pencere else olay.gonderen
        val metin = when {
            olay.notify -> "Çevrimiçi oldu"
            olay.mention -> "${olay.gonderen} takma adınızı söyledi"
            else -> "Yeni özel mesaj"
        }
        // Notification.Builder(context, kanalId) API 26+; minSdk 24
        // oldugu icin Android 7'de kanalsiz kurucu kullanilir.
        val bildirimKurucu = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(context, kanalId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        val bildirim = bildirimKurucu
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setContentIntent(acIntent)
            .setAutoCancel(true)
            .apply {
                if (titresim) setVibrate(longArrayOf(0, 200, 100, 200))
            }
            .build()
        try { nm.notify(bildirimId.hashCode(), bildirim) }
        catch (_: SecurityException) { }
      }
    }
    // Bildirime dokunulunca istenen pencere aktif olsun. Pencere
    // henuz listede degilse (baglanti yeni kuruluyor olabilir)
    // listeye girince gecilir.
    val acilacakPencere by MainActivity.acilacakPencere.collectAsState()
    LaunchedEffect(acilacakPencere, pencereler) {
        val hedef = acilacakPencere ?: return@LaunchedEffect
        val eslesen = pencereler.firstOrNull {
            it.equals(hedef, ignoreCase = true) }
        if (eslesen != null) {
            aktifPencere = eslesen
            MainActivity.acilacakPencere.value = null
        }
    }
    // Pencere acilinca o pencerenin bekleyen bildirimi kalksin.
    LaunchedEffect(aktifPencere) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        nm.cancel(("ozel:" + aktifPencere.lowercase()).hashCode())
        nm.cancel(("mention:" + aktifPencere.lowercase()).hashCode())
    }
    // Servis + wake lock senkronu: bagli kalmak isteniyorsa (gecici
    // kopmada otomatik yeniden baglanma araligi dahil) tek wake lock
    // tutulur, gunduzde on plan servisi de calisir; gece modunda
    // servis durur (bildirim yok) ama wake lock baglantiyi yasatir.
    // Baglanti istegi bitince (Tum Baglantilari Kes, /quit, Cikis)
    // ikisi de birakilir, "bagli" bildirimi kalmaz. /quit de
    // Tum Baglantilari Kes gibi giris ekranina doner: radyo
    // kapanir, bildirimler temizlenir, ekran bagli gibi durmaz.
    // Gecici kopmada baglantiIstegi acik kaldigi icin (otomatik
    // yeniden baglanma) sohbet ekrani yerinde kalir.
    LaunchedEffect(geceModu, baglantiIstegi) {
        if (baglantiIstegi) {
            BaglantiYasamDongusu.wakeLockAl(context)
            if (geceModu) BaglantiYasamDongusu.geceServisiBaslat(context)
            else BaglantiYasamDongusu.servisBaslat(context)
        } else {
            BaglantiYasamDongusu.hepsiniDurdur(context)
            if (!girisEkrani) {
                radyoKapat()
                bildirimleriTemizle()
                menuAcik = false
                girisEkrani = true
            }
        }
    }

    // Kilit her seyin ustunde: diyaloglar (log, ban listesi vb.)
    // kilitten once cizilirse ayri pencere olarak kilidin ustune
    // cikar. Bu yuzden kilit kontrolu ilk diyalogdan once gelir;
    // acik diyalog durumu korunur ama kilit acilmadan gorunmez.
    if (kilitli) {
        Column(modifier = modifier.fillMaxSize().background(Color.Black).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text("🔒", fontSize = 56.sp)
            Spacer(modifier = Modifier.height(16.dp))
            Text("Uygulama Kilitli", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(value = girilenKilit,
                onValueChange = { girilenKilit = it; kilitHata = false },
                label = { Text("Şifre", color = Color(0xFFB0B0B0)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    cursorColor = Color.White,
                    focusedContainerColor = Color(0xFF222222),
                    unfocusedContainerColor = Color(0xFF222222)),
                modifier = Modifier.fillMaxWidth())
            if (kilitHata) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("Şifre yanlış", color = Color(0xFFFF5252),
                    fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {
                if (girilenKilit == kilitSifre) {
                    kilitli = false; girilenKilit = ""; kilitHata = false
                } else {
                    // Yanlis sifre: uyari goster, alani temizle.
                    kilitHata = true; girilenKilit = ""
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Kilidi Aç") }
        }
        return
    }


    if (seciliKullanici != null) {
        val hedefHam = seciliKullanici!!
        val hedefNick = hedefHam.trim().trimStart('~', '&', '@', '%', '+')
        // Kendi nickine kick/ban/op alma gibi islemler gosterilmez.
        val kendiMi = hedefNick.equals(client.gecerliNick, ignoreCase = true)
        // Yetki suzmesi: aktif kanaldaki kendi prefix'ime gore
        // op gerektiren islemler gizlenir. Seviye: ~=5 &=4 @=3 %=2 +=1
        fun yetkiSeviyesi(ham: String?): Int = when (ham?.firstOrNull()) {
            '~' -> 5; '&' -> 4; '@' -> 3; '%' -> 2; '+' -> 1; else -> 0
        }
        val benimYetkim = yetkiSeviyesi(aktifKullanicilar.firstOrNull {
            it.trimStart('~', '&', '@', '%', '+')
                .equals(client.gecerliNick, ignoreCase = true)
        })
        val hareketler = if (kendiMi) listOf("Whois", "Ping")
        else buildList {
            add("Whois")
            if (benimYetkim >= 2) { add("Kick"); add("Kick/ban"); add("Ban") }
            add("Ping"); add("PV"); add("Davet et")
            add(if (client.yoksayiliyorMu(hedefHam)) "Yoksaymayı kaldır" else "Yoksay")
            add("Bildir")
            if (benimYetkim >= 2) {
                add("Op ver (+o)")
                if (benimYetkim >= 4) { add("Admin ver (+a)"); add("Kurucu ver (+q)") }
                add("Halfop ver (+h)"); add("Voice ver (+v)")
                add("Op al (-o)")
                if (benimYetkim >= 4) { add("Admin al (-a)"); add("Kurucu al (-q)") }
                add("Halfop al (-h)"); add("Voice al (-v)")
            }
        }
        // Baslikta hedef nick, 👑/[SM]/kulaklik ekiyle (kullanici
        // listesindeki gorunumun aynisi).
        val baslikMetni = buildAnnotatedString {
            append("Hareketler: ")
            append(hedefHam.trim())
            val baslikTac = kurucuMu(hedefHam.trim())
            if (baslikTac) append("👑")
            val (baslikSm, baslikDj) = ekSecimi(hedefNick,
                halfopMu(hedefHam.trim()),
                hedefNick.lowercase() in radyoOpNickler &&
                    !(baslikTac && radyoKanaliMi(aktifPencere)))
            if (baslikSm) {
                withStyle(SpanStyle(
                    color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFD4A017),
                    fontWeight = FontWeight.Bold)) { append("[SM]") }
            }
            if (baslikDj) {
                withStyle(SpanStyle(
                    color = if (geceModu) Color(0xFFF48FB1) else Color(0xFF8E24AA),
                    fontWeight = FontWeight.Bold)) { append("🎧") }
            }
        }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { seciliKullanici = null },
            title = { Text(baslikMetni) },
            text = {
                LazyColumn {
                    items(hareketler) { hareket ->
                        Text(hareket, fontSize = (yaziBoyutu + 3).sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                // Kick/ban tek dokunusla degil, onayli.
                                if (hareket == "Kick" || hareket == "Kick/ban" ||
                                        hareket == "Ban") {
                                    onayHareket = hareket to hedefHam
                                } else if (hareket == "Bildir") {
                                    bildirSebebi = ""
                                    bildirHedefi = hedefHam
                                } else if (hareket == "Davet et") {
                                    // Kullanici zaten bu kanalda; ayni
                                    // kanala davet hata veriyordu.
                                    // Hangi kanala davet edilecegi
                                    // secilir.
                                    davetHedefi = hedefHam
                                } else {
                                    client.kullaniciHareketiGonder(
                                        aktifPencere, hedefHam, hareket)
                                    if (hareket == "PV") {
                                        aktifPencere = hedefNick
                                    }
                                }
                                seciliKullanici = null
                            }.padding(vertical = 10.dp, horizontal = 4.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { seciliKullanici = null }) { Text("Kapat") } }
        )
    }

    if (bildirHedefi != null) {
        val bildirNick = bildirHedefi!!.trim()
            .trimStart('~', '&', '@', '%', '+')
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { bildirHedefi = null },
            title = { Text("$bildirNick bildir") },
            text = {
                Column {
                    Text("Sebebi yazın. Bildirim #Operhelp kanalına " +
                        "ve dostyerirc@dostyeri.org adresine e-posta " +
                        "olarak gönderilir.",
                        fontSize = (yaziBoyutu + 3).sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = bildirSebebi,
                        onValueChange = { bildirSebebi = it },
                        label = { Text("Sebep") },
                        modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sebep = bildirSebebi.trim()
                        .ifBlank { "Sebep belirtilmedi" }
                    // 1) IRC: #Operhelp kanalina bildirim.
                    client.mesajVeyaKomutGonder("Sunucu",
                        "/msg #Operhelp [Bildir] $bildirNick " +
                        "($aktifPencere): $sebep")
                    // 2) E-posta uygulamasiyla gonderim.
                    try {
                        val posta = Intent(Intent.ACTION_SENDTO,
                            android.net.Uri.parse(
                                "mailto:dostyerirc@dostyeri.org"))
                        posta.putExtra(Intent.EXTRA_SUBJECT,
                            "DostyeriRC bildirim: $bildirNick")
                        posta.putExtra(Intent.EXTRA_TEXT,
                            "Bildirilen nick: $bildirNick\n" +
                            "Kanal/pencere: $aktifPencere\n" +
                            "Bildiren nick: ${client.gecerliNick}\n" +
                            "Sebep: $sebep")
                        context.startActivity(posta)
                    } catch (_: Exception) {
                        Toast.makeText(context,
                            "E-posta uygulaması bulunamadı; " +
                            "bildirim #Operhelp kanalına gönderildi",
                            Toast.LENGTH_LONG).show()
                    }
                    bildirHedefi = null
                }) { Text("Gönder") }
            },
            dismissButton = {
                TextButton(onClick = { bildirHedefi = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }
    if (pilIzniDiyalogu) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { pilIzniDiyalogu = false },
            title = { Text("Bağlantı düşmesin") },
            text = { Text(
                "Gece modunda telefon, pil tasarrufu için uygulamayı " +
                "uyutup bağlantıyı düşürebilir. İzin verirseniz " +
                "DostyeriRC pil kısıtlamasından muaf olur ve " +
                "bağlantı gece boyu açık kalır. Bildirim gelmez.",
                fontSize = (yaziBoyutu + 3).sp) },
            confirmButton = {
                TextButton(onClick = {
                    pilIzniDiyalogu = false
                    try {
                        val istek = Intent(
                            android.provider.Settings
                                .ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            android.net.Uri.parse(
                                "package:" + context.packageName))
                        context.startActivity(istek)
                    } catch (_: Exception) {
                        try {
                            context.startActivity(Intent(
                                android.provider.Settings
                                    .ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        } catch (_: Exception) { }
                    }
                }) { Text("İzin ver") }
            },
            dismissButton = {
                TextButton(onClick = { pilIzniDiyalogu = false }) {
                    Text("Şimdi değil")
                }
            }
        )
    }
    if (onayHareket != null) {
        val (onaylanacakHareket, onayHedefHam) = onayHareket!!
        val onayHedefNick = onayHedefHam.trim().trimStart('~', '&', '@', '%', '+')
        val onayMetni = when (onaylanacakHareket) {
            "Kick" -> "$onayHedefNick $aktifPencere kanalından atılsın mı?"
            "Kick/ban" -> "$onayHedefNick $aktifPencere kanalından atılıp yasaklansın mı?"
            else -> "$onayHedefNick $aktifPencere kanalında yasaklansın mı?"
        }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { onayHareket = null },
            title = { Text("Onay") },
            text = { Text(onayMetni, fontSize = (yaziBoyutu + 3).sp) },
            confirmButton = {
                TextButton(onClick = {
                    client.kullaniciHareketiGonder(
                        aktifPencere, onayHedefHam, onaylanacakHareket)
                    onayHareket = null
                }) { Text("Evet") }
            },
            dismissButton = {
                TextButton(onClick = { onayHareket = null }) { Text("Hayır") }
            }
        )
    }
    if (davetHedefi != null) {
        val davetNick = davetHedefi!!.trim()
            .trimStart('~', '&', '@', '%', '+')
        val davetKanallari = pencereler.filter {
            it.startsWith("#") || it.startsWith("&") }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { davetHedefi = null },
            title = { Text("$davetNick hangi kanala davet edilsin?") },
            text = {
                if (davetKanallari.isEmpty()) {
                    Text("Davet edecek kanal yok, önce bir kanala girin.",
                        fontSize = (yaziBoyutu + 3).sp)
                } else {
                    LazyColumn {
                        items(davetKanallari) { kanal ->
                            val zatenOrada = kanalKullanicilari[kanal]
                                .orEmpty().any {
                                    it.trimStart('~', '&', '@', '%', '+')
                                        .equals(davetNick, ignoreCase = true)
                                }
                            Text(
                                if (zatenOrada) "$kanal (zaten burada)"
                                else kanal,
                                fontSize = (yaziBoyutu + 3).sp,
                                color = if (zatenOrada)
                                    (if (geceModu) Color(0xFF9E9E9E)
                                     else Color.Gray)
                                else (if (geceModu) Color.White
                                      else Color.Black),
                                modifier = Modifier.fillMaxWidth()
                                    .clickable(enabled = !zatenOrada) {
                                        client.davetEt(davetNick, kanal)
                                        davetHedefi = null
                                    }
                                    .padding(vertical = 10.dp,
                                        horizontal = 4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { davetHedefi = null }) {
                    Text("Kapat") }
            }
        )
    }
    if (pencerelerAcik) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { pencerelerAcik = false },
            title = { Text("Pencereler") },
            text = {
                Column {
                    pencereler.forEach { pencere ->
                        Text(pencere, fontSize = (yaziBoyutu + 3).sp,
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
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { kanalEkleAcik = false },
            title = { Text("Kanala Gir") },
            text = {
                OutlinedTextField(value = yeniKanalText, onValueChange = { yeniKanalText = it },
                        colors = diyalogAlanRenkleri(geceModu),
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
    if (kanallarAcik) {
        val gosterilenKanallar = remember(kanalListesi, kanalArama) {
            kanalListesi
                .filter { kanalArama.isBlank() ||
                    it.ad.contains(kanalArama, ignoreCase = true) ||
                    it.konu.contains(kanalArama, ignoreCase = true) }
                .sortedByDescending { it.kullaniciSayisi }
        }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { kanallarAcik = false },
            title = { Text("Kanallar") },
            text = {
                Column {
                    OutlinedTextField(value = kanalArama,
                        colors = diyalogAlanRenkleri(geceModu),
                        onValueChange = { kanalArama = it },
                        placeholder = { Text("Kanal ara") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    if (kanalListesiHata) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Liste alınamadı, tekrar dene",
                                fontSize = (yaziBoyutu + 1).sp,
                                modifier = Modifier.weight(1f))
                            TextButton(onClick = { client.kanalListesiIste() }) {
                                Text("Yenile")
                            }
                        }
                    } else if (kanalListesiYukleniyor && kanalListesi.isEmpty()) {
                        Text("Kanallar yükleniyor...")
                    } else if (gosterilenKanallar.isEmpty()) {
                        Text(if (kanalListesiYukleniyor) "Kanallar yükleniyor..."
                            else "Kanal bulunamadı")
                    }
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(gosterilenKanallar) { kanal ->
                            Column(modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    client.kanalaKatil(kanal.ad)
                                    aktifPencere = kanal.ad
                                    kanallarAcik = false
                                }.padding(vertical = 8.dp, horizontal = 4.dp)) {
                                Text("${kanal.ad} (${kanal.kullaniciSayisi})",
                                    fontWeight = FontWeight.Bold, fontSize = (yaziBoyutu + 3).sp)
                                if (kanal.konu.isNotBlank()) {
                                    Text(kanal.konu, fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { kanallarAcik = false }) { Text("Kapat") } }
        )
    }
    if (aramaAcik) {
        val eslesenler = remember(aktifMesajlar, aramaMetni) {
            if (aramaMetni.isBlank()) emptyList()
            else aktifMesajlar.withIndex().filter { (_, satir) ->
                (satir.contains(aramaMetni, ignoreCase = true) ||
                    satir.any { it.code < 32 } ||
                    aramaMetni.any { it.code >= 0x2600 }) &&
                    renkliMetin(satir).text
                        .contains(aramaMetni, ignoreCase = true)
            }
        }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { aramaAcik = false },
            title = { Text("Ara: $aktifPencere") },
            text = {
                Column {
                    OutlinedTextField(value = aramaMetni,
                        colors = diyalogAlanRenkleri(geceModu),
                        onValueChange = { aramaMetni = it },
                        placeholder = { Text("Kelime ara") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    if (aramaMetni.isNotBlank()) {
                        Text("${eslesenler.size} sonuç bulundu", fontSize = (yaziBoyutu + 1).sp,
                            color = Color.Gray)
                    }
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(eslesenler, key = { it.index },
                            contentType = { "mesaj" }) { (sira, satir) ->
                            Text(mesajMetni(satir, saatGoster, gecerliNick, aktifGmNickler,
                                geceModu, aktifDjNickler, aktifTacNickler,
                                aktifKalkanNickler),
                                fontSize = yaziBoyutu.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        aramaAcik = false
                                        scope.launch {
                                            listState.animateScrollToItem(sira)
                                        }
                                    }.padding(vertical = 8.dp, horizontal = 4.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { aramaAcik = false }) { Text("Kapat") } }
        )
    }
    if (loglarAcik && seciliLog == null) {
        // Log listesi arka planda (IO) okunur; buyuk logda
        // arayuz donmaz. null = henuz yukleniyor.
        val loglar by produceState<List<LogBilgisi>?>(
            null, logTazeleme) {
            value = null
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) { client.loglariListele() }
        }
        val logGruplari = listOf(
            "Sunucu" to loglar.orEmpty().filter { it.ad == "Sunucu" },
            "Kanallar" to loglar.orEmpty().filter { it.ad.startsWith("#") || it.ad.startsWith("&") },
            "Özel mesajlar" to loglar.orEmpty().filter {
                it.ad != "Sunucu" && !it.ad.startsWith("#") && !it.ad.startsWith("&") }
        ).filter { it.second.isNotEmpty() }
        AlertDialog(
            onDismissRequest = { loglarAcik = false },
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            title = { Text("Loglar") },
            text = {
                if (loglar == null) {
                    Text("Loglar yükleniyor...")
                } else if (loglar!!.isEmpty()) {
                    Text("Kayıtlı log yok")
                } else {
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        logGruplari.forEach { (baslik, grup) ->
                            item {
                                Text(baslik, fontWeight = FontWeight.Bold,
                                    fontSize = (yaziBoyutu + 2).sp, color = Color.Gray,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                            }
                            items(grup) { log ->
                                val kapali = when {
                                    log.ad == "Sunucu" -> !sunucuLoglari
                                    log.ad.startsWith("#") || log.ad.startsWith("&") -> !kanalLoglari
                                    else -> !ozelLoglari
                                }
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            logArama = ""
                                            seciliLog = log.ad
                                        }.padding(vertical = 8.dp, horizontal = 4.dp)) {
                                    Text(log.ad, fontWeight = FontWeight.Bold,
                                        fontSize = (yaziBoyutu + 3).sp, modifier = Modifier.weight(1f))
                                    Text("${log.satirSayisi} satır" +
                                        if (kapali) " • log kapalı" else "",
                                        fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { loglarAcik = false }) { Text("Kapat") } }
        )
    }
    if (loglarAcik && seciliLog != null) {
        val logPencere = seciliLog!!
        // Log arka planda okunur; arama da arka planda ve kisa
        // bir beklemeyle (her tusta tum satirlar ana is
        // parcaciginda yeniden ayristirilmaz).
        val logSatirlari by produceState<List<String>?>(
            null, logPencere, logTazeleme) {
            value = null
            value = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO) { client.logOku(logPencere) }
        }
        val gosterilenLog by produceState<List<String>>(
            emptyList(), logSatirlari, logArama) {
            val satirlar = logSatirlari ?: emptyList()
            if (logArama.isBlank()) {
                value = satirlar
            } else {
                kotlinx.coroutines.delay(150)
                value = kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.Default) {
                    satirlar.filter {
                        renkliMetin(it).text.contains(
                            logArama, ignoreCase = true) }
                }
            }
        }
        AlertDialog(
            onDismissRequest = { seciliLog = null },
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            title = { Text("Log: $logPencere") },
            text = {
                Column {
                    OutlinedTextField(value = logArama,
                        colors = diyalogAlanRenkleri(geceModu),
                        onValueChange = { logArama = it },
                        placeholder = { Text("Logda ara") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    if (logArama.isNotBlank()) {
                        Text("${gosterilenLog.size} sonuç bulundu", fontSize = (yaziBoyutu + 1).sp,
                            color = Color.Gray)
                    }
                    if (logSatirlari == null) {
                        Text("Log yükleniyor...")
                    }
                    val anahtarliLog = remember(gosterilenLog) {
                        anahtarliListe(gosterilenLog) }
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(anahtarliLog, key = { it.first },
                            contentType = { "mesaj" }) { (_, satir) ->
                            Text(mesajMetni(satir, saatGoster, gecerliNick,
                                geceModu = geceModu),
                                fontSize = yaziBoyutu.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .padding(vertical = 3.dp, horizontal = 4.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { logSilOnay = logPencere }) {
                        Text("Sil", color = Color(0xFFC62828))
                    }
                    TextButton(onClick = {
                        val satirlar = logSatirlari ?: return@TextButton
                        scope.launch {
                            try {
                                val metin = kotlinx.coroutines.withContext(
                                    kotlinx.coroutines.Dispatchers.Default) {
                                    satirlar.joinToString("\n") {
                                        renkliMetin(it).text }
                                }
                                val paylas = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT,
                                        "DostyeriRC log: $logPencere")
                                    putExtra(Intent.EXTRA_TEXT, metin)
                                }
                                context.startActivity(
                                    Intent.createChooser(paylas, "Logu paylaş"))
                            } catch (_: Exception) { }
                        }
                    }) { Text("Paylaş") }
                    TextButton(onClick = { seciliLog = null }) { Text("Kapat") }
                }
            }
        )
    }
    if (logSilOnay != null) {
        val silinecek = logSilOnay!!
        AlertDialog(
            onDismissRequest = { logSilOnay = null },
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            title = { Text("Log silinsin mi?") },
            text = { Text("$silinecek logu silinecek. Bu geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    client.logSil(silinecek)
                    logSilOnay = null
                    seciliLog = null
                    logTazeleme++
                }) { Text("Sil", color = Color(0xFFC62828)) }
            },
            dismissButton = {
                TextButton(onClick = { logSilOnay = null }) { Text("Vazgeç") }
            }
        )
    }
    if (kanalAyarlariAcik) {
        val modBilgisi = kanalModlari?.takeIf {
            it.kanal.equals(aktifPencere, ignoreCase = true) }
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { kanalAyarlariAcik = false },
            title = { Text("Kanal ayarları: $aktifPencere") },
            text = {
                Column {
                    if (modBilgisi == null) {
                        Text("Kanal modları yükleniyor...")
                    } else {
                        Text("Mevcut modlar: +" + modBilgisi.modlar.ifBlank { "(yok)" },
                            fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        val modListesi = listOf(
                            'm' to "Moderasyon (sadece yetkililer yazar)",
                            't' to "Konu kilidi (sadece op konu değiştirir)",
                            'n' to "Dışarıdan mesaj yok",
                            'i' to "Davetli (sadece davetle girilir)",
                            's' to "Gizli kanal",
                            'k' to "Kanal şifresi",
                            'l' to "Kullanıcı limiti")
                        LazyColumn(modifier = Modifier.height(360.dp)) {
                            items(modListesi) { (mod, aciklama) ->
                                val acikMi = mod in modBilgisi.modlar
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                            .padding(vertical = 6.dp)) {
                                        Text("+$mod  $aciklama",
                                            fontSize = (yaziBoyutu + 2).sp,
                                            modifier = Modifier.weight(1f))
                                        Switch(checked = acikMi, onCheckedChange = { yeni ->
                                            when (mod) {
                                                'k' -> if (yeni) {
                                                    if (modSifre.isNotBlank())
                                                        client.kanalModuDegistir(
                                                            aktifPencere, mod, true, modSifre.trim())
                                                } else {
                                                    val mevcut = modBilgisi.parametreler['k']
                                                        ?.takeIf { it != "*" } ?: modSifre.trim()
                                                    client.kanalModuDegistir(
                                                        aktifPencere, mod, false, mevcut)
                                                }
                                                'l' -> if (yeni) {
                                                    val limit = modLimit.trim().toIntOrNull()
                                                    if (limit != null && limit > 0)
                                                        client.kanalModuDegistir(
                                                            aktifPencere, mod, true, limit.toString())
                                                } else client.kanalModuDegistir(
                                                    aktifPencere, mod, false)
                                                else -> client.kanalModuDegistir(
                                                    aktifPencere, mod, yeni)
                                            }
                                        })
                                    }
                                    if (mod == 'k') {
                                        OutlinedTextField(value = modSifre,
                                            colors = diyalogAlanRenkleri(geceModu),
                                            onValueChange = { modSifre = it },
                                            placeholder = { Text(
                                                if (acikMi) "Şifreyi kaldırmak için gerekirse buraya yazın"
                                                else "Yeni kanal şifresi") },
                                            visualTransformation =
                                                PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Password),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth())
                                    }
                                    if (mod == 'l') {
                                        OutlinedTextField(value = modLimit,
                                            colors = diyalogAlanRenkleri(geceModu),
                                            onValueChange = { deger ->
                                                modLimit = deger.filter { it.isDigit() } },
                                            placeholder = { Text(
                                                modBilgisi.parametreler['l']
                                                    ?.let { "Mevcut limit: $it" }
                                                    ?: "Kullanıcı limiti (örn. 50)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        Text("Yetkiniz yoksa sunucu değişikliği reddeder.",
                            fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                    }
                    if (kanalModHatasi != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Hata: ${kanalModHatasi!!.second}",
                            color = Color(0xFFC62828),
                            fontSize = (yaziBoyutu + 2).sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { client.kanalModlariIste(aktifPencere) }) {
                        Text("Yenile") }
                    TextButton(onClick = { kanalAyarlariAcik = false }) { Text("Kapat") }
                }
            }
        )
    }
    if (banListesiAcik) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { banListesiAcik = false },
            title = { Text("Ban listesi: $aktifPencere") },
            text = {
                Column {
                    if (banListesiYukleniyor && banListesi.isEmpty()) {
                        Text("Ban listesi yükleniyor...")
                    } else if (banListesi.isEmpty()) {
                        Text("Bu kanalda ban yok")
                    }
                    LazyColumn(modifier = Modifier.height(400.dp)) {
                        items(banListesi) { ban ->
                            Column(modifier = Modifier.fillMaxWidth()
                                .clickable { banKaldirOnay = ban.maske }
                                .padding(vertical = 8.dp, horizontal = 4.dp)) {
                                Text(ban.maske, fontWeight = FontWeight.Bold,
                                    fontSize = (yaziBoyutu + 3).sp)
                                val tarih = if (ban.zaman > 0)
                                    java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",
                                        java.util.Locale("tr"))
                                        .format(java.util.Date(ban.zaman * 1000))
                                else ""
                                Text(listOf(ban.koyan, tarih)
                                    .filter { it.isNotBlank() }.joinToString(" • "),
                                    fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                            }
                        }
                    }
                    if (kanalModHatasi != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Hata: ${kanalModHatasi!!.second}",
                            color = Color(0xFFC62828),
                            fontSize = (yaziBoyutu + 2).sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = { client.banListesiIste(aktifPencere) }) {
                        Text("Yenile") }
                    TextButton(onClick = { banListesiAcik = false }) { Text("Kapat") }
                }
            }
        )
    }
    if (banKaldirOnay != null) {
        val maske = banKaldirOnay!!
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { banKaldirOnay = null },
            title = { Text("Ban kaldırılsın mı?") },
            text = { Text("$maske banı $aktifPencere kanalından kaldırılacak.") },
            confirmButton = {
                TextButton(onClick = {
                    client.banKaldir(aktifPencere, maske)
                    banKaldirOnay = null
                }) { Text("Kaldır", color = Color(0xFFC62828)) }
            },
            dismissButton = {
                TextButton(onClick = { banKaldirOnay = null }) { Text("Vazgeç") }
            }
        )
    }
    if (hakkindaAcik) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { hakkindaAcik = false },
            title = { Text("DostyeriRC") },
            text = { Text("DostYeri.Org sohbet uygulaması\nirc.dostyeri.org") },
            confirmButton = { TextButton(onClick = { hakkindaAcik = false }) { Text("Kapat") } },
            dismissButton = {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW,
                            android.net.Uri.parse(
                                "https://www.dostyeri.org/gizlilik-politikasi/")))
                    } catch (_: Exception) { }
                }) { Text("Gizlilik Politikası") }
            }
        )
    }

    if (paletAcik) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { paletAcik = false },
            title = { Text("Metin düzenle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Önplan rengi")
                    mircRenkleri.chunked(8).forEach { satirRenkler ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            satirRenkler.forEach { renk ->
                                val kod = mircRenkleri.indexOf(renk)
                                val secili = seciliOnRenk == kod
                                Box(modifier = Modifier.size(34.dp)
                                    .background(renk)
                                    .border(if (secili) 3.dp else 1.dp,
                                        if (secili) Pembe else Color.Gray)
                                    .clickable { seciliOnRenk = kod },
                                    contentAlignment = Alignment.Center) {
                                    if (secili) Text("✓", fontWeight = FontWeight.Bold,
                                        color = if (kod in listOf(0, 8, 9, 11, 15))
                                            Color.Black else Color.White)
                                }
                            }
                        }
                    }
                    Text("Arkaplan rengi")
                    mircRenkleri.chunked(8).forEach { satirRenkler ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            satirRenkler.forEach { renk ->
                                val kod = mircRenkleri.indexOf(renk)
                                val secili = seciliArkaRenk == kod
                                Box(modifier = Modifier.size(34.dp)
                                    .background(renk)
                                    .border(if (secili) 3.dp else 1.dp,
                                        if (secili) Pembe else Color.Gray)
                                    .clickable { seciliArkaRenk = kod },
                                    contentAlignment = Alignment.Center) {
                                    if (secili) Text("✓", fontWeight = FontWeight.Bold,
                                        color = if (kod in listOf(0, 8, 9, 11, 15))
                                            Color.Black else Color.White)
                                }
                            }
                        }
                    }
                    Text("Metin düzenleyici")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(
                            Triple("B", seciliKalin) { seciliKalin = !seciliKalin },
                            Triple("U", seciliAltiCizili) { seciliAltiCizili = !seciliAltiCizili },
                            Triple("I", seciliItalik) { seciliItalik = !seciliItalik },
                            Triple("S", seciliUstuCizili) { seciliUstuCizili = !seciliUstuCizili }
                        ).forEach { (harf, secili, tikla) ->
                            Box(modifier = Modifier.size(44.dp)
                                .background(if (secili) Pembe.copy(alpha = 0.18f)
                                    else Color.Transparent)
                                .border(if (secili) 2.dp else 1.dp,
                                    if (secili) Pembe else Color.Gray)
                                .clickable { tikla() },
                                contentAlignment = Alignment.Center) {
                                Text(harf, fontSize = 20.sp,
                                    fontWeight = if (harf == "B")
                                        FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (harf == "I")
                                        FontStyle.Italic else FontStyle.Normal,
                                    textDecoration = when (harf) {
                                        "U" -> TextDecoration.Underline
                                        "S" -> TextDecoration.LineThrough
                                        else -> null
                                    })
                            }
                        }
                    }
                    // Secilen renklerin onizlemesi.
                    Box(modifier = Modifier.fillMaxWidth()
                        .background(seciliArkaRenk?.let { mircRenkleri[it] }
                            ?: if (geceModu) Color.Black else Color.White)
                        .border(1.dp, Color.Gray)
                        .padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text("Önizleme: Merhaba herkese!",
                            fontWeight = if (seciliKalin) FontWeight.Bold
                                else FontWeight.Normal,
                            fontStyle = if (seciliItalik) FontStyle.Italic
                                else FontStyle.Normal,
                            textDecoration = TextDecoration.combine(listOfNotNull(
                                if (seciliAltiCizili) TextDecoration.Underline else null,
                                if (seciliUstuCizili) TextDecoration.LineThrough else null
                            )).takeIf { seciliAltiCizili || seciliUstuCizili },
                            color = seciliOnRenk?.let { mircRenkleri[it] }
                                ?: if (geceModu) Color.White else Color.Black)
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
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,onDismissRequest = { nickSifreKutusu = false },
            title = { Text("Kayıtlı nick") },
            text = { Column {
                Text("Bu nick kayıtlı bir nicktir, lütfen şifrenizi girin.")
                OutlinedTextField(value = girilenNickSifre,
                        colors = diyalogAlanRenkleri(geceModu),
                    onValueChange = { girilenNickSifre = it },
                    label = { Text("Nick şifresi") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation())
            } },
            confirmButton = { TextButton(onClick = {
                client.nickSifresiGonder(girilenNickSifre)
                // Yabanci sunucuda girilen sifre kayitli ana sunucu
                // NickServ sifresini ezmesin.
                if (client.bagliSunucuAnaMi) nickServSifre = girilenNickSifre
                girilenNickSifre = ""; nickSifreKutusu = false
            }) { Text("Gönder") } },
            dismissButton = { TextButton(onClick = { nickSifreKutusu = false }) { Text("Sonra") } })
    }
    if (guncellemeBaglanti.isNotBlank()) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,onDismissRequest = { guncellemeBaglanti = "" },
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
    if (ayarlarAcik) {
        androidx.compose.runtime.CompositionLocalProvider(
            YerelYaziBoyutu provides yaziBoyutu) {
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
                    "irc" -> "IRC Ayarları"
                    else -> "Ayarlar"
                }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()
                .padding(horizontal = 16.dp)) {
                if (ayarKategori == "secim") {
                    listOf("gorunum" to "🎨  Görünüm Ayarları",
                        "gizlilik" to "🔒  Gizlilik Ayarları",
                        "irc" to "💬  IRC Ayarları",
                        "cikis" to "🚪  Çıkış").forEach { (anahtar, baslik) ->
                        item {
                            Text(baslik, fontSize = (yaziBoyutu + 6).sp,
                                color = if (geceModu) Color.White else Color.Black,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        if (anahtar == "cikis") {
                                            radyoKapat()
                                            bildirimleriTemizle()
                                            client.cikisYap()
                                            BaglantiYasamDongusu.hepsiniDurdur(context)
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
                        // NotYeri yalnizca kilit aktifken (acik +
                        // sifre var); kilit kapaninca simge
                        // DostyeriRC'ye doner, gece modu etkilemez.
                        ikonNotYeriYap(it && kilitSifre.isNotBlank())
                        if (it && kilitSifre.isBlank()) {
                            // Sifresiz kilit devreye girmez; kullanici
                            // korundugunu sanmasin.
                            Toast.makeText(context,
                                "Kilit şifresi yok; şifre belirlemeden " +
                                "uygulama kilidi çalışmaz.",
                                Toast.LENGTH_LONG).show()
                        }
                    } }
                    if (kilitAcik && kilitSifre.isBlank()) {
                        item { Text(
                            "Kilit şifresi yok; şifre belirlemeden " +
                            "uygulama kilidi çalışmaz, uygulama " +
                            "şifresiz açılır.",
                            fontSize = (yaziBoyutu + 1).sp,
                            color = Color(0xFFC62828),
                            modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                    item { AyarAlan("Kilit şifresi (yeni)", yeniKilit, geceModu, sifre = true) { yeniKilit = it } }
                    item { Button(onClick = {
                        if (yeniKilit.isNotBlank()) {
                            val sifreli = Guvenlik.sifrele(yeniKilit)
                            if (sifreli == null) {
                                Toast.makeText(context,
                                    "Şifre güvenli kaydedilemedi; düz metin olarak da saklanmadı.",
                                    Toast.LENGTH_LONG).show()
                            } else {
                                kilitSifre = yeniKilit
                                kilitAcik = true
                                prefs.edit().putString("kilitSifre", sifreli)
                                    .putBoolean("kilitAcik", true).apply()
                                ikonNotYeriYap(true)
                                yeniKilit = ""
                            }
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
                    item { AyarAnahtar("Titreşim", titresim, geceModu) {
                        titresim = it
                        prefs.edit().putBoolean("titresim", it).apply()
                    } }
                }
                if (ayarKategori == "irc") {
                item { AyarBaslik("Takma isim") }
                item { AyarAlan("Takma isim", nick, geceModu) { nick = it } }
                item { AyarAlan("Yedek nick (nick doluysa)", yedekNick, geceModu) { yedekNick = it } }
                item { AyarAnahtar("Nick boşalınca geri al", nickGeriAlAcik, geceModu) {
                    nickGeriAlAcik = it
                    prefs.edit().putBoolean("nickGeriAl", it).apply()
                } }
                item { AyarBaslik("Notify listesi") }
                item { AyarAlan("Takip edilecek nickler (virgülle)", notifyNickler, geceModu) {
                    notifyNickler = it
                } }
                item { Text("Bu nickler çevrimiçi olunca haber verilir.",
                    fontSize = (yaziBoyutu + 1).sp, color = Color.Gray,
                    modifier = Modifier.padding(vertical = 4.dp)) }
                item { AyarAnahtar("Kick olunca kanala geri gir", kickGeriGirAcik, geceModu) {
                    kickGeriGirAcik = it
                    prefs.edit().putBoolean("kickGeriGir", it).apply()
                } }
                item { AyarBaslik("Otomatik away") }
                item { AyarAnahtar("Otomatik away açık", otoAwayAcik, geceModu) {
                    otoAwayAcik = it
                    prefs.edit().putBoolean("otoAway", it).apply()
                } }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Away süresi: $otoAwayDakika dakika", modifier = Modifier.weight(1f),
                            color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 4).sp)
                        listOf(5, 10, 15, 30).forEach { dk ->
                            TextButton(onClick = {
                                otoAwayDakika = dk
                                prefs.edit().putInt("otoAwayDakika", dk).apply()
                            }) {
                                Text("$dk", fontWeight = if (otoAwayDakika == dk)
                                    FontWeight.Bold else FontWeight.Normal,
                                    color = if (otoAwayDakika == dk) Pembe
                                        else if (geceModu) Color.White else Color.Black)
                            }
                        }
                    }
                }
                item { AyarBaslik("Sunucular") }
                item { AyarAlan("Adres", sunucuAdres, geceModu) { sunucuAdres = it } }
                item { AyarAlan("Port", sunucuPort, geceModu) { sunucuPort = it.filter { c -> c.isDigit() } } }
                item { AyarAlan("Şifre (sunucu)", sunucuSifre, geceModu, sifre = true) { sunucuSifre = it } }
                item { AyarAnahtar("Güvenli bağlantı (SSL)", sslKullan, geceModu) {
                    sslKullan = it
                    // Varsayilan port cifti kendiliginden degissin;
                    // kullanicinin elle yazdigi ozel port ezilmez.
                    if (it && (sunucuPort == "6667" || sunucuPort.isBlank()))
                        sunucuPort = "6697"
                    else if (!it && (sunucuPort == "6697" || sunucuPort.isBlank()))
                        sunucuPort = "6667"
                } }
                item { AyarBaslik("Kimlik doğrulama") }
                item { AyarAlan("NickServ şifresi", nickServSifre, geceModu, sifre = true) { nickServSifre = it } }
                item { AyarAlan("Oper nick", operNick, geceModu) { operNick = it } }
                item { AyarAlan("Oper şifresi", operSifre, geceModu, sifre = true) { operSifre = it } }
                item { AyarAlan("Özel IRC komutları (satır satır)", ozelKomutlar, geceModu,
                        sifre = true, cokSatirli = true) { ozelKomutlar = it } }
                item { AyarBaslik("Kanallar") }
                item { AyarAlan("Otomatik girilecek kanallar (virgülle)", otoKanallar, geceModu) { otoKanallar = it } }
                item { AyarBaslik("IRC") }
                item { AyarAnahtar("Giriş, ayrılma ve çıkış mesajlarını göster", girisCikisGoster, geceModu) {
                    girisCikisGoster = it
                    prefs.edit().putBoolean("girisCikisGoster", it).apply()
                } }
                item { AyarAnahtar("Zaman damgası göster", saatGoster, geceModu) {
                    saatGoster = it
                    prefs.edit().putBoolean("saatGoster", it).apply()
                } }
                }
                if (ayarKategori == "gorunum") {
                item { AyarBaslik("Görünüm") }
                item { Text("Renk teması", fontSize = (yaziBoyutu + 4).sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 8.dp)) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)) {
                        listOf(0xFF1479A8L, 0xFF2E7D32L, 0xFF6A1B9AL, 0xFFC62828L,
                            0xFFEF6C00L, 0xFF00838FL, 0xFF283593L, 0xFF4E342EL,
                            0xFF000000L).forEach { kod ->
                            Box(modifier = Modifier.size(32.dp).background(Color(kod))
                                .border(if (temaRengi == Color(kod)) 3.dp else 1.dp,
                                    if (temaRengi == Color(kod)) Color(0xFFFF4081) else Color.Gray)
                                .clickable {
                                    temaRengi = Color(kod)
                                    prefs.edit().putLong("temaRengi", kod).apply()
                                })
                        }
                    }
                }
                item { Text("Sohbet arka planı", fontSize = (yaziBoyutu + 4).sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 8.dp)) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)) {
                        // Renkli palet: ust sira acik renkler, alt
                        // sira koyu renkler (gri skala degil).
                        listOf(0xFFFFFFFFL, 0xFFFFF8E1L, 0xFFFFF3E0L, 0xFFE8F5E9L,
                            0xFFE3F2FDL, 0xFFFCE4ECL, 0xFFEDE7F6L, 0xFFE0F2F1L,
                            0xFF10222EL, 0xFF1A237EL, 0xFF1B5E20L, 0xFF4A148CL,
                            0xFF880E4FL, 0xFF3E2723L, 0xFF004D40L, 0xFF000000L)
                            .chunked(8).forEach { sira ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                sira.forEach { kod ->
                                    Box(modifier = Modifier.size(32.dp).background(Color(kod))
                                        .border(if (sohbetArkaRengi == Color(kod)) 3.dp else 1.dp,
                                            if (sohbetArkaRengi == Color(kod)) Color(0xFFFF4081) else Color.Gray)
                                        .clickable {
                                            sohbetArkaRengi = Color(kod)
                                            prefs.edit().putLong("sohbetArkaRengi", kod).apply()
                                        })
                                }
                            }
                        }
                    }
                }
                item { Text("Kullanıcı listesi arka planı", fontSize = (yaziBoyutu + 4).sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 8.dp)) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)) {
                        // Renkli palet: ust sira acik renkler, alt
                        // sira koyu renkler (gri skala degil).
                        listOf(0xFFFFFFFFL, 0xFFFFF8E1L, 0xFFFFF3E0L, 0xFFE8F5E9L,
                            0xFFE3F2FDL, 0xFFFCE4ECL, 0xFFEDE7F6L, 0xFFE0F2F1L,
                            0xFF10222EL, 0xFF1A237EL, 0xFF1B5E20L, 0xFF4A148CL,
                            0xFF880E4FL, 0xFF3E2723L, 0xFF004D40L, 0xFF000000L)
                            .chunked(8).forEach { sira ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                sira.forEach { kod ->
                                    Box(modifier = Modifier.size(32.dp).background(Color(kod))
                                        .border(if (kullaniciArkaRengi == Color(kod)) 3.dp else 1.dp,
                                            if (kullaniciArkaRengi == Color(kod)) Color(0xFFFF4081) else Color.Gray)
                                        .clickable {
                                            kullaniciArkaRengi = Color(kod)
                                            prefs.edit().putLong("kullaniciArkaRengi", kod).apply()
                                        })
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Gece modu (gizli, bildirimsiz)", modifier = Modifier.weight(1f),
                            color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 4).sp)
                        Switch(checked = geceModu, onCheckedChange = { acik ->
                            geceModuDegistir(acik)
                        })
                    }
                }
                if (geceModu && kilitSifre.isBlank()) {
                    item { Text(
                        "Kilit şifresi yok; gece modunda uygulama şifresiz açılır. " +
                        "Gizlilik ayarlarından kilit şifresi belirleyin.",
                        fontSize = (yaziBoyutu + 1).sp, color = Color(0xFFC62828),
                        modifier = Modifier.padding(vertical = 4.dp)) }
                }
                item { AyarAnahtar("Kullanıcı listesi açık", kullanicilarAcik, geceModu) {
                    kullaniciPaneliniAyarla(it)
                } }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                        Text("Yazı tipi boyutu: $yaziBoyutu", modifier = Modifier.weight(1f),
                            color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 4).sp)
                        TextButton(onClick = { if (yaziBoyutu > 10) { yaziBoyutu--; prefs.edit().putInt("yaziBoyutu", yaziBoyutu).apply() } }) { Text("A-") }
                        TextButton(onClick = { if (yaziBoyutu < 22) { yaziBoyutu++; prefs.edit().putInt("yaziBoyutu", yaziBoyutu).apply() } }) { Text("A+") }
                    }
                }
                item { AyarBaslik("Log ayarları") }
                // Anahtari kapatmak eski loglari silmez; sadece yeni
                // kayit durur. Kapatmadan once bellekteki son satirlar
                // kayda tazelenir. Silme sadece Loglar ekranindan,
                // onayli Sil ile olur.
                item { AyarAnahtar("Kanal logları", kanalLoglari, geceModu) {
                    if (!it) client.loglariTazele()
                    kanalLoglari = it
                    prefs.edit().putBoolean("kanalLoglari", it).apply()
                } }
                item { AyarAnahtar("Özel mesaj logları", ozelLoglari, geceModu) {
                    if (!it) client.loglariTazele()
                    ozelLoglari = it
                    prefs.edit().putBoolean("ozelLoglari", it).apply()
                } }
                item { AyarAnahtar("Sunucu logları", sunucuLoglari, geceModu) {
                    if (!it) client.loglariTazele()
                    sunucuLoglari = it
                    prefs.edit().putBoolean("sunucuLoglari", it).apply()
                } }
                item {
                    TextButton(onClick = {
                        client.loglariTazele()
                        seciliLog = null
                        loglarAcik = true
                    }) { Text("📜 Logları gör", fontSize = (yaziBoyutu + 4).sp) }
                }
                }
                if (ayarKategori == "irc") {
                item { AyarBaslik("Ağ") }
                item { Text("Otomatik yeniden bağlanma açık", fontSize = (yaziBoyutu + 4).sp,
                    color = if (geceModu) Color.White else Color.Black,
                    modifier = Modifier.padding(vertical = 10.dp)) }
                item { AyarBaslik("Dosya transferi") }
                item { Text("Henüz desteklenmiyor", fontSize = (yaziBoyutu + 4).sp, color = Color.Gray,
                    modifier = Modifier.padding(vertical = 10.dp)) }
                }
            }
            if (ayarKategori == "irc") {
                Row(modifier = Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.End) {
                    Button(onClick = {
                        val kaydedildi = ircAyarlariniKaydet(senkron = true)
                        Toast.makeText(context,
                            if (kaydedildi) "Ayarlar kaydedildi"
                            else "Ayarlar güvenli kaydedilemedi; şifreler düz metin olarak da saklanmadı.",
                            if (kaydedildi) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                    }) { Text("Kaydet") }
                }
            }
        }
        }
        return
    }

    if (sunucuDialog) {
        AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,
            onDismissRequest = { sunucuDialog = false },
            title = { Text("Sunucu adresi") },
            text = {
                OutlinedTextField(value = girilenSunucu, onValueChange = { girilenSunucu = it },
                        colors = diyalogAlanRenkleri(geceModu),
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    val hedef = girilenSunucu.trim()
                    if (hedef.isBlank()) {
                        Toast.makeText(context, "Sunucu adresini yazın",
                            Toast.LENGTH_SHORT).show()
                    } else {
                        // Kayitli ana adres ezilmez: sifrelerin hangi
                        // sunucuya gidecegi buna gore belli olur.
                        geciciSunucu = hedef
                        sunucuDialog = false
                        baglanmayaBasla(hedef)
                    }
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
                        geceModuDegistir(!geceModu)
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
                onClick = { baglanmayaBasla(
                    geciciSunucu.ifBlank { sunucuAdres }) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
            ) { Text("Bağlan") }
            Spacer(modifier = Modifier.height(12.dp))
            BaglantiDurumYazisi(client, geceModu, pingli = false)
            if (radyoCaliyor || radyoYukleniyor) {
                // Giris ekraninda da radyo durdurulabilsin.
                TextButton(onClick = { radyoKapat() }) {
                    Text(if (radyoYukleniyor) "Radyo Yükleniyor... (iptal)"
                         else "Radyo Kapat",
                        fontSize = (yaziBoyutu + 3).sp, color = temaRengi)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text("Farklı bir sunucuya bağlan", fontSize = (yaziBoyutu + 4).sp, color = temaRengi,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { girilenSunucu = ""; sunucuDialog = true }
                    .padding(vertical = 8.dp))
            if (geciciSunucu.isNotBlank()) {
                Text("Seçilen sunucu: $geciciSunucu", fontSize = 15.sp, color = Color.Gray)
                Text("DostYeri.Org'a dön", fontSize = 15.sp, color = temaRengi,
                    modifier = Modifier.clickable { geciciSunucu = "" }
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

    // Klavye acilinca pencere zaten klavye kadar kuculur; mesaj
    // girisi klavyenin hemen ustunde durur. Buraya ayrica
    // imePadding eklenirse klavye yuksekligi ikinci kez sayilir
    // ve giris ile klavye arasinda kocaman bos alan kalir
    // (Ali'nin fotografi, 2026-12-20).
    Column(modifier = modifier.fillMaxSize()
        .background(if (geceModu) Color.Black else Color.White)) {
        // Üst bar
        Row(
            modifier = Modifier.fillMaxWidth().background(if (geceModu) Color(0xFF10222E) else temaRengi)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DostYeri.Org", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                BaglantiDurumYazisi(client, geceModu, pingli = true)
            }
            Text("+", color = Color.White, fontSize = 28.sp,
                modifier = Modifier.clickable { kanalEkleAcik = true }.padding(horizontal = 14.dp, vertical = 6.dp))
            Box {
                Text("⋮", color = Color.White, fontSize = 26.sp,
                    modifier = Modifier.clickable { menuAcik = true }.padding(horizontal = 12.dp, vertical = 6.dp))
                DropdownMenu(expanded = menuAcik, onDismissRequest = { menuAcik = false },
                        containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White) {
                    DropdownMenuItem(text = { Text(when {
                            radyoYukleniyor -> "Radyo Yükleniyor... (iptal)"
                            radyoCaliyor -> "Radyo Kapat"
                            else -> "Radyo Aç"
                        }, color = if (geceModu) Color.White else Color.Black,
                        fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        if (radyoCaliyor || radyoYukleniyor) radyoKapat() else radyoAc(); menuAcik = false
                    })
                    if (radyoCaliyor || radyoYukleniyor) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text("🔊 Radyo sesi", color = if (geceModu) Color.White else Color.Black,
                                fontSize = (yaziBoyutu + 1).sp)
                            Slider(value = radyoSes, onValueChange = {
                                radyoSes = it
                                prefs.edit().putFloat("radyoSes", it).apply()
                                try {
                                    (RadyoTutucu.player ?: radyoPlayer)
                                        ?.setVolume(it, it)
                                } catch (_: Exception) { }
                            }, modifier = Modifier.width(200.dp))
                        }
                    }
                    DropdownMenuItem(text = { Text("Kullanıcılar", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        kullaniciPaneliniAyarla(!kullanicilarAcik)
                        menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Pencereler", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        pencerelerAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Kanallar", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        menuAcik = false
                        kanalArama = ""
                        kanallarAcik = true
                        client.kanalListesiIste()
                    })
                    DropdownMenuItem(text = { Text("Ara", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        menuAcik = false
                        aramaMetni = ""
                        aramaAcik = true
                    })
                    if (aktifPencere.startsWith("#") || aktifPencere.startsWith("&")) {
                        DropdownMenuItem(text = { Text("Kanal ayarları", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                            menuAcik = false
                            modSifre = ""
                            modLimit = ""
                            kanalAyarlariAcik = true
                            client.kanalModlariIste(aktifPencere)
                        })
                        DropdownMenuItem(text = { Text("Ban listesi", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                            menuAcik = false
                            banListesiAcik = true
                            client.banListesiIste(aktifPencere)
                        })
                    }
                    DropdownMenuItem(text = { Text("Tüm Bağlantıları Kes", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        radyoKapat()
                        bildirimleriTemizle()
                        client.baglantiyiKes()
                        BaglantiYasamDongusu.hepsiniDurdur(context)
                        girisEkrani = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Ayarlar", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        ayarKategori = "secim"; ayarlarAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Hakkında...", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        hakkindaAcik = true; menuAcik = false
                    })
                    DropdownMenuItem(text = { Text("Çıkış", color = if (geceModu) Color.White else Color.Black, fontSize = (yaziBoyutu + 3).sp) }, onClick = {
                        menuAcik = false
                        radyoKapat()
                        bildirimleriTemizle()
                        client.cikisYap()
                        BaglantiYasamDongusu.hepsiniDurdur(context)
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
        // Tek toplayici: her parmak hareketinde yeni coroutine
        // baslatmak yerine kayma akisi dinlenir; 1 pikselden kucuk
        // degisimler sekme cubugunu yeniden yerlesime zorlamaz.
        LaunchedEffect(aktifPencere) {
            var sonHedefX = Int.MIN_VALUE
            snapshotFlow { kayma }.collect { guncelKayma ->
                val basX = sekmeBasX
                val sira = pencereler.indexOf(aktifPencere)
                if (guncelKayma != 0f && basX != null && sira >= 0 &&
                    toplamGenisligi > 0) {
                    val mesafe = if (guncelKayma < 0) sekmeMesafeIleri
                        else sekmeMesafeGeri
                    if (mesafe > 0f) {
                        val hedefX = (basX + guncelKayma /
                            toplamGenisligi * mesafe).toInt()
                        if (kotlin.math.abs(hedefX - sonHedefX) >= 1) {
                            sonHedefX = hedefX
                            sekmeDurumu.scrollToItem(sira, -hedefX)
                        }
                    }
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
            // Secilen arka planlar (gece modu kendi koyu zeminini korur);
            // koyu zemin secilirse yazi rengi de aciga doner.
            val sohbetZemin = if (geceModu) Color.Black else sohbetArkaRengi
            val sohbetKoyu = geceModu ||
                (0.299f * sohbetArkaRengi.red + 0.587f * sohbetArkaRengi.green +
                    0.114f * sohbetArkaRengi.blue) < 0.5f
            val kullaniciZemin = if (geceModu) Color(0xFF1A1A1A) else kullaniciArkaRengi
            val kullaniciKoyu = geceModu ||
                (0.299f * kullaniciArkaRengi.red + 0.587f * kullaniciArkaRengi.green +
                    0.114f * kullaniciArkaRengi.blue) < 0.5f
        LazyRow(state = sekmeDurumu, modifier = Modifier.fillMaxWidth().background(if (geceModu) Color(0xFF10222E) else temaRengi)) {
            items(pencereler, key = { it },
                contentType = { "sekme" }) { pencere ->
                Column(
                    modifier = Modifier.combinedClickable(onClick = { aktifPencere = pencere }, onLongClick = { if (pencere != "Sunucu") client.pencereKapat(pencere) })
                        // Kanal isimleri bir tik kucuk ve biraz yukarida;
                        // bar kisalinca sohbet alanina daha cok yer kalir.
                        // Yatay bosluk aynen korunur, isimler karismaz.
                        .padding(start = 16.dp, end = 16.dp, top = 3.dp, bottom = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Seth sekmesi: afilli egik altin yazi; vurgu/okunmamis
                    // renkleri oncelikli kalir.
                    val sethSekmesi = pencere.equals("Seth", ignoreCase = true)
                    // Ozel penceresi olan halfop (%) kullaniciya sekmede
                    // sari [SM] eki (herhangi bir kanalda % ise).
                    val ozelSekme = !pencere.startsWith("#") &&
                        !pencere.startsWith("&") && pencere != "Sunucu"
                    // G-Bot ozel sekmesinde 🎧/[SM] yerine 🛡️
                    // kalkan, tek isaret (Ali, 2026-12-19).
                    val gBotSekmesi = ozelSekme &&
                        pencere.equals("G-Bot", ignoreCase = true)
                    val (smSekmesi, djSekmesi) = if (ozelSekme && !gBotSekmesi)
                        ekSecimi(pencere,
                            pencere.lowercase() in tumHalfopNickler,
                            pencere.lowercase() in radyoOpNickler)
                    else false to false
                    // Ozel penceresi olan radyo op'una sekmede 🎧 eki
                    // (#Radyo'da op ise; [SM] ile ayni kapsam).
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pencere, fontWeight = FontWeight.Bold,
                        fontSize = if (sethSekmesi) (yaziBoyutu + 2).sp else yaziBoyutu.sp,
                        fontFamily = if (sethSekmesi) FontFamily.Cursive else null,
                        fontStyle = if (sethSekmesi) FontStyle.Italic else null,
                        // Sekme renkleri: nick mention yesil, yeni mesaj
                        // (kanal/ozel) belirgin kirmizi, sadece giris/cikis
                        // amber, yazi yoksa beyaz (Seth altin egik).
                        color = when {
                                vurgulu.contains(pencere) -> Color(0xFF76FF03)
                                okunmamis.contains(pencere) ->
                                    if (geceModu) Color(0xFFFF6B6B) else Color(0xFFFF4757)
                                girisler.contains(pencere) -> Color(0xFFFFC107)
                                sethSekmesi -> Color(0xFFFFD778)
                                else -> Color.White
                            })
                    if (smSekmesi) {
                        Text("[SM]", fontWeight = FontWeight.Bold, fontSize = (yaziBoyutu - 2).sp,
                            color = if (geceModu) Color(0xFFFFD54F) else Color(0xFFFFD54F))
                    }
                    if (djSekmesi) {
                        Text("🎧", fontSize = (yaziBoyutu - 2).sp)
                    }
                    if (gBotSekmesi) {
                        Text("🛡️", fontSize = (yaziBoyutu - 2).sp)
                    }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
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
        // Kaydirma yonu ve komsu pencere. Gecis (parmak surukleme +
        // tamamlama/geri donme animasyonu) surerken kullanici
        // bolumu kapatilir: sayfalar tam ve sabit genislikte kayar,
        // yazilar gecis boyunca yeniden dizilmez, iki kanal ic ice
        // gorunmez (Ali, 2026-12-20: AndroIRC gibi temiz gecis).
        // derivedStateOf: kayma her karede degisse de bu deger
        // sadece gecis baslayip biterken degisir, ekran her karede
        // yeniden kurulmaz.
        val gecisSuruyor by remember {
            derivedStateOf { kayma != 0f }
        }
        val kaymaYonu by remember {
            derivedStateOf {
                when {
                    kayma < -1f -> -1
                    kayma > 1f -> 1
                    else -> 0
                }
            }
        }
        val siraSimdi = pencereler.indexOf(aktifPencere)
        val komsu = when {
            kaymaYonu < 0 && siraSimdi >= 0 && siraSimdi < pencereler.lastIndex ->
                pencereler[siraSimdi + 1]
            kaymaYonu > 0 && siraSimdi > 0 -> pencereler[siraSimdi - 1]
            else -> null
        }
        // Mesajlar + kullanıcılar
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
            .onSizeChanged { toplamGenisligi = it.width }
            .background(sohbetZemin)) {
            if (komsu != null && toplamGenisligi > 0) {
                // Onizleme satirlari bir kez islenir; parmak
                // hareket ettikce satirlar yeniden ayristirilmaz.
                val komsuSatirlari = pencereMesajlari[komsu].orEmpty()
                val komsuMetinleri = remember(komsu, komsuSatirlari,
                    saatGoster, gecerliNick, sohbetKoyu) {
                    val gm = gmNickleri(komsu)
                    val dj = djNickleri(komsu)
                    val tac = tacNickleri(komsu)
                    val kalkan = kalkanNickleri(komsu)
                    komsuSatirlari.takeLast(50).map { satir ->
                        mesajMetni(satir, saatGoster, gecerliNick,
                            gm, sohbetKoyu, dj, tac, kalkan)
                    }
                }
                // Onizleme, gercek mesaj listesiyle ayni bicimde ve
                // SON mesaja cipali cizilir (Ali, 2026-12-20:
                // kaydirirken gelecek pencerenin ilk giris bolumu
                // gorunuyor, bitince son mesaja sicriyordu). Eski
                // Column tasinca ustten baslayip son satirlari
                // alttan kirpiyordu. Burada liste dogrudan son
                // ogede, en dipte acilir: icerik ekrandan uzunsa
                // son mesaj alt kenarda durur ve ustten kirpilir,
                // az mesaj varsa gercek listedeki gibi ustten
                // baslar. Gecis bitince sicrama olmaz. Kanal adi
                // basligi yok; sekme zaten gosteriyor, baslik ilk
                // satirla ust uste biniyordu. Kullanici listesi
                // onizlemede de cizilmez, sayfa tam genislik kayar.
                val komsuListeDurumu = remember(komsu,
                    komsuMetinleri.size) {
                    LazyListState(
                        firstVisibleItemIndex =
                            (komsuMetinleri.size - 1).coerceAtLeast(0),
                        firstVisibleItemScrollOffset = Int.MAX_VALUE)
                }
                val anahtarliKomsu = remember(komsuMetinleri) {
                    anahtarliListe(komsuMetinleri) }
                Box(modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        translationX = kayma +
                            if (kaymaYonu < 0) toplamGenisligi.toFloat()
                            else -toplamGenisligi.toFloat()
                    }
                    .background(sohbetZemin)) {
                    if (komsuMetinleri.isEmpty()) {
                        if (!komsu.equals("Seth", ignoreCase = true)) {
                            Text("Henüz mesaj yok", color = Color.Gray,
                                fontSize = (yaziBoyutu + 2).sp,
                                modifier = Modifier.align(Alignment.Center))
                        }
                    } else {
                        LazyColumn(
                            state = komsuListeDurumu,
                            userScrollEnabled = false,
                            modifier = Modifier.fillMaxSize()
                                .padding(horizontal = 8.dp)
                        ) {
                            items(anahtarliKomsu, key = { it.first },
                                contentType = { "mesaj" }) { (_, satirMetni) ->
                                Text(satirMetni,
                                    fontSize = yaziBoyutu.sp,
                                    lineHeight = (yaziBoyutu * 1.15f).sp,
                                    color = if (sohbetKoyu)
                                        Color(0xFFE0E0E0) else Color.Black,
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(vertical = 1.dp))
                            }
                        }
                    }
                }
            }
        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight().clipToBounds()
                .pointerInput(pencereler, aktifPencere) {
                    var toplamKayma = 0f
                    var sonZaman = 0L
                    var sonKonum = 0f
                    var hiz = 0f
                    // Her harekette liste taranmasin diye sira surukleme
                    // basinda bir kez bulunur.
                    var suruklemeSirasi = -1
                    var ileriKomsuVar = false
                    var geriKomsuVar = false
                    fun yerineDon() {
                        val baslangic = kayma
                        kaymaAnimasyonu?.cancel()
                        kaymaAnimasyonu = scope.launch {
                            Animatable(baslangic).animateTo(0f, tween(200)) { kayma = value }
                            kayma = 0f
                        }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { baslangic ->
                            kaymaAnimasyonu?.cancel()
                            toplamKayma = kayma
                            suruklemeSirasi = pencereler.indexOf(aktifPencere)
                            ileriKomsuVar = suruklemeSirasi >= 0 &&
                                suruklemeSirasi < pencereler.lastIndex
                            geriKomsuVar = suruklemeSirasi > 0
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
                                    if (toplamGenisligi > 0)
                                        kayma / toplamGenisligi * mevcutMesafe else 0f
                            } else {
                                sekmeBasX = null
                            }
                        },
                        onDragEnd = {
                            val genislik = toplamGenisligi.toFloat()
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
                                    Animatable(baslangic).animateTo(bitis, tween(180)) { kayma = value }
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
                        val komsuVar = if (toplamKayma < 0)
                            ileriKomsuVar else geriKomsuVar
                        // Ilk/son pencerede o yone kaydirma direncli olur.
                        kayma = if (komsuVar) toplamKayma
                            else (toplamKayma * 0.3f).coerceIn(-120.dp.toPx(), 120.dp.toPx())
                        degisim.consume()
                    }
                }) {
            Box(modifier = Modifier.fillMaxSize()
                .graphicsLayer { translationX = kayma }
                .background(sohbetZemin)) {
            // Silik celenkli Seth filigrani SADECE Seth ozel penceresinde;
            // kanallarda ve diger ozel pencerelerde asla gorunmez.
            // Kalp susleri yok: yazinin etrafinda defne celengi cizilir.
            // Celenk cok soluk (alpha 0.03, belli belirsiz); ortadaki
            // yazi eski el yazisi tarzinda ve eski soluklugunda
            // (alpha 0.10) aynen kalir, gece/gunduz ayni.
            if (aktifPencere.equals("Seth", ignoreCase = true)) {
                val filigranRengi = (if (geceModu) Color.White else temaRengi)
                    .copy(alpha = 0.10f)
                val celenkRengi = (if (geceModu) Color.White else temaRengi)
                    .copy(alpha = 0.03f)
                Box(modifier = Modifier.align(Alignment.Center)
                    .size(width = 290.dp, height = 210.dp),
                    contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val merkezX = size.width / 2f
                        val merkezY = size.height / 2f
                        val yaricapX = size.width * 0.42f
                        val yaricapY = size.height * 0.42f
                        val dalKalinligi = size.width * 0.008f
                        // Sol ve sag defne dallari (ustte ve altta acik)
                        drawArc(color = celenkRengi, startAngle = 82f,
                            sweepAngle = 176f, useCenter = false,
                            topLeft = Offset(merkezX - yaricapX,
                                merkezY - yaricapY),
                            size = Size(yaricapX * 2f, yaricapY * 2f),
                            style = Stroke(width = dalKalinligi))
                        drawArc(color = celenkRengi, startAngle = 282f,
                            sweepAngle = 176f, useCenter = false,
                            topLeft = Offset(merkezX - yaricapX,
                                merkezY - yaricapY),
                            size = Size(yaricapX * 2f, yaricapY * 2f),
                            style = Stroke(width = dalKalinligi))
                        // Yapraklar: dal boyunca kucuk elipsler
                        val yaprakGenislik = size.width * 0.11f
                        val yaprakYukseklik = size.width * 0.038f
                        val solAcilar = listOf(88f, 106f, 124f, 142f, 160f,
                            178f, 196f, 214f, 232f, 250f)
                        val sagAcilar = listOf(92f, 74f, 56f, 38f, 20f,
                            2f, -16f, -34f, -52f, -70f)
                        for (aci in solAcilar + sagAcilar) {
                            val radyan = Math.toRadians(aci.toDouble())
                            val yaprakX = merkezX +
                                (yaricapX * kotlin.math.cos(radyan)).toFloat()
                            val yaprakY = merkezY +
                                (yaricapY * kotlin.math.sin(radyan)).toFloat()
                            // Yaprak, dala capraz disa dogru donsun
                            val donus = if (aci > 90f && aci < 270f)
                                aci - 55f else aci + 55f
                            rotate(degrees = donus,
                                pivot = Offset(yaprakX, yaprakY)) {
                                drawOval(color = celenkRengi,
                                    topLeft = Offset(
                                        yaprakX - yaprakGenislik / 2f,
                                        yaprakY - yaprakYukseklik / 2f),
                                    size = Size(yaprakGenislik,
                                        yaprakYukseklik))
                            }
                        }
                    }
                    Text("Seth", fontSize = 72.sp,
                        fontFamily = FontFamily.Cursive,
                        fontStyle = FontStyle.Italic, color = filigranRengi)
                }
            }
            val anahtarliMesajlar = remember(aktifMesajlar) {
                anahtarliListe(aktifMesajlar) }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
                    .padding(horizontal = 8.dp)
            ) {
                items(anahtarliMesajlar, key = { it.first },
                    contentType = { "mesaj" }) { (_, satir) ->
                    // Metin ayrıştırması satır başına önbellekte:
                    // flood'da her yeniden çizimde tekrarlanmaz.
                    val islenmisMetin = remember(satir, saatGoster,
                        gecerliNick, aktifGmNickler, sohbetKoyu,
                        aktifDjNickler, aktifTacNickler,
                        aktifKalkanNickler) {
                        mesajMetni(satir, saatGoster, gecerliNick,
                            aktifGmNickler, sohbetKoyu, aktifDjNickler,
                            aktifTacNickler, aktifKalkanNickler)
                    }
                    Text(islenmisMetin, fontSize = yaziBoyutu.sp,
                        lineHeight = (yaziBoyutu * 1.15f).sp,
                        color = if (sohbetKoyu) Color(0xFFE0E0E0) else Color.Black,
                        modifier = Modifier.fillMaxWidth()
                            .combinedClickable(onClick = { }, onLongClick = {
                                val panoya = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                panoya.setPrimaryClip(ClipData.newPlainText("DostyeriRC", renkliMetin(satir).text))
                                Toast.makeText(context, "Kopyalandı", Toast.LENGTH_SHORT).show()
                            })
                            .padding(vertical = 1.dp))
                }
            }
            if (aktifMesajlar.isEmpty() &&
                !aktifPencere.equals("Seth", ignoreCase = true)) {
                Text("Henüz mesaj yok", color = Color.Gray,
                    fontSize = (yaziBoyutu + 2).sp,
                    modifier = Modifier.align(Alignment.Center))
            }
            }
            }
            // Cekmece: panel suruklenirken gorunen genisligi parmakla
            // degisir, icerik tercih genisliginde kalip sagdan kirpilir.
            // Boylece saga cekince liste tamamen kapanir, tercih
            // genisligi kaybolmaz. Panel mesaj alaninin disinda oldugu
            // icin bu surukleme pencere kaydirmayla cakismaz.
            // Gecis surerken panel cizilmez; mesaj alani tam
            // genisligi alir. Gecis bitince (kayma 0 olunca) panel,
            // tercih aciksa ve klavye kapaliysa eski genisligiyle
            // kendiliginden geri gelir; tercih/kayitli genislik
            // degismez. Klavye acikken gizli kalma aynen surer.
            if (!gecisSuruyor && (kullaniciPaneliGorunur ||
                    kullaniciPanelGorselGenislik != null) &&
                !klavyeAcik && aktifKullanicilar.isNotEmpty()) {
              val panelToplamGenislik = kullaniciGenislik + 22f
              val panelGorselGenislik = kullaniciPanelGorselGenislik
                  ?: panelToplamGenislik
              val panelListeGenislik =
                  if (kullaniciPanelBoyutlandiriyor)
                      (panelGorselGenislik - 22f).coerceAtLeast(80f)
                  else maxOf(panelToplamGenislik, panelGorselGenislik) - 22f
              Box(modifier = Modifier.width(panelGorselGenislik.dp)
                  .fillMaxHeight().clipToBounds()
                  .graphicsLayer { translationX = kayma }) {
              Row(modifier = Modifier.width((panelListeGenislik + 22f).dp)
                  .fillMaxHeight()
                  // Liste govdesinden yatay cekme: ac/kapa. Dikey
                  // kaydirma ve kullaniciya dokunma aynen calisir.
                  .pointerInput(Unit) {
                      var baslangicGenislik = 0f
                      var toplamSurukleme = 0f
                      detectHorizontalDragGestures(
                          onDragStart = {
                              kullaniciPanelAnimasyonu?.cancel()
                              baslangicGenislik =
                                  kullaniciPanelGorselGenislik
                                      ?: (kullaniciGenislik + 22f)
                              toplamSurukleme = 0f
                          },
                          onDragEnd = { kullaniciPaneliniOturt() },
                          onDragCancel = { kullaniciPaneliniOturt() }
                      ) { degisim, surukle ->
                          toplamSurukleme += surukle
                          kullaniciPanelGorselGenislik =
                              (baslangicGenislik -
                                  toplamSurukleme / density)
                                  .coerceIn(0f, kullaniciGenislik + 22f)
                          degisim.consume()
                      }
                  }) {
                Box(modifier = Modifier.width(22.dp).fillMaxHeight()
                    .background(if (geceModu) Color(0xFF333333) else Color(0xFFDDDDDD))
                    // Tutamac: sola/saga cekmek genisligi ayarlar;
                    // saga cekmeye devam edip yarisindan fazla
                    // kapatinca panel tamamen kapanir, genislik
                    // tercihi degismez.
                    .pointerInput(Unit) {
                        var baslangicGenislik = 0f
                        var toplamSurukleme = 0f
                        fun tutamacBitti() {
                            kullaniciPanelBoyutlandiriyor = false
                            val gorsel = kullaniciPanelGorselGenislik
                                ?: (kullaniciGenislik + 22f)
                            if (gorsel <= (kullaniciGenislik + 22f) / 2f) {
                                kullaniciPaneliniOturt()
                            } else {
                                kullaniciGenislik = (gorsel - 22f).toInt()
                                    .coerceIn(80, 260)
                                prefs.edit()
                                    .putInt("kullaniciGenislik",
                                        kullaniciGenislik).apply()
                                kullanicilarAcik = true
                                prefs.edit()
                                    .putBoolean("kullanicilarAcik", true)
                                    .apply()
                                kullaniciPanelGorselGenislik = null
                            }
                        }
                        detectHorizontalDragGestures(
                            onDragStart = {
                                kullaniciPanelAnimasyonu?.cancel()
                                kullaniciPanelBoyutlandiriyor = true
                                baslangicGenislik =
                                    kullaniciPanelGorselGenislik
                                        ?: (kullaniciGenislik + 22f)
                                toplamSurukleme = 0f
                            },
                            onDragEnd = { tutamacBitti() },
                            onDragCancel = { tutamacBitti() }
                        ) { degisim, surukle ->
                            toplamSurukleme += surukle
                            kullaniciPanelGorselGenislik =
                                (baslangicGenislik -
                                    toplamSurukleme / density)
                                    .coerceIn(0f, 282f)
                            degisim.consume()
                        }
                    },
                    contentAlignment = Alignment.Center) {
                    Text("⋮", fontSize = 22.sp, color = Color.Gray)
                }
                val anahtarliKullanicilar = remember(aktifKullanicilar) {
                    anahtarliListe(aktifKullanicilar) }
                LazyColumn(
                    modifier = Modifier.width(panelListeGenislik.dp)
                        .fillMaxHeight()
                        .background(kullaniciZemin).padding(6.dp)
                ) {
                    items(anahtarliKullanicilar,
                        key = { it.first },
                        contentType = { "kullanici" }) { (_, uye) ->
                        // Seth: kirmizi, egik/cursive, kalin (prefix korunur)
                        val sethUye = uye.trimStart('~', '&', '@', '%', '+')
                            .equals("Seth", ignoreCase = true)
                        // Kanal sahibi (~) sadece bu kanalin listesinde
                        // 👑 alir. Halfop (%) kullanicilara sari [SM]
                        // etiketi; #Radyo'da op (@ ve ustu) olanlara
                        // kulaklik 🎧 eki HER kanalin listesinde.
                        // #Radyo'da ~ ise 🎧 yerine 👑 gorunur;
                        // &/@ 🎧 almaya devam eder. [SM]/🎧 ikisi de
                        // varsa sadece son alinan yetkinin eki gorunur.
                        val uyeNick = uye.trimStart('~', '&', '@', '%', '+')
                        // G-Bot guvenlik botu: 🛡️ kalkan kanal
                        // kullanici listesinde ve ozel
                        // penceresinde/sekmesinde, tek isaret olarak
                        // (👑/[SM]/🎧 bastirilir). Kanal
                        // mesajlarinda kalkan cikmaz.
                        val gBotUye = uyeNick.equals("G-Bot", ignoreCase = true)
                        val uyeTac = !gBotUye && kurucuMu(uye)
                        val (uyeSm, uyeDj) = if (gBotUye) false to false
                            else ekSecimi(uyeNick,
                                halfopMu(uye),
                                uyeNick.lowercase() in radyoOpNickler &&
                                    !(uyeTac && radyoKanaliMi(aktifPencere)))
                        val uyeMetni = remember(uye, radyoOpNickler,
                            vipNickler, ekSirasi, aktifPencere,
                            kullaniciKoyu, geceModu) {
                        buildAnnotatedString {
                            append(uye)
                            if (gBotUye) append("🛡️")
                            if (uyeTac) append("👑")
                            if (uyeSm) {
                                withStyle(SpanStyle(
                                    color = if (kullaniciKoyu) Color(0xFFFFD54F) else Color(0xFFD4A017),
                                    fontWeight = FontWeight.Bold)) { append("[SM]") }
                            }
                            if (uyeDj) {
                                withStyle(SpanStyle(
                                    color = if (geceModu) Color(0xFFF48FB1) else Color(0xFF8E24AA),
                                    fontWeight = FontWeight.Bold)) { append("🎧") }
                            }
                            if (!gBotUye && !uyeTac && !uyeSm && !uyeDj &&
                                uyeNick.lowercase() in vipNickler) {
                                append("⭐")
                            }
                        }
                        }
                        Text(uyeMetni, fontSize = if (sethUye) (yaziBoyutu + 5).sp else (yaziBoyutu + 3).sp,
                            fontFamily = if (sethUye) FontFamily.Cursive else null,
                            fontStyle = if (sethUye) FontStyle.Italic else null,
                            fontWeight = if (sethUye ||
                                radyoOpMu(uye))
                                FontWeight.ExtraBold else FontWeight.Normal,
                            color = when {
                                sethUye -> if (kullaniciKoyu) Color(0xFFFF8A80) else Color(0xFFB71C1C)
                                radyoOpMu(uye) -> if (kullaniciKoyu) Color(0xFFFF8A80) else Color(0xFF8B3A3A)
                                halfopMu(uye) -> if (kullaniciKoyu) Color(0xFF90CAF9) else Color(0xFF2F4F6F)
                                '+' in onEkler(uye) -> if (kullaniciKoyu) Color(0xFFA5D6A7) else Color(0xFF4E7A51)
                                else -> if (kullaniciKoyu) Color.White else Color.Black
                            },
                            modifier = Modifier.fillMaxWidth()
                                .clickable { seciliKullanici = uye }
                                .padding(vertical = 8.dp, horizontal = 4.dp))
                    }
                }
              }
              }
            }
        }
        // Panel kapaliyken en sag kenardan sola cekince geri acilir.
        // Kenar bolgesi mesaj alaninin ustundedir ve yatay suruklemeyi
        // tuketir; boylece pencere kaydirmayla cakismaz. Klavye
        // acikken ve kullanici listesi olmayan pencerede cikmaz.
        if (!gecisSuruyor && !kullanicilarAcik && !klavyeAcik &&
            aktifKullanicilar.isNotEmpty()) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)
                .width(28.dp).fillMaxHeight()
                .pointerInput(Unit) {
                    var baslangicGenislik = 0f
                    var toplamSurukleme = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            kullaniciPanelAnimasyonu?.cancel()
                            baslangicGenislik =
                                kullaniciPanelGorselGenislik ?: 0f
                            kullaniciPanelGorselGenislik = baslangicGenislik
                            toplamSurukleme = 0f
                        },
                        onDragEnd = { kullaniciPaneliniOturt() },
                        onDragCancel = { kullaniciPaneliniOturt() }
                    ) { degisim, surukle ->
                        toplamSurukleme += surukle
                        kullaniciPanelGorselGenislik =
                            (baslangicGenislik - toplamSurukleme / density)
                                .coerceIn(0f, kullaniciGenislik + 22f)
                        degisim.consume()
                    }
                })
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
            AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,onDismissRequest = { emojiAcik = false },
                title = { Text("İfadeler") },
                text = {
                    LazyColumn(modifier = Modifier.height(360.dp)) {
                        // Paneldeki her emojinin isaret karsiligi
                        // vardir: sunucuya isaret gider, DostyeriRC
                        // ekranda emojiyi gosterir.
                        val emojiler = listOf(
                            "😀","😁","😂","🤣","😊","😍",
                            "😎","😢","😭","😡","😜","🥰",
                            "😅","😇","🙃","😌","😏","😒",
                            "😤","😱","🥺","🤯","🥳","🤗",
                            "🤭","😬","🙄","😴","🤔","👍",
                            "👎","👏","🙏","👋","✌️","👌",
                            "💪","🙌","👀","❤️","💖","💔",
                            "🔥","🎉","🌹","🌈","❄️","☕",
                            "🇹🇷","⭐","💯","🎵","⚽","🍀",
                            "🌙","☀️","🎂","🍕","🍺","🎧")
                        items(emojiler.chunked(6)) { sira ->
                            Row {
                                sira.forEach { e ->
                                    Text(e, fontSize = 26.sp, modifier = Modifier.clickable {
                                        val bas = yazilanMesaj.selection.start
                                            .coerceIn(0, yazilanMesaj.text.length)
                                        val son = yazilanMesaj.selection.end
                                            .coerceIn(bas, yazilanMesaj.text.length)
                                        val yeni = yazilanMesaj.text.substring(0, bas) + e +
                                            yazilanMesaj.text.substring(son)
                                        yazilanMesaj = TextFieldValue(yeni,
                                            TextRange(bas + e.length))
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
            AlertDialog(
            containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
            titleContentColor = if (geceModu) Color.White else Color.Black,
            textContentColor = if (geceModu) Color.White else Color.Black,onDismissRequest = { hazirAcik = false },
                title = { Text("⚡ Hazır Mesajlar") },
                text = {
                    Column {
                        Text("Dokununca yazı alanına gelir; göndermek için ➤ basın.",
                            fontSize = (yaziBoyutu + 1).sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (hazirMesajlar.isEmpty()) {
                            Text("Hazır mesaj yok, aşağıdan ekleyebilirsiniz.",
                                fontSize = (yaziBoyutu + 2).sp, color = Color.Gray)
                        }
                        LazyColumn(modifier = Modifier.height(320.dp)) {
                            items(hazirMesajlar) { h ->
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()) {
                                    Text(h, fontSize = (yaziBoyutu + 3).sp,
                                        modifier = Modifier.weight(1f)
                                            .clickable {
                                                yazilanMesaj = TextFieldValue(h,
                                                    TextRange(h.length))
                                                hazirAcik = false
                                            }.padding(vertical = 10.dp))
                                    Text("✕", fontSize = (yaziBoyutu + 4).sp,
                                        color = Color(0xFFC62828),
                                        modifier = Modifier.clickable {
                                            hazirSilOnay = h
                                        }.padding(horizontal = 10.dp, vertical = 10.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = yeniHazirMesaj,
                                colors = diyalogAlanRenkleri(geceModu),
                                onValueChange = { yeniHazirMesaj = it },
                                placeholder = { Text("Yeni hazır mesaj") },
                                singleLine = true,
                                modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val yeni = yeniHazirMesaj.trim()
                                if (yeni.isNotBlank() && yeni !in hazirMesajlar) {
                                    hazirMesajlariKaydet(hazirMesajlar + yeni)
                                }
                                yeniHazirMesaj = ""
                            }) { Text("Ekle") }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { hazirAcik = false }) { Text("KAPAT") } })
        }
        if (hazirSilOnay != null) {
            val silinecekHazir = hazirSilOnay!!
            AlertDialog(
                containerColor = if (geceModu) Color(0xFF1C1C1C) else Color.White,
                titleContentColor = if (geceModu) Color.White else Color.Black,
                textContentColor = if (geceModu) Color.White else Color.Black,
                onDismissRequest = { hazirSilOnay = null },
                title = { Text("Hazır mesaj silinsin mi?") },
                text = { Text("\"$silinecekHazir\" silinecek.") },
                confirmButton = {
                    TextButton(onClick = {
                        hazirMesajlariKaydet(hazirMesajlar - silinecekHazir)
                        hazirSilOnay = null
                    }) { Text("Sil", color = Color(0xFFC62828)) }
                },
                dismissButton = {
                    TextButton(onClick = { hazirSilOnay = null }) { Text("Vazgeç") }
                })
        }
        // Mesaj girişi: altindaki siyah serit klavye acikken
        // kutuyu birkac milim yukari tasir, gonderme tusu ve
        // kutunun alti klavyenin altinda kalmaz (Ali'nin
        // fotografi, 2026-12-20).
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp,
                    bottom = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔍", fontSize = 22.sp,
                modifier = Modifier.clickable {
                    // Kanalda o kanalin uyeleri tamamlanir. Ozel
                    // pencerede kanal uyeleri listesi olmadigi icin
                    // konusulan nick ile girilen kanallardaki tum
                    // nickler aday olur; boylece ozelde de nick
                    // tablama calisir (Ali, 2026-12-21).
                    val uyeler = if (aktifPencere.startsWith("#") ||
                        aktifPencere.startsWith("&")) {
                        kanalKullanicilari[aktifPencere].orEmpty()
                    } else {
                        buildList {
                            if (aktifPencere != "Sunucu" &&
                                aktifPencere != "Global") {
                                add(aktifPencere)
                            }
                            kanalKullanicilari.values.forEach { addAll(it) }
                        }
                    }.map { it.trimStart('~', '&', '@', '%', '+')
                            .removeSuffix("[SM]").trim() }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase() }
                        .sortedBy { it.lowercase() }
                    // Ozelde konusulan nick, ayni harfle baslayan
                    // baska nickler olsa bile ilk sirada gelir.
                    val uyelerSirali = if (!aktifPencere.startsWith("#") &&
                        !aktifPencere.startsWith("&") &&
                        aktifPencere != "Sunucu" && aktifPencere != "Global") {
                        val ozelNick = aktifPencere.removeSuffix("[SM]").trim()
                        listOfNotNull(uyeler.firstOrNull {
                            it.equals(ozelNick, true) }) +
                            uyeler.filterNot { it.equals(ozelNick, true) }
                    } else uyeler
                    val sonKelime = yazilanMesaj.text.trimEnd().substringAfterLast(' ')
                    val onEk = if (tabOnEk.isNotBlank() &&
                        uyeler.any { it.equals(sonKelime.removeSuffix(":"), true) }) tabOnEk
                        else sonKelime
                    val eslesen = uyelerSirali.filter { it.startsWith(onEk, true) }
                    if (eslesen.isEmpty()) {
                        Toast.makeText(context, "Nick bulunamadı",
                            Toast.LENGTH_SHORT).show()
                    } else {
                        val secilen = eslesen[tabSira % eslesen.size]
                        tabOnEk = onEk
                        tabSira++
                        val onceki = yazilanMesaj.text.trimEnd().removeSuffix(sonKelime)
                        val yeniMetin = onceki + secilen + if (onceki.isBlank()) ": " else " "
                        yazilanMesaj = TextFieldValue(yeniMetin, TextRange(yeniMetin.length))
                    }
                }.padding(horizontal = 10.dp, vertical = 10.dp))
            Box(modifier = Modifier.weight(1f).height(42.dp)
                .background(if (geceModu) Color(0xFF222222) else Color.White,
                    androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart) {
                if (yazilanMesaj.text.isEmpty()) {
                    Text("Bir mesaj girin", fontSize = (yaziBoyutu + 2).sp,
                        color = if (geceModu) Color(0xFFB0B0B0) else Color.Gray)
                }
                // Alan, gorunen kutu genisliginden dar olamaz (bosken
                // de dokunma alani tam genisliktir); metin uzadikca
                // alan metin kadar genisler ve yatay kaydirma ile
                // imlecin oldugu kisim gosterilir.
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()
                    .onSizeChanged { mesajKutusuGenislikPx = it.width }
                    // Parmak yeri yalnizca izlenir, olay tuketilmez;
                    // secim/tutamac davranisi BasicTextField'da kalir.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val olay = awaitPointerEvent(PointerEventPass.Initial)
                                val degisim = olay.changes.firstOrNull()
                                if (degisim == null) {
                                    imlecParmakBasili = false
                                } else if (degisim.pressed) {
                                    if (!imlecParmakBasili) {
                                        imlecParmakBaslangicX = degisim.position.x
                                        imlecParmakBaslangicZamani =
                                            System.currentTimeMillis()
                                    }
                                    imlecParmakBasili = true
                                    imlecParmakX = degisim.position.x
                                } else {
                                    imlecParmakBasili = false
                                }
                            }
                        }
                    }) {
                androidx.compose.foundation.text.BasicTextField(
                    value = yazilanMesaj,
                    onValueChange = { yeni ->
                        // Metin ayni, secim degisti: tutamac/
                        // bosluk tusuyla imlec tasiniyor. Yon ve
                        // zaman kenar kaydirma + balon icin saklanir.
                        if (yeni.text == yazilanMesaj.text &&
                            yeni.selection != yazilanMesaj.selection) {
                            sonSecimYonu = when {
                                yeni.selection.end > yazilanMesaj.selection.end -> 1
                                yeni.selection.end < yazilanMesaj.selection.end -> -1
                                yeni.selection.start > yazilanMesaj.selection.start -> 1
                                else -> -1
                            }
                            balonSonZaman = System.currentTimeMillis()
                        }
                        yazilanMesaj = yeni; tabSira = 0; tabOnEk = ""
                    },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = (yaziBoyutu + 2).sp,
                        color = if (geceModu) Color.White else Color.Black),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(
                        if (geceModu) Color.White else Color.Black),
                    onTextLayout = { duzen ->
                        val uzunluk = duzen.layoutInput.text.length
                        val secim = yazilanMesaj.selection
                        val basX = duzen.getCursorRect(
                            secim.start.coerceIn(0, uzunluk)).right
                        val sonX = duzen.getCursorRect(
                            secim.end.coerceIn(0, uzunluk)).right
                        // Secim araliginda suruklenen uc, onceki
                        // secimle karsilastirilarak bulunur.
                        val aktifX = when {
                            secim.collapsed -> basX
                            secim.start != oncekiSecim.start -> basX
                            else -> sonX
                        }
                        oncekiSecim = secim
                        // Esik 1,5px: alt piksel dalgalanmasi
                        // kaydirma etkisini bosuna tetikleyip
                        // titreme yapmasin.
                        if (kotlin.math.abs(aktifX - aktifImlecX) > 1.5f) {
                            aktifImlecX = aktifX
                        }
                    },
                    modifier = Modifier.horizontalScroll(mesajKaydirmaDurumu)
                        .widthIn(min = maxWidth)
                        // Sonda imlec/tutamac kenara yapismasin diye
                        // kaydirilabilir alana ek bosluk (yukaridaki
                        // kenar payiyla ayni olcu).
                        .padding(end = 48.dp)
                        .onFocusChanged { mesajGirisiOdakli = it.isFocused }
                        // Donanim klavyesi/emulatorde yukari-asagi ok
                        // tuslari da gecmiste gezinir (ses tuslariyla
                        // ayni is).
                        .onPreviewKeyEvent { olay ->
                            if (olay.type != KeyEventType.KeyDown) false
                            else when (olay.key) {
                                Key.DirectionUp -> gecmisteGezin(1)
                                Key.DirectionDown -> gecmisteGezin(-1)
                                else -> false
                            }
                        })
                }
                // Buyutec balonu: surukleme sirasinda imlecin
                // cevresindeki yazi buyuk gosterilir, imlec yeri
                // pembe cizgiyle isaretlidir (Ali, 2026-12-27).
                // Balon sabit genisliktedir ve yatay konumu kutu
                // icinde kalacak sekilde sinirlanir; onceki hali
                // solda kesiliyordu (Ali, 2026-12-28). Icinde
                // emoji yoktur. Modifier.magnifier tek satirlik
                // kaydirilabilir alanda parmak konumunu ayrica
                // takip ister ve eski Android'de calismaz; balon
                // her surumde ayni gorunur.
                val parmakSurukleniyor = imlecParmakBasili &&
                    kotlin.math.abs(imlecParmakX - imlecParmakBaslangicX) >=
                        with(yogunluk) { 6.dp.toPx() }
                if ((parmakSurukleniyor || balonAcik) &&
                    yazilanMesaj.text.isNotEmpty()) {
                    val imlec = yazilanMesaj.selection.end
                        .coerceIn(0, yazilanMesaj.text.length)
                    val bas = (imlec - 10).coerceAtLeast(0)
                    val son = (imlec + 10)
                        .coerceAtMost(yazilanMesaj.text.length)
                    val balonGenislik = minOf(280.dp,
                        with(yogunluk) { mesajKutusuGenislikPx.toDp() })
                    val merkezPx = if (imlecParmakBasili) imlecParmakX
                        else aktifImlecX - mesajKaydirmaDurumu.value
                    val balonPx = with(yogunluk) { balonGenislik.toPx() }
                    val balonXPx = (merkezPx - balonPx / 2f).coerceIn(
                        0f, (mesajKutusuGenislikPx - balonPx).coerceAtLeast(0f))
                    Box(modifier = Modifier.align(Alignment.TopStart)
                        .offset(x = with(yogunluk) { balonXPx.toDp() },
                            y = (-118).dp)
                        .width(balonGenislik)
                        .zIndex(1f)
                        .shadow(4.dp,
                            androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(if (geceModu) Color(0xFF333333)
                            else Color.White,
                            androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .border(1.dp, Color.Gray,
                            androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(buildAnnotatedString {
                            append(yazilanMesaj.text.substring(bas, imlec))
                            withStyle(SpanStyle(color = Color(0xFFE91E63),
                                fontWeight = FontWeight.Bold)) { append("|") }
                            append(yazilanMesaj.text.substring(imlec, son))
                        }, fontSize = 19.sp, maxLines = 1, softWrap = false,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                            color = if (geceModu) Color.White else Color.Black)
                    }
                }
            }
            Text("➤", fontSize = 26.sp, color = Color.Gray,
                modifier = Modifier.clickable {
                    // Bos mesaj (renk kodu olsa bile) gonderilmez;
                    // komutlara renk kodu eklenmez.
                    if (yazilanMesaj.text.isNotBlank()) {
                    val on = seciliOnRenk
                    val arka = seciliArkaRenk
                    val renkKodu = if (yazilanMesaj.text.trim()
                            .startsWith("/")) "" else when {
                        on != null && arka != null ->
                            "\u0003" + on.toString().padStart(2, '0') + "," +
                                arka.toString().padStart(2, '0')
                        on != null -> "\u0003" + on.toString().padStart(2, '0')
                        arka != null -> "\u000301," + arka.toString().padStart(2, '0')
                        else -> ""
                    }
                    val bicimKodu = if (yazilanMesaj.text.trim()
                            .startsWith("/")) "" else buildString {
                        if (seciliKalin) append('\u0002')
                        if (seciliItalik) append('\u001D')
                        if (seciliAltiCizili) append('\u001F')
                        if (seciliUstuCizili) append('\u001E')
                    }
                    client.mesajVeyaKomutGonder(aktifPencere,
                        renkKodu + bicimKodu + yazilanMesaj.text)
                    // Gonderilen yazi (renk/bicim kodu olmadan, yazildigi
                    // gibi) yazildigi pencerenin gecmisine girer
                    // (komutlar da); ayni yazi ust uste iki kez
                    // girmez. Gezinme sifirlanir.
                    val gonderilen = yazilanMesaj.text
                    val gecmisAnahtari = aktifPencere.lowercase()
                    val pencereGecmisi =
                        gonderilenGecmisler[gecmisAnahtari].orEmpty()
                    if (gonderilen.isNotBlank() &&
                        pencereGecmisi.lastOrNull() != gonderilen) {
                        gonderilenGecmisler = gonderilenGecmisler +
                            (gecmisAnahtari to
                                (pencereGecmisi + gonderilen).takeLast(50))
                    }
                    gecmisSira = null
                    gecmisTaslak = ""
                    gecmisPencere = null
                    yazilanMesaj = TextFieldValue("")
                    }
                }.padding(horizontal = 12.dp, vertical = 8.dp))
        }
        // Mesaj kutusunun altindaki siyah serit (Ali, 2026-12-20).
        Spacer(modifier = Modifier.fillMaxWidth()
            .height(if (klavyeAcik) 24.dp else 8.dp)
            .background(Color.Black))
    }
}
