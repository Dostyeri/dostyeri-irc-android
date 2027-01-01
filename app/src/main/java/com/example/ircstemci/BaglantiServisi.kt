package com.example.ircstemci

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.net.wifi.WifiManager
import android.os.PowerManager

// Baglanti yasam dongusunun tek kapisi: on plan servisi ve wake
// lock buradan yonetilir. Wake lock TEK ornektir; durum degistikce
// ust uste yeni kilit alinmaz, gerek kalmayinca birakilir.
// Servis durdurulunca "bagli" bildirimi de kalkar.
object BaglantiYasamDongusu {
    const val BILDIRIM_ID = 1
    private var wakeLock: PowerManager.WakeLock? = null
    // Wifi kilidi: ekran kapaninca Wi-Fi radyosu uyuyup soketi
    // dusurmesin (gece modunda on plan servisi yokken baglanti
    // kopmasinin ana sebeplerinden biri). Bildirim gerektirmez.
    private var wifiLock: WifiManager.WifiLock? = null
    // Wake lock 12 saat ust sinirla alinir ama baglanti surerken
    // 15 dakikada bir yenilenir; boylece uzun baglantida sessizce
    // dusup arka plan baglantisini oldurmez. Telefon sureci
    // dondurursa (Doze/pil tasarrufu) bu thread de uyur; asil
    // koruma pil kisitlamasi muafiyetidir (gece modu acilinca
    // bir kez sorulur).
    @Volatile private var yenilemeAktif = false
    private var yenilemeThread: Thread? = null

    @Synchronized
    fun servisBaslat(context: Context) {
        try {
            val servis = Intent(context, BaglantiServisi::class.java)
                .putExtra(BaglantiServisi.ON_PLAN, true)
            if (Build.VERSION.SDK_INT >= 26)
                context.startForegroundService(servis)
            else context.startService(servis)
        } catch (_: Exception) { }
    }

    // Gece modu: servis TAMAMEN durdurulmaz, bildirimsiz arka plan
    // servisi olarak surer. Servisi durdurmak + ikon (alias)
    // degistirmek bazi telefonlarda (MIUI) sureci oldurup
    // baglantiyi kopariyordu; calisan servis sureci ayakta tutar.
    // Bildirim kaldirilir, gece kurali (bildirim/titresim yok)
    // korunur. Uygulama on plandayken cagrildigi icin arka plan
    // baslatma kisitina takilmaz.
    @Synchronized
    fun geceServisiBaslat(context: Context) {
        try {
            val servis = Intent(context, BaglantiServisi::class.java)
                .putExtra(BaglantiServisi.ON_PLAN, false)
            context.startService(servis)
        } catch (_: Exception) { }
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            nm.cancel(BILDIRIM_ID)
        } catch (_: Exception) { }
    }

    @Synchronized
    fun servisDurdur(context: Context) {
        try {
            context.stopService(Intent(context, BaglantiServisi::class.java))
        } catch (_: Exception) { }
        // Servis coktan olmus olsa bile "bagli" bildirimi kalmasin.
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            nm.cancel(BILDIRIM_ID)
        } catch (_: Exception) { }
    }

    // Tek wake lock: zaten tutuluysa tekrar alinmaz. 12 saat ust
    // sinirla alinir; yenileme thread'i saatte bir suresi dolmadan
    // tazeler, baglanti ne kadar uzun surerse sursun kilit dusmez.
    @Synchronized
    fun wakeLockAl(context: Context) {
        try {
            val kilit = wakeLock ?: run {
                val pm = context.applicationContext
                    .getSystemService(Context.POWER_SERVICE) as PowerManager
                pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK, "DostyeriRC:baglanti"
                ).apply { setReferenceCounted(false) }
                    .also { wakeLock = it }
            }
            // Her cagrida sureyi tazele (referans sayimi kapali,
            // ust uste acquire guvenli): kilit eski cagridan
            // dolmak uzereyken sessizce dusmesin.
            kilit.acquire(12 * 60 * 60 * 1000L)
            // Wifi kilidi de baglanti suresince tutulur.
            try {
                val wk = wifiLock ?: run {
                    val wm = context.applicationContext
                        .getSystemService(Context.WIFI_SERVICE) as WifiManager
                    // LOW_LATENCY yalnizca ekran acik + uygulama
                    // ondeyken etkindir; gece ekran kapaliyken ise
                    // yaramaz. HIGH_PERF eski Android'de ekran
                    // kapaliyken de Wi-Fi'yi uyutmaz, yeni
                    // Android'de (34+) sistem bunu zaten
                    // LOW_LATENCY'ye cevirir. O yuzden hep
                    // HIGH_PERF iste.
                    @Suppress("DEPRECATION")
                    val mod = WifiManager.WIFI_MODE_FULL_HIGH_PERF
                    wm.createWifiLock(mod, "DostyeriRC:baglanti")
                        .apply { setReferenceCounted(false) }
                        .also { wifiLock = it }
                }
                if (!wk.isHeld) wk.acquire()
            } catch (_: Exception) { }
            yenilemeAktif = true
            if (yenilemeThread?.isAlive != true) {
                yenilemeThread = Thread {
                    while (yenilemeAktif) {
                        try {
                            Thread.sleep(15 * 60 * 1000L)
                        } catch (_: InterruptedException) {
                            break
                        }
                        synchronized(BaglantiYasamDongusu) {
                            if (yenilemeAktif) {
                                try {
                                    val k = wakeLock
                                    // Once birakip sonra alma: arada
                                    // bosluk kalir, sistem sureci
                                    // uyutabilir. Tekrar acquire
                                    // suresiyi uzatir (referans
                                    // sayimi kapali).
                                    k?.acquire(12 * 60 * 60 * 1000L)
                                    val wk = wifiLock
                                    if (wk != null && !wk.isHeld) wk.acquire()
                                } catch (_: Exception) { }
                            }
                        }
                    }
                }.apply { isDaemon = true; start() }
            }
        } catch (_: Exception) { }
    }

    @Synchronized
    fun wakeLockBirak() {
        yenilemeAktif = false
        yenilemeThread?.interrupt()
        yenilemeThread = null
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) { }
        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) { }
    }

    // Cikis / tum baglantilari kes / quit: servis + wake lock +
    // "bagli" bildirimi hep birlikte kalksin.
    @Synchronized
    fun hepsiniDurdur(context: Context) {
        servisDurdur(context)
        wakeLockBirak()
    }
}

class BaglantiServisi : Service() {
    companion object { const val ON_PLAN = "onPlan" }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Sistem START_STICKY servisi intent'siz diriltirse
        // varsayilan "on plan" sanilip gece modunda bildirim
        // cikmasin: gece durumu ayarlardan okunur. Geceyse
        // bildirimsiz surer; gunduzde baglanti istemcisi surecle
        // birlikte oldugu icin dirilen servis tek basina
        // "bagli" bildirimi gostermez, kendini durdurur.
        val geceKayitli = try {
            getSharedPreferences("ayarlar", Context.MODE_PRIVATE)
                .getBoolean("gece", false)
        } catch (_: Exception) { false }
        if (intent == null && !geceKayitli) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.getBooleanExtra(ON_PLAN, true) == false ||
                (intent == null && geceKayitli)) {
            // Gece modu: on plan bildirimi kaldirilir ama servis
            // calismaya devam eder; surec/baglanti ayakta kalir.
            try {
                if (Build.VERSION.SDK_INT >= 24) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
            } catch (_: Exception) { }
            try {
                val nm = getSystemService(NotificationManager::class.java)
                nm.cancel(BaglantiYasamDongusu.BILDIRIM_ID)
            } catch (_: Exception) { }
            try { BaglantiYasamDongusu.wakeLockAl(applicationContext) } catch (_: Exception) { }
            return START_STICKY
        }
        val kanalId = "baglanti"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(kanalId, "Bağlantı", NotificationManager.IMPORTANCE_LOW))
        }
        val bildirim: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, kanalId)
                .setContentTitle("DostyeriRC bağlı")
                .setContentText("Sohbet arka planda açık")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("DostyeriRC bağlı")
                .setContentText("Sohbet arka planda açık")
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .build()
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(BaglantiYasamDongusu.BILDIRIM_ID, bildirim, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)
            } else {
                startForeground(BaglantiYasamDongusu.BILDIRIM_ID, bildirim)
            }
        } catch (_: Exception) { stopSelf(); return START_NOT_STICKY }
        // NOT_STICKY: surec olurse servis tek basina dirilip baglanti
        // yokken "bagli" bildirimi gostermesin; baglanti istemcisi de
        // surecle birlikte olur, dirilen servis bir ise yaramaz.
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Uygulama son uygulamalar ekranindan supurulurse servis
        // ve kilitler baglanti istegi surerken ayakta kalsin;
        // bazi telefonlar gorev silinince sureci oldurmeye
        // calisir. Kilitler tazelenir, servis durdurulmaz.
        try { BaglantiYasamDongusu.wakeLockAl(applicationContext) }
        catch (_: Exception) { }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // Bildirimi acikca kaldir. Wake lock'a DOKUNMA: gece modunda
        // servis durur ama baglanti wake lock ile yasamaya devam eder;
        // kilidi birakmak BaglantiYasamDongusu.hepsiniDurdur'un isi.
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) { }
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.cancel(BaglantiYasamDongusu.BILDIRIM_ID)
        } catch (_: Exception) { }
        super.onDestroy()
    }
}
