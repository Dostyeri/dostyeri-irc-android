package com.example.ircstemci

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Arayüz dili: tr / en / fr. Mesajlar çevrilmez, sadece arayüz metinleri.
object Dil {
    var secili by mutableStateOf("tr")
        private set

    fun yukle(prefs: SharedPreferences) {
        // Kayıtlı seçim yoksa ilk açılışta telefon dili baz alınır.
        secili = prefs.getString("dil", null) ?: when (java.util.Locale.getDefault().language) {
            "en" -> "en"
            "fr" -> "fr"
            else -> "tr"
        }
    }

    fun sec(prefs: SharedPreferences, dil: String) {
        secili = dil
        prefs.edit().putString("dil", dil).apply()
    }
}

// Türkçe kaynak metni seçili dile çevirir; sözlükte yoksa aynen bırakır.
fun t(metin: String): String {
    if (Dil.secili == "tr") return metin
    val cift = Ceviriler[metin] ?: return metin
    return if (Dil.secili == "fr") cift.second else cift.first
}

private val Ceviriler: Map<String, Pair<String, String>> = mapOf(
    // Giriş ekranı
    "Takma İsim" to ("Nickname" to "Pseudo"),
    "Bağlan" to ("Connect" to "Se connecter"),
    "BAĞLAN" to ("CONNECT" to "SE CONNECTER"),
    "İPTAL" to ("CANCEL" to "ANNULER"),
    "Farklı bir sunucuya bağlan" to ("Connect to another server" to "Se connecter à un autre serveur"),
    "DostYeri.Org'a dön" to ("Back to DostYeri.Org" to "Retour à DostYeri.Org"),
    "Biliyor muydunuz?" to ("Did you know?" to "Le saviez-vous ?"),
    "▶ DostFM Dinle" to ("▶ Listen to DostFM" to "▶ Écouter DostFM"),
    "⏹ DostFM Kapat" to ("⏹ Stop DostFM" to "⏹ Arrêter DostFM"),
    "⏳ Yükleniyor (iptal)" to ("⏳ Loading (cancel)" to "⏳ Chargement (annuler)"),
    "Radyo Aç" to ("Turn radio on" to "Allumer la radio"),
    "Radyo Kapat" to ("Turn radio off" to "Éteindre la radio"),
    "Radyo Yükleniyor... (iptal)" to ("Radio loading... (cancel)" to "Radio en chargement... (annuler)"),
    "🔊 Radyo sesi" to ("🔊 Radio volume" to "🔊 Volume de la radio"),
    "DostFM radyosunu kapat" to ("Turn off DostFM radio" to "Éteindre la radio DostFM"),
    "DostFM radyosunu aç" to ("Turn on DostFM radio" to "Allumer la radio DostFM"),
    "Önce takma adınızı yazın" to ("Enter your nickname first" to "Entrez d'abord votre pseudo"),
    "Sunucu adresini yazın" to ("Enter the server address" to "Entrez l'adresse du serveur"),
    "Radyo kesildi, yeniden bağlanılıyor" to ("Radio interrupted, reconnecting" to "Radio interrompue, reconnexion"),
    // Ayarlar
    "Ayarlar" to ("Settings" to "Réglages"),
    "Görünüm Ayarları" to ("Appearance Settings" to "Réglages d'apparence"),
    "Gizlilik Ayarları" to ("Privacy Settings" to "Réglages de confidentialité"),
    "IRC Ayarları" to ("IRC Settings" to "Réglages IRC"),
    "🎨  Görünüm Ayarları" to ("🎨  Appearance Settings" to "🎨  Réglages d'apparence"),
    "🔒  Gizlilik Ayarları" to ("🔒  Privacy Settings" to "🔒  Réglages de confidentialité"),
    "💬  IRC Ayarları" to ("💬  IRC Settings" to "💬  Réglages IRC"),
    "🚪  Çıkış" to ("🚪  Exit" to "🚪  Quitter"),
    "🌐  Dil Seçeneği" to ("🌐  Language" to "🌐  Langue"),
    "Dil Seçeneği" to ("Language" to "Langue"),
    "Çıkış" to ("Exit" to "Quitter"),
    "Görünüm" to ("Appearance" to "Apparence"),
    "Renk teması" to ("Colour theme" to "Thème de couleur"),
    "Sohbet arka planı" to ("Chat background" to "Fond du salon"),
    "Kullanıcı listesi arka planı" to ("User list background" to "Fond de la liste des utilisateurs"),
    "Kullanıcı listesi açık" to ("User list open" to "Liste des utilisateurs ouverte"),
    "Log ayarları" to ("Log settings" to "Réglages des journaux"),
    "Kanal logları" to ("Channel logs" to "Journaux des salons"),
    "Özel mesaj logları" to ("Private message logs" to "Journaux des messages privés"),
    "Sunucu logları" to ("Server logs" to "Journaux du serveur"),
    "📜 Logları gör" to ("📜 View logs" to "📜 Voir les journaux"),
    "Ağ" to ("Network" to "Réseau"),
    "Otomatik yeniden bağlanma açık" to ("Auto-reconnect on" to "Reconnexion automatique activée"),
    "Henüz desteklenmiyor" to ("Not supported yet" to "Pas encore pris en charge"),
    "Uygulama kilidi" to ("App lock" to "Verrouillage de l'application"),
    "Uygulama kilidi açık" to ("App lock on" to "Verrouillage activé"),
    "Kilit şifresi (yeni)" to ("Lock password (new)" to "Mot de passe de verrouillage (nouveau)"),
    "Şifreyi Kaydet" to ("Save password" to "Enregistrer le mot de passe"),
    "Bildirimler açık" to ("Notifications on" to "Notifications activées"),
    "Titreşim" to ("Vibration" to "Vibration"),
    "Nick boşalınca geri al" to ("Reclaim nick when free" to "Récupérer le pseudo quand il se libère"),
    "Takip edilecek nickler (virgülle)" to ("Nicks to watch (comma separated)" to "Pseudos à surveiller (séparés par des virgules)"),
    "Bu nickler çevrimiçi olunca haber verilir." to ("You will be notified when these nicks come online." to "Vous serez averti quand ces pseudos seront en ligne."),
    "Otomatik away açık" to ("Auto-away on" to "Absence automatique activée"),
    "Şifre (sunucu)" to ("Password (server)" to "Mot de passe (serveur)"),
    "Güvenli bağlantı (SSL)" to ("Secure connection (SSL)" to "Connexion sécurisée (SSL)"),
    "Kimlik doğrulama" to ("Authentication" to "Authentification"),
    "NickServ şifresi" to ("NickServ password" to "Mot de passe NickServ"),
    "Oper şifresi" to ("Oper password" to "Mot de passe Oper"),
    "Özel IRC komutları (satır satır)" to ("Custom IRC commands (one per line)" to "Commandes IRC personnalisées (une par ligne)"),
    "Otomatik girilecek kanallar (virgülle)" to ("Auto-join channels (comma separated)" to "Salons à rejoindre automatiquement (virgules)"),
    "Giriş, ayrılma ve çıkış mesajlarını göster" to ("Show join, part and quit messages" to "Afficher les messages d'entrée, de départ et de sortie"),
    "Zaman damgası göster" to ("Show timestamps" to "Afficher les horodatages"),
    // Menüler ve genel
    "Kullanıcılar" to ("Users" to "Utilisateurs"),
    "Kanal ayarları" to ("Channel settings" to "Réglages du salon"),
    "Özel Kilitleme: Açık (kapat)" to ("Private lock: On (turn off)" to "Verrouillage privé : activé (désactiver)"),
    "Özel Kilitleme: Kapalı (aç)" to ("Private lock: Off (turn on)" to "Verrouillage privé : désactivé (activer)"),
    "Tüm Bağlantıları Kes" to ("Disconnect all" to "Tout déconnecter"),
    "Hakkında..." to ("About..." to "À propos..."),
    "Özel kilitleme açık, kapatmak için dokun" to ("Private lock on, tap to turn off" to "Verrouillage privé activé, touchez pour désactiver"),
    "Özel kilitleme kapalı, açmak için dokun" to ("Private lock off, tap to turn on" to "Verrouillage privé désactivé, touchez pour activer"),
    "Özel kilitleme açıldı, özel mesajlar kapalı" to ("Private lock on, private messages closed" to "Verrouillage privé activé, messages privés fermés"),
    "Özel kilitleme kapatıldı, özel mesajlar açık" to ("Private lock off, private messages open" to "Verrouillage privé désactivé, messages privés ouverts"),
    "Engellenenler" to ("Blocked users" to "Utilisateurs bloqués"),
    "Engeli kaldır" to ("Unblock" to "Débloquer"),
    "Yoksay" to ("Ignore" to "Ignorer"),
    "Yoksaymayı kaldır" to ("Remove ignore" to "Retirer l'ignoré"),
    "Bildir" to ("Report" to "Signaler"),
    "Gönder" to ("Send" to "Envoyer"),
    "Vazgeç" to ("Cancel" to "Annuler"),
    "Hayır" to ("No" to "Non"),
    "Evet" to ("Yes" to "Oui"),
    "Kapat" to ("Close" to "Fermer"),
    "Yenile" to ("Refresh" to "Actualiser"),
    "Kaldır" to ("Remove" to "Retirer"),
    "Paylaş" to ("Share" to "Partager"),
    "Kopyalandı" to ("Copied" to "Copié"),
    "Henüz mesaj yok" to ("No messages yet" to "Aucun message pour le moment"),
    "Bir mesaj girin" to ("Type a message" to "Écrivez un message"),
    "İfadeler" to ("Emoticons" to "Émoticônes"),
    "Hazır Mesajlar" to ("Ready messages" to "Messages prêts"),
    "Gizlilik Politikası" to ("Privacy Policy" to "Politique de confidentialité"),
    "Metin düzenle" to ("Edit text" to "Modifier le texte"),
    "Metin düzenleyici" to ("Text editor" to "Éditeur de texte"),
    "Önplan rengi" to ("Foreground colour" to "Couleur du texte"),
    "Kayıtlı nick" to ("Registered nick" to "Pseudo enregistré"),
    "Bu nick kayıtlı bir nicktir, lütfen şifrenizi girin." to ("This nick is registered, please enter your password." to "Ce pseudo est enregistré, veuillez entrer votre mot de passe."),
    "Nick şifresi" to ("Nick password" to "Mot de passe du pseudo"),
    "Yeni sürüm var" to ("New version available" to "Nouvelle version disponible"),
    "DostyeriRC'nin yeni sürümü çıktı. Güncellensin mi?" to ("A new version of DostyeriRC is out. Update now?" to "Une nouvelle version de DostyeriRC est disponible. Mettre à jour ?"),
    "Güncelle" to ("Update" to "Mettre à jour"),
    "Şifre" to ("Password" to "Mot de passe"),
    "Şifre yanlış" to ("Wrong password" to "Mot de passe incorrect"),
    "Kilidi Aç" to ("Unlock" to "Déverrouiller"),
    // Kanal / liste / log
    "Kanallar yükleniyor..." to ("Loading channels..." to "Chargement des salons..."),
    "Kanal bulunamadı" to ("No channel found" to "Aucun salon trouvé"),
    "Liste alınamadı, tekrar dene" to ("Could not load list, try again" to "Liste impossible à charger, réessayez"),
    "Davet edecek kanal yok, önce bir kanala girin." to ("No channel to invite to, join a channel first." to "Aucun salon où inviter, rejoignez d'abord un salon."),
    "Loglar yükleniyor..." to ("Loading logs..." to "Chargement des journaux..."),
    "Kayıtlı log yok" to ("No saved logs" to "Aucun journal enregistré"),
    "Log yükleniyor..." to ("Loading log..." to "Chargement du journal..."),
    "Kanal modları yükleniyor..." to ("Loading channel modes..." to "Chargement des modes du salon..."),
    "Konuyu değiştir" to ("Change topic" to "Changer le sujet"),
    "Konuyu sadece yetkililer değiştirebilir." to ("Only operators can change the topic." to "Seuls les opérateurs peuvent changer le sujet."),
    "Konu kilidi (sadece op konu değiştirir)" to ("Topic lock (only ops change topic)" to "Verrouillage du sujet (seuls les ops le changent)"),
    "Dışarıdan mesaj yok" to ("No outside messages" to "Pas de messages extérieurs"),
    "Kanal şifresi" to ("Channel password" to "Mot de passe du salon"),
    "Kullanıcı limiti" to ("User limit" to "Limite d'utilisateurs"),
    "Yetkiniz yoksa sunucu değişikliği reddeder." to ("If you lack permission, the server will reject the change." to "Sans autorisation, le serveur rejettera le changement."),
    "Ban listesi yükleniyor..." to ("Loading ban list..." to "Chargement de la liste des bannis..."),
    "Ban kaldırılsın mı?" to ("Remove ban?" to "Retirer le bannissement ?"),
    "Çevrimiçi oldu" to ("Came online" to "Est en ligne"),
    "Yeni özel mesaj" to ("New private message" to "Nouveau message privé"),
    "Bağlantı düşmesin" to ("Keep the connection alive" to "Garder la connexion active"),
    "İzin ver" to ("Allow" to "Autoriser"),
    "Şimdi değil" to ("Not now" to "Pas maintenant"),
    "Ara" to ("Search" to "Rechercher"),
    "Ban listesi" to ("Ban list" to "Liste des bannis"),
    "Davet et" to ("Invite" to "Inviter"),
    "Ekle" to ("Add" to "Ajouter"),
    "Sil" to ("Delete" to "Supprimer"),
    "Kanallar" to ("Channels" to "Salons"),
    "Pencereler" to ("Windows" to "Fenêtres"),
    "Nick bulunamadı" to ("Nick not found" to "Pseudo introuvable"),
    "⚡ Hazır Mesajlar" to ("⚡ Ready messages" to "⚡ Messages prêts"),
    "Yeni hazır mesaj" to ("New ready message" to "Nouveau message prêt"),
    "Hazır mesaj silinsin mi?" to ("Delete ready message?" to "Supprimer le message prêt ?"),
    "Hazır mesaj yok, aşağıdan ekleyebilirsiniz." to ("No ready messages, add one below." to "Aucun message prêt, ajoutez-en un ci-dessous."),
    "Dokununca yazı alanına gelir; göndermek için ➤ basın." to ("Tap to put it in the text box; press ➤ to send." to "Touchez pour le mettre dans la zone de texte ; appuyez sur ➤ pour envoyer."),
    "KAPAT" to ("CLOSE" to "FERMER"),
    "Op ver (+o)" to ("Give op (+o)" to "Donner op (+o)"),
    "Op al (-o)" to ("Take op (-o)" to "Retirer op (-o)"),
    "Halfop ver (+h)" to ("Give halfop (+h)" to "Donner halfop (+h)"),
    "Halfop al (-h)" to ("Take halfop (-h)" to "Retirer halfop (-h)"),
    "Voice ver (+v)" to ("Give voice (+v)" to "Donner voice (+v)"),
    "Voice al (-v)" to ("Take voice (-v)" to "Retirer voice (-v)"),
    "Admin ver (+a)" to ("Give admin (+a)" to "Donner admin (+a)"),
    "Admin al (-a)" to ("Take admin (-a)" to "Retirer admin (-a)"),
    "Kurucu ver (+q)" to ("Give owner (+q)" to "Donner propriétaire (+q)"),
    "Kurucu al (-q)" to ("Take owner (-q)" to "Retirer propriétaire (-q)"),
    "DostYeri.Org sohbet sunucusuna DostyeriRC ile bağlanın!\n" to ("Connect to the DostYeri.Org chat server with DostyeriRC!\n" to "Connectez-vous au serveur de discussion DostYeri.Org avec DostyeriRC !\n"),
    "Radyomuz: DostFM - dinle.dostfm.org\n" to ("Our radio: DostFM - dinle.dostfm.org\n" to "Notre radio : DostFM - dinle.dostfm.org\n"),
    "Reklam ve duyurularınız için: #Sohbet kanalına bekleriz." to ("For ads and announcements, join us in #Sohbet." to "Pour les annonces et publicités, rejoignez-nous sur #Sohbet.")
)
