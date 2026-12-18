package com.example.ircstemci.irc

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.BufferedWriter
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.io.OutputStreamWriter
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

object IrcClientTutucu { var ornek: IrcClient? = null }

class IrcClient(private val scope: CoroutineScope, private val context: android.content.Context? = null) {
    private val yoksayilanlar = mutableSetOf<String>()
    private val kayitlar = context?.getSharedPreferences("sohbet_kaydi", android.content.Context.MODE_PRIVATE)
    private val ayarlar = context?.getSharedPreferences("ayarlar", android.content.Context.MODE_PRIVATE)

    private fun logAcikMi(pencere: String): Boolean = when {
        pencere == "Sunucu" -> true
        pencere.startsWith("#") || pencere.startsWith("&") ->
            ayarlar?.getBoolean("kanalLoglari", true) ?: true
        else -> ayarlar?.getBoolean("ozelLoglari", true) ?: true
    }

    @Volatile var bagliMi: Boolean = false
    private val _baglantiDurumu = MutableStateFlow("Bağlı değil (${DostYeriVarsayilan.SUNUCU_ADI})")
    val baglantiDurumu: StateFlow<String> = _baglantiDurumu.asStateFlow()

    private val _pencereMesajlari = MutableStateFlow<Map<String, List<String>>>(mapOf("Sunucu" to emptyList()))
    val pencereMesajlari: StateFlow<Map<String, List<String>>> = _pencereMesajlari.asStateFlow()

    private val _kanalKullanicilari = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val kanalKullanicilari: StateFlow<Map<String, List<String>>> = _kanalKullanicilari.asStateFlow()

    private val _pencereler = MutableStateFlow<List<String>>(listOf("Sunucu"))
    val pencereler: StateFlow<List<String>> = _pencereler.asStateFlow()

    private val _okunmamis = MutableStateFlow<Set<String>>(emptySet())
    val okunmamis: StateFlow<Set<String>> = _okunmamis.asStateFlow()
    private val _vurgulu = MutableStateFlow<Set<String>>(emptySet())
    val vurgulu: StateFlow<Set<String>> = _vurgulu.asStateFlow()
    private val _girisler = MutableStateFlow<Set<String>>(emptySet())
    val girisler: StateFlow<Set<String>> = _girisler.asStateFlow()
    fun pencereOkundu(pencere: String) {
        _okunmamis.value = _okunmamis.value - pencere
        _vurgulu.value = _vurgulu.value - pencere
        _girisler.value = _girisler.value - pencere
    }

    private val _sethOnline = MutableStateFlow(0)
    val sethOnline: StateFlow<Int> = _sethOnline.asStateFlow()
    private val _globalMesaj = MutableStateFlow<Pair<Int, String>?>(null)
    private val _nickSifreIstegi = MutableStateFlow(0)
    val nickSifreIstegi: StateFlow<Int> = _nickSifreIstegi.asStateFlow()
    val globalMesaj: StateFlow<Pair<Int, String>?> = _globalMesaj.asStateFlow()
    private var globalSayac = 0
    private val sonNamesZamani = mutableMapOf<String, Long>()
    private val sonKayitZamani = mutableMapOf<String, Long>()
    @Volatile private var sethBildirildi = false

    private val _sonOzelMesaj = MutableStateFlow<Pair<String, String>?>(null)
    val sonOzelMesaj: StateFlow<Pair<String, String>?> = _sonOzelMesaj.asStateFlow()

    private val _pingMs = MutableStateFlow<Long?>(null)
    val pingMs: StateFlow<Long?> = _pingMs.asStateFlow()

    private var aktifNick: String = DostYeriVarsayilan.VARSAYILAN_NICK
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var okumaJob: Job? = null
    @Volatile private var bagliKal = false
    @Volatile private var baglantiNesli = 0
    private var sonHost = DostYeriVarsayilan.HOST
    private var sonPort = DostYeriVarsayilan.PORT_TCP
    private var sonKanal = DostYeriVarsayilan.VARSAYILAN_KANAL
    private var sonTls = false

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
        operSifresi: String = ""
    ) {
        sethBildirildi = false
        bagliKal = true
        sonHost = host; sonPort = port; sonKanal = ilkKanal; sonTls = useTls
        baglantiNesli++
        val buNesil = baglantiNesli
        try { socket?.close() } catch (_: Exception) { }
        bagliKal = true
        aktifNick = nick.trim().ifBlank { DostYeriVarsayilan.VARSAYILAN_NICK }
        val hedefHost = host.trim().ifBlank { DostYeriVarsayilan.HOST }

        _baglantiDurumu.value = "Bağlanıyor ($hedefHost:$port)..."
        _pencereMesajlari.value = mapOf("Sunucu" to emptyList())
        _kanalKullanicilari.value = emptyMap()
        _pencereler.value = listOf("Sunucu")

        okumaJob = scope.launch(Dispatchers.IO) {
            try {
                val yeniSocket: Socket = if (useTls) {
                    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    val sslSocket = factory.createSocket()
                    sslSocket.connect(InetSocketAddress(hedefHost, port), 10_000)
                    sslSocket
                } else {
                    val tcpSocket = Socket()
                    tcpSocket.connect(InetSocketAddress(hedefHost, port), 10_000)
                    tcpSocket
                }
                yeniSocket.keepAlive = true
                yeniSocket.tcpNoDelay = true
                yeniSocket.soTimeout = 180_000
                socket = yeniSocket

                val reader = BufferedInputStream(yeniSocket.getInputStream())
                val yeniWriter = BufferedWriter(OutputStreamWriter(yeniSocket.getOutputStream(), Charset.forName("windows-1254")))
                writer = yeniWriter

                pencereEkle("Sunucu")
                mesajEkle("Sunucu", "*** $hedefHost:$port (${if (useTls) "TLS" else "TCP"}) bağlandı.")
                bagliMi = true
                _baglantiDurumu.value = "Bağlandı ($aktifNick)"

                if (sunucuSifresi.isNotBlank()) hamGonder("PASS $sunucuSifresi")
                hamGonder("NICK $aktifNick")
                hamGonder("USER $aktifNick 0 * :DostYeriIRC")

                if (nickServSifresi.isNotBlank()) {
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(2_000)
                        hamGonder("PRIVMSG NickServ :IDENTIFY $nickServSifresi")
                    }
                }
                if (operSifresi.isNotBlank()) {
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(3_000)
                        hamGonder("OPER $aktifNick $operSifresi")
                        // Whois bildirimleri snomask W ile gelir; oper olduktan
                        // sonra iste ki "size whois komutunu uyguladı" satırı düşsün.
                        kotlinx.coroutines.delay(1_500)
                        hamGonder("MODE $aktifNick +s +W")
                    }
                }
                ozelKomutlar.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { komut ->
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(2_500)
                        hamGonder(komut.removePrefix("/"))
                    }
                }
                ilkKanal.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    .forEach { kanalaKatil(it) }
                scope.launch(Dispatchers.IO) {
                    while (yeniSocket.isConnected && !yeniSocket.isClosed) {
                        hamGonder("PING ${System.currentTimeMillis()}")
                        kotlinx.coroutines.delay(45_000)
                    }
                }

                while (yeniSocket.isConnected && !yeniSocket.isClosed) {
                    val satir = satirOku(reader) ?: break
                    satiriIsle(satir)
                }
            } catch (e: Exception) {
                mesajEkle("Sunucu", "*** Bağlantı hatası: ${e.localizedMessage ?: e.message}")
            } finally {
                if (buNesil != baglantiNesli) return@launch
                bagliMi = false
                _baglantiDurumu.value = "Bağlı değil (${DostYeriVarsayilan.SUNUCU_ADI})"
                mesajEkle("Sunucu", "*** Bağlantı kapandı.")
                if (bagliKal) {
                    mesajEkle("Sunucu", "*** 5 saniye içinde yeniden bağlanılıyor...")
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(3_000)
                        if (bagliKal) baglan(sonHost, sonPort, aktifNick, sonKanal, sonTls)
                    }
                }
            }
        }
    }

    fun kanalaKatil(kanalAdi: String) {
        val temiz = kanalAdi.trim()
        if (temiz.isBlank()) return
        val kanal = if (temiz.startsWith("#") || temiz.startsWith("&")) temiz else "#$temiz"
        pencereEkle(kanal)
        scope.launch(Dispatchers.IO) {
            hamGonder("JOIN $kanal")
        }
    }

    fun pencereKapat(pencereHam: String) {
        val pencere = kanonik(pencereHam.trim())
        if (pencere == "Sunucu") return
        scope.launch(Dispatchers.IO) {
            if (pencere.startsWith("#") || pencere.startsWith("&")) hamGonder("PART $pencere")
        }
        _pencereler.value = _pencereler.value.filterNot { it.equals(pencere, true) }
        _pencereMesajlari.value = _pencereMesajlari.value - pencere
        _kanalKullanicilari.value = _kanalKullanicilari.value - pencere
    }

    fun ozelPencereAc(kullaniciAdi: String) {
        val temizNick = kullaniciAdi.trim().removePrefix("~").removePrefix("&")
            .removePrefix("@").removePrefix("%").removePrefix("+")
        if (temizNick.isNotBlank()) {
            pencereEkle(temizNick)
        }
    }


    // Sunucu Türkçe karakterleri windows-1254 ile gönderebilir; UTF-8 değilse ona düş.
    private fun satirOku(girdi: BufferedInputStream): String? {
        val tampon = ByteArrayOutputStream()
        var b = girdi.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) tampon.write(b)
            b = girdi.read()
        }
        val baytlar = tampon.toByteArray()
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(baytlar)).toString()
        } catch (e: CharacterCodingException) {
            String(baytlar, Charset.forName("windows-1254"))
        }
    }

    private fun temizNick(ham: String): String =
        ham.trim().trimStart('~', '&', '@', '%', '+')

    private fun yetkiSirasi(ham: String): Int = when {
        ham.startsWith("~") -> 0
        ham.startsWith("&") -> 1
        ham.startsWith("@") -> 2
        ham.startsWith("%") -> 3
        ham.startsWith("+") -> 4
        else -> 5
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

    private fun satiriIsle(satir: String) {
        if (satir.startsWith("PING")) {
            val payload = satir.removePrefix("PING").trim()
            scope.launch(Dispatchers.IO) {
                hamGonder("PONG $payload")
            }
            return
        }

        if (satir.contains(" PONG ")) {
            val damga = satir.substringAfterLast(":").trim().toLongOrNull()
                ?: satir.substringAfterLast(" ").trim().toLongOrNull()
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
        // kullanıcıdan gelen özel notice gönderenin penceresine gider.
        val onEk = if (satir.startsWith(":")) satir.substring(1).substringBefore(" ") else ""
        val komutGovde = if (satir.startsWith(":")) satir.substringAfter(" ") else satir
        val noticeKomutu = komutGovde.substringBefore(" ").uppercase()
            .takeIf { it in setOf("NOTICE", "WALLOPS", "GLOBOPS", "CHATOPS", "LOCOPS") }
        if (noticeKomutu != null) {
            val gonderen = onEk.substringBefore("!").ifBlank { DostYeriVarsayilan.SUNUCU_ADI }
            if (yoksayilanlar.contains(gonderen.lowercase())) return
            val kalan = komutGovde.substringAfter(" ", missingDelimiterValue = "")
            val hedef = if (noticeKomutu == "NOTICE") kalan.substringBefore(" ") else ""
            val metin = when {
                kalan.startsWith(":") -> kalan.drop(1).trim()
                kalan.contains(" :") -> kalan.substringAfter(" :").trim()
                else -> kalan.removePrefix(hedef).trim()
            }
            val temizHedef = hedef.trimStart('+', '@', '%')
            val servisler = setOf("nickserv", "chanserv", "operserv", "global",
                "memoserv", "hostserv", "botserv", "statserv")
            val sunucudan = !onEk.contains("!") || gonderen.contains(".") ||
                servisler.contains(gonderen.lowercase())
            val pencere = when {
                temizHedef.startsWith("#") || temizHedef.startsWith("&") -> temizHedef
                noticeKomutu != "NOTICE" -> "Sunucu"
                sunucudan -> "Sunucu"
                hedef.equals(aktifNick, ignoreCase = true) -> gonderen
                else -> "Sunucu"
            }
            mesajEkle(pencere, "-$gonderen- $metin")
            if (pencere == "Sunucu" && sunucudan) {
                // Oper/sunucu bildirimi gözden kaçmasın: Sunucu sekmesi vurgulansın.
                _okunmamis.value = _okunmamis.value + "Sunucu"
                _vurgulu.value = _vurgulu.value + "Sunucu"
            } else if (pencere == gonderen) {
                _okunmamis.value = _okunmamis.value + pencere
                _vurgulu.value = _vurgulu.value + pencere
            }
            if (gonderen.equals("NickServ", true)) {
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
        if (satir.startsWith(":") && satir.contains(" MODE ")) {
            val gonderen = satir.substring(1).substringBefore("!")
            val kalan = satir.substringAfter(" MODE ")
            val hedef = kalan.substringBefore(" ")
            val degisiklik = kalan.substringAfter(" ", missingDelimiterValue = "")
            if (hedef.startsWith("#")) {
                mesajEkle(hedef, "** $gonderen, $degisiklik modunu ayarladı")
                _girisler.value = _girisler.value + hedef
                scope.launch(Dispatchers.IO) { hamGonder("NAMES $hedef") }
            }
            return
        }
        val privmsgIndex = satir.indexOf(" PRIVMSG ")
        if (satir.startsWith(":") && privmsgIndex != -1) {
            val gonderen = satir.substring(1, privmsgIndex).substringBefore("!")
            if (yoksayilanlar.contains(gonderen.lowercase())) return
            val kalan = satir.substring(privmsgIndex + " PRIVMSG ".length)
            val hedef = kalan.substringBefore(" ")
            val metin = kalan.substringAfter(" :", missingDelimiterValue = kalan)

            val temizHedef2 = hedef.trimStart('+', '@', '%')
            val pencere = if (hedef.equals(aktifNick, ignoreCase = true)) gonderen else temizHedef2
            if (pencere == gonderen) {
                _sonOzelMesaj.value = gonderen to metin
                if (!_okunmamis.value.contains(pencere)) {
                    _pencereler.value.filter { it != pencere }.forEach {
                        mesajEkle(it, "** $gonderen'den yeni özel mesaj")
                    }
                }
            } else if (metin.contains(aktifNick, ignoreCase = true) &&
                !gonderen.equals(aktifNick, ignoreCase = true)) {
                _pencereler.value.filter { it != pencere }.forEach {
                    mesajEkle(it, "** $gonderen, $pencere kanalında takma adınızı söyledi")
                }
            }
            pencereEkle(pencere)
            if (!gonderen.equals(aktifNick, true)) {
                _okunmamis.value = _okunmamis.value + pencere
                if (pencere == gonderen || metin.contains(aktifNick, true)) {
                    _vurgulu.value = _vurgulu.value + pencere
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

        if (satir.contains(" 353 ")) {
            // :sunucu 353 nick = #kanal :~kurucu &yonetici @op %halfop +voice uye
            val kanal = kanonik(satir.substringAfter(" 353 ").split(" ")
                .firstOrNull { it.startsWith("#") || it.startsWith("&") } ?: "")
            val uyelerStr = satir.substringAfterLast(" :", missingDelimiterValue = "").trim()
            if (kanal.isNotBlank() && uyelerStr.isNotBlank()) {
                val yeniUyeler = uyelerStr.split(" ").filter { it.isNotBlank() }
                if (!sethBildirildi && yeniUyeler.any { temizNick(it).equals("Seth", true) }) {
                    sethBildirildi = true
                    _sethOnline.value++
                    _pencereler.value.forEach { mesajEkle(it, "** DostyeriRC Yapımcısı Seth Online") }
                }
                val simdi = System.currentTimeMillis()
                val onceki = sonNamesZamani[kanal] ?: 0L
                sonNamesZamani[kanal] = simdi
                scope.launch(Dispatchers.Main) {
                    val mevcut = if (simdi - onceki > 2000) emptyList()
                        else _kanalKullanicilari.value[kanal].orEmpty()
                    _kanalKullanicilari.value = _kanalKullanicilari.value +
                        (kanal to kullanicilariSirala(mevcut + yeniUyeler))
                }
            }
            return
        }

        if (satir.startsWith(":") && satir.contains(" JOIN ")) {
            val nick = satir.substring(1).substringBefore("!")
            val kanal = satir.substringAfter(" JOIN ").substringBefore(" ").removePrefix(":").trim()
            if (kanal.isNotBlank()) {
                pencereEkle(kanal)
                mesajEkle(kanal, "** $nick $kanal kanalına katıldı")
                if (!nick.equals(aktifNick, true)) _girisler.value = _girisler.value + kanal
                if (!sethBildirildi && nick.equals("Seth", true)) {
                    sethBildirildi = true
                    _sethOnline.value++
                    _pencereler.value.forEach { mesajEkle(it, "** DostyeriRC Yapımcısı Seth Online") }
                }
                kullaniciEkle(kanal, nick)
            }
            return
        }

        if (satir.startsWith(":") && satir.contains(" NICK ")) {
            val eskiNick = satir.substring(1).substringBefore("!")
            val yeniNick = satir.substringAfter(" NICK ").removePrefix(":").trim()
            if (yeniNick.isNotBlank()) {
                if (eskiNick.equals(aktifNick, true)) aktifNick = yeniNick
                _pencereler.value.filter { it.startsWith("#") }.forEach { kanal ->
                    val uyeler = _kanalKullanicilari.value[kanal].orEmpty()
                    if (uyeler.any { temizNick(it).equals(eskiNick, true) }) {
                        mesajEkle(kanal, "** $eskiNick takma adını $yeniNick olarak değiştirdi")
                        _kanalKullanicilari.value = _kanalKullanicilari.value + (kanal to
                            kullanicilariSirala(uyeler.map {
                                val onEk = it.takeWhile { c -> c in "~&@%+" }
                                if (temizNick(it).equals(eskiNick, true)) onEk + yeniNick else it
                            }))
                    }
                }
            }
            return
        }

        if (satir.startsWith(":") && satir.contains(" PART ")) {
            val nick = satir.substring(1).substringBefore("!")
            val kanal = satir.substringAfter(" PART ").substringBefore(" ").trim()
            if (kanal.isNotBlank()) {
                mesajEkle(kanal, "** $nick $kanal kanalından ayrıldı")
                _girisler.value = _girisler.value + kanal
                kullaniciCikar(kanal, nick)
            }
            return
        }

        if (satir.startsWith(":") && satir.contains(" QUIT")) {
            val nick = satir.substring(1).substringBefore("!")
            val sebep = satir.substringAfter(" :", missingDelimiterValue = "")
                .replace(Regex("\u0003\\d{0,2}(,\\d{0,2})?"), "")
                .replace(Regex("[\u0002\u001D\u001F\u000F]"), "")
                .replace(Regex("\\s+"), " ").trim()
            _pencereler.value.filter { it.startsWith("#") }.forEach { kanal ->
                if (_kanalKullanicilari.value[kanal].orEmpty().any { temizNick(it).equals(nick, true) }) {
                    mesajEkle(kanal, "** $nick çıktı ($sebep)")
                }
                kullaniciCikar(kanal, nick)
            }
            return
        }
        if (satir.contains(" 433 ")) {
            val alt = aktifNick + "_"
            aktifNick = alt
            scope.launch(Dispatchers.IO) { hamGonder("NICK $alt") }
            mesajEkle("Sunucu", "** Nick kullanımda, $alt deneniyor")
            return
        }
        // Sayısal cevaplar (whois vb.) statüde ** ile
        val sayisal = Regex("^:\\S+ (\\d{3}) \\S+ ?(.*)$").find(satir)
        if (sayisal != null) {
            val kod = sayisal.groupValues[1]
            val kalan = sayisal.groupValues[2].removePrefix(":")
            when (kod) {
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
                "332" -> {
                    val kanal = kalan.substringBefore(" :").substringAfterLast(" ")
                    mesajEkle(kanal, "** Konu: ${kalan.substringAfter(" :")}")
                }
                "001", "002", "003", "004", "005", "251", "252", "253", "254", "255",
                "265", "266", "375", "372", "376", "353", "366" ->
                    mesajEkle("Sunucu", "** ${kalan.substringAfter(" :", kalan)}")
                else -> mesajEkle("Sunucu", "** $kalan")
            }
            return
        }
        mesajEkle("Sunucu", satir)
    }

    fun nickSifresiGonder(sifre: String) {
        scope.launch(Dispatchers.IO) { hamGonder("PRIVMSG NickServ :IDENTIFY $sifre") }
    }

    fun mesajVeyaKomutGonder(pencere: String, girdi: String) {
        val metin = girdi.trim()
        if (metin.isEmpty()) return

        if (metin.startsWith("/")) {
            komutIsle(pencere, metin.drop(1))
            return
        }

        if (pencere == "Sunucu") {
            mesajEkle("Sunucu", "*** Sunucu sekmesine doğrudan mesaj yerine /join #Sohbet yazabilirsin.")
            return
        }

        scope.launch(Dispatchers.IO) {
            hamGonder("PRIVMSG $pencere :$metin")
            mesajEkle(pencere, "($aktifNick) $metin")
        }
    }

    private fun komutIsle(aktifPencere: String, komutSatiri: String) {
        val parcalar = komutSatiri.split(" ", limit = 2)
        val komut = parcalar[0].lowercase()
        val arg = parcalar.getOrElse(1) { "" }.trim()

        scope.launch(Dispatchers.IO) {
            when (komut) {
                "me", "ame" -> if (arg.isNotBlank() && aktifPencere != "Sunucu") {
                    hamGonder("PRIVMSG $aktifPencere :\u0001ACTION $arg\u0001")
                    mesajEkle(aktifPencere, "* $aktifNick $arg")
                }
                "join", "j" -> if (arg.isNotBlank()) kanalaKatil(arg)
                "part", "close", "kapat" -> pencereKapat(if (arg.isNotBlank()) arg.substringBefore(" ") else aktifPencere)
                "nick" -> if (arg.isNotBlank()) {
                    aktifNick = arg
                    hamGonder("NICK $arg")
                }
                "whois" -> if (arg.isNotBlank()) hamGonder("WHOIS $arg")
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
                "msg", "query", "pv" -> {
                    val hedef = arg.substringBefore(" ")
                    val mesaj = arg.substringAfter(" ", missingDelimiterValue = "")
                    if (hedef.isNotBlank()) {
                        pencereEkle(hedef)
                        if (mesaj.isNotBlank()) {
                            hamGonder("PRIVMSG $hedef :$mesaj")
                            mesajEkle(hedef, "($aktifNick) $mesaj")
                        }
                    }
                }
                "ignore" -> {
                    if (arg.isBlank()) {
                        mesajEkle(aktifPencere, "** Yoksayılanlar: " +
                            if (yoksayilanlar.isEmpty()) "(boş)" else yoksayilanlar.joinToString(", "))
                    } else {
                        yoksayilanlar.add(arg.substringBefore(" ").lowercase())
                        mesajEkle(aktifPencere, "** ${arg.substringBefore(" ")} yoksayılıyor")
                    }
                }
                "unignore" -> {
                    yoksayilanlar.remove(arg.substringBefore(" ").lowercase())
                    mesajEkle(aktifPencere, "** ${arg.substringBefore(" ")} artık yoksayılmıyor")
                }
                else -> hamGonder(komutSatiri)
            }
        }
    }

    fun kullaniciHareketiGonder(kanal: String, hamKullanici: String, hareket: String) {
        val temizNick = hamKullanici.trim().removePrefix("~").removePrefix("&")
            .removePrefix("@").removePrefix("%").removePrefix("+")
        if (temizNick.isBlank()) return

        when (hareket) {
            "PV" -> ozelPencereAc(temizNick)
            "Whois" -> scope.launch(Dispatchers.IO) { hamGonder("WHOIS $temizNick") }
            "Kick" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("KICK $kanal $temizNick :Kick") }
            "Kick/ban" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) {
                hamGonder("MODE $kanal +b $temizNick!*@*")
                hamGonder("KICK $kanal $temizNick :Kick/ban")
            }
            "Ping" -> scope.launch(Dispatchers.IO) { hamGonder("PING $temizNick") }
            "Op ver (+o)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +o $temizNick") }
            "Halfop ver (+h)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +h $temizNick") }
            "Voice ver (+v)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal +v $temizNick") }
            "Op al (-o)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -o $temizNick") }
            "Halfop al (-h)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -h $temizNick") }
            "Voice al (-v)" -> if (kanal.startsWith("#")) scope.launch(Dispatchers.IO) { hamGonder("MODE $kanal -v $temizNick") }
        }
    }

    private val yazmaKilidi = Any()
    fun hamGonder(komut: String) {
        try {
            val w = writer ?: return
            synchronized(yazmaKilidi) {
                w.write("$komut\r\n")
                w.flush()
            }
        } catch (e: Exception) {
            mesajEkle("Sunucu", "*** Gönderim hatası: ${e.localizedMessage ?: e.message}")
            try { socket?.close() } catch (_: Exception) { }
        }
    }

    fun cikisYap() {
        bagliKal = false
        scope.launch(Dispatchers.IO) {
            hamGonder("QUIT :DostyeriRC")
            baglantiyiKes()
        }
    }

    fun baglantiyiKes(yenidenBaglan: Boolean = true) {
        if (!yenidenBaglan) { /* iç kullanım */ } else bagliKal = false
        okumaJob?.cancel()
        okumaJob = null
        try {
            writer?.close()
            socket?.close()
        } catch (_: Exception) {
        }
        writer = null
        socket = null
    }

    private fun kanonik(pencere: String): String =
        _pencereler.value.firstOrNull { it.equals(pencere, ignoreCase = true) } ?: pencere

    private fun pencereEkle(pencereHam: String) {
        val pencere = kanonik(pencereHam)
        scope.launch(Dispatchers.Main) {
            val p2 = _pencereler.value.firstOrNull { it.equals(pencere, ignoreCase = true) } ?: pencere
            if (!_pencereler.value.contains(p2)) {
                _pencereler.value = _pencereler.value + p2
            }
            if (!_pencereMesajlari.value.containsKey(p2)) {
                _pencereMesajlari.value = _pencereMesajlari.value + (p2 to emptyList())
            }
        }
    }

    private fun mesajEkle(pencereHam: String, satir: String) {
        val pencere = kanonik(pencereHam)
        val saat = SimpleDateFormat("HH:mm", Locale("tr")).format(Date())
        val damgali = "[$saat] $satir"
        pencereEkle(pencere)
        var mevcut = _pencereMesajlari.value[pencere].orEmpty()
        if (mevcut.isEmpty() && logAcikMi(pencere)) {
            val eski = kayitlar?.getString(pencere, null)
            if (!eski.isNullOrBlank()) mevcut = eski.lines()
        }
        val yeni = (mevcut + damgali).takeLast(400)
        _pencereMesajlari.value = _pencereMesajlari.value + (pencere to yeni)
        val simdiKayit = System.currentTimeMillis()
        if (logAcikMi(pencere) && simdiKayit - (sonKayitZamani[pencere] ?: 0L) > 5000) {
            sonKayitZamani[pencere] = simdiKayit
            kayitlar?.edit()?.putString(pencere, yeni.takeLast(200).joinToString("\n"))?.apply()
        }
    }

    private fun kullaniciEkle(kanal: String, nick: String) {
        scope.launch(Dispatchers.Main) {
            val mevcut = _kanalKullanicilari.value[kanal].orEmpty()
            val varMi = mevcut.any {
                it.removePrefix("~").removePrefix("&").removePrefix("@").removePrefix("%").removePrefix("+")
                    .equals(nick, ignoreCase = true)
            }
            _kanalKullanicilari.value = _kanalKullanicilari.value + (kanal to kullanicilariSirala(mevcut + nick))
        }
    }

    private fun kullaniciCikar(kanal: String, nick: String) {
        scope.launch(Dispatchers.Main) {
            val mevcut = _kanalKullanicilari.value[kanal].orEmpty()
            val kalan = mevcut.filterNot {
                it.removePrefix("~").removePrefix("&").removePrefix("@").removePrefix("%").removePrefix("+")
                    .equals(nick, ignoreCase = true)
            }
            _kanalKullanicilari.value = _kanalKullanicilari.value + (kanal to kalan)
        }
    }
}
