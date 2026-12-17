package com.example.ircstemci

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ircstemci.irc.DostYeriVarsayilan
import com.example.ircstemci.irc.IrcClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    IrcTamEkran(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun IrcTamEkran(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val client = remember { IrcClient(scope) }

    val durum by client.baglantiDurumu.collectAsState()
    val pencereler by client.pencereler.collectAsState()
    val pencereMesajlari by client.pencereMesajlari.collectAsState()
    val kanalKullanicilari by client.kanalKullanicilari.collectAsState()

    var ayarlarAcik by remember { mutableStateOf(true) }
    var host by remember { mutableStateOf(DostYeriVarsayilan.HOST) }
    var portText by remember { mutableStateOf(DostYeriVarsayilan.PORT_TCP.toString()) }
    var nick by remember { mutableStateOf(DostYeriVarsayilan.VARSAYILAN_NICK) }
    var ilkKanal by remember { mutableStateOf(DostYeriVarsayilan.VARSAYILAN_KANAL) }
    var useTls by remember { mutableStateOf(false) }

    var aktifPencere by remember { mutableStateOf("Sunucu") }
    var yeniKanalText by remember { mutableStateOf("") }
    var yazilanMesaj by remember { mutableStateOf("") }
    var seciliKullanici by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pencereler) {
        if (!pencereler.contains(aktifPencere) && pencereler.isNotEmpty()) {
            aktifPencere = pencereler.last()
        }
    }

    val aktifMesajlar = pencereMesajlari[aktifPencere].orEmpty()
    val aktifKullanicilar = if (aktifPencere.startsWith("#")) {
        kanalKullanicilari[aktifPencere].orEmpty()
    } else {
        emptyList()
    }

    val listState = rememberLazyListState()
    LaunchedEffect(aktifMesajlar.size, aktifPencere) {
        if (aktifMesajlar.isNotEmpty()) {
            listState.animateScrollToItem(aktifMesajlar.size - 1)
        }
    }

    if (seciliKullanici != null) {
        val hareketler = listOf("Whois", "Kick", "Kick/ban", "Ping", "PV", "Op ver (+o)", "Halfop ver (+h)", "Voice ver (+v)", "Op al (-o)", "Halfop al (-h)", "Voice al (-v)")
        AlertDialog(
            onDismissRequest = { seciliKullanici = null },
            title = { Text("Hareketler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    hareketler.forEach { hareket ->
                        Text(
                            text = hareket,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val hedefNick = seciliKullanici!!
                                    client.kullaniciHareketiGonder(aktifPencere, hedefNick, hareket)
                                    if (hareket == "PV") {
                                        val temiz = hedefNick.trim()
                                            .removePrefix("~").removePrefix("&")
                                            .removePrefix("@").removePrefix("%").removePrefix("+")
                                        aktifPencere = temiz
                                    }
                                    seciliKullanici = null
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { seciliKullanici = null }) {
                    Text("Kapat")
                }
            }
        )
    }


    if (ayarlarAcik) {
        Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color(0xFF1479A8))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DostyeriRC", color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(90.dp))
            Text("Dostyeri", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            Text("RC", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color(0xFF1479A8))
            Spacer(modifier = Modifier.height(40.dp))
            OutlinedTextField(
                value = nick, onValueChange = { nick = it },
                label = { Text("Takma İsim") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (nick.isNotBlank()) {
                        aktifPencere = "Sunucu"
                        client.baglan(nick = nick)
                        ayarlarAcik = false
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp)
            ) { Text("Bağlan") }
            Spacer(modifier = Modifier.height(12.dp))
            Text(durum, style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "DostyeriRC",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = durum,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { ayarlarAcik = !ayarlarAcik }) {
                Text(if (ayarlarAcik) "Gizle" else "Sunucu")
            }
        }

        if (ayarlarAcik) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Sunucu Adresi") },
                    singleLine = true,
                    modifier = Modifier.weight(2f)
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Port") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    label = { Text("Takma İsim") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = ilkKanal,
                    onValueChange = { ilkKanal = it },
                    label = { Text("İlk Kanal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("TLS (SSL)")
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = useTls,
                        onCheckedChange = { checked ->
                            useTls = checked
                            if (checked && portText == DostYeriVarsayilan.PORT_TCP.toString()) {
                                portText = DostYeriVarsayilan.PORT_TLS.toString()
                            } else if (!checked && portText == DostYeriVarsayilan.PORT_TLS.toString()) {
                                portText = DostYeriVarsayilan.PORT_TCP.toString()
                            }
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val port = portText.toIntOrNull()
                                ?: if (useTls) DostYeriVarsayilan.PORT_TLS else DostYeriVarsayilan.PORT_TCP
                            if (nick.isNotBlank()) {
                                aktifPencere = "Sunucu"
                                client.baglan(
                                    host = host.ifBlank { DostYeriVarsayilan.HOST },
                                    port = port,
                                    nick = nick,
                                    ilkKanal = ilkKanal,
                                    useTls = useTls
                                )
                                ayarlarAcik = false
                            }
                        }
                    ) {
                        Text("Bağlan")
                    }
                    OutlinedButton(onClick = { client.baglantiyiKes() }) {
                        Text("Kes")
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(pencereler) { pencere ->
                FilterChip(
                    selected = pencere == aktifPencere,
                    onClick = { aktifPencere = pencere },
                    label = { Text(pencere) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = yeniKanalText,
                onValueChange = { yeniKanalText = it },
                placeholder = { Text("Yeni kanal (ör. #Radyo)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    if (yeniKanalText.isNotBlank()) {
                        client.kanalaKatil(yeniKanalText)
                        val temiz = yeniKanalText.trim()
                        aktifPencere = if (temiz.startsWith("#")) temiz else "#$temiz"
                        yeniKanalText = ""
                    }
                }
            ) {
                Text("Gir")
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(if (aktifKullanicilar.isNotEmpty()) 2.3f else 1f)
                    .fillMaxHeight()
            ) {
                items(aktifMesajlar) { satir ->
                    Text(
                        text = satir,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }

            if (aktifKullanicilar.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Text(
                            text = "Kullanıcılar (${aktifKullanicilar.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(aktifKullanicilar) { uye ->
                        Text(
                            text = uye,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { seciliKullanici = uye }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = yazilanMesaj,
                onValueChange = { yazilanMesaj = it },
                placeholder = { Text("$aktifPencere mesaj veya /join #kanal") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    client.mesajVeyaKomutGonder(aktifPencere, yazilanMesaj)
                    yazilanMesaj = ""
                }
            ) {
                Text("Gönder")
            }
        }
    }
}
