package com.skoni.agentdeckpro

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MainTab(val label: String) {
    SLOTS("Slot"),
    TALK("Talk"),
    CONTENT("Konten"),
    SKILLS("Skill"),
    SYSTEM("Sistem")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentDeckApp(store: AppStore, webSlotManager: WebSlotManager) {
    var state by remember { mutableStateOf(store.load()) }
    var tab by remember { mutableStateOf(MainTab.SLOTS) }
    var openSlotId by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }

    fun update(newState: AppState, eventType: String? = null, eventDetail: String = "") {
        val finalState = if (eventType != null) newState.withEvent(eventType, eventDetail) else newState
        state = finalState
        store.save(finalState)
    }

    fun openSlot(slot: AccountSlot) {
        val updatedSlot = slot.copy(lastOpenedAt = nowMs(), openCount = slot.openCount + 1)
        update(
            state.copy(slots = state.slots.map { if (it.id == slot.id) updatedSlot else it }),
            "slot_dibuka",
            "Slot ${slot.name} dibuka"
        )
        webSlotManager.applyProxy(updatedSlot, state.globalProxy) { message -> status = message }
        openSlotId = slot.id
    }

    val openSlot = state.slots.firstOrNull { it.id == openSlotId }
    if (openSlot != null) {
        WebSlotScreen(
            slot = openSlot,
            manager = webSlotManager,
            status = status,
            onStatus = { status = it },
            onBack = { openSlotId = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AgentDeck Pro", fontWeight = FontWeight.Bold)
                        Text(
                            "Pusat kendali multi-agent lokal",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(item.label.take(1), fontWeight = FontWeight.Bold) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (status.isNotBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(status, modifier = Modifier.weight(1f))
                        TextButton(onClick = { status = "" }) { Text("Tutup") }
                    }
                }
            }

            when (tab) {
                MainTab.SLOTS -> SlotsScreen(
                    state = state,
                    manager = webSlotManager,
                    onUpdate = { newState, type, detail -> update(newState, type, detail) },
                    onOpenSlot = { openSlot(it) },
                    onStatus = { status = it }
                )
                MainTab.TALK -> TalkScreen(
                    state = state,
                    onUpdate = { newState, type, detail -> update(newState, type, detail) },
                    onStatus = { status = it }
                )
                MainTab.CONTENT -> ContentScreen(
                    state = state,
                    onUpdate = { newState, type, detail -> update(newState, type, detail) },
                    onStatus = { status = it }
                )
                MainTab.SKILLS -> SkillsScreen(
                    state = state,
                    onUpdate = { newState, type, detail -> update(newState, type, detail) },
                    onStatus = { status = it }
                )
                MainTab.SYSTEM -> SystemScreen(
                    state = state,
                    manager = webSlotManager,
                    onUpdate = { newState, type, detail -> update(newState, type, detail) },
                    onStatus = { status = it }
                )
            }
        }
    }
}

@Composable
private fun WebSlotScreen(
    slot: AccountSlot,
    manager: WebSlotManager,
    status: String,
    onStatus: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var reloadTick by remember(slot.id) { mutableStateOf(0) }
    BackHandler { onBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onBack) { Text("Kembali") }
            Column(modifier = Modifier.weight(1f)) {
                Text(slot.name, fontWeight = FontWeight.Bold)
                Text(slot.division, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { reloadTick++ }) { Text("Muat ulang") }
        }
        if (status.isNotBlank()) {
            Text(
                status,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = {
                manager.getOrCreate(context, slot) { message -> onStatus(message) }
            },
            update = { webView ->
                if (reloadTick > 0) {
                    webView.reload()
                    reloadTick = 0
                }
            }
        )
    }
}

@Composable
private fun SlotsScreen(
    state: AppState,
    manager: WebSlotManager,
    onUpdate: (AppState, String?, String) -> Unit,
    onOpenSlot: (AccountSlot) -> Unit,
    onStatus: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var editingSlot by remember { mutableStateOf<AccountSlot?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var broadcastMessage by remember { mutableStateOf("") }
    var selectedTargets by remember { mutableStateOf<Set<String>>(emptySet()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle("Slot akun Muse")
            Text(
                if (manager.isMultiProfileSupported) {
                    "WebView memakai profil terpisah per slot melalui ProfileStore."
                } else {
                    "ProfileStore tidak didukung di WebView perangkat ini. Slot memakai penyimpanan WebView bersama sebagai fallback, jadi sesi dapat saling memengaruhi."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    editingSlot = null
                    showEditor = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tambah slot")
            }
        }

        items(state.slots, key = { it.id }) { slot ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slot.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${slot.division} • ${slot.url}")
                            Text(
                                "Dibuka ${slot.openCount} kali" +
                                    if (slot.lastOpenedAt > 0) " • terakhir ${formatDate(slot.lastOpenedAt)}" else "",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "Proxy: ${proxyLabel(slot, state.globalProxy)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Checkbox(
                            checked = slot.id in selectedTargets,
                            onCheckedChange = { checked ->
                                selectedTargets = if (checked) {
                                    selectedTargets + slot.id
                                } else {
                                    selectedTargets - slot.id
                                }
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenSlot(slot) }, modifier = Modifier.weight(1f)) {
                            Text("Buka")
                        }
                        OutlinedButton(onClick = {
                            editingSlot = slot
                            showEditor = true
                        }) {
                            Text("Ubah")
                        }
                        OutlinedButton(onClick = {
                            manager.destroySlot(slot.id, deleteProfile = true)
                            onUpdate(
                                state.copy(
                                    slots = state.slots.filterNot { it.id == slot.id },
                                    broadcasts = state.broadcasts.map { broadcast ->
                                        broadcast.copy(
                                            targetSlotIds = broadcast.targetSlotIds.filterNot { it == slot.id }
                                        )
                                    }
                                ),
                                "slot_dihapus",
                                "Slot ${slot.name} dihapus"
                            )
                            selectedTargets = selectedTargets - slot.id
                            onStatus("Slot ${slot.name} dihapus")
                        }) {
                            Text("Hapus")
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            SectionTitle("Broadcast transparan")
            Text(
                "Pesan disimpan sebagai antrean. Kamu menyalinnya, membuka slot tujuan, lalu menempel dan mengirimnya sendiri. Aplikasi tidak menyuntikkan prompt secara diam-diam."
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = broadcastMessage,
                onValueChange = { broadcastMessage = it },
                label = { Text("Isi broadcast") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (broadcastMessage.isBlank() || selectedTargets.isEmpty()) {
                        onStatus("Isi pesan dan pilih minimal satu slot tujuan")
                    } else {
                        val item = BroadcastItem(
                            message = broadcastMessage.trim(),
                            targetSlotIds = selectedTargets.toList()
                        )
                        onUpdate(
                            state.copy(broadcasts = listOf(item) + state.broadcasts),
                            "broadcast_dibuat",
                            "Broadcast untuk ${selectedTargets.size} slot dibuat"
                        )
                        broadcastMessage = ""
                        onStatus("Broadcast masuk antrean")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan ke antrean broadcast")
            }
        }

        items(state.broadcasts, key = { it.id }) { broadcast ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(broadcast.message)
                    Text(
                        "Status: ${broadcast.status.name} • ${formatDate(broadcast.createdAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Tujuan: " + broadcast.targetSlotIds.mapNotNull { id ->
                            state.slots.firstOrNull { it.id == id }?.name
                        }.joinToString(", ").ifBlank { "tidak ada slot tersisa" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(broadcast.message))
                            onUpdate(
                                state.copy(
                                    broadcasts = state.broadcasts.map {
                                        if (it.id == broadcast.id) it.copy(status = BroadcastStatus.COPIED) else it
                                    }
                                ),
                                "broadcast_disalin",
                                "Isi broadcast disalin"
                            )
                            onStatus("Pesan broadcast disalin")
                        }) {
                            Text("Salin pesan")
                        }
                        OutlinedButton(onClick = {
                            onUpdate(
                                state.copy(broadcasts = state.broadcasts.filterNot { it.id == broadcast.id }),
                                "broadcast_dihapus",
                                "Antrean broadcast dihapus"
                            )
                        }) {
                            Text("Hapus")
                        }
                    }
                    broadcast.targetSlotIds.forEach { targetId ->
                        val target = state.slots.firstOrNull { it.id == targetId }
                        if (target != null) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(broadcast.message))
                                    onUpdate(
                                        state.copy(
                                            broadcasts = state.broadcasts.map {
                                                if (it.id == broadcast.id) {
                                                    it.copy(status = BroadcastStatus.OPENED)
                                                } else {
                                                    it
                                                }
                                            }
                                        ),
                                        "broadcast_slot_dibuka",
                                        "Slot ${target.name} dibuka untuk broadcast"
                                    )
                                    onOpenSlot(target)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Salin lalu buka ${target.name}")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        SlotEditorDialog(
            initial = editingSlot,
            onDismiss = { showEditor = false },
            onSave = { saved ->
                val newSlots = if (state.slots.any { it.id == saved.id }) {
                    state.slots.map { if (it.id == saved.id) saved else it }
                } else {
                    state.slots + saved
                }
                onUpdate(
                    state.copy(slots = newSlots),
                    "slot_disimpan",
                    "Slot ${saved.name} disimpan"
                )
                showEditor = false
                onStatus("Slot ${saved.name} disimpan")
            }
        )
    }
}

@Composable
private fun SlotEditorDialog(
    initial: AccountSlot?,
    onDismiss: () -> Unit,
    onSave: (AccountSlot) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var url by remember(initial?.id) { mutableStateOf(initial?.url ?: "https://muse.ai") }
    var division by remember(initial?.id) { mutableStateOf(initial?.division ?: "Umum") }
    var proxyMode by remember(initial?.id) { mutableStateOf(initial?.proxyMode ?: ProxyMode.GLOBAL) }
    var proxyEnabled by remember(initial?.id) { mutableStateOf(initial?.proxy?.enabled ?: false) }
    var proxyHost by remember(initial?.id) { mutableStateOf(initial?.proxy?.host ?: "") }
    var proxyPort by remember(initial?.id) {
        mutableStateOf((initial?.proxy?.port ?: 8080).toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah slot" else "Ubah slot") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama slot") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = division,
                        onValueChange = { division = it },
                        label = { Text("Divisi") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL awal") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Text("Mode proxy: ${proxyMode.name}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProxyMode.entries.forEach { mode ->
                            OutlinedButton(onClick = { proxyMode = mode }) {
                                Text(if (proxyMode == mode) "• ${mode.name}" else mode.name)
                            }
                        }
                    }
                }
                if (proxyMode == ProxyMode.MANUAL) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = proxyEnabled,
                                onCheckedChange = { proxyEnabled = it }
                            )
                            Text("Aktifkan proxy manual slot ini")
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            label = { Text("Host proxy") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Port proxy") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val base = initial ?: AccountSlot(name = name.trim())
                onSave(
                    base.copy(
                        name = name.trim().ifBlank { "Slot" },
                        url = url.trim().ifBlank { "https://muse.ai" },
                        division = division.trim().ifBlank { "Umum" },
                        proxyMode = proxyMode,
                        proxy = ProxyConfigData(
                            enabled = proxyEnabled,
                            host = proxyHost.trim(),
                            port = proxyPort.toIntOrNull()?.coerceIn(1, 65535) ?: 8080
                        )
                    )
                )
            }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

fun formatDate(timestamp: Long): String {
    if (timestamp <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(timestamp))
}

fun proxyLabel(slot: AccountSlot, globalProxy: ProxyConfigData): String = when (slot.proxyMode) {
    ProxyMode.NONE -> "tanpa proxy"
    ProxyMode.GLOBAL -> if (globalProxy.isValid) {
        "global ${globalProxy.host}:${globalProxy.port}"
    } else {
        "global (nonaktif)"
    }
    ProxyMode.MANUAL -> if (slot.proxy.isValid) {
        "manual ${slot.proxy.host}:${slot.proxy.port}"
    } else {
        "manual (nonaktif/tidak lengkap)"
    }
}

fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
