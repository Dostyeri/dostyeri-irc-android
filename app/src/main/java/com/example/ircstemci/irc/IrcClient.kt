package com.example.ircstemci.irc

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.BufferedOutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocketFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DostYeriVarsayilan {
    const val SUNUCU_ADI = "DostYeri.Org"
    const val HOST = "irc.dostyeri.org"
    const val PORT_TCP = 6667
    const val PORT_TLS = 6697
    const val VARSAYILAN_NICK = "DostKullanici"
    const val VARSAYILAN_KANAL = "#Sohbet"
}

// Gulen yuzler sunucuya emoji olarak degil, :d :( ;) gibi metin
// isaretleriyle gider; baska istemciler isareti, DostyeriRC ise
// ekranda emojiyi gorur. Emoji panelindeki ifadelerin tamami da
// bir isarete cevrilir. Gelen isaretler saklanan satirda aynen
// kalir, yalnizca goruntuleme katmaninda emojiye donusur.
object GulenYuzler {
    private val isaretEmojileri = listOf(
        ":'(" to "😢", ":-)" to "🙂", ":-(" to "🙁", ";-)" to "😉",
        "</3" to "💔", "<3" to "❤️", "@};-" to "🌹", ">:(" to "😡",
        ":coffee:" to "☕", ":clap:" to "👏", ":pray:" to "🙏",
        ":kiss:" to "💋",
        ":party:" to "🎉", ":fire:" to "🔥", ":sleep:" to "😴",
        ":think:" to "🤔", ":music:" to "🎵", ":clover:" to "🍀",
        ":star:" to "⭐", ":moon:" to "🌙", ":ball:" to "⚽",
        ":sun:" to "☀️", ":100:" to "💯", ":tr:" to "🇹🇷",
        ":rofl:" to "🤣", ":sweat:" to "😅", ":angel:" to "😇",
        ":silly:" to "🙃", ":relieved:" to "😌", ":smirk:" to "😏",
        ":unamused:" to "😒", ":triumph:" to "😤", ":scream:" to "😱",
        ":pleading:" to "🥺", ":sob:" to "😭", ":mindblown:" to "🤯",
        ":partying:" to "🥳", ":hug:" to "🤗", ":giggle:" to "🤭",
        ":grimace:" to "😬", ":eyeroll:" to "🙄", ":wave:" to "👋",
        ":victory:" to "✌️", ":okhand:" to "👌", ":muscle:" to "💪",
        ":hands:" to "🙌", ":eyes:" to "👀", ":love:" to "💖",
        ":rainbow:" to "🌈", ":snow:" to "❄️", ":cake:" to "🎂",
        ":pizza:" to "🍕", ":beer:" to "🍺", ":headphones:" to "🎧",
        "*_*" to "😍", "(y)" to "👍", "(n)" to "👎", "=*" to "😘",
        ":)" to "😊", ":(" to "🙁", ";)" to "😉", ";p" to "😜",
        ":d" to "😀", ":D" to "😁", ":p" to "😛", ":P" to "😛",
        ":o" to "😮", ":O" to "😮", ":*" to "😘", ":/" to "😕",
        ":|" to "😐", ":s" to "😖", ":S" to "😖", ":3" to "🥰",
        "8)" to "😎", "B)" to "😎", "xd" to "😆", "XD" to "😂"
    )
    private val isaretHaritasi = isaretEmojileri.toMap()
    private val isaretDeseni = Regex(
        isaretEmojileri.joinToString("|") { Regex.escape(it.first) })

    private val emojiIsaretleri = buildList {
        // Ten rengi ekli haller de ayni isarete gitsin. Tonlu
        // haller once eklenir ki desen, tonu disarida birakip
        // sadece sade emojiyi yakalamasin.
        listOf("👍" to "(y)", "👎" to "(n)",
            "👏" to ":clap:", "🙏" to ":pray:", "👋" to ":wave:",
            "👌" to ":okhand:", "💪" to ":muscle:",
            "🙌" to ":hands:").forEach { (emoji, isaret) ->
            listOf("🏻", "🏼", "🏽", "🏾", "🏿").forEach { ton ->
                add(emoji + ton to isaret)
            }
            add(emoji to isaret)
        }
        addAll(listOf(
            "🇹🇷" to ":tr:", "❤️" to "<3", "❤" to "<3",
            "☀️" to ":sun:", "☀" to ":sun:",
            "☹️" to ":(", "☹" to ":(",
            "😀" to ":d", "😁" to ":D", "😄" to ":D", "😃" to ":D",
            "😂" to "XD", "🤣" to ":rofl:", "😆" to "XD",
            "😊" to ":)", "🙂" to ":)", "😍" to "*_*",
            "😎" to "B)", "😢" to ":'(", "😭" to ":sob:",
            "😡" to ">:(", "😠" to ">:(", "💔" to "</3",
            "🔥" to ":fire:", "🎉" to ":party:", "🥳" to ":partying:",
            "😅" to ":sweat:", "😇" to ":angel:", "🙃" to ":silly:",
            "😌" to ":relieved:", "😏" to ":smirk:",
            "😒" to ":unamused:", "😤" to ":triumph:",
            "😱" to ":scream:", "🥺" to ":pleading:",
            "🤯" to ":mindblown:", "🤗" to ":hug:",
            "🤭" to ":giggle:", "😬" to ":grimace:",
            "✌️" to ":victory:", "✌🏻" to ":victory:",
            "✌🏼" to ":victory:", "✌🏽" to ":victory:",
            "✌🏾" to ":victory:", "✌🏿" to ":victory:",
            "✌" to ":victory:", "👀" to ":eyes:", "💖" to ":love:",
            "🌈" to ":rainbow:", "❄️" to ":snow:", "❄" to ":snow:",
            "🎂" to ":cake:", "🍕" to ":pizza:", "🍺" to ":beer:",
            "🎧" to ":headphones:",
            "🌹" to "@};-", "☕" to ":coffee:",
            "⭐" to ":star:", "🌟" to ":star:",
            "😴" to ":sleep:", "🤔" to ":think:",
            "😜" to ";p", "🤪" to ";p", "🥰" to ":3",
            "💯" to ":100:", "🎵" to ":music:", "🎶" to ":music:",
            "⚽" to ":ball:", "🌙" to ":moon:", "🍀" to ":clover:",
            "😉" to ";)", "😛" to ":p", "😋" to ":p",
            "😮" to ":o", "😲" to ":o", "😯" to ":o",
            "😘" to "=*", "😗" to ":*", "💋" to ":kiss:",
            "😕" to ":/", "🙄" to ":eyeroll:",
            "😐" to ":|", "😑" to ":|",
            "😖" to ":s", "😣" to ":s",
            "🙁" to ":(", "😞" to ":(", "😔" to ":(",
            "🧡" to "<3", "💛" to "<3", "💚" to "<3", "💙" to "<3",
            "💜" to "<3", "🖤" to "<3", "🤍" to "<3", "🤎" to "<3"
        ))
    }
    private val emojiHaritasi = emojiIsaretleri.toMap()
    private val emojiDeseni = Regex(
        emojiIsaretleri.joinToString("|") { Regex.escape(it.first) })

    // Isaret kelimenin, URL'nin veya saatin parcasiysa cevrilmez:
    // "https://site/:d", "soru?x=:)", "18:47" ve "3:3" korunur.
    // "selam :d", "selam:)" ve "guzel :)." cevrilir.
    private fun isaretGecerliMi(metin: String, bas: Int, son: Int,
                                isaret: String): Boolean {
        val onceki = if (bas > 0) metin[bas - 1] else null
        val sonraki = if (son + 1 < metin.length) metin[son + 1] else null
        if (sonraki != null && (sonraki.isLetterOrDigit() ||
                sonraki in "_/\\@")) return false
        if (sonraki == ':' && son + 2 < metin.length &&
            metin[son + 2].isDigit()) return false
        if (sonraki == '.' && son + 2 < metin.length &&
            metin[son + 2].isLetterOrDigit()) return false
        if (onceki != null && onceki in "/\\?&=#%+@") return false
        val tokenBas = (bas - 1 downTo 0)
            .firstOrNull { metin[it].isWhitespace() }?.plus(1) ?: 0
        val tokenOneki = metin.substring(tokenBas, bas)
        if ('/' in tokenOneki || '\\' in tokenOneki ||
            '@' in tokenOneki) return false
        // "www.site.com:)" gibi alan adi/saat parcasi da korunur;
        // ":):)" gibi pes pese isaretler bundan etkilenmez.
        if (tokenOneki.any { it.isLetterOrDigit() } &&
            ('.' in tokenOneki || ':' in tokenOneki)) return false
        val kisaKod = isaret.length > 2 &&
            isaret.first() == ':' && isaret.last() == ':'
        if (kisaKod || isaret in setOf("xd", "XD", "8)", "B)",
                "*_*", "@};-", "(y)", "(n)")) {
            if (onceki != null &&
                (onceki.isLetterOrDigit() || onceki == '_')) return false
        } else if (onceki?.isDigit() == true) {
            return false
        }
        return true
    }

    fun emojiyeCevir(metin: String): String {
        if (metin.none { it in ":;<xXB8@*(" }) return metin
        return isaretDeseni.replace(metin) { eslesme ->
            val isaret = eslesme.value
            if (isaretGecerliMi(metin, eslesme.range.first,
                    eslesme.range.last, isaret)) {
                isaretHaritasi[isaret] ?: isaret
            } else isaret
        }
    }

    fun isareteCevir(metin: String): String {
        if (metin.none { it.isHighSurrogate() || it.code >= 0x2600 }) {
            return metin
        }
        return emojiDeseni.replace(metin) { eslesme ->
            val isaret = emojiHaritasi[eslesme.value] ?: eslesme.value
            val onceki = if (eslesme.range.first > 0)
                metin[eslesme.range.first - 1] else null
            val sonraki = if (eslesme.range.last + 1 < metin.length)
                metin[eslesme.range.last + 1] else null
            // Isaret kelimeye/yanindaki emojiye yapisik giderse
            // karsi DostyeriRC'de de ayirt edilebilsin diye araya
            // bosluk konur: "selam😊" -> "selam :)", "😊😊" -> ":) :)".
            val onceBosluk = onceki != null &&
                (onceki.isLetterOrDigit() || onceki == '_')
            val sonraBosluk = sonraki != null &&
                (sonraki.isLetterOrDigit() || sonraki == '_' ||
                    sonraki.isHighSurrogate() || sonraki in "☕⭐☀❤☹❄✌")
            (if (onceBosluk) " " else "") + isaret +
                (if (sonraBosluk) " " else "")
        }
    }
}

object IrcClientTutucu { var ornek: IrcClient? = null }

// Kanal listesi (LIST) satiri: kanal adi, kullanici sayisi, konu
// (renk kodlari temizlenmis).
data class KanalBilgisi(val ad: String, val kullaniciSayisi: Int, val konu: String)

// Bildirim olayi: ozel mesaj (mention=false, pencere=gonderen) veya
// kanalda nick mention (mention=true, pencere=kanal). Mesaj metni
// tasinmaz; bildirimde metin gorunmez. sayac her olayda artar ki
// ayni kisiden gelen ikinci mesaj da bildirim uretsin.
data class BildirimOlayi(val sayac: Int, val pencere: String,
    val gonderen: String, val mention: Boolean, val notify: Boolean = false)

// Kanal modu cevabi (324): mod harfleri ve parametre alan modlarin
// (k sifre, l limit vb.) degerleri.
data class KanalModBilgisi(val kanal: String, val modlar: String,
    val parametreler: Map<Char, String>)

// Ban listesi satiri (367): ban maskesi, koyan ve zaman (epoch sn).
data class BanBilgisi(val maske: String, val koyan: String, val zaman: Long)

// Kayitli log bilgisi: pencere adi ve satir sayisi (Loglar ekrani).
data class LogBilgisi(val ad: String, val satirSayisi: Int)

class IrcClient(private val scope: CoroutineScope, private val context: android.content.Context? = null) {
    private val yoksayilanlar = mutableSetOf<String>()
    private val kayitlar = context?.getSharedPreferences("sohbet_kaydi", android.content.Context.MODE_PRIVATE)
    private val ayarlar = context?.getSharedPreferences("ayarlar", android.content.Context.MODE_PRIVATE)

    private fun logAcikMi(pencere: String): Boolean = when {
        // Sunucu logu da ayara uyar (Görünüm > Log ayarları).
        pencere == "Sunucu" ->
            ayarlar?.getBoolean("sunucuLoglari", false) ?: false
        pencere.startsWith("#") || pencere.startsWith("&") ->
            ayarlar?.getBoolean("kanalLoglari", false) ?: false
        else -> ayarlar?.getBoolean("ozelLoglari", false) ?: false
    }

    // "Giris, ayrilma ve cikis mesajlarini goster" anahtari
    // (IRC ayarlari, kalici). Kapaliyken join/part/quit satirlari
    // pencerelere yazilmaz; kullanici listesi yine guncellenir.
    private fun girisCikisGosterMi(): Boolean =
        ayarlar?.getBoolean("girisCikisGoster", true) ?: true

    // Sifreler pencereye ve loga acik yazilmasin. Elle yazilan
    // "/msg NickServ IDENTIFY sifre" yankisi, sunucudan gelen
    // "MODE #kanal +k sifre" satiri ve benzerleri merkezi olarak
    // maskelenir; boylece yeni bir yankı yolu eklense de sifre
    // goruntu/log/paylasim katmanina ulasmaz.
    // Regex'ler bir kez derlenir: flood'da her satirda yeniden
    // derlemek kasmanin ana sebeplerindendi.
    private val maskeDesenleri = listOf(
        Regex("(?i)\\b(IDENTIFY|REGISTER)\\s+.+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)\\b(PASS)\\s*:?\\s*\\S+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)\\b(OPER\\s+\\S+)\\s+\\S+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)\\b(SET\\s+PASSWORD|SETPASS)\\s+.+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)\\b(GHOST|RECOVER|RELEASE|DROP|REGAIN)\\s+(\\S+)\\s+.+") to
            { g: List<String> -> "${g[1]} ${g[2]} ***" },
        Regex("(?i)\\b(PASSWD|PASSWORD|AUTH)\\s+.+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)\\b(JOIN\\s+\\S+)\\s+\\S+") to { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)(\\bMODE\\s+\\S+\\s+[+-][A-Za-z]*k[A-Za-z]*)\\s+.+") to
            { g: List<String> -> "${g[1]} ***" },
        Regex("(?i)([+-][A-Za-z]*k[A-Za-z]*)\\s+.+?(?=\\s+modunu ayarladı)") to
            { g: List<String> -> "${g[1]} ***" }
    )
    private val maskeAnahtarlari = listOf("identify", "register", "pass",
        "oper", "setpass", "ghost", "recover", "release", "drop",
        "regain", "passwd", "password", "auth", "join", "mode",
        "modunu ayarladı")

    private fun hassasBilgileriMaskele(satir: String): String {
        // Hizli yol: anahtar kelime yoksa hicbir desen calismaz.
        val kucuk = satir.lowercase()
        if (maskeAnahtarlari.none { it in kucuk }) return satir
        var sonuc = satir
        for ((desen, degistir) in maskeDesenleri) {
            sonuc = desen.replace(sonuc) { degistir(it.groupValues) }
        }
        return sonuc
    }

    // Loglar ekrani acilirken acik pencerelerin bellekteki son
    // mesajlarini kayda tazeler (normal kayit 5 sn'de bir oldugu
    // icin liste/icerik guncel olsun). Bos pencere eski logu silmez,
    // log anahtari kapali pencereye yazilmaz.
    // Log anahtari kapaliyken gelen satirlar: anahtar tekrar
    // acilinca kapaliyken gelenler loga girmesin diye pencere
    // basina satir -> adet olarak tutulur. Ayni satir acikken
    // tekrar gelirse adet kadar eski kopya atlanir, yeni kopya
    // loga girer. Anahtari kapatmak eski kayitlari silmez.
    private val logDisiSatirlar =
        mutableMapOf<String, MutableMap<String, Int>>()

    private fun logDisiIsaretle(pencere: String, satir: String) {
        val harita = logDisiSatirlar.getOrPut(pencere) { mutableMapOf() }
        harita[satir] = (harita[satir] ?: 0) + 1
        // Gece boyu sinirsiz buyume yok: en eski kayitlar duser.
        while (harita.size > 400) harita.remove(harita.keys.first())
    }

    private fun logaYazilacaklar(pencere: String,
                                 mesajlar: List<String>): List<String> {
        val harita = logDisiSatirlar[pencere] ?: return mesajlar
        // Bellekten dusen satirlarin kaydi da dussun (sinirsiz buyume yok).
        val bellekte = mesajlar.toSet()
        harita.keys.retainAll(bellekte)
        if (harita.isEmpty()) {
            logDisiSatirlar.remove(pencere)
            return mesajlar
        }
        val kalan = harita.toMutableMap()
        return mesajlar.filter { satir ->
            val adet = kalan[satir] ?: 0
            if (adet > 0) {
                kalan[satir] = adet - 1
                false
            } else true
        }
    }

    // Kayitli log ile bellekteki loga yazilacak satirlari
    // birlestirip kaydeder. Anahtar bir sure kapali kalip tekrar
    // acilinca eski kayit, bellekteki satirlarin ustune yazilmasiyla
    // kaybolmaz; ortak kuyruk/bas kisim bir kez yazilir.
    private fun logKaydet(pencere: String, mesajlar: List<String>) {
        val kayit = kayitlar ?: return
        // Satirlar bellekte zaten maskeli; 400 satiri her kayitta
        // yeniden maskelemek flood'da kasmaya yol aciyordu.
        val yazilacak = logaYazilacaklar(pencere, mesajlar)
        val eski = kayit.getString(pencere, null)
            ?.takeIf { it.isNotBlank() }?.lines().orEmpty()
        // Ortak kisim: eski kaydın son satirinin yazilacak icindeki
        // yerinden geriye dogru eslesme aranir (karesel karsilastirma yok).
        var ortak = 0
        if (eski.isNotEmpty() && yazilacak.isNotEmpty()) {
            val sonSatir = eski.last()
            for (i in yazilacak.indices) {
                if (yazilacak[i] == sonSatir) {
                    var k = 0
                    while (k <= i && k < eski.size &&
                        eski[eski.size - 1 - k] == yazilacak[i - k]) k++
                    if (k == i + 1) ortak = i + 1
                }
            }
        }
        val birlesik = (eski + yazilacak.drop(ortak)).takeLast(200)
        if (birlesik.isNotEmpty()) {
            kayit.edit().putString(pencere,
                birlesik.joinToString("\n")).apply()
        }
    }

    fun loglariTazele() {
        bekleyenMesajlariIsle()
        if (kayitlar == null) return
        for ((pencere, mesajlar) in _pencereMesajlari.value) {
            if (mesajlar.isNotEmpty() && logAcikMi(pencere)) {
                logKaydet(pencere, mesajlar)
            }
        }
    }

    // Kayitli butun loglar: Sunucu, kanallar, ozeller sirasiyla,
    // her grup kendi icinde alfabetik. Log anahtarinin acik/kapali
    // olmasina bakilmaz; anahtar kapaliyken de eski kayitlar
    // Loglar ekraninda gorunur.
    fun loglariListele(): List<LogBilgisi> {
        val kayit = kayitlar ?: return emptyList()
        return kayit.all.entries
            .mapNotNull { (ad, deger) ->
                val metin = deger as? String ?: return@mapNotNull null
                if (metin.isBlank()) null
                else LogBilgisi(ad, metin.lines().size)
            }
            .sortedWith(compareBy<LogBilgisi> { pencereSirasi(it.ad) }
                .thenBy { it.ad.lowercase() })
    }

    fun logOku(pencere: String): List<String> {
        val ham = kayitlar?.getString(pencere, null) ?: return emptyList()
        val maskeli = ham.lines().map { hassasBilgileriMaskele(it) }
        // Eski logda acik sifre kalmissa okunurken kayit da
        // maskeli haliyle degistirilir; paylasim da bunu kullanir.
        val maskeliMetin = maskeli.joinToString("\n")
        if (maskeliMetin != ham) {
            kayitlar?.edit()?.putString(pencere, maskeliMetin)?.apply()
        }
        return maskeli
    }

    // Logu siler; silme sadece Loglar ekranindan, onayli Sil ile
    // olur. Log anahtarini kapatmak eski loglari silmez, sadece
    // yeni kaydi durdurur. Pencere aciksa bellekteki mesajlari da
    // temizlenir; yoksa bir sonraki mesajda eski log kayda geri
    // yazilirdi.
    // Log anahtari acik da olsa kapali da olsa silme calisir;
    // anahtar durumuna bakilmaz.
    fun logSil(pencere: String) {
        bekleyenMesajlariIsle()
        kayitlar?.edit()?.remove(pencere)?.apply()
        sonKayitZamani.remove(pencere)
        logDisiSatirlar.remove(pencere)
        // Pencere aciksa (buyuk/kucuk harf farki olsa da) bellekteki
        // mesajlari temizlenir ki silinen log geri yazilmasin.
        val acikPencere = _pencereMesajlari.value.keys
            .firstOrNull { it.equals(pencere, ignoreCase = true) }
        if (acikPencere != null) {
            logDisiSatirlar.remove(acikPencere)
            sonKayitZamani.remove(acikPencere)
            _pencereMesajlari.value =
                _pencereMesajlari.value + (acikPencere to emptyList())
        }
    }

    @Volatile var bagliMi: Boolean = false
    private val _baglantiDurumu = MutableStateFlow("Bağlı değil (${DostYeriVarsayilan.SUNUCU_ADI})")
    val baglantiDurumu: StateFlow<String> = _baglantiDurumu.asStateFlow()

    // Baglanti istegi: kullanici bagli kalmak istiyor mu (otomatik
    // yeniden baglanma araligi dahil). Arayuz, on plan servisini ve
    // wake lock'u buna gore yonetir: gecici kopmada ikisi de yasar
    // (yeniden baglanma arka planda calissin), kullanici kesince /
    // /quit / cikista ikisi de durur, "bagli" bildirimi kalmaz.
    private val _baglantiIstegi = MutableStateFlow(false)
    val baglantiIstegi: StateFlow<Boolean> = _baglantiIstegi.asStateFlow()

    private val _pencereMesajlari = MutableStateFlow<Map<String, List<String>>>(mapOf("Sunucu" to emptyList()))
    val pencereMesajlari: StateFlow<Map<String, List<String>>> = _pencereMesajlari.asStateFlow()

    private val _kanalKullanicilari = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val kanalKullanicilari: StateFlow<Map<String, List<String>>> = _kanalKullanicilari.asStateFlow()

    // Ek kurali (Ali, 2026-12-19): [SM] (% halfop) ve kulaklik
    // (#Radyo'da op) eklerinden sadece SON alinan yetkinin eki
    // gorunur, digeri kaybolur. Her yetkinin ilk goruldugu sira
    // sayaci tutulur; yetki kaybedilirse o sira silinir, kalan ek
    // geri gorunur; yetki yeniden alinirsa yeni (son) sirayi alir.
    // Kalici degil: uygulama yeniden baslayinca ilk gorulen sira
    // baz alinir. Deger: kucuk harfli nick -> (halfop sirasi,
    // radyo op sirasi); yetki yoksa ilgili sira null.
    private val _ekSirasi = MutableStateFlow<Map<String, Pair<Int?, Int?>>>(emptyMap())
    val ekSirasi: StateFlow<Map<String, Pair<Int?, Int?>>> = _ekSirasi.asStateFlow()
    private var ekSayaci = 0
    private val ekKilidi = Any()

    // VIP/Gold kullanicilar G-Bot'un online duyurusundan taninir:
    // "Sunucumuz VIP Kullanıcısı Lia Şu Anda Online!" /
    // "DostYeri.Org Gold Kullanıcısı Lia Su Anda Online."
    // Degerler kucuk harfli nicklerdir; yildiz sadece
    // DostyeriRC'de gorunur, sunucuya bir sey gitmez.
    private val _vipNickler = MutableStateFlow<Set<String>>(emptySet())
    val vipNickler: StateFlow<Set<String>> = _vipNickler.asStateFlow()

    // Kullanici listelerinin TEK guncelleme kapisi: ek sirasini da
    // ayni anda isler ki yetki kazanim/kaybi kacirilmasin.
    private fun kullanicilariGuncelle(yeni: Map<String, List<String>>) {
        synchronized(ekKilidi) {
            // Multi-prefix NAMES ("~@%nick"): yetki on eklerin
            // icinde aranir, sadece basta degil.
            fun onEkler(uye: String) = uye.takeWhile { it in "~&@%+" }
            val halfop = yeni.values.flatten()
                .filter { '%' in onEkler(it) }
                .map { temizNick(it).lowercase() }.toSet()
            val radyo = yeni.entries
                .filter { it.key.equals("#Radyo", true) || it.key.equals("&Radyo", true) }
                .flatMap { it.value }
                .filter { uye -> onEkler(uye).any { it in "~&@" } }
                .map { temizNick(it).lowercase() }.toSet()
            val guncel = _ekSirasi.value.toMutableMap()
            for (nick in halfop + radyo) {
                val eski = guncel[nick]
                // Iki yetki ayni guncellemede ilk kez gorulurse sira
                // esit yazilir; beraberlik UI'da tutarlidir (🎧 kazanir),
                // dongu sirasi sonucu belirlemez.
                val ikisiDeYeni = nick in halfop && nick in radyo &&
                    eski?.first == null && eski?.second == null
                val ortakSira = if (ikisiDeYeni) ++ekSayaci else null
                val h = if (nick in halfop) eski?.first ?: ortakSira ?: ++ekSayaci else null
                val r = if (nick in radyo) eski?.second ?: ortakSira ?: ++ekSayaci else null
                guncel[nick] = h to r
            }
            guncel.keys.retainAll(halfop + radyo)
            _ekSirasi.value = guncel
            _kanalKullanicilari.value = yeni
        }
    }

    // Nick degisiminde ek sirasi yeni nicke tasinir; boylece sadece
    // nick degisti diye son alinan yetki degismez.
    private fun ekNickDegisti(eskiNick: String, yeniNick: String) {
        synchronized(ekKilidi) {
            val eski = _ekSirasi.value[eskiNick.lowercase()] ?: return
            _ekSirasi.value = _ekSirasi.value - eskiNick.lowercase() +
                (yeniNick.lowercase() to eski)
        }
    }

    private val _pencereler = MutableStateFlow<List<String>>(listOf("Sunucu"))
    val pencereler: StateFlow<List<String>> = _pencereler.asStateFlow()

    // Ozel pencere yeniden adlandirmalari: kucuk harfli eski ad ->
    // yeni ad. Arayuzdeki aktif pencere eski adda kalirsa bu
    // zinciri takip edip yeni ada gecer (aktif pencere kapanmis
    // sayilip komsuya atlamaz). Pencere listesi guncellenmeden
    // once yazilir ki arayuz etkisi zinciri hazir bulsun.
    @Volatile private var pencereAdiDegisimleri: Map<String, String> =
        emptyMap()
    fun pencereAdiDegisimHaritasi(): Map<String, String> =
        pencereAdiDegisimleri

    // Ali (2026-12-24): ozel mesaj uyarisi Sunucu'ya kisi basina
    // yalnizca ilk seferde yazilir; sonrasi sekme yanip soner.
    private val ozelUyariVerilenler = mutableSetOf<String>()
    private val _okunmamis = MutableStateFlow<Set<String>>(emptySet())
    val okunmamis: StateFlow<Set<String>> = _okunmamis.asStateFlow()
    private val _vurgulu = MutableStateFlow<Set<String>>(emptySet())
    val vurgulu: StateFlow<Set<String>> = _vurgulu.asStateFlow()
    private val _girisler = MutableStateFlow<Set<String>>(emptySet())
    val girisler: StateFlow<Set<String>> = _girisler.asStateFlow()
    // Arayuzde secili pencere: buraya gelen mesaj/olay sekme rengi
    // uretmez. Boylece aktif sekme mesaj gelince kirmizi/yesil olup
    // pencere degistirilene kadar bayat renkte kalmaz.
    @Volatile private var aktifPencereAdi = "Sunucu"
    // Secili pencere kullanicinin gozu onunde mi: kilit ekrani,
    // ayarlar, giris ekrani acikken veya uygulama arka plandayken
    // degildir. O sirada gelen mention/ozel mesaj izsiz
    // kaybolmasin: sekme isareti ve uyari satiri yine uretilir.
    @Volatile private var aktifPencereGorunur = true

    fun aktifPencereyiBildir(pencere: String, gorunur: Boolean = true) {
        aktifPencereAdi = kanonik(pencere.trim())
        aktifPencereGorunur = gorunur
        if (gorunur) pencereOkundu(aktifPencereAdi)
    }

    private fun aktifPencereMi(pencere: String): Boolean =
        aktifPencereGorunur &&
            kanonik(pencere.trim()).equals(aktifPencereAdi, ignoreCase = true)

    private fun sekmeIsaretle(
        akis: MutableStateFlow<Set<String>>,
        pencere: String
    ) {
        val hedef = kanonik(pencere.trim())
        if (hedef.isBlank() || aktifPencereMi(hedef)) return
        // Zaten isaretliyse yeni kume uretme (flood'da her mesajda
        // arayuz yeniden ciziliyordu).
        if (akis.value.contains(hedef)) return
        // Ayni pencerenin farkli buyuk/kucuk harfli eski kaydi kalmasin;
        // sekme listesinde gorunen kanonik ad kullanilsin.
        akis.value = akis.value.filterNot { it.equals(hedef, ignoreCase = true) }.toSet() + hedef
    }

    private fun okunmamisIsaretle(pencere: String) =
        sekmeIsaretle(_okunmamis, pencere)

    private fun vurguluIsaretle(pencere: String) =
        sekmeIsaretle(_vurgulu, pencere)

    private fun girisIsaretle(pencere: String) =
        sekmeIsaretle(_girisler, pencere)

    fun pencereOkundu(pencere: String) {
        _okunmamis.value = _okunmamis.value
            .filterNot { it.equals(pencere, ignoreCase = true) }.toSet()
        _vurgulu.value = _vurgulu.value
            .filterNot { it.equals(pencere, ignoreCase = true) }.toSet()
        _girisler.value = _girisler.value
            .filterNot { it.equals(pencere, ignoreCase = true) }.toSet()
    }

    private val _globalMesaj = MutableStateFlow<Pair<Int, String>?>(null)
    private val _nickSifreIstegi = MutableStateFlow(0)
    val nickSifreIstegi: StateFlow<Int> = _nickSifreIstegi.asStateFlow()
    val globalMesaj: StateFlow<Pair<Int, String>?> = _globalMesaj.asStateFlow()
    private var globalSayac = 0
    private val sonNamesZamani = mutableMapOf<String, Long>()
    private val sonKayitZamani = mutableMapOf<String, Long>()

    // Flood'da mesajlar toplu islenir: satirlar bekleyen kuyruga
    // girer, en fazla 80 ms'de bir tek StateFlow guncellemesiyle
    // pencerelere islenir. Tek mesajda gecikme hissedilmez,
    // saniyede onlarca mesajda arayuz kasmaz.
    private val bekleyenMesajlar =
        mutableMapOf<String, MutableList<String>>()
    private val bekleyenKilidi = Any()
    private var bekleyenPlanlandi = false
    private var sonMesajIsleme = 0L
    // MODE sonrasi NAMES istekleri kanal basina birlestirilir:
    // G-Bot temizliginde her MODE icin ayri NAMES gitmez.
    private val namesIsleri = mutableMapOf<String, Job>()

    private val _sonOzelMesaj = MutableStateFlow<Pair<String, String>?>(null)
    val sonOzelMesaj: StateFlow<Pair<String, String>?> = _sonOzelMesaj.asStateFlow()

    // Bildirim olaylari (ozel mesaj + kanal mention + notify).
    // Kuyruk (Channel) kullanilir: hizli ard arda gelen mesajlarda
    // tek StateFlow'daki gibi olaylar birbirini ezmez, hepsi sirayla
    // arayuze ulasir. Arayuz gece modu/bildirim anahtari/aktif
    // pencere kurallarina gore bildirim gosterir.
    private val bildirimKuyrugu = Channel<BildirimOlayi>(Channel.UNLIMITED)
    val bildirimler: Flow<BildirimOlayi> = bildirimKuyrugu.receiveAsFlow()
    private var bildirimSayaci = 0
    // Flood siniri: ayni kisiden dakikada en cok 5 bildirim;
    // fazlasi sessizce dusurulur (mesajin kendisi pencerede durur).
    private val bildirimZamanlari = mutableMapOf<String, ArrayDeque<Long>>()
    private fun bildirimYayinla(pencere: String, gonderen: String, mention: Boolean,
                                 notify: Boolean = false) {
        if (!notify) {
            val simdi = System.currentTimeMillis()
            val zamanlar = bildirimZamanlari.getOrPut(gonderen.lowercase()) {
                ArrayDeque()
            }
            while (zamanlar.isNotEmpty() && simdi - zamanlar.first() > 60_000)
                zamanlar.removeFirst()
            if (zamanlar.size >= 5) return
            zamanlar.addLast(simdi)
        }
        bildirimSayaci++
        bildirimKuyrugu.trySend(
            BildirimOlayi(bildirimSayaci, pencere, gonderen, mention, notify))
    }

    // Ozel mesaj floodu: ayni kisiden dakikada 30'dan fazla ozel
    // mesaj gelirse fazlasi sessizce dusurulur; pencere/log
    // sinirsiz buyumez. Ayrica ozel pencere sayisi en cok 60:
    // ustunde yeni ozel pencere acilmaz.
    private val ozelMesajZamanlari = mutableMapOf<String, ArrayDeque<Long>>()
    private val mentionZamanlari = mutableMapOf<String, ArrayDeque<Long>>()
    private fun floodMu(harita: MutableMap<String, ArrayDeque<Long>>,
                        gonderen: String, sinir: Int): Boolean {
        val simdi = System.currentTimeMillis()
        val zamanlar = harita.getOrPut(gonderen.lowercase()) { ArrayDeque() }
        while (zamanlar.isNotEmpty() && simdi - zamanlar.first() > 60_000)
            zamanlar.removeFirst()
        if (zamanlar.size >= sinir) return true
        zamanlar.addLast(simdi)
        return false
    }
    private fun ozelFloodMu(gonderen: String): Boolean =
        floodMu(ozelMesajZamanlari, gonderen, 30)

    // Ozel pencere acan her yol (PRIVMSG, NOTICE, CTCP) ayni
    // sinira uyar: ayni kisiden dakikada 30, toplam 60 ozel
    // pencere. Asilirsa satir sessizce dusurulur.
    private fun ozelPencereFloodMu(gonderen: String,
                                   pencere: String): Boolean {
        if (ozelFloodMu(gonderen)) return true
        val pencereVar = _pencereler.value.any {
            it.equals(pencere, ignoreCase = true)
        }
        if (pencereVar) return false
        val ozelSayisi = _pencereler.value.count {
            it != "Sunucu" && !it.startsWith("#") && !it.startsWith("&")
        }
        return ozelSayisi >= 60
    }

    private val _pingMs = MutableStateFlow<Long?>(null)
    val pingMs: StateFlow<Long?> = _pingMs.asStateFlow()

    // Kanal listesi: LIST cevabi (322 satirlari, 323 son).
    // 322 satirlari once tamponda birikir; arayuz her satirda tum
    // listeyi kopyalamak yerine kisa araliklarla toplu guncellenir.
    private val _kanalListesi = MutableStateFlow<List<KanalBilgisi>>(emptyList())
    val kanalListesi: StateFlow<List<KanalBilgisi>> = _kanalListesi.asStateFlow()
    private val _kanalListesiYukleniyor = MutableStateFlow(false)
    val kanalListesiYukleniyor: StateFlow<Boolean> = _kanalListesiYukleniyor.asStateFlow()
    private val _kanalListesiHata = MutableStateFlow(false)
    val kanalListesiHata: StateFlow<Boolean> = _kanalListesiHata.asStateFlow()
    // /list komutu arayuze kanallar diyalogunu acmasini soyler.
    // Kuyruk oldugu icin eski istek ekran yeniden kurulunca tekrar
    // diyalog acmaz.
    private val kanalListesiAcKuyrugu = Channel<Unit>(Channel.BUFFERED)
    val kanalListesiAcIstekleri: Flow<Unit> =
        kanalListesiAcKuyrugu.receiveAsFlow()
    // /q nick: arayuz dogrudan o nickin penceresine gecsin.
    private val pencereGecisKuyrugu = Channel<String>(Channel.BUFFERED)
    val pencereGecisIstekleri: Flow<String> =
        pencereGecisKuyrugu.receiveAsFlow()
    private val kanalListesiKilidi = Any()
    private val kanalListesiTamponu = linkedMapOf<String, KanalBilgisi>()
    private var kanalListesiNesli = 0
    private var kanalListesiYayinIsi: Job? = null
    private var kanalListesiZamanAsimiIsi: Job? = null

    private fun kanalListesiniYayinla(nesil: Int) {
        synchronized(kanalListesiKilidi) {
            if (nesil == kanalListesiNesli) {
                _kanalListesi.value = kanalListesiTamponu.values.toList()
            }
        }
    }

    private fun kanalListesiYayininiPlanla(nesil: Int) {
        synchronized(kanalListesiKilidi) {
            if (nesil != kanalListesiNesli ||
                kanalListesiYayinIsi?.isActive == true) return
            kanalListesiYayinIsi = scope.launch {
                kotlinx.coroutines.delay(250)
                synchronized(kanalListesiKilidi) {
                    if (nesil == kanalListesiNesli) {
                        kanalListesiYayinIsi = null
                    }
                }
                kanalListesiniYayinla(nesil)
            }
        }
    }

    fun kanalListesiIste() {
        synchronized(kanalListesiKilidi) {
            kanalListesiNesli++
            val nesil = kanalListesiNesli
            kanalListesiTamponu.clear()
            kanalListesiYayinIsi?.cancel()
            kanalListesiYayinIsi = null
            kanalListesiZamanAsimiIsi?.cancel()
            _kanalListesi.value = emptyList()
            _kanalListesiHata.value = false
            _kanalListesiYukleniyor.value = true
            kanalListesiZamanAsimiIsi = scope.launch {
                kotlinx.coroutines.delay(15_000)
                val zamanAsimi = synchronized(kanalListesiKilidi) {
                    if (nesil == kanalListesiNesli &&
                        _kanalListesiYukleniyor.value) {
                        kanalListesiZamanAsimiIsi = null
                        true
                    } else false
                }
                if (zamanAsimi) {
                    // Gelen satirlar kaybolmasin; kismi liste gosterilir
                    // ama tamamlanmadigi hata + Yenile ile belli olur.
                    kanalListesiniYayinla(nesil)
                    _kanalListesiYukleniyor.value = false
                    _kanalListesiHata.value = true
                }
            }
        }
        scope.launch(Dispatchers.IO) { hamGonder("LIST") }
    }

    fun kanalListesiAcVeIste() {
        kanalListesiAcKuyrugu.trySend(Unit)
        kanalListesiIste()
    }

    // Kanal modlari (324) ve ban listesi (367/368).
    private val _kanalModlari = MutableStateFlow<KanalModBilgisi?>(null)
    val kanalModlari: StateFlow<KanalModBilgisi?> = _kanalModlari.asStateFlow()
    private val _kanalKonulari = MutableStateFlow<Map<String,String>>(emptyMap())
    val kanalKonulari: StateFlow<Map<String,String>> = _kanalKonulari.asStateFlow()
    private fun konuGuncelle(kanal: String, konu: String) {
        val anahtar = _kanalKonulari.value.keys.firstOrNull { it.equals(kanal,true) } ?: kanal
        _kanalKonulari.value = _kanalKonulari.value + (anahtar to konu)
    }
    fun kanalKonusuDegistir(kanal: String, konu: String) {
        val temiz = konu.replace("\r"," ").replace("\n"," ").trim()
        scope.launch(Dispatchers.IO) { hamGonder("TOPIC $kanal :$temiz") }
    }
    private val _banListesi = MutableStateFlow<List<BanBilgisi>>(emptyList())
    val banListesi: StateFlow<List<BanBilgisi>> = _banListesi.asStateFlow()
    private val _banListesiYukleniyor = MutableStateFlow(false)
    val banListesiYukleniyor: StateFlow<Boolean> = _banListesiYukleniyor.asStateFlow()
    @Volatile private var banListesiKanali = ""
    // Kanal modu/ban hatasi (482 yetki yok vb.): diyalogda ve kanalda
    // gosterilsin diye sayacli olay.
    private val _kanalModHatasi = MutableStateFlow<Pair<Int, String>?>(null)
    val kanalModHatasi: StateFlow<Pair<Int, String>?> = _kanalModHatasi.asStateFlow()
    private var kanalModHataSayaci = 0

    fun kanalModlariIste(kanal: String) {
        _kanalModlari.value = null
        _kanalModHatasi.value = null
        scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal"); hamGonder("TOPIC $kanal") }
    }

    fun kanalModuDegistir(kanal: String, mod: Char, acik: Boolean,
                          parametre: String = "") {
        val isaret = if (acik) "+" else "-"
        val ek = if (parametre.isNotBlank()) " $parametre" else ""
        scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal $isaret$mod$ek") }
    }

    fun banListesiIste(kanal: String, hatayiTemizle: Boolean = true) {
        banListesiKanali = kanal
        _banListesi.value = emptyList()
        _banListesiYukleniyor.value = true
        if (hatayiTemizle) _kanalModHatasi.value = null
        scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +b") }
    }

    fun banKaldir(kanal: String, maske: String) {
        _banListesi.value = _banListesi.value.filterNot { it.maske == maske }
        scope.launch(Dispatchers.IO) {
            hamGonder("MODE $kanal -b $maske")
            // Yetki yoksa sunucu reddeder; listeyi tazeleyip gercek
            // durumu goster (kaldirilamayan ban geri gelir).
            kotlinx.coroutines.delay(700)
            if (banListesiKanali.equals(kanal, true))
                banListesiIste(kanal, hatayiTemizle = false)
        }
    }

    // Notify listesi: ayarlardaki nickler ISON ile takip edilir.
    // Deger: kucuk harfli nick -> cevrimici mi (bilinmiyorsa yok).
    private val notifyDurumu = mutableMapOf<String, Boolean>()
    private val notifyKilidi = Any()

    private fun notifyNickleri(): List<String> =
        (ayarlar?.getString("notifyNickler", "") ?: "")
            .split(",").map { it.trim() }.filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

    // Ayar degisince ve periyodik olarak cagrilir; bagli degilse
    // sessizce gecer. Liste bosalirsa bilinen durumlar temizlenir.
    fun notifySorgula() {
        if (!bagliMi || !kayitTamam) return
        val nickler = notifyNickleri()
        synchronized(notifyKilidi) {
            notifyDurumu.keys.retainAll(nickler.map { it.lowercase() }.toSet())
        }
        if (nickler.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            hamGonder("ISON " + nickler.joinToString(" "))
        }
    }

    // Kick olunca geri girme: kanal basina deneme sayisi ve son
    // kick zamani; ust uste kicklenirse bekleme katlanir.
    private val kickDenemeleri = mutableMapOf<String, Pair<Int, Long>>()
    private val kickGeriGirisJoblari = mutableMapOf<String, Job>()

    private fun kickGeriGirisIptal(kanal: String) {
        kickGeriGirisJoblari.remove(kanal.lowercase())?.cancel()
    }

    // Arayuz icin gecerli nick akisi: mention vurgusu ayar
    // nickine degil, su an gecerli nicke (nick degisimi / yedek
    // nick sonrasi da) bakar.
    private val _gecerliNick =
        MutableStateFlow(DostYeriVarsayilan.VARSAYILAN_NICK)
    val gecerliNickAkisi: StateFlow<String> = _gecerliNick.asStateFlow()
    private var aktifNick: String = DostYeriVarsayilan.VARSAYILAN_NICK
        set(value) {
            field = value
            _gecerliNick.value = value
        }
    // Arayuz icin: su an gecerli olan nick (yedek nicke dusulduyse o).
    // Hareketler menusunde kendi nickini tanimak icin kullanilir.
    val gecerliNick: String get() = aktifNick
    // Son baglanilan sunucu kayitli ana sunucu mu (sifre kapsami).
    // Istemcide tutulur: activity yenilense de sifirlanmaz,
    // yabanci sunucuda girilen NickServ sifresi kayitli
    // DostYeri sifresini ezemez.
    @Volatile var bagliSunucuAnaMi: Boolean = true
    // Istenen nick: baglanirken secilen (veya /nick ile degistirilen)
    // nick. Aktif nick bundan farkliysa (dolu oldugu icin nick_ vb.)
    // bosalinca geri alinir (ayarlardan kapatilabilir).
    private var istenenNick: String = DostYeriVarsayilan.VARSAYILAN_NICK
    private var yedekNick: String = ""
    private var yedekDenendi = false
    // Nick geri alma dongu korumasi: bot/servis nicki tekrar tekrar
    // degistirirse uygulama her seferinde geri almaya calisip
    // donguye girer. 2 dakika icinde en fazla 2 deneme yapilir,
    // sonrasi sessizce birakilir (aktif nick aynen kalir).
    private val nickGeriAlmaZamanlari = mutableListOf<Long>()
    private fun nickGeriAlmayiDene() {
        if (!(ayarlar?.getBoolean("nickGeriAl", true) ?: true)) return
        val simdi = System.currentTimeMillis()
        val izinVar = synchronized(nickGeriAlmaZamanlari) {
            nickGeriAlmaZamanlari.removeAll { simdi - it > 120_000 }
            if (nickGeriAlmaZamanlari.size >= 2) false
            else {
                nickGeriAlmaZamanlari.add(simdi)
                true
            }
        }
        if (izinVar)
            scope.launch(Dispatchers.IO) { hamGonder("NICK $istenenNick") }
    }
    // Nick dolu (433) sirasinda denenen nickler (kucuk harf):
    // asil -> yedek -> asil_ -> asil__ ... Ayni nick ikinci kez
    // denenmez (yedek, asil_ ile ayniysa bile sira ilerler).
    private val denenenNickler = mutableSetOf<String>()
    private var kayitTamam = false
    // Otomatik away: son mesaj yazma zamani + away durumu.
    @Volatile private var sonYazmaZamani = System.currentTimeMillis()
    @Volatile private var awayDurumu = false
    private var socket: Socket? = null
    private var writer: BufferedOutputStream? = null
    private var okumaJob: Job? = null
    private var pingJob: Job? = null
    // Sunucudan son satir alinan zaman: soket sessizce olurse
    // (Wi-Fi uyku, NAT dusmesi) okuma 180 sn zaman asimina kadar
    // asili kalir; ping dongusu sessizlik uzayinca soketi kapatip
    // hizli yeniden baglanmayi tetikler.
    @Volatile private var sonAlinanZamani = System.currentTimeMillis()
    @Volatile private var bagliKal = false
        set(value) {
            field = value
            _baglantiIstegi.value = value
        }
    @Volatile private var baglantiNesli = 0
    private var sonHost = DostYeriVarsayilan.HOST
    private var sonPort = DostYeriVarsayilan.PORT_TCP
    private var sonKanal = DostYeriVarsayilan.VARSAYILAN_KANAL
    private var sonTls = false
    // Yeniden baglanmada sunucu/NickServ/oper sifresi ve perform
    // komutlari tekrar gonderilsin diye son baglanti parametreleri
    // saklanir (sadece bellekte, diske yazilmaz).
    private var sonSunucuSifresi = ""
    private var sonNickServSifresi = ""
    private var sonOperNicki = ""
    private var sonOperSifresi = ""
    private var sonOzelKomutlar = ""
    // Otomatik yeniden baglanma (gece/gunduz fark etmez):
    // ilk 5 deneme kisa aralikla (2, 4, 8, 16, 32 sn),
    // sonrasi 5 dakikada bir sonsuza kadar devam eder;
    // vazgecilmez. Elle baglanma sayaci sifirlar; kayit
    // tamamlaninca (001) da sifirlanir. Kullanici kesince
    // (Cikis / Tum Kes / /quit) bagliKal=false olur;
    // servis/wake lock kapanir.
    private var yenidenBaglanmaDenemesi = 0
    // Elle /away ile konulan away: oto-away bunu kaldirmaz,
    // mesaj yazinca da kendiliginden kalkmaz.
    @Volatile private var elleAway = false

    // Kayit sonrasi islem (otomatik kanallara katilim, ardindan
    // NickServ/OPER/perform) her baglantida yalnizca bir kez
    // calisir: normalde 001 (welcome) gelince, 001 gelmezse
    // zaman asiminda. Islem nesil + sokete baglidir; eski
    // baglantinin 001'i veya zaman asimi yeni baglantinin
    // sifrelerini/komutlarini tetikleyemez.
    private val kayitKilidi = Any()
    private var bekleyenKayitNesli: Int? = null
    private var bekleyenKayitSoketi: Socket? = null
    private var bekleyenKayitIslemi: (suspend () -> Unit)? = null
    private var kayitZamanAsimiJob: Job? = null

    private fun bekleyenKaydiIptalEt(nesil: Int? = null) {
        val zamanAsimi = synchronized(kayitKilidi) {
            if (nesil != null && bekleyenKayitNesli != nesil) {
                null
            } else {
                bekleyenKayitNesli = null
                bekleyenKayitSoketi = null
                bekleyenKayitIslemi = null
                val job = kayitZamanAsimiJob
                kayitZamanAsimiJob = null
                job
            }
        }
        zamanAsimi?.cancel()
    }

    private fun kayitSonrasiIslemiBaslat(nesil: Int, soket: Socket) {
        val (islem, zamanAsimi) = synchronized(kayitKilidi) {
            if (bekleyenKayitNesli != nesil ||
                bekleyenKayitSoketi !== soket) {
                null to null
            } else {
                val bekleyen = bekleyenKayitIslemi
                bekleyenKayitNesli = null
                bekleyenKayitSoketi = null
                bekleyenKayitIslemi = null
                val job = kayitZamanAsimiJob
                kayitZamanAsimiJob = null
                bekleyen to job
            }
        }
        zamanAsimi?.cancel()
        if (islem != null) {
            scope.launch(Dispatchers.IO) { islem() }
        }
    }

    private fun kayitSonrasiIslemiPlanla(
        nesil: Int,
        soket: Socket,
        islem: suspend () -> Unit
    ) {
        bekleyenKaydiIptalEt()
        synchronized(kayitKilidi) {
            bekleyenKayitNesli = nesil
            bekleyenKayitSoketi = soket
            bekleyenKayitIslemi = islem
        }
        val zamanAsimi = scope.launch(Dispatchers.IO) {
            // 001 gelmezse baglanti asili kalmasin: makul bir
            // sure sonra ayni sirayla (once kanallar, sonra
            // NickServ/OPER/perform) yine gonderilir.
            kotlinx.coroutines.delay(30_000)
            kayitSonrasiIslemiBaslat(nesil, soket)
        }
        synchronized(kayitKilidi) {
            if (bekleyenKayitNesli == nesil &&
                bekleyenKayitSoketi === soket &&
                bekleyenKayitIslemi != null) {
                kayitZamanAsimiJob = zamanAsimi
            } else {
                zamanAsimi.cancel()
            }
        }
    }

    fun baglan(
        host: String = DostYeriVarsayilan.HOST,
        port: Int = DostYeriVarsayilan.PORT_TCP,
        nick: String = DostYeriVarsayilan.VARSAYILAN_NICK,
        ilkKanal: String = DostYeriVarsayilan.VARSAYILAN_KANAL,
        useTls: Boolean = false,
        sunucuSifresi: String = "",
        nickServSifresi: String = "",
        ozelKomutlar: String = "",
        alternatifNick: String = "",
        operNicki: String = "",
        operSifresi: String = "",
        otomatikYenidenBaglanma: Boolean = false
    ) {
        if (!otomatikYenidenBaglanma) yenidenBaglanmaDenemesi = 0
        bekleyenKaydiIptalEt()
        bagliKal = true
        sonHost = host; sonPort = port; sonKanal = ilkKanal; sonTls = useTls
        sonSunucuSifresi = sunucuSifresi; sonNickServSifresi = nickServSifresi
        sonOperNicki = operNicki.trim()
        sonOperSifresi = operSifresi; sonOzelKomutlar = ozelKomutlar
        baglantiNesli++
        val buNesil = baglantiNesli
        try { socket?.close() } catch (_: Exception) { }
        bagliKal = true
        aktifNick = nick.trim().ifBlank { DostYeriVarsayilan.VARSAYILAN_NICK }
        istenenNick = aktifNick
        yedekNick = alternatifNick.trim()
            .ifBlank { ayarlar?.getString("yedekNick", "")?.trim() ?: "" }
        yedekDenendi = false
        synchronized(denenenNickler) {
            denenenNickler.clear()
            denenenNickler.add(aktifNick.lowercase())
        }
        kayitTamam = false
        // Yeni oturumda +D yoktur; kilit simgesi/menu eski
        // oturumun durumunu gostermesin.
        ozelKilitAcik = false
        _ozelKilitAcik.value = false
        synchronized(notifyKilidi) { notifyDurumu.clear() }
        kickGeriGirisJoblari.values.forEach { it.cancel() }
        kickGeriGirisJoblari.clear()
        awayDurumu = false
        elleAway = false
        sonYazmaZamani = System.currentTimeMillis()
        val hedefHost = host.trim().ifBlank { DostYeriVarsayilan.HOST }

        _pingMs.value = null
        _baglantiDurumu.value = "Bağlanıyor ($hedefHost:$port)..."
        _pencereMesajlari.value = mapOf("Sunucu" to emptyList())
        kullanicilariGuncelle(emptyMap())
        _vipNickler.value = emptySet()
        _pencereler.value = listOf("Sunucu")
        pencereAdiDegisimleri = emptyMap()
        _okunmamis.value = emptySet()
        _vurgulu.value = emptySet()
        _girisler.value = emptySet()

        okumaJob = scope.launch(Dispatchers.IO) {
            try {
                val yeniSocket: Socket = if (useTls) {
                    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    val sslSocket = factory.createSocket() as javax.net.ssl.SSLSocket
                    sslSocket.connect(InetSocketAddress(hedefHost, port), 10_000)
                    // Sertifika adi kontrolu: sahte sertifikayla
                    // sifreler alinamasin. SNI + HTTPS kimlik dogrulama.
                    sslSocket.sslParameters = sslSocket.sslParameters.apply {
                        endpointIdentificationAlgorithm = "HTTPS"
                        setServerNames(mutableListOf<javax.net.ssl.SNIServerName>(
                            javax.net.ssl.SNIHostName(hedefHost)))
                    }
                    sslSocket.startHandshake()
                    sslSocket
                } else {
                    val tcpSocket = Socket()
                    tcpSocket.connect(InetSocketAddress(hedefHost, port), 10_000)
                    tcpSocket
                }
                if (buNesil != baglantiNesli) {
                    try { yeniSocket.close() } catch (_: Exception) { }
                    return@launch
                }
                yeniSocket.keepAlive = true
                yeniSocket.tcpNoDelay = true
                // 90 sn: ping dongusu (20 sn) sessizligi daha once
                // yakalar; bu, okumanin sonsuza kadar asili
                // kalmamasinin son guvencesi.
                yeniSocket.soTimeout = 90_000
                sonAlinanZamani = System.currentTimeMillis()
                socket = yeniSocket

                val reader = BufferedInputStream(yeniSocket.getInputStream())
                // Giden yazi satir satir kodlanir (hamGonder):
                // windows-1254'e sigan satirlar oyle gider ki
                // sunucudaki eski istemciler Turkce karakterleri
                // "Ä°yi akÅŸamlar" gibi bozuk gormesin; emoji gibi
                // 1254 disi karakter varsa satir UTF-8 gider.
                val yeniWriter = BufferedOutputStream(yeniSocket.getOutputStream())
                writer = yeniWriter
                // Kayit sonrasi gonderimler sadece KENDI baglantisina
                // gitsin: hizli kopup baska sunucuya baglanilirsa eski
                // sifreler/komutlar yeni baglantiya gitmez. Sifrelerin
                // yalnizca kayitli ana sunucuya verilmesi kurali
                // baglan() cagrisinda korunur; yabanci sunucuda bu
                // degerler bos gelir.
                val buBaglantiGecerli = {
                    bagliKal && buNesil == baglantiNesli &&
                        socket === yeniSocket && !yeniSocket.isClosed
                }

                // Sira: once kayit tamamlansin (001; gelmezse zaman
                // asimi), sonra otomatik kanallara katilim baslasin,
                // ardindan NickServ, OPER ve perform komutlari
                // gonderilsin. JOIN'ler ayni baglantinin yazicisina
                // dogrudan yazilir ki komutlar JOIN'lerin onune
                // gecmesin.
                val otomatikKanallar = ilkKanal.split(",")
                    .map { it.trim() }.filter { it.isNotBlank() }
                val performKomutlari = ozelKomutlar.lines()
                    .map { it.trim() }.filter { it.isNotBlank() }
                kayitSonrasiIslemiPlanla(buNesil, yeniSocket) {
                    for (kanal in otomatikKanallar) {
                        if (!buBaglantiGecerli()) {
                            return@kayitSonrasiIslemiPlanla
                        }
                        kanalaKatil(
                            kanal,
                            hemenGonder = true,
                            hedefWriter = yeniWriter,
                            hedefSocket = yeniSocket
                        )
                    }
                    // Sifre yalnizca istenen nickteyken gonderilir;
                    // nick askida kalip yedek nickte (nick_) girildiyse
                    // yanlis nicke sifre denenmez. Istenen nick geri
                    // alininca NICK isleyicisi identify gonderir.
                    if (nickServSifresi.isNotBlank() &&
                        aktifNick.equals(istenenNick, true) &&
                        buBaglantiGecerli()) {
                        hamGonder(
                            "PRIVMSG NickServ :IDENTIFY $nickServSifresi",
                            yeniWriter,
                            yeniSocket
                        )
                    }
                    if (operSifresi.isNotBlank() &&
                        buBaglantiGecerli()) {
                        // Oper nick alani bossa mevcut nick kullanilir.
                        val kullanilacakOperNicki =
                            operNicki.trim().ifBlank { aktifNick }
                        hamGonder(
                            "OPER $kullanilacakOperNicki $operSifresi",
                            yeniWriter,
                            yeniSocket
                        )
                        // Whois bildirimleri snomask W ile gelir; oper
                        // olduktan sonra iste ki "size whois komutunu
                        // uyguladı" satırı düşsün.
                        scope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(1_500)
                            if (buBaglantiGecerli()) {
                                hamGonder(
                                    "MODE $aktifNick +s +W",
                                    yeniWriter,
                                    yeniSocket
                                )
                            }
                        }
                    }
                    // Perform komutlari tek is parcaciginda sirayla
                    // gider; her komuttan once baglanti kontrolu
                    // yapilir.
                    for (komut in performKomutlari) {
                        if (!buBaglantiGecerli()) break
                        hamGonder(
                            komut.removePrefix("/"),
                            yeniWriter,
                            yeniSocket
                        )
                        kotlinx.coroutines.delay(300)
                    }
                }

                pencereEkle("Sunucu")
                mesajEkle("Sunucu", "*** $hedefHost:$port (${if (useTls) "TLS" else "TCP"}) bağlandı.")
                bagliMi = true
                _baglantiDurumu.value = "Bağlandı ($aktifNick)"

                if (sunucuSifresi.isNotBlank()) {
                    hamGonder("PASS $sunucuSifresi", yeniWriter, yeniSocket)
                }
                hamGonder("NICK $aktifNick", yeniWriter, yeniSocket)
                // ident sabit: DostyeriRC@ip
                hamGonder(
                    "USER DostyeriRC 0 * :DostYeriIRC",
                    yeniWriter,
                    yeniSocket
                )
                // Tek ping dongusu: yeni baglanti eskisini iptal eder;
                // nesil/soket kontrolu de gec uyanan eski dongunun
                // yeni baglantiya PING gondermesini engeller.
                pingJob?.cancel()
                pingJob = scope.launch(Dispatchers.IO) {
                    while (buNesil == baglantiNesli && bagliMi &&
                        socket === yeniSocket &&
                        yeniSocket.isConnected && !yeniSocket.isClosed) {
                        // Sessizlik cok uzadiysa soket olmus
                        // demektir (PONG bile gelmiyor): kapat ki
                        // okuma dongusu bitsin ve yeniden baglanma
                        // hemen baslasin. Telefon uyuyup uyanirsa
                        // ilk kontrolde bu yakalanir.
                        if (System.currentTimeMillis() - sonAlinanZamani > 70_000) {
                            try { yeniSocket.close() } catch (_: Exception) { }
                            break
                        }
                        hamGonder("PING ${System.currentTimeMillis()}")
                        kotlinx.coroutines.delay(20_000)
                    }
                }
                // Otomatik away + nick geri alma: 30 sn'de bir bak.
                // Away: X dk mesaj yazilmazsa AWAY, yazinca kaldirilir
                // (mesajVeyaKomutGonder). Ayar kapaliyken away kaldirilir.
                // Nick geri alma periyodik denenmez: baglanti kopup
                // nick askida (ghost) kalirsa yedek nickte (nick_)
                // sakin kalinir; istenen nicki kullanan cikarsa /
                // nick degistirirse o an bir kez denenir (QUIT/NICK).
                scope.launch(Dispatchers.IO) {
                    var notifySayaci = 0
                    while (yeniSocket.isConnected && !yeniSocket.isClosed &&
                        buNesil == baglantiNesli) {
                        kotlinx.coroutines.delay(30_000)
                        if (!bagliMi) continue
                        val otoAway = ayarlar?.getBoolean("otoAway", true) ?: true
                        val awayDakika = (ayarlar?.getInt("otoAwayDakika", 10) ?: 10)
                            .coerceIn(1, 120)
                        if (otoAway && !awayDurumu &&
                            System.currentTimeMillis() - sonYazmaZamani >=
                                awayDakika * 60_000L) {
                            awayDurumu = true
                            hamGonder("AWAY :Uzaktayım")
                        } else if (!otoAway && awayDurumu && !elleAway) {
                            awayDurumu = false
                            hamGonder("AWAY")
                        }
                        // Notify: 60 sn'de bir ISON ile yokla.
                        notifySayaci++
                        if (notifySayaci % 2 == 0) notifySorgula()
                    }
                }

                while (yeniSocket.isConnected && !yeniSocket.isClosed) {
                    val satir = satirOku(reader) ?: break
                    sonAlinanZamani = System.currentTimeMillis()
                    satiriIsle(satir, buNesil, yeniSocket)
                }
            } catch (e: Exception) {
                if (buNesil == baglantiNesli) {
                    val aciklama = when (e) {
                        is java.net.UnknownHostException ->
                            "Sunucu bulunamadı. Sunucu adresini kontrol edin."
                        is java.net.ConnectException ->
                            "Bağlantı reddedildi. Sunucu kapalı olabilir."
                        is java.net.SocketTimeoutException ->
                            "Bağlantı zaman aşımına uğradı. İnternetinizi kontrol edin."
                        is javax.net.ssl.SSLException ->
                            "Güvenli bağlantı kurulamadı. SSL ayarını kontrol edin."
                        else ->
                            "Bağlantı kurulamadı. İnternet bağlantınızı kontrol edin."
                    }
                    mesajEkle("Sunucu", "*** Bağlantı hatası: $aciklama")
                }
            } finally {
                if (buNesil != baglantiNesli) return@launch
                bekleyenKaydiIptalEt(buNesil)
                bagliMi = false
                // Eski ping degeri ekranda kalmasin; durum satiri
                // kopmayi ve (bagli kalmak isteniyorsa) yeniden
                // baglanma beklemesini dogru gostersin.
                _pingMs.value = null
                _baglantiDurumu.value = if (bagliKal)
                    "Bağlantı koptu, yeniden bağlanılıyor..."
                else "Bağlı değil (${DostYeriVarsayilan.SUNUCU_ADI})"
                mesajEkle("Sunucu", "*** Bağlantı kapandı.")
                if (bagliKal) {
                    yenidenBaglanmaDenemesi++
                    run {
                        // Vazgecme yok (Ali'nin kurali): gece/
                        // gunduz fark etmez, baglanti dusunce
                        // otomatik baglanilir. Ilk 5 deneme kisa
                        // aralikla (2, 4, 8, 16, 32 sn); 5 deneme
                        // de tutmazsa uygulama acik kaldigi surece
                        // 5 dakikada bir sonsuza kadar denenir.
                        // Kullanici keserse (Cikis / Tum Kes /
                        // /quit) bagliKal=false olur, deneme durur.
                        val beklemeSn =
                            if (yenidenBaglanmaDenemesi <= 5)
                                2L shl (yenidenBaglanmaDenemesi - 1)
                            else 300L
                        val beklemeYazisi =
                            if (beklemeSn >= 60L)
                                "${beklemeSn / 60} dakika"
                            else "$beklemeSn saniye"
                        mesajEkle("Sunucu",
                            "*** $beklemeYazisi içinde yeniden bağlanılıyor " +
                            "(deneme $yenidenBaglanmaDenemesi)...")
                        scope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(beklemeSn * 1000)
                            if (bagliKal && buNesil == baglantiNesli)
                                baglan(sonHost, sonPort, istenenNick, sonKanal, sonTls,
                                    sunucuSifresi = sonSunucuSifresi,
                                    nickServSifresi = sonNickServSifresi,
                                    ozelKomutlar = sonOzelKomutlar,
                                    alternatifNick = yedekNick,
                                    operNicki = sonOperNicki,
                                    operSifresi = sonOperSifresi,
                                    otomatikYenidenBaglanma = true)
                        }
                    }
                }
            }
        }
    }

    fun kanalaKatil(
        kanalAdi: String,
        hemenGonder: Boolean = false,
        hedefWriter: BufferedOutputStream? = null,
        hedefSocket: Socket? = null
    ) {
        val temiz = kanalAdi.trim()
        if (temiz.isBlank()) return
        // "/join #kanal anahtar": anahtar sekme adina yazilmaz,
        // JOIN ile birlikte gider, logda maskelenir.
        val parcalar = temiz.split(Regex("\\s+"), limit = 2)
        val hamKanal = parcalar[0]
        val anahtar = parcalar.getOrElse(1) { "" }.trim()
        val kanal = if (hamKanal.startsWith("#") || hamKanal.startsWith("&"))
            hamKanal else "#$hamKanal"
        pencereEkle(kanal)
        val komut = if (anahtar.isBlank()) "JOIN $kanal"
            else "JOIN $kanal $anahtar"
        if (hemenGonder) {
            // Kayit sonrasi otomatik katilimda JOIN, ardindan
            // gidecek NickServ/OPER/perform komutlarindan once
            // ayni baglantinin yazicisina dogrudan yazilir.
            hamGonder(komut, hedefWriter, hedefSocket)
        } else {
            scope.launch(Dispatchers.IO) {
                hamGonder(komut)
            }
        }
    }

    fun pencereKapat(pencereHam: String) {
        bekleyenMesajlariIsle()
        val pencere = kanonik(pencereHam.trim())
        if (pencere == "Sunucu") return
        kickGeriGirisIptal(pencere)
        scope.launch(Dispatchers.IO) {
            if (pencere.startsWith("#") || pencere.startsWith("&")) hamGonder("PART $pencere")
        }
        _pencereler.value = _pencereler.value.filterNot { it.equals(pencere, true) }
        // Kapanan pencereye ait eski yeniden adlandirma kaydi
        // kalmasin; ayni nickle acilan yeni pencere kapaninca
        // arayuz yanlislikla eski hedefe gitmesin.
        pencereAdiDegisimleri = pencereAdiDegisimleri.filterNot {
            it.key.equals(pencere, true) || it.value.equals(pencere, true)
        }
        logDisiSatirlar.remove(pencere)
        pencereOkundu(pencere)
        _pencereMesajlari.value = _pencereMesajlari.value - pencere
        kullanicilariGuncelle(_kanalKullanicilari.value - pencere)
    }

    fun ozelPencereAc(kullaniciAdi: String) {
        val temizNick = kullaniciAdi.trim().removePrefix("~").removePrefix("&")
            .removePrefix("@").removePrefix("%").removePrefix("+")
        if (temizNick.isNotBlank()) {
            pencereEkle(temizNick)
        }
    }

    // Karsi taraf nick degistirince ozel pencerenin adi da yeni
    // nick olur: mesajlar, log ve okunmamis/vurgu/giris isaretleri
    // yeni ada tasinir, sekme yerinde kalir (sira korunur), aktif
    // pencereyse aktif kalir (arayuz zinciri takip eder, buradaki
    // aktifPencereAdi da guncellenir). Yeni nickle acik baska bir
    // ozel pencere varsa ikisi birlesir. Sunucu/Global pencereleri
    // ve kanallar bu yoldan yeniden adlandirilmaz. Ekler
    // ([SM]/🎧/🛡️) ada/yetkiye bagli oldugundan yeni nicke gore
    // kendiliginden gorunur (ek sirasi ve kanal listeleri NICK
    // isleyicisinde ayrica guncellenir).
    private fun ozelPencereyiYenidenAdlandir(eskiNick: String,
                                             yeniNick: String) {
        bekleyenMesajlariIsle()
        if (yeniNick.startsWith("#") || yeniNick.startsWith("&") ||
            yeniNick.equals("Sunucu", true) ||
            yeniNick.equals("Global", true)) return
        val eskiPencere = _pencereler.value
            .firstOrNull { it.equals(eskiNick, true) } ?: return
        if (eskiPencere.startsWith("#") || eskiPencere.startsWith("&") ||
            eskiPencere.equals("Sunucu", true) ||
            eskiPencere.equals("Global", true)) return
        if (eskiPencere == yeniNick) return
        val hedefPencere = _pencereler.value.firstOrNull {
            it.equals(yeniNick, true) && !it.equals(eskiPencere, true)
        }
        // Zincir once yazilir: arayuz pencere listesi degisimini
        // islerken eski aktif adin yeni karsiligini bulabilsin.
        val zincir = pencereAdiDegisimleri.toMutableMap()
        zincir[eskiPencere.lowercase()] = yeniNick
        while (zincir.size > 20) zincir.remove(zincir.keys.first())
        pencereAdiDegisimleri = zincir
        // Mesajlar yeni ada tasinir (hedef pencere varsa birlesir).
        val mesajlar = _pencereMesajlari.value.toMutableMap()
        val eskiMesajlar = mesajlar.remove(eskiPencere).orEmpty()
        val hedefMesajlar = if (hedefPencere != null)
            mesajlar.remove(hedefPencere).orEmpty() else emptyList()
        mesajlar[yeniNick] = (eskiMesajlar + hedefMesajlar).takeLast(400)
        _pencereMesajlari.value = mesajlar
        // Sekme yerinde yeniden adlandirilir; sira korunur,
        // birlesen hedef sekmesi duser.
        _pencereler.value = _pencereler.value.mapNotNull { pencere ->
            when {
                pencere.equals(eskiPencere, true) -> yeniNick
                hedefPencere != null &&
                    pencere.equals(hedefPencere, true) -> null
                else -> pencere
            }
        }
        // Okunmamis/vurgu/giris isaretleri yeni ada tasinir.
        fun tasinmis(kume: Set<String>): Set<String> = kume.map {
            if (it.equals(eskiPencere, true) ||
                (hedefPencere != null && it.equals(hedefPencere, true)))
                yeniNick else it
        }.toSet()
        _okunmamis.value = tasinmis(_okunmamis.value)
        _vurgulu.value = tasinmis(_vurgulu.value)
        _girisler.value = tasinmis(_girisler.value)
        if (aktifPencereAdi.equals(eskiPencere, true) ||
            (hedefPencere != null &&
                aktifPencereAdi.equals(hedefPencere, true)))
            aktifPencereAdi = yeniNick
        // Kayitli log yeni ada tasinir (hedef logu varsa birlesir).
        kayitlar?.let { kayit ->
            val eskiLog = kayit.getString(eskiPencere, null)
            val hedefLog = hedefPencere?.let { kayit.getString(it, null) }
            if (eskiLog != null || hedefLog != null) {
                val birlesik = listOfNotNull(eskiLog, hedefLog)
                    .flatMap { it.lines() }.takeLast(200)
                    .joinToString("\n")
                val editor = kayit.edit().remove(eskiPencere)
                if (hedefPencere != null) editor.remove(hedefPencere)
                editor.putString(yeniNick, birlesik).apply()
            }
        }
        // Log disi satir kayitlari ve son kayit zamani da tasinir
        // ki log anahtari kurallari yeni adda aynen sursun.
        val eskiDisi = logDisiSatirlar.remove(eskiPencere)
        val hedefDisi = hedefPencere?.let { logDisiSatirlar.remove(it) }
        if (eskiDisi != null || hedefDisi != null) {
            val birlesik = mutableMapOf<String, Int>()
            listOfNotNull(eskiDisi, hedefDisi).forEach { harita ->
                harita.forEach { (satir, adet) ->
                    birlesik[satir] = (birlesik[satir] ?: 0) + adet
                }
            }
            logDisiSatirlar[yeniNick] = birlesik
        }
        val eskiZaman = sonKayitZamani.remove(eskiPencere)
        val hedefZaman = hedefPencere?.let { sonKayitZamani.remove(it) }
        listOfNotNull(eskiZaman, hedefZaman).maxOrNull()?.let {
            sonKayitZamani[yeniNick] = it
        }
    }


    // Gelen satir cozumleme: once kati UTF-8. Tutmazsa satir
    // ya windows-1254'tur (eski istemciler) ya da icinde tek
    // tuk bozuk/1254 bayt olan UTF-8'dir (botlar karisik
    // gonderebilir). Tek bozuk bayt yuzunden butun satir
    // 1254 okunursa UTF-8 Turkce "Ä°yi akÅŸamlar" olur; o
    // yuzden gecerli UTF-8 dizileri agirlikli puanlanir
    // (2 bayt=1, 3 bayt=3, 4 bayt/emoji=4): puan bozuk
    // bayttan az degilse karma cozum yapilir; gecerli
    // diziler UTF-8, bozuk baytlar tek tek windows-1254
    // okunur. Boylece satirda Turkce 1254 baytlari olsa
    // bile emoji "ğ" ve kutulara donusmez.
    private fun utf8DiziUzunlugu(baytlar: ByteArray, i: Int): Int {
        val b0 = baytlar[i].toInt() and 0xFF
        val uzunluk = when (b0) {
            in 0xC2..0xDF -> 2
            in 0xE0..0xEF -> 3
            in 0xF0..0xF4 -> 4
            else -> return 0
        }
        if (i + uzunluk > baytlar.size) return 0
        val b1 = baytlar[i + 1].toInt() and 0xFF
        val ikinciAralik = when (b0) {
            0xE0 -> 0xA0..0xBF
            0xED -> 0x80..0x9F
            0xF0 -> 0x90..0xBF
            0xF4 -> 0x80..0x8F
            else -> 0x80..0xBF
        }
        if (b1 !in ikinciAralik) return 0
        for (j in 2 until uzunluk) {
            val bj = baytlar[i + j].toInt() and 0xFF
            if (bj !in 0x80..0xBF) return 0
        }
        return uzunluk
    }

    private fun baytlariCoz(baytlar: ByteArray): String {
        try {
            return Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(baytlar)).toString()
        } catch (e: CharacterCodingException) {
            // Asagida karma/1254 cozum yapilir.
        }
        val tr1254 = Charset.forName("windows-1254")
        var utf8Puani = 0
        var gucluDizi = false
        var bozukBayt = 0
        var i = 0
        while (i < baytlar.size) {
            val b = baytlar[i].toInt() and 0xFF
            if (b < 0x80) {
                i++
            } else {
                val uzunluk = utf8DiziUzunlugu(baytlar, i)
                if (uzunluk > 0) {
                    utf8Puani += when (uzunluk) {
                        2 -> 1
                        3 -> 3
                        else -> 4
                    }
                    // 3/4 baytlik gecerli dizi (emoji/sembol)
                    // 1254 Turkce metinde rastgele olusmaz;
                    // varsa satir ne kadar Turkce olursa olsun
                    // karma cozum uygulanir.
                    if (uzunluk >= 3) gucluDizi = true
                    i += uzunluk
                } else {
                    bozukBayt++
                    i++
                }
            }
        }
        if (!gucluDizi && (utf8Puani == 0 || bozukBayt > utf8Puani)) {
            return String(baytlar, tr1254)
        }
        val sonuc = StringBuilder(baytlar.size)
        i = 0
        while (i < baytlar.size) {
            val b = baytlar[i].toInt() and 0xFF
            if (b < 0x80) {
                sonuc.append(b.toChar())
                i++
            } else {
                val uzunluk = utf8DiziUzunlugu(baytlar, i)
                if (uzunluk > 0) {
                    sonuc.append(String(baytlar, i, uzunluk, Charsets.UTF_8))
                    i += uzunluk
                } else {
                    sonuc.append(String(baytlar, i, 1, tr1254))
                    i++
                }
            }
        }
        return sonuc.toString()
    }

    // Sunucu Türkçe karakterleri windows-1254 ile gönderebilir.
    private fun satirOku(girdi: BufferedInputStream): String? {
        // Satir uzunlugu sinirli (32 KB): sunucu satir sonu
        // gondermeden veri yollarssa bellek dolmaz; fazlasi
        // satir sonuna kadar okunup atilir. Uzun mesajlar
        // bizim tarafta kesilmez, tamami gosterilir.
        val tampon = ByteArrayOutputStream()
        var b = girdi.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code && tampon.size() < 32768) tampon.write(b)
            b = girdi.read()
        }
        return baytlariCoz(tampon.toByteArray())
    }

    private fun temizNick(ham: String): String =
        ham.trim().trimStart('~', '&', '@', '%', '+')

    private val listeSatiriDeseni =
        Regex("^:\\S+ 322 \\S+ (\\S+) (\\d+) ?:(.*)$")
    private val renkKoduDeseni = Regex("\u0003\\d{0,2}(,\\d{0,2})?")
    private val hexRenkDeseni =
        Regex("\u0004([0-9A-Fa-f]{6})?(,[0-9A-Fa-f]{6})?")
    private val bicimKoduDeseni =
        Regex("[\u0002\u0004\u0011\u001D\u001E\u001F\u000F\u0016]")

    private fun renkKodlariniTemizle(metin: String): String {
        if (metin.none { it.code in setOf(3, 4, 2, 17, 29, 30, 31, 15, 22) })
            return metin
        return metin.replace(renkKoduDeseni, "")
            .replace(hexRenkDeseni, "")
            .replace(bicimKoduDeseni, "")
    }

    // VIP/Gold duyurusu sadece G-Bot'tan gelirse gecerli. Duyuru
    // renkli gelebilir; once mIRC renk/bicim kodlari temizlenir.
    // Turkce harfli ve harfsiz yazimlarin ikisi de kabul edilir.
    private fun vipDuyurusunuIsle(gonderen: String, metin: String) {
        if (!gonderen.equals("G-Bot", ignoreCase = true)) return
        val temiz = renkKodlariniTemizle(metin)
        val eslesme = Regex(
            "(?i)\\b(?:VIP|Gold)\\s+Kullan[ıi]c[ıi]s[ıi]\\s+" +
                "([\\p{L}\\p{N}_\\-\\[\\]\\\\`^{|}]+)\\s+" +
                "[ŞS]u\\s+Anda\\s+Online\\b"
        ).find(temiz) ?: return
        val nick = eslesme.groupValues[1].lowercase()
        if (nick.isNotBlank()) _vipNickler.value = _vipNickler.value + nick
    }

    // Mention sadece nick kelime olarak gecince: renk kodlari atilir,
    // nick baska bir kelimenin/nickin parcasiysa (orn. icinde geciyorsa)
    // mention sayilmaz. Boylece konu/bot satirlari yanlis uyari uretmez.
    private var mentionDesenCache: Pair<String, Regex>? = null
    private fun mentionDeseni(): Regex {
        val mevcut = mentionDesenCache
        if (mevcut != null && mevcut.first == aktifNick) return mevcut.second
        val desen = Regex("(?i)(?<![\\p{L}\\p{N}_\\-\\[\\]\\\\`^{|}])" +
            Regex.escape(aktifNick) + "(?![\\p{L}\\p{N}_\\-\\[\\]\\\\`^{|}])")
        mentionDesenCache = aktifNick to desen
        return desen
    }

    private fun nickGeciyorMu(metin: String): Boolean {
        if (aktifNick.isBlank()) return false
        if (!metin.contains(aktifNick, ignoreCase = true)) return false
        val temiz = renkKodlariniTemizle(metin)
        return mentionDeseni().containsMatchIn(temiz)
    }

    private fun yetkiSirasi(ham: String): Int {
        // Multi-prefix ("~@%nick"): en yuksek on ek belirler.
        val onEkler = ham.takeWhile { it in "~&@%+" }
        return when {
            '~' in onEkler -> 0
            '&' in onEkler -> 1
            '@' in onEkler -> 2
            '%' in onEkler -> 3
            '+' in onEkler -> 4
            else -> 5
        }
    }

    // Aynı nick tek satırda, en yüksek yetkisiyle; yetkiye göre, içinde alfabetik.
    private fun kullanicilariSirala(liste: List<String>): List<String> {
        val enIyi = linkedMapOf<String, String>()
        for (ham in liste) {
            val anahtar = temizNick(ham).lowercase()
            if (anahtar.isBlank()) continue
            val mevcut = enIyi[anahtar]
            if (mevcut == null || yetkiSirasi(ham) < yetkiSirasi(mevcut)) enIyi[anahtar] = ham
        }
        return enIyi.values.sortedWith(
            compareBy<String> { yetkiSirasi(it) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { temizNick(it) }
        )
    }

    private fun satiriIsle(satir: String, nesil: Int, soket: Socket) {
        // Komut, satirin komut konumundan okunur: [:onek] KOMUT ...
        // Mesaj/konu/MOTD iceriginde gecen MODE, PONG, 433 gibi
        // kelimeler komut sanilmaz.
        val onEk = if (satir.startsWith(":"))
            satir.substring(1).substringBefore(" ") else ""
        val komutGovde = if (satir.startsWith(":"))
            satir.substringAfter(" ", missingDelimiterValue = "") else satir
        val komut = komutGovde.substringBefore(" ").uppercase()
        val komutArgumanlari =
            komutGovde.substringAfter(" ", missingDelimiterValue = "")

        if (komut == "PING") {
            val payload = komutArgumanlari.trim()
            scope.launch(Dispatchers.IO) {
                hamGonder("PONG $payload")
            }
            return
        }

        if (komut == "PONG") {
            val damga = komutArgumanlari.substringAfterLast(":").trim().toLongOrNull()
                ?: komutArgumanlari.substringAfterLast(" ").trim().toLongOrNull()
            if (damga != null) {
                val olculen = System.currentTimeMillis() - damga
                val onceki = _pingMs.value
                _pingMs.value = if (onceki == null || olculen < onceki) olculen
                    else (onceki * 3 + olculen) / 4
            }
            return
        }
        // NOTICE ve oper duyuruları (WALLOPS vb.): sunucu kaynaklı olanlar
        // (gönderen sunucu adı/servis, örn. whois uygulandı bildirimi)
        // her zaman "Sunucu" penceresine; kanal notice'ı kanala,
        // kullanıcıdan gelen özel notice, Ali'nin isteğiyle, o an
        // bakılan pencerede notice olarak görünür (özel açılmaz).
        val noticeKomutu = komut
            .takeIf { it in setOf("NOTICE", "WALLOPS", "GLOBOPS", "CHATOPS", "LOCOPS") }
        if (noticeKomutu != null) {
            val gonderen = onEk.substringBefore("!").ifBlank { DostYeriVarsayilan.SUNUCU_ADI }
            val kalan = komutGovde.substringAfter(" ", missingDelimiterValue = "")
            val hedef = if (noticeKomutu == "NOTICE") kalan.substringBefore(" ") else ""
            val metin = when {
                kalan.startsWith(":") -> kalan.drop(1).trim()
                kalan.contains(" :") -> kalan.substringAfter(" :").trim()
                else -> kalan.removePrefix(hedef).trim()
            }
            vipDuyurusunuIsle(gonderen, metin)
            if (yoksayilanlar.contains(gonderen.lowercase())) return
            val temizHedef = hedef.trimStart('+', '@', '%')
            val servisler = setOf("nickserv", "chanserv", "operserv", "global",
                "memoserv", "hostserv", "botserv", "statserv")
            val sunucudan = !onEk.contains("!") || gonderen.contains(".") ||
                servisler.contains(gonderen.lowercase())
            // Global duyurulari ust kayan yaziya ek olarak ozel
            // mesajlar grubundaki "Global" penceresinde toplanir.
            // Pencere kapatilsa bile sonraki Global mesajinda
            // mesajEkle/pencereEkle yoluyla yeniden acilir; Sunucu
            // penceresine ayrica yazilmaz.
            val globalMi = noticeKomutu == "NOTICE" &&
                gonderen.equals("Global", ignoreCase = true)
            val pencere = when {
                globalMi -> "Global"
                temizHedef.startsWith("#") || temizHedef.startsWith("&") -> temizHedef
                noticeKomutu != "NOTICE" -> "Sunucu"
                sunucudan -> "Sunucu"
                hedef.equals(aktifNick, ignoreCase = true) -> aktifPencereAdi
                else -> "Sunucu"
            }
            // Ozel NOTICE de flood sinirina uyar (servis/Global
            // ve kanal notice'lari haric).
            if (hedef.equals(aktifNick, ignoreCase = true) && !sunucudan && !globalMi &&
                !gonderen.equals(aktifNick, ignoreCase = true) &&
                ozelPencereFloodMu(gonderen, pencere)) return
            mesajEkle(pencere, "-$gonderen- $metin")
            val ctcpMi = metin.startsWith("\u0001") &&
                !metin.startsWith("\u0001ACTION ")
            if (!ctcpMi && globalMi) {
                // Ozel mesaj gibi yeni mesaj kirmizisi; aktif
                // penceredeyse yardimci fonksiyon isaretlemez.
                // Bildirim uretilmez, kayan yazi zaten haber verir.
                okunmamisIsaretle("Global")
            } else if (!ctcpMi && pencere == "Sunucu" && sunucudan) {
                // Oper/sunucu bildirimi gözden kaçmasın: Sunucu sekmesi vurgulansın.
                okunmamisIsaretle("Sunucu")
                vurguluIsaretle("Sunucu")
            } else if (!ctcpMi &&
                (pencere.startsWith("#") || pencere.startsWith("&")) &&
                !gonderen.equals(aktifNick, ignoreCase = true)) {
                // Kanal NOTICE'i de yeni mesajdir: kirmizi; nick
                // kelime olarak geciyorsa mention yesili oncelikli olur.
                okunmamisIsaretle(pencere)
                if (nickGeciyorMu(metin)) vurguluIsaretle(pencere)
            } else if (!ctcpMi && pencere == gonderen &&
                !gonderen.equals(aktifNick, ignoreCase = true)) {
                // Ozel mesaj sekmesi kirmizi olur (okunmamis); yesil
                // sadece kanalda nick mention icin.
                okunmamisIsaretle(pencere)
            }
            if (gonderen.equals("NickServ", true) &&
                aktifNick.equals(istenenNick, true)) {
                val kucuk = metin.lowercase()
                if (kucuk.contains("identify") || kucuk.contains("kayıtlı") ||
                    kucuk.contains("kayitli") || kucuk.contains("registered") ||
                    kucuk.contains("şifrenizi") || kucuk.contains("sifrenizi")) {
                    _nickSifreIstegi.value++
                }
            }
            if (gonderen.equals("Global", true)) {
                globalSayac++
                _globalMesaj.value = globalSayac to metin
            }
            return
        }
        if (satir.startsWith(":") && komut == "MODE") {
            val gonderen = onEk.substringBefore("!")
            val kalan = komutArgumanlari
            val hedef = kalan.substringBefore(" ")
            val degisiklik = kalan.substringAfter(" ", missingDelimiterValue = "")
            if (hedef.startsWith("#") || hedef.startsWith("&")) {
                mesajEkle(hedef, "** $gonderen, $degisiklik modunu ayarladı")
                girisIsaretle(hedef)
                // NAMES birlestirme: 1,5 sn icindeki MODE'lar tek
                // NAMES istegiyle cevaplanir (kullanici listesi
                // yine guncellenir, sadece toplu).
                namesIsleri.remove(hedef.lowercase())?.cancel()
                namesIsleri[hedef.lowercase()] = scope.launch(Dispatchers.IO) {
                    kotlinx.coroutines.delay(1500)
                    hamGonder("NAMES $hedef")
                }
                // Kanal ayarlari ekrani bu kanali gosteriyorsa modlari
                // tazele ki anahtarlar gercek durumu gostersin.
                if (_kanalModlari.value?.kanal?.equals(hedef, true) == true) {
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(300)
                        hamGonder("MODE $hedef")
                    }
                }
            } else if (hedef.equals(aktifNick, ignoreCase = true)) {
                // Kendi nick modumuz: +D/-D elle komutla veya
                // sunucudan degisse de kilit simgesi/menu gercek
                // durumu gostersin.
                var isaret = '+'
                for (harf in degisiklik.substringBefore(" ")) {
                    when (harf) {
                        '+', '-' -> isaret = harf
                        'D' -> {
                            ozelKilitAcik = isaret == '+'
                            _ozelKilitAcik.value = ozelKilitAcik
                        }
                    }
                }
            }
            return
        }
        if (satir.startsWith(":") && komut == "PRIVMSG") {
            val gonderen = onEk.substringBefore("!")
            val kalan = komutArgumanlari
            val hedef = kalan.substringBefore(" ")
            val metin = kalan.substringAfter(" :", missingDelimiterValue = kalan)
            vipDuyurusunuIsle(gonderen, metin)
            if (yoksayilanlar.contains(gonderen.lowercase())) return

            val temizHedef2 = hedef.trimStart('+', '@', '%')
            val pencere = if (hedef.equals(aktifNick, ignoreCase = true)) gonderen else temizHedef2
            val ctcpMi = metin.startsWith("\u0001") &&
                !metin.startsWith("\u0001ACTION ")
            // Flood siniri: cok hizli ozel mesaj fazlasi sessizce
            // dusurulur; yeni ozel pencere sayisi da sinirli.
            // CTCP de ozel pencere actigi icin sinira dahildir.
            if (pencere == gonderen &&
                !gonderen.equals(aktifNick, ignoreCase = true)) {
                if (ozelPencereFloodMu(gonderen, pencere)) return
            }
            if (pencere == gonderen) {
                _sonOzelMesaj.value = gonderen to metin
                if (!ctcpMi && !gonderen.equals(aktifNick, ignoreCase = true)) {
                    bildirimYayinla(pencere, gonderen, mention = false)
                }
                if (!ctcpMi && !aktifPencereMi(pencere) &&
                    ozelUyariVerilenler.add(pencere.lowercase())) {
                    // Uyari satiri sadece Sunucu penceresine, kisi
                    // basina ilk seferde yazilir.
                    mesajEkle("Sunucu", "** $gonderen'den yeni özel mesaj")
                }
            } else if (nickGeciyorMu(metin) &&
                !gonderen.equals(aktifNick, ignoreCase = true)) {
                // Mention floodu: dakikada 30'dan fazlasinda bildirim
                // ve Sunucu'ya uyari satiri uretilmez;
                // mesajin kendisi kanalda gorunmeye devam eder.
                val mentionFlood = !ctcpMi &&
                    floodMu(mentionZamanlari, gonderen, 30)
                if (!ctcpMi && !mentionFlood)
                    bildirimYayinla(pencere, gonderen, mention = true)
                if (!ctcpMi && !mentionFlood && !aktifPencereMi(pencere)) {
                    // Uyari satiri sadece Sunucu penceresine yazilir;
                    // kanallara/ozel pencerelere (ve loglarina) gitmez.
                    mesajEkle("Sunucu", "** $gonderen, $pencere kanalında takma adınızı söyledi")
                }
            }
            pencereEkle(pencere)
            if (!ctcpMi && !gonderen.equals(aktifNick, true)) {
                // Yeni mesaj (kanal/ozel): sekme kirmizi (okunmamis).
                // Yesil (vurgulu) sadece kanalda nick kelime olarak
                // gecince; ozel mesajin kendisi yesil yapmaz. Aktif
                // pencere yardimci fonksiyonlarda isaretlenmez.
                okunmamisIsaretle(pencere)
                if (pencere != gonderen && nickGeciyorMu(metin)) {
                    vurguluIsaretle(pencere)
                }
            }
            if (metin.startsWith("\u0001ACTION ") && metin.endsWith("\u0001")) {
                mesajEkle(pencere, "* $gonderen " + metin.removePrefix("\u0001ACTION ").removeSuffix("\u0001"))
            } else if (metin.startsWith("\u0001")) {
                // diger CTCP isteklerini gosterme
            } else {
                mesajEkle(pencere, "($gonderen) $metin")
            }
            return
        }

        // Konu degisimi: ham satir Sunucu'ya dusmesin, ilgili kanalda
        // duzgun satir olsun. Sekmeyi kirmizi yapmaz, en fazla amber.
        // Mention da sayilmaz (konu metninde nick gecse bile uyari yok).
        // Oneksiz gelse bile komut konumundan taninir; bilinmeyen
        // satir yedegine dusup Sunucu'ya ham gidemez. Pencere acik
        // degilse (kanal kapatilmis/girilmemis) pencere yeniden
        // acilmaz ve satir hicbir yere dusmez.
        if (komut == "TOPIC") {
            val nick = onEk.substringBefore("!")
            val kalan = komutGovde.substringAfter(" ", missingDelimiterValue = "")
            val kanal = kalan.substringBefore(" ").trim()
            val konu = if (kalan.contains(" :")) kalan.substringAfter(" :")
                else kalan.substringAfter(" ", missingDelimiterValue = "")
            if ((kanal.startsWith("#") || kanal.startsWith("&")) &&
                _pencereler.value.any { it.equals(kanal, ignoreCase = true) }) {
                konuGuncelle(kanal, konu)
                mesajEkle(kanal, "** $nick $kanal konusunu değiştirdi: $konu")
                girisIsaretle(kanonik(kanal))
            }
            return
        }
        if (satir.startsWith(":") && komut == "KICK") {
            val nick = onEk.substringBefore("!")
            val kalan = komutGovde.substringAfter(" ", missingDelimiterValue = "")
            val kanal = kalan.substringBefore(" ").trim()
            val hedef = kalan.substringAfter(" ", missingDelimiterValue = "").substringBefore(" ").trim()
            val sebep = if (kalan.contains(" :")) kalan.substringAfter(" :") else ""
            if (kanal.startsWith("#") || kanal.startsWith("&")) {
                mesajEkle(kanal, "** $hedef, $nick tarafından $kanal kanalından atıldı" +
                    if (sebep.isNotBlank()) " ($sebep)" else "")
                girisIsaretle(kanonik(kanal))
                kullaniciCikar(kanonik(kanal), hedef)
                // Kendimiz atildiysak ve ayar aciksa geri gir: ilk
                // sefer 3 sn, ust uste kicklenirse bekleme katlanir
                // (3, 6, 12, 24, 48, en cok 60 sn). Banliysak sunucu
                // 474 ile reddeder ve deneme birakilir.
                if (hedef.equals(aktifNick, true) &&
                    (ayarlar?.getBoolean("kickGeriGir", true) ?: true)) {
                    val anahtar = kanal.lowercase()
                    val simdi = System.currentTimeMillis()
                    val onceki = kickDenemeleri[anahtar]
                    val deneme = if (onceki == null ||
                        simdi - onceki.second > 5 * 60_000L) 1 else onceki.first + 1
                    kickDenemeleri[anahtar] = deneme to simdi
                    val beklemeSn = minOf(3L shl minOf(deneme - 1, 5), 60L)
                    mesajEkle(kanal, "** $beklemeSn saniye içinde $kanal kanalına geri girilecek")
                    val nesil = baglantiNesli
                    kickGeriGirisJoblari.remove(anahtar)?.cancel()
                    kickGeriGirisJoblari[anahtar] = scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(beklemeSn * 1000)
                        if (bagliKal && bagliMi && nesil == baglantiNesli &&
                            (ayarlar?.getBoolean("kickGeriGir", true) ?: true) &&
                            _pencereler.value.any { it.equals(kanal, true) }) {
                            hamGonder("JOIN $kanal")
                        }
                    }
                }
            }
            return
        }
        if (satir.startsWith(":") && komut == "INVITE") {
            val nick = onEk.substringBefore("!")
            val kanal = komutGovde.substringAfterLast(" ").removePrefix(":").trim()
            mesajEkle("Sunucu", "** $nick sizi $kanal kanalına davet etti")
            okunmamisIsaretle("Sunucu")
            return
        }

        if (komut == "353") {
            // :sunucu 353 nick = #kanal :~kurucu &yonetici @op %halfop +voice uye
            val kanal = kanonik(komutArgumanlari.split(" ")
                .firstOrNull { it.startsWith("#") || it.startsWith("&") } ?: "")
            val uyelerStr = satir.substringAfterLast(" :", missingDelimiterValue = "").trim()
            if (kanal.isNotBlank() && uyelerStr.isNotBlank()) {
                val yeniUyeler = uyelerStr.split(" ").filter { it.isNotBlank() }
                val simdi = System.currentTimeMillis()
                val onceki = sonNamesZamani[kanal] ?: 0L
                sonNamesZamani[kanal] = simdi
                scope.launch(Dispatchers.Main) {
                    val mevcut = if (simdi - onceki > 2000) emptyList()
                        else _kanalKullanicilari.value[kanal].orEmpty()
                    kullanicilariGuncelle(_kanalKullanicilari.value +
                        (kanal to kullanicilariSirala(mevcut + yeniUyeler)))
                }
            }
            return
        }

        if (satir.startsWith(":") && komut == "JOIN") {
            val nick = onEk.substringBefore("!")
            val kanal = komutArgumanlari.substringBefore(" ").removePrefix(":").trim()
            if (kanal.isNotBlank()) {
                pencereEkle(kanal)
                if (girisCikisGosterMi())
                    mesajEkle(kanal, "** $nick $kanal kanalına katıldı")
                if (!nick.equals(aktifNick, true)) girisIsaretle(kanal)
                kullaniciEkle(kanal, nick)
            }
            return
        }

        if (satir.startsWith(":") && komut == "NICK") {
            val eskiNick = onEk.substringBefore("!")
            val yeniNick = komutArgumanlari.removePrefix(":").trim()
            if (yeniNick.isNotBlank()) {
                val kendiNickimiz = eskiNick.equals(aktifNick, true)
                if (kendiNickimiz) {
                    aktifNick = yeniNick
                    // Istenen nick geri alindiysa sifreyi bir kez
                    // gonder (yedek nickteyken gonderilmemisti).
                    if (yeniNick.equals(istenenNick, true) &&
                        !eskiNick.equals(istenenNick, true) &&
                        sonNickServSifresi.isNotBlank()) {
                        scope.launch(Dispatchers.IO) {
                            hamGonder("PRIVMSG NickServ :IDENTIFY $sonNickServSifresi")
                        }
                    }
                }
                // Istenen nicki kullanan baska kisi nick degistirdiyse
                // nick bosaldi: geri almayi dene. Kendi nickimiz
                // bot/servis tarafindan degistirildiyse hic denenmez;
                // yoksa bot degistirdikce geri alma dongusu olur.
                if (!kendiNickimiz &&
                    eskiNick.equals(istenenNick, true) &&
                    !aktifNick.equals(istenenNick, true)) {
                    nickGeriAlmayiDene()
                }
                ekNickDegisti(eskiNick, yeniNick)
                // Karsi tarafin ozel penceresi yeni nicki alsin;
                // kendi nick degisimimiz pencere adlarini etkilemez.
                if (!kendiNickimiz)
                    ozelPencereyiYenidenAdlandir(eskiNick, yeniNick)
                if (eskiNick.lowercase() in _vipNickler.value) {
                    _vipNickler.value = _vipNickler.value -
                        eskiNick.lowercase() + yeniNick.lowercase()
                }
                _pencereler.value.filter { it.startsWith("#") || it.startsWith("&") }.forEach { kanal ->
                    val uyeler = _kanalKullanicilari.value[kanal].orEmpty()
                    if (uyeler.any { temizNick(it).equals(eskiNick, true) }) {
                        mesajEkle(kanal, "** $eskiNick takma adını $yeniNick olarak değiştirdi")
                        kullanicilariGuncelle(_kanalKullanicilari.value + (kanal to
                            kullanicilariSirala(uyeler.map {
                                val onEk = it.takeWhile { c -> c in "~&@%+" }
                                if (temizNick(it).equals(eskiNick, true)) onEk + yeniNick else it
                            })))
                    }
                }
            }
            return
        }

        if (satir.startsWith(":") && komut == "PART") {
            val nick = onEk.substringBefore("!")
            val kanal = komutArgumanlari.substringBefore(" ").trim()
            if (kanal.isNotBlank()) {
                if (nick.equals(aktifNick, ignoreCase = true)) {
                    // Kendi PART yankimiz: pencere uzun basma//part ile
                    // zaten kapatildiysa mesajEkle onu geri acmasin.
                    // Sadece kullanici listesinden kendimizi dusur.
                    kullaniciCikar(kanal, nick)
                } else {
                    if (girisCikisGosterMi())
                        mesajEkle(kanal, "** $nick $kanal kanalından ayrıldı")
                    girisIsaretle(kanal)
                    kullaniciCikar(kanal, nick)
                }
            }
            return
        }

        if (satir.startsWith(":") && komut == "QUIT") {
            val nick = onEk.substringBefore("!")
            _vipNickler.value = _vipNickler.value - nick.lowercase()
            // Istenen nicki kullanan kisi ciktiysa nick bosaldi:
            // hemen geri almayi dene.
            if (nick.equals(istenenNick, true) &&
                !aktifNick.equals(istenenNick, true)) {
                nickGeriAlmayiDene()
            }
            val sebep = satir.substringAfter(" :", missingDelimiterValue = "")
                .replace(Regex("\u0003\\d{0,2}(,\\d{0,2})?"), "")
                .replace(Regex("[\u0002\u001D\u001F\u000F]"), "")
                .replace(Regex("\\s+"), " ").trim()
            _pencereler.value.filter { it.startsWith("#") || it.startsWith("&") }.forEach { kanal ->
                if (girisCikisGosterMi() &&
                    _kanalKullanicilari.value[kanal].orEmpty().any { temizNick(it).equals(nick, true) }) {
                    mesajEkle(kanal, "** $nick çıktı ($sebep)")
                }
                kullaniciCikar(kanal, nick)
            }
            return
        }
        // Kanal listesi cevabi: 321 baslangic, 322 kanal satiri,
        // 323 son. Sunucu penceresine ham satir dusmez.
        val listeSatiri = if (komut == "322")
            listeSatiriDeseni.find(satir) else null
        if (listeSatiri != null) {
            val kanalAdi = listeSatiri.groupValues[1]
            val sayi = listeSatiri.groupValues[2].toIntOrNull() ?: 0
            val konu = listeSatiri.groupValues[3]
                .replace(Regex("\u0003\\d{0,2}(,\\d{0,2})?"), "")
                .replace(Regex("[\u0002\u001D\u001F\u000F\u0016]"), "").trim()
            val nesil = synchronized(kanalListesiKilidi) {
                kanalListesiTamponu[kanalAdi.lowercase()] =
                    KanalBilgisi(kanalAdi, sayi, konu)
                kanalListesiNesli
            }
            kanalListesiYayininiPlanla(nesil)
            return
        }
        if (komut == "321" || komut == "323") {
            if (komut == "323") {
                val nesil = synchronized(kanalListesiKilidi) {
                    kanalListesiYayinIsi?.cancel()
                    kanalListesiYayinIsi = null
                    kanalListesiZamanAsimiIsi?.cancel()
                    kanalListesiZamanAsimiIsi = null
                    kanalListesiNesli
                }
                kanalListesiniYayinla(nesil)
                _kanalListesiYukleniyor.value = false
                _kanalListesiHata.value = false
            }
            return
        }
        if (komut == "433") {
            // Dolu olan nick hangisi? :sunucu 433 * denenenNick :...
            val denenen = komutArgumanlari.split(" ")
                .getOrNull(1)?.takeIf { it.isNotBlank() } ?: aktifNick
            if (kayitTamam && denenen.equals(istenenNick, true) &&
                !aktifNick.equals(istenenNick, true)) {
                // Nick geri alma denemesi tutmadi; aktif nick aynen
                // kalir, sessizce vazgecilir (periyodik deneme surer).
                return
            }
            // Sira: asil nick doluysa yedek nick, o da doluysa
            // asil nickin sonuna _ eklenir (gerekirse tekrar _):
            // asil -> yedek -> asil_ -> asil__ ...
            val alt = synchronized(denenenNickler) {
                denenenNickler.add(denenen.lowercase())
                val secilen = if (!yedekDenendi && yedekNick.isNotBlank() &&
                    yedekNick.lowercase() !in denenenNickler) {
                    yedekDenendi = true
                    yedekNick
                } else {
                    var cizgi = 1
                    var aday = istenenNick + "_".repeat(cizgi)
                    while (aday.lowercase() in denenenNickler) {
                        cizgi++
                        aday = istenenNick + "_".repeat(cizgi)
                    }
                    aday
                }
                denenenNickler.add(secilen.lowercase())
                secilen
            }
            aktifNick = alt
            scope.launch(Dispatchers.IO) { hamGonder("NICK $alt") }
            mesajEkle("Sunucu", "** Nick kullanımda, $alt deneniyor")
            return
        }
        // Notify cevabi (ISON): 303 cevrimici nickleri listeler.
        val isonCevabi = Regex("^:\\S+ 303 \\S+ ?:(.*)$").find(satir)
        if (isonCevabi != null) {
            val cevrimici = isonCevabi.groupValues[1].split(" ")
                .map { it.trim() }.filter { it.isNotBlank() }
                .associateBy { it.lowercase() }
            synchronized(notifyKilidi) {
                for (nick in notifyNickleri()) {
                    if (nick.equals(aktifNick, true)) continue
                    val anahtar = nick.lowercase()
                    val simdiCevrimici = cevrimici.containsKey(anahtar)
                    val onceki = notifyDurumu[anahtar]
                    if (onceki == null) {
                        // Ilk yoklama: sadece satir, bildirim yok.
                        if (simdiCevrimici) {
                            mesajEkle("Sunucu", "** Notify: $nick çevrimiçi")
                            okunmamisIsaretle("Sunucu")
                        }
                    } else if (simdiCevrimici && !onceki) {
                        mesajEkle("Sunucu", "** Notify: $nick çevrimiçi oldu")
                        okunmamisIsaretle("Sunucu")
                        vurguluIsaretle("Sunucu")
                        bildirimYayinla("Sunucu", nick, mention = false, notify = true)
                    } else if (!simdiCevrimici && onceki) {
                        mesajEkle("Sunucu", "** Notify: $nick çevrimdışı oldu")
                        okunmamisIsaretle("Sunucu")
                    }
                    notifyDurumu[anahtar] = simdiCevrimici
                }
            }
            return
        }
        // Kanal modu cevabi (324): :sunucu 324 nick #kanal +modlar [parametreler]
        val modCevabi = Regex("^:\\S+ 324 \\S+ (\\S+) (\\S+)(?: (.*))?$").find(satir)
        if (modCevabi != null) {
            val kanal = modCevabi.groupValues[1]
            val modlar = modCevabi.groupValues[2].removePrefix("+")
            val parametreler = modCevabi.groupValues[3]
                .split(" ").map { it.trim() }.filter { it.isNotBlank() }
            // Parametre alan modlar sirasiyla parametreleri tuketir.
            val parametreMap = mutableMapOf<Char, String>()
            var sira = 0
            for (mod in modlar) {
                if (mod in "klfjL" && sira < parametreler.size) {
                    parametreMap[mod] = parametreler[sira++]
                }
            }
            _kanalModlari.value = KanalModBilgisi(kanal, modlar, parametreMap)
            return
        }
        // Ban listesi (367 satir, 368 son).
        val banSatiri = Regex("^:\\S+ 367 \\S+ (\\S+) (\\S+)(?: (\\S+))?(?: (\\d+))?").find(satir)
        if (banSatiri != null) {
            val kanal = banSatiri.groupValues[1]
            if (kanal.equals(banListesiKanali, true)) {
                val maske = banSatiri.groupValues[2]
                _banListesi.value = _banListesi.value
                    .filterNot { it.maske == maske } + BanBilgisi(
                        maske,
                        banSatiri.groupValues[3],
                        banSatiri.groupValues[4].toLongOrNull() ?: 0L)
            }
            return
        }
        if (Regex("^:\\S+ 368 ").containsMatchIn(satir)) {
            _banListesiYukleniyor.value = false
            return
        }
        // Kanal modu / ban / giris hatalari: ham satir yerine kanalda
        // duzgun satir + acik diyalogda hata. 474 (banli) geri girme
        // denemesini de birakir.
        val hataCevabi = Regex("^:\\S+ (471|472|473|474|475|476|477|482|467) \\S+ (\\S+) ?:(.*)$")
            .find(satir)
        if (hataCevabi != null) {
            val kod = hataCevabi.groupValues[1]
            val kanal = hataCevabi.groupValues[2]
            val aciklama = when (kod) {
                "471" -> "kanal dolu"
                "472" -> "bilinmeyen kanal modu"
                "473" -> "kanal davetli, davet olmadan girilemez"
                "474" -> "kanaldan banlısınız"
                "475" -> "kanal şifresi yanlış"
                "476" -> "geçersiz kanal maskesi"
                "477" -> "kanala girmek için kayıtlı nick gerekli"
                "482" -> "kanal operatörü değilsiniz"
                "467" -> "kanal şifresi zaten ayarlı"
                else -> "sunucu isteği kabul etmedi"
            }
            if (kod == "474") kickGeriGirisIptal(kanal)
            if (kanal.startsWith("#") || kanal.startsWith("&")) {
                mesajEkle(kanal, "** Hata: $aciklama ($kanal)")
                girisIsaretle(kanonik(kanal))
            } else {
                mesajEkle("Sunucu", "** Hata: $aciklama")
            }
            kanalModHataSayaci++
            _kanalModHatasi.value = kanalModHataSayaci to aciklama
            if (kod == "482" || kod == "472" || kod == "467") {
                _banListesiYukleniyor.value = false
            }
            return
        }
        // Sayısal cevaplar (whois vb.) statüde ** ile
        val sayisal = Regex("^:\\S+ (\\d{3}) \\S+ ?(.*)$").find(satir)
        if (sayisal != null) {
            val kod = sayisal.groupValues[1]
            val kalan = sayisal.groupValues[2].removePrefix(":")
            when (kod) {
                // 341 davet kabul: "<kanal> <nick>" veya
                // "<nick> <kanal>" sirasi sunucuya gore degisir.
                "341" -> {
                    val parca = kalan.split(" ").filter { it.isNotBlank() }
                    val kanal = parca.firstOrNull {
                        it.startsWith("#") || it.startsWith("&") }
                    val nick = parca.firstOrNull { it != kanal }
                    if (kanal != null && nick != null)
                        mesajEkle(kanonik(kanal),
                            "** $nick ${kanonik(kanal)} kanalına davet edildi")
                }
                // 443 zaten kanalda: "<nick> <kanal> :..." -
                // kanalda tek satir, tekrarinda spam yok.
                "443" -> {
                    val parca = kalan.substringBefore(" :")
                        .split(" ").filter { it.isNotBlank() }
                    val kanal = parca.firstOrNull {
                        it.startsWith("#") || it.startsWith("&") }
                    val nick = parca.firstOrNull { it != kanal }
                    if (kanal != null && nick != null)
                        davetUyarisi(kanonik(kanal),
                            "** $nick zaten ${kanonik(kanal)} kanalında")
                    else davetUyarisi("Sunucu",
                        "** Davet edilemedi: kullanıcı zaten kanalda")
                }
                // 401 boyle nick yok / 442 o kanalda degilsiniz.
                "401" -> davetUyarisi("Sunucu",
                    "** Böyle bir nick yok: ${kalan.substringBefore(" ")}")
                "442" -> {
                    val kanal = kalan.substringBefore(" :")
                        .split(" ").firstOrNull {
                            it.startsWith("#") || it.startsWith("&") }
                    davetUyarisi("Sunucu",
                        "** ${kanal ?: "O"} kanalında değilsiniz")
                }
                "311" -> {
                    val parca = kalan.split(" ")
                    if (parca.size >= 4) mesajEkle("Sunucu", "** [Whois ${parca[0]} (${parca[1]}@${parca[2]})")
                }
                "312" -> mesajEkle("Sunucu", "** on ${kalan.substringAfter(" ").removePrefix(":")}")
                "317" -> {
                    val parca = kalan.split(" ")
                    if (parca.size >= 3) mesajEkle("Sunucu", "** Idle: ${parca[1]} sn, signon: ${parca[2]}")
                }
                "319" -> mesajEkle("Sunucu", "** Channels: ${kalan.substringAfter(" :")}")
                "318" -> mesajEkle("Sunucu", "** /Whois ${kalan.substringBefore(" ")}]")
                "330", "671", "378", "379", "338", "307", "313", "301" ->
                    mesajEkle("Sunucu", "** ${kalan.substringAfter(" ", kalan)}")
                "331" -> {
                    val kanal = kalan.substringBefore(" :").substringAfterLast(" ")
                    if (kanal.startsWith("#") || kanal.startsWith("&")) {
                        konuGuncelle(kanal, "")
                        mesajEkle(kanal, "** $kanal kanalının konusu yok")
                    }
                }
                "332" -> {
                    val kanal = kalan.substringBefore(" :").substringAfterLast(" ")
                    if (kanal.startsWith("#") || kanal.startsWith("&")) {
                        konuGuncelle(kanal, kalan.substringAfter(" :"))
                        mesajEkle(kanal, "** Konu: ${kalan.substringAfter(" :")}")
                    }
                }
                "333" -> {
                    // kanal ayarlayan zaman: kanalda bilgi satiri, ham degil
                    val parca = kalan.split(" ")
                    if (parca.size >= 2 && (parca[0].startsWith("#") || parca[0].startsWith("&")))
                        mesajEkle(parca[0], "** Konuyu ${parca[1].substringBefore("!")} ayarladı")
                }
                "001" -> {
                    // Yalnizca bu baglantinin 001'i kaydi tamamlar;
                    // eski baglantidan gec gelen welcome yeni
                    // baglantinin islemini erken tetikleyemez.
                    if (bagliKal && nesil == baglantiNesli &&
                        socket === soket) {
                        kayitTamam = true
                        yenidenBaglanmaDenemesi = 0
                        mesajEkle("Sunucu",
                            "** ${kalan.substringAfter(" :", kalan)}")
                        kayitSonrasiIslemiBaslat(nesil, soket)
                        notifySorgula()
                    }
                }
                "002", "003", "004", "005", "251", "252", "253", "254", "255",
                "265", "266", "375", "372", "376" ->
                    mesajEkle("Sunucu", "** ${kalan.substringAfter(" :", kalan)}")
                // 353 yukarida isleniyor; 366 (NAMES sonu) ve 329
                // (kanal kurulus zamani, epoch sayisi) kullaniciya
                // bilgi vermiyor, Sunucu penceresine ham dusmesin.
                // 321/322/323/324/367/368 de yukarida isleniyor; bicim
                // tutmazsa ham satir yerine sessizce yutulsun.
                "353", "366", "329",
                "321", "322", "323", "324", "367", "368" -> Unit
                else -> mesajEkle("Sunucu", "** $kalan")
            }
            return
        }
        // Bilinmeyen satir: ham ":nick!user@host KOMUT ..." haliyle
        // hicbir pencerede gorunmesin; onek atilip duzgun satir olsun.
        if (satir.startsWith(":")) {
            val govde = satir.substringAfter(" ", missingDelimiterValue = "")
            if (govde.isNotBlank()) mesajEkle("Sunucu", "** $govde")
        } else if (satir.isNotBlank()) {
            mesajEkle("Sunucu", "** $satir")
        }
    }

    fun nickSifresiGonder(sifre: String) {
        if (sifre.isNotBlank()) sonNickServSifresi = sifre
        scope.launch(Dispatchers.IO) { hamGonder("PRIVMSG NickServ :IDENTIFY $sifre") }
    }

    // Uzun mesaj IRC 512 bayt satir sinirina takilip kesilmesin
    // diye parcalara bolunur. Parca, mumkunse kelime sinirindan
    // kesilir; tek kelime cok uzunsa karakter sinirindan (surrogate
    // ciftleri bolunmeden) kesilir. Bayt hesabi UTF-8 uzerinden
    // yapilir; windows-1254 giden satirlarda da guvenli tarafta
    // kalinir. Satir sonu karakterleri bosluga cevrilir: yapistirilan
    // cok satirli metin ikinci bir komuta donusemez.
    private fun mesajParcala(metin: String, enCokBayt: Int): List<String> {
        val temiz = metin.replace('\r', ' ').replace('\n', ' ')
        if (temiz.toByteArray(Charsets.UTF_8).size <= enCokBayt)
            return listOf(temiz)
        val parcalar = mutableListOf<String>()
        var kalan = temiz
        while (kalan.isNotEmpty()) {
            if (kalan.toByteArray(Charsets.UTF_8).size <= enCokBayt) {
                parcalar.add(kalan.trimStart(' '))
                break
            }
            // Bayt sinirina sigan en uzun onek (kod noktasi bazinda).
            var bayt = 0
            var kesim = 0
            var i = 0
            while (i < kalan.length) {
                val kod = Character.codePointAt(kalan, i)
                val uzunluk = Character.charCount(kod)
                val kodBayt = when {
                    kod < 0x80 -> 1
                    kod < 0x800 -> 2
                    kod < 0x10000 -> 3
                    else -> 4
                }
                if (bayt + kodBayt > enCokBayt) break
                bayt += kodBayt
                i += uzunluk
                kesim = i
            }
            if (kesim == 0) kesim = 1
            // Kelime siniri parcanin yarisindan sonraysa oradan kes.
            val bosluk = kalan.lastIndexOf(' ', kesim - 1)
            val gercekKesim = if (bosluk > kesim / 2) bosluk else kesim
            parcalar.add(kalan.substring(0, gercekKesim).trimEnd(' '))
            kalan = kalan.substring(gercekKesim).trimStart(' ')
        }
        return parcalar.filter { it.isNotEmpty() }
    }

    // PRIVMSG gonderimi tek yerden: uzun metin bolunur, her parca
    // ayri satir olarak gider ve yerelde ayri satir olarak gorunur.
    // Bastaki renk/bicim kodlari sonraki parcalara da uygulanir.
    // eylem=true ise her parca CTCP ACTION olarak sarilir (/me).
    private suspend fun privmsgGonder(hedef: String, metin: String,
                              eylem: Boolean = false) {
        val onKod = Regex(
            "^([\u0003](\\d{1,2}(,\\d{1,2})?)?|" +
            "[\u0002\u001D\u001F\u001E])+")
            .find(metin)?.value ?: ""
        // Sunucu satiri ":nick!ident@host PRIVMSG hedef :metin"
        // olarak iletir; baslik payi birakilarak toplam 512 bayt
        // sinirinin guvenli altinda kalinir.
        val onEkBayt = "PRIVMSG $hedef :".toByteArray(Charsets.UTF_8).size
        val butce = (350 - onEkBayt -
            onKod.toByteArray(Charsets.UTF_8).size -
            if (eylem) 9 else 0).coerceAtLeast(100)
        // Parcalar arka arkaya aninda giderse sunucunun flood
        // korumasi sonrakileri dusurebilir; aralara kisa bekleme
        // konur, mesajin tamami sirayla gider.
        mesajParcala(metin.removePrefix(onKod), butce)
            .forEachIndexed { sira, parca ->
                if (sira > 0) kotlinx.coroutines.delay(500)
                val govde = onKod + parca
                if (eylem) {
                    hamGonder("PRIVMSG $hedef :\u0001ACTION $govde\u0001")
                    mesajEkle(hedef, "* $aktifNick $govde")
                } else {
                    hamGonder("PRIVMSG $hedef :$govde")
                    mesajEkle(hedef, "($aktifNick) $govde")
                }
            }
    }

    fun mesajVeyaKomutGonder(pencere: String, girdi: String) {
        val metin = girdi.trim()
        // Renk seciliyken gonderim renk koduyla baslar: kod
        // atilinca bos kaliyorsa hicbir sey gonderilmez; "/join"
        // gibi komutlar renk koduna ragmen komut olarak calisir.
        val kodsuzBas = metin.replace(
            Regex("^([\\u0003](\\d{1,2}(,\\d{1,2})?)?|" +
                "\\u0004([0-9A-Fa-f]{6}(,[0-9A-Fa-f]{6})?)?|" +
                "[\\u0002\\u001D\\u001F\\u000F\\u0016\\u0011\\u001E])+"),
            "").trim()
        if (kodsuzBas.isEmpty()) return
        // Kullanici yazdi: away sayaci sifirlanir. Oto-away kaldirilir;
        // elle konulan away (/away) mesajla kalkmaz, yine /away ile kalkar.
        sonYazmaZamani = System.currentTimeMillis()
        if (awayDurumu && !elleAway &&
            !kodsuzBas.lowercase().startsWith("/away")) {
            awayDurumu = false
            scope.launch(Dispatchers.IO) { hamGonder("AWAY") }
        }

        if (kodsuzBas.startsWith("/")) {
            komutIsle(pencere, kodsuzBas.drop(1))
            return
        }

        if (pencere == "Sunucu") {
            mesajEkle("Sunucu", "*** Sunucu sekmesine doğrudan mesaj yerine /join #Sohbet yazabilirsin.")
            return
        }

        // Emoji sunucuya isaret olarak gider (:d gibi); yerel
        // yankida da isaret saklanir, ekran emojiye cevirir.
        val gidenMetin = GulenYuzler.isareteCevir(metin)
        scope.launch(Dispatchers.IO) {
            privmsgGonder(pencere, gidenMetin)
        }
    }

    private fun komutIsle(aktifPencere: String, komutSatiri: String) {
        val parcalar = komutSatiri.split(" ", limit = 2)
        val komut = parcalar[0].lowercase()
        val arg = parcalar.getOrElse(1) { "" }.trim()

        scope.launch(Dispatchers.IO) {
            when (komut) {
                "me" -> if (arg.isNotBlank() && aktifPencere != "Sunucu") {
                    privmsgGonder(aktifPencere,
                        GulenYuzler.isareteCevir(arg), eylem = true)
                }
                // /ame: eylem butun kanallara gider.
                "ame" -> if (arg.isNotBlank()) {
                    val eylem = GulenYuzler.isareteCevir(arg)
                    _pencereler.value
                        .filter { it.startsWith("#") || it.startsWith("&") }
                        .forEach { kanal ->
                            privmsgGonder(kanal, eylem, eylem = true)
                        }
                }
                // /away [mesaj]: away koyar; away iken argumansiz /away
                // kaldirir. Elle away oto-away ile cakismaz.
                "away" -> {
                    if (arg.isBlank() && awayDurumu) {
                        awayDurumu = false; elleAway = false
                        hamGonder("AWAY")
                        mesajEkle(aktifPencere, "** Away kaldırıldı")
                    } else {
                        awayDurumu = true; elleAway = true
                        hamGonder("AWAY :${arg.ifBlank { "Uzaktayım" }}")
                        mesajEkle(aktifPencere,
                            "** Away: ${arg.ifBlank { "Uzaktayım" }}")
                    }
                    sonYazmaZamani = System.currentTimeMillis()
                }
                "help", "yardim", "yardım" -> {
                    listOf(
                        "** Komutlar:",
                        "** /join #kanal - kanala gir",
                        "** /part [#kanal] - kanaldan çık / pencereyi kapat",
                        "** /msg nick mesaj - özel mesaj gönder",
                        "** /msg #kanal mesaj - kanala mesaj gönder",
                        "** /query nick (/q nick) - özel pencere aç",
                        "** /nick yeniNick - nick değiştir",
                        "** /whois nick - kullanıcı bilgisi",
                        "** /list - kanal listesi",
                        "** /kick nick [sebep] - kanaldan at",
                        "** /invite nick [#kanal] - kanala davet et",
                        "** /op nick, /voice nick - yetki ver",
                        "** /me eylem - aktif pencerede eylem",
                        "** /ame eylem - bütün kanallarda eylem",
                        "** /away [mesaj] - away koy, tekrar /away kaldırır",
                        "** /ignore [nick], /unignore nick - yoksay",
                        "** /quit [mesaj] - bağlantıyı kapat",
                        "** /help - bu liste"
                    ).forEach { mesajEkle(aktifPencere, it) }
                }
                // /quit: otomatik yeniden baglanma olmadan cik.
                "quit", "cik", "çık" -> {
                    bekleyenKaydiIptalEt()
                    bagliKal = false
                    hamGonder("QUIT :${arg.ifBlank { "DostyeriRC" }}")
                    mesajEkle("Sunucu", "** Çıkış yapıldı.")
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(300)
                        baglantiyiKes()
                    }
                }
                "join", "j" -> if (arg.isNotBlank()) kanalaKatil(arg)
                "part", "close", "kapat" -> pencereKapat(if (arg.isNotBlank()) arg.substringBefore(" ") else aktifPencere)
                "nick" -> if (arg.isNotBlank()) {
                    aktifNick = arg.substringBefore(" ")
                    istenenNick = aktifNick
                    yedekDenendi = false
                    synchronized(denenenNickler) {
                        denenenNickler.clear()
                        denenenNickler.add(aktifNick.lowercase())
                    }
                    hamGonder("NICK $aktifNick")
                }
                "whois" -> if (arg.isNotBlank()) hamGonder("WHOIS $arg")
                "list" -> kanalListesiAcVeIste()
                // /invite nick [#kanal] (tersi /invite #kanal nick de
                // kabul): kanal verilmezse aktif kanal kullanilir.
                "invite", "davet" -> {
                    val parca = arg.split(" ").filter { it.isNotBlank() }
                    val birinciKanal = parca.firstOrNull()
                        ?.let { it.startsWith("#") || it.startsWith("&") } == true
                    val hedefNick = if (birinciKanal) parca.getOrElse(1) { "" }
                        else parca.getOrElse(0) { "" }
                    val hedefKanal = when {
                        birinciKanal -> parca[0]
                        parca.size >= 2 -> parca[1]
                        aktifPencere.startsWith("#") || aktifPencere.startsWith("&") ->
                            aktifPencere
                        else -> ""
                    }
                    if (hedefNick.isBlank() || hedefKanal.isBlank()) {
                        mesajEkle(aktifPencere,
                            "** Kullanım: /invite nick #kanal")
                    } else davetEt(hedefNick, hedefKanal)
                }
                "kick" -> if (aktifPencere.startsWith("#") && arg.isNotBlank()) {
                    val hedefNick = arg.substringBefore(" ")
                    val sebep = arg.substringAfter(" ", missingDelimiterValue = "Sebep belirtilmedi")
                    hamGonder("KICK $aktifPencere $hedefNick :$sebep")
                }
                "op" -> if (aktifPencere.startsWith("#") && arg.isNotBlank()) {
                    hamGonder("MODE $aktifPencere +o $arg")
                }
                "voice" -> if (aktifPencere.startsWith("#") && arg.isNotBlank()) {
                    hamGonder("MODE $aktifPencere +v $arg")
                }
                "msg", "query", "q", "pv" -> {
                    val hedef = arg.substringBefore(" ")
                    val mesaj = arg.substringAfter(" ", missingDelimiterValue = "")
                    if (hedef.isBlank()) {
                        mesajEkle(aktifPencere,
                            "** Kullanım: /q nick [mesaj]")
                    } else {
                        // /msg #kanal mesaj: ozel pencere acilmaz,
                        // mesaj kanala gider ve kanal penceresine duser.
                        pencereEkle(hedef)
                        // /q, /query, /pv: dogrudan o pencereye gec.
                        // /msg yerinde kalir (mIRC davranisi).
                        if (komut != "msg" &&
                            !hedef.startsWith("#") && !hedef.startsWith("&")) {
                            pencereGecisKuyrugu.trySend(hedef)
                        }
                        if (mesaj.isNotBlank()) {
                            privmsgGonder(hedef,
                                GulenYuzler.isareteCevir(mesaj))
                        }
                    }
                }
                "ignore" -> {
                    if (arg.isBlank()) {
                        mesajEkle(aktifPencere, "** Yoksayılanlar: " +
                            if (yoksayilanlar.isEmpty()) "(boş)" else yoksayilanlar.joinToString(", "))
                    } else {
                        yoksayilanlar.add(arg.substringBefore(" ").lowercase()); engellenenleriYayinla()
                        mesajEkle(aktifPencere, "** ${arg.substringBefore(" ")} yoksayılıyor")
                    }
                }
                "unignore" -> {
                    yoksayilanlar.remove(arg.substringBefore(" ").lowercase()); engellenenleriYayinla()
                    mesajEkle(aktifPencere, "** ${arg.substringBefore(" ")} artık yoksayılmıyor")
                }
                else -> hamGonder(komutSatiri)
            }
        }
    }

    // Hareketler menusunde "Yoksay" / "Yoksaymayi kaldir" etiketi
    // icin: kullanici su an yoksayiliyor mu?
    fun yoksayiliyorMu(hamKullanici: String): Boolean =
        yoksayilanlar.contains(temizNick(hamKullanici).lowercase())

    // Ozel kilitleme: +D modu ozel mesajlari kapatir.
    private val _ozelKilitAcik = MutableStateFlow(false)
    val ozelKilitAcikAkis: StateFlow<Boolean> = _ozelKilitAcik.asStateFlow()
    var ozelKilitAcik = false
        private set
    private val _engellenenler = MutableStateFlow<List<String>>(emptyList())
    val engellenenlerAkis: StateFlow<List<String>> = _engellenenler.asStateFlow()
    private fun engellenenleriYayinla() { _engellenenler.value = yoksayilanlar.sorted() }
    fun ozelKilitDegistir() {
        ozelKilitAcik = !ozelKilitAcik
        _ozelKilitAcik.value = ozelKilitAcik
        val isaret = if (ozelKilitAcik) "+D" else "-D"
        scope.launch(Dispatchers.IO) { hamGonder("MODE $aktifNick $isaret") }
        mesajEkle("Sunucu", if (ozelKilitAcik)
            "** Özel kilitleme açıldı, özel mesajlar kapalı"
            else "** Özel kilitleme kapatıldı, özel mesajlar açık")
    }
    fun engellenenler(): List<String> = yoksayilanlar.sorted()
    fun engelEkle(nick: String) {
        val n = nick.trim().lowercase()
        if (n.isNotEmpty()) { yoksayilanlar.add(n); engellenenleriYayinla() }
    }
    fun engelKaldir(nick: String) { yoksayilanlar.remove(nick.lowercase()); engellenenleriYayinla() }

    // Davet hata/uyari satirlari ayni metinle ust uste spam
    // olmasin: ayni uyari 15 saniye icinde tekrar yazilmaz.
    private val sonDavetUyarisi = mutableMapOf<String, Long>()
    private fun davetUyarisi(pencere: String, metin: String) {
        val simdi = System.currentTimeMillis()
        val anahtar = pencere.lowercase() + "|" + metin.lowercase()
        synchronized(sonDavetUyarisi) {
            val onceki = sonDavetUyarisi[anahtar] ?: 0L
            if (simdi - onceki < 15_000) return
            sonDavetUyarisi[anahtar] = simdi
        }
        mesajEkle(pencere, metin)
    }

    // INVITE <nick> <kanal>: kendi nickine ve zaten kanalda olan
    // kisiye davet gonderilmez (sunucu "kendinizi davet
    // edemezsiniz / zaten kanalda" uyarisi veriyordu). Basari
    // satiri sunucunun 341 cevabiyla yazilir.
    fun davetEt(hedefNick: String, kanal: String) {
        val nick = temizNick(hedefNick)
        if (nick.isBlank() || !(kanal.startsWith("#") || kanal.startsWith("&"))) return
        if (nick.equals(aktifNick, ignoreCase = true)) {
            davetUyarisi(kanal, "** Kendinizi $kanal kanalına davet edemezsiniz")
            return
        }
        val gercekKanal = kanonik(kanal)
        val zatenOrada = _kanalKullanicilari.value.entries
            .firstOrNull { it.key.equals(gercekKanal, ignoreCase = true) }
            ?.value.orEmpty()
            .any { temizNick(it).equals(nick, ignoreCase = true) }
        if (zatenOrada) {
            davetUyarisi(gercekKanal, "** $nick zaten $gercekKanal kanalında")
            return
        }
        scope.launch(Dispatchers.IO) { hamGonder("INVITE $nick $gercekKanal") }
    }

    fun kullaniciHareketiGonder(kanal: String, hamKullanici: String, hareket: String) {
        val temizNick = temizNick(hamKullanici)
        if (temizNick.isBlank()) return
        val kanalMi = kanal.startsWith("#") || kanal.startsWith("&")

        when (hareket) {
            "PV" -> ozelPencereAc(temizNick)
            "Whois" -> scope.launch(Dispatchers.IO) { hamGonder("WHOIS $temizNick") }
            "Kick" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("KICK $kanal $temizNick :Kick") }
            "Kick/ban" -> if (kanalMi) scope.launch(Dispatchers.IO) {
                hamGonder("MODE $kanal +b $temizNick!*@*")
                hamGonder("KICK $kanal $temizNick :Kick/ban")
            }
            // Sadece ban: kick olmadan yasakla.
            "Ban" -> if (kanalMi) scope.launch(Dispatchers.IO) {
                hamGonder("MODE $kanal +b $temizNick!*@*")
            }
            "Ping" -> scope.launch(Dispatchers.IO) { hamGonder("PING $temizNick") }
            // Davet: kullanici zaten bu kanalda oldugu icin ayni
            // kanala davet sunucuda hata veriyordu. Arayuz kanal
            // secimi acar ve davetEt() cagirir; buraya duserse de
            // davetEt kontrollerinden (kendi/zaten kanalda) gecer.
            "Davet et" -> if (kanalMi) davetEt(temizNick, kanal)
            // Yoksay / yoksaymayi kaldir: /ignore ile ayni liste.
            "Yoksay", "Yoksaymayı kaldır" -> {
                if (yoksayilanlar.contains(temizNick.lowercase())) {
                    yoksayilanlar.remove(temizNick.lowercase()); engellenenleriYayinla()
                    mesajEkle(kanal, "** $temizNick artık yoksayılmıyor")
                } else {
                    yoksayilanlar.add(temizNick.lowercase()); engellenenleriYayinla()
                    mesajEkle(kanal, "** $temizNick yoksayılıyor")
                }
            }
            "Op ver (+o)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +o $temizNick") }
            // UnrealIRCd: & admin = +a, ~ kurucu (owner) = +q.
            "Admin ver (+a)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +a $temizNick") }
            "Kurucu ver (+q)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +q $temizNick") }
            "Halfop ver (+h)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +h $temizNick") }
            "Voice ver (+v)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +v $temizNick") }
            "Op al (-o)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -o $temizNick") }
            "Admin al (-a)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -a $temizNick") }
            "Kurucu al (-q)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -q $temizNick") }
            "Halfop al (-h)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -h $temizNick") }
            "Voice al (-v)" -> if (kanalMi) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -v $temizNick") }
        }
    }

    private val yazmaKilidi = Any()
    fun hamGonder(komut: String) {
        hamGonder(komut, writer, socket)
    }

    // Kayit sonrasi sifre/komutlar hedef baglantinin yazicisina
    // yazilir; bu arada baska sunucuya gecilmisse eski komut
    // yeni baglantinin yazicisina dusemez.
    private fun hamGonder(
        komut: String,
        hedefWriter: BufferedOutputStream?,
        hedefSocket: Socket?
    ) {
        try {
            val w = hedefWriter ?: return
            // Satir windows-1254'e sigiyorsa oyle gonder: sunucudaki
            // eski istemciler (mIRC/AndroIRC Turkce ayari) UTF-8
            // Turkceyi "Ä°yi akÅŸamlar" gibi bozuk goruyor.
            // Emoji/1254 disi karakter varsa satir her zaman
            // UTF-8 gider, "?" ya da "ğ" + kutu olmaz. Renk
            // kodu emojiyle karissa da kural degismez. Hazir
            // mesajlar da bu yoldan gecer. canEncode'a
            // guvenilmez: emoji acikca aranir, geri kalani
            // REPORT ile kodlanir; sigmazsa UTF-8'e dusulur.
            var emojiVar = false
            var i = 0
            while (i < komut.length) {
                val c = komut[i]
                if (c.isHighSurrogate() || c.code in 0x2300..0x27BF ||
                    c.code in 0x2B00..0x2BFF ||
                    c.code == 0xFE0F || c.code == 0x200D) {
                    emojiVar = true
                    break
                }
                i++
            }
            val baytlar = if (emojiVar) {
                komut.toByteArray(Charsets.UTF_8)
            } else {
                try {
                    val tampon = Charset.forName("windows-1254")
                        .newEncoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .encode(CharBuffer.wrap(komut))
                    ByteArray(tampon.remaining()).also { tampon.get(it) }
                } catch (e: CharacterCodingException) {
                    komut.toByteArray(Charsets.UTF_8)
                }
            }
            synchronized(yazmaKilidi) {
                w.write(baytlar)
                w.write('\r'.code)
                w.write('\n'.code)
                w.flush()
            }
        } catch (e: Exception) {
            mesajEkle("Sunucu", "*** Mesaj gönderilemedi, bağlantı kopmuş olabilir.")
            try { hedefSocket?.close() } catch (_: Exception) { }
        }
    }

    fun cikisYap() {
        bekleyenKaydiIptalEt()
        bagliKal = false
        scope.launch(Dispatchers.IO) {
            hamGonder("QUIT :DostyeriRC")
            baglantiyiKes()
        }
    }

    fun baglantiyiKes(yenidenBaglan: Boolean = true) {
        bekleyenKaydiIptalEt()
        if (!yenidenBaglan) { /* iç kullanım */ } else bagliKal = false
        // Nesli ilerlet: kapanan soketin okuma dongusu finally'de
        // durumu/yeniden baglanmayi tetiklemesin.
        baglantiNesli++
        pingJob?.cancel()
        pingJob = null
        okumaJob?.cancel()
        okumaJob = null
        try {
            writer?.close()
            socket?.close()
        } catch (_: Exception) {
        }
        writer = null
        socket = null
        bagliMi = false
        _pingMs.value = null
        _baglantiDurumu.value = "Bağlı değil (${DostYeriVarsayilan.SUNUCU_ADI})"
    }

    private fun kanonik(pencere: String): String =
        _pencereler.value.firstOrNull { it.equals(pencere, ignoreCase = true) } ?: pencere

    // Pencere sirasi: once Sunucu, sonra #Sohbet, #Radyo, #Dostyeri,
    // sonra diger kanallar (# / &), en sonda ozeller. Kanallar daima
    // solda; ozel pencereler kanallarin arasina girmez. Diger kanallar
    // girilis sirasiyla dizilir, son girilen en sagda kalir (kararli
    // siralama). Kanal adlari buyuk/kucuk harf duyarsiz eslesir.
    private fun pencereSirasi(pencere: String): Int = when {
        pencere.equals("Sunucu", ignoreCase = true) -> 0
        pencere.equals("#Sohbet", ignoreCase = true) -> 1
        pencere.equals("#Radyo", ignoreCase = true) -> 2
        pencere.equals("#Dostyeri", ignoreCase = true) -> 3
        pencere.startsWith("#") || pencere.startsWith("&") -> 4
        else -> 5
    }

    private fun pencereEkle(pencereHam: String) {
        val pencere = kanonik(pencereHam)
        // Hizli yol: pencere zaten aciksa ana is parcacigina
        // is gonderme (flood'da her mesajda oluyordu).
        if (_pencereler.value.contains(pencere) &&
            _pencereMesajlari.value.containsKey(pencere)) return
        scope.launch(Dispatchers.Main) {
            var p2 = _pencereler.value.firstOrNull { it.equals(pencere, ignoreCase = true) } ?: pencere
            // Bu istek kuyruktayken pencere yeniden adlandirildiysa
            // eski adla ikinci pencere acilmasin; zincir takip edilir.
            val ziyaretEdilen = mutableSetOf<String>()
            while (!_pencereler.value.contains(p2)) {
                val sonraki = pencereAdiDegisimleri[p2.lowercase()]
                    ?: break
                if (!ziyaretEdilen.add(p2.lowercase())) break
                p2 = _pencereler.value
                    .firstOrNull { it.equals(sonraki, ignoreCase = true) }
                    ?: sonraki
            }
            if (!_pencereler.value.contains(p2)) {
                // Bu adla yeni pencere acildiysa eski yeniden
                // adlandirma kaydi artik gecerli degil.
                pencereAdiDegisimleri =
                    pencereAdiDegisimleri - p2.lowercase()
                _pencereler.value = (_pencereler.value + p2)
                    .sortedBy { pencereSirasi(it) }
            }
            if (!_pencereMesajlari.value.containsKey(p2)) {
                _pencereMesajlari.value = _pencereMesajlari.value + (p2 to emptyList())
            }
        }
    }

    private var saatDamgasiCache: Pair<Long, String>? = null
    private fun saatDamgasi(): String {
        val dakika = System.currentTimeMillis() / 60000
        val mevcut = saatDamgasiCache
        if (mevcut != null && mevcut.first == dakika) return mevcut.second
        val saat = SimpleDateFormat("HH:mm", Locale("tr")).format(Date())
        saatDamgasiCache = dakika to saat
        return saat
    }

    private fun mesajEkle(pencereHam: String, satirHam: String) {
        val pencere = kanonik(pencereHam)
        val satir = hassasBilgileriMaskele(satirHam)
        val damgali = "[${saatDamgasi()}] $satir"
        pencereEkle(pencere)
        val simdi = System.currentTimeMillis()
        var hemenIsle = false
        var planla = false
        synchronized(bekleyenKilidi) {
            bekleyenMesajlar.getOrPut(pencere) { mutableListOf() }
                .add(damgali)
            if (simdi - sonMesajIsleme >= 80) hemenIsle = true
            else if (!bekleyenPlanlandi) {
                bekleyenPlanlandi = true
                planla = true
            }
        }
        if (hemenIsle) bekleyenMesajlariIsle()
        else if (planla) scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(80)
            synchronized(bekleyenKilidi) { bekleyenPlanlandi = false }
            bekleyenMesajlariIsle()
        }
    }

    // Bekleyen satirlari tek StateFlow guncellemesiyle isler.
    private fun bekleyenMesajlariIsle() {
        val islenecek: Map<String, List<String>>
        synchronized(bekleyenKilidi) {
            if (bekleyenMesajlar.isEmpty()) return
            islenecek = bekleyenMesajlar.mapValues { it.value.toList() }
            bekleyenMesajlar.clear()
            sonMesajIsleme = System.currentTimeMillis()
        }
        var harita = _pencereMesajlari.value
        for ((pencere, satirlar) in islenecek) {
            var mevcut = harita[pencere].orEmpty()
            val logAcik = logAcikMi(pencere)
            if (mevcut.isEmpty() && logAcik) {
                val eski = kayitlar?.getString(pencere, null)
                if (!eski.isNullOrBlank()) mevcut = eski.lines()
                    .map { hassasBilgileriMaskele(it) }
            }
            val yeni = (mevcut + satirlar).takeLast(400)
            harita = harita + (pencere to yeni)
            if (!logAcik) {
                // Log kapaliyken gelen satirlar, anahtar tekrar
                // acilinca da loga yazilmasin.
                satirlar.forEach { logDisiIsaretle(pencere, it) }
            } else {
                val simdiKayit = System.currentTimeMillis()
                if (simdiKayit - (sonKayitZamani[pencere] ?: 0L) > 5000) {
                    sonKayitZamani[pencere] = simdiKayit
                    logKaydet(pencere, yeni)
                }
            }
        }
        _pencereMesajlari.value = harita
    }

    private fun kullaniciEkle(kanal: String, nick: String) {
        scope.launch(Dispatchers.Main) {
            val mevcut = _kanalKullanicilari.value[kanal].orEmpty()
            val varMi = mevcut.any {
                it.removePrefix("~").removePrefix("&").removePrefix("@").removePrefix("%").removePrefix("+")
                    .equals(nick, ignoreCase = true)
            }
            kullanicilariGuncelle(_kanalKullanicilari.value + (kanal to kullanicilariSirala(mevcut + nick)))
        }
    }

    private fun kullaniciCikar(kanal: String, nick: String) {
        scope.launch(Dispatchers.Main) {
            val mevcut = _kanalKullanicilari.value[kanal].orEmpty()
            val kalan = mevcut.filterNot {
                it.removePrefix("~").removePrefix("&").removePrefix("@").removePrefix("%").removePrefix("+")
                    .equals(nick, ignoreCase = true)
            }
            kullanicilariGuncelle(_kanalKullanicilari.value + (kanal to kalan))
        }
    }
}
