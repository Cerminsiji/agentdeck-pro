package com.skoni.agentdeckpro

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun TalkScreen(
    state: AppState,
    onUpdate: (AppState, String?, String) -> Unit,
    onStatus: (String) -> Unit
) {
    var selectedRoomId by remember {
        mutableStateOf(state.rooms.firstOrNull()?.id ?: "")
    }
    val selectedRoom = state.rooms.firstOrNull { it.id == selectedRoomId } ?: state.rooms.firstOrNull()
    var roomName by remember { mutableStateOf("") }
    var roomDivision by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("Koordinator") }
    var messageBody by remember { mutableStateOf("") }
    var pollQuestion by remember { mutableStateOf("") }
    var pollOptions by remember { mutableStateOf("") }
    var approvalTitle by remember { mutableStateOf("") }
    var approvalDetail by remember { mutableStateOf("") }
    var approvalRequester by remember { mutableStateOf("Koordinator") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle("Muse Talk tim lokal")
            Text("Ruangan divisi, mention, polling, dan approval disimpan lokal di perangkat.")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = roomName,
                onValueChange = { roomName = it },
                label = { Text("Nama ruangan baru") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = roomDivision,
                onValueChange = { roomDivision = it },
                label = { Text("Divisi ruangan") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (roomName.isBlank()) {
                        onStatus("Nama ruangan belum diisi")
                    } else {
                        val room = TeamRoom(
                            name = roomName.trim(),
                            division = roomDivision.trim().ifBlank { "Umum" }
                        )
                        onUpdate(
                            state.copy(rooms = state.rooms + room),
                            "ruangan_dibuat",
                            "Ruangan ${room.name} dibuat"
                        )
                        selectedRoomId = room.id
                        roomName = ""
                        roomDivision = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Buat ruangan divisi")
            }
        }

        items(state.rooms, key = { it.id }) { room ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.name, fontWeight = FontWeight.Bold)
                        Text("Divisi: ${room.division}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (selectedRoom?.id == room.id) {
                        Text("Aktif", fontWeight = FontWeight.Bold)
                    } else {
                        OutlinedButton(onClick = { selectedRoomId = room.id }) {
                            Text("Pilih")
                        }
                    }
                    if (state.rooms.size > 1) {
                        TextButton(onClick = {
                            val remaining = state.rooms.filterNot { it.id == room.id }
                            onUpdate(
                                state.copy(
                                    rooms = remaining,
                                    messages = state.messages.filterNot { it.roomId == room.id },
                                    polls = state.polls.filterNot { it.roomId == room.id }
                                ),
                                "ruangan_dihapus",
                                "Ruangan ${room.name} dihapus"
                            )
                            selectedRoomId = remaining.firstOrNull()?.id ?: ""
                        }) {
                            Text("Hapus")
                        }
                    }
                }
            }
        }

        if (selectedRoom != null) {
            item {
                Spacer(Modifier.height(6.dp))
                SectionTitle("Pesan di ${selectedRoom.name}")
                Text(
                    "Mention memakai format @NamaSlot tanpa spasi. Contoh: " +
                        state.slots.joinToString(", ") { "@" + it.name.replace(" ", "") }
                            .ifBlank { "@Koordinator" },
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Pengirim") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = messageBody,
                    onValueChange = { messageBody = it },
                    label = { Text("Pesan tim") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (messageBody.isBlank()) {
                            onStatus("Pesan masih kosong")
                        } else {
                            val knownNames = state.slots.map { it.name } + listOf("Koordinator")
                            val message = TeamMessage(
                                roomId = selectedRoom.id,
                                author = author.trim().ifBlank { "Koordinator" },
                                body = messageBody.trim(),
                                mentions = extractMentions(messageBody, knownNames)
                            )
                            onUpdate(
                                state.copy(messages = state.messages + message),
                                "pesan_tim",
                                "Pesan dikirim ke ${selectedRoom.name}"
                            )
                            messageBody = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kirim ke ruangan")
                }
            }

            items(
                state.messages.filter { it.roomId == selectedRoom.id },
                key = { it.id }
            ) { message ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(message.author, fontWeight = FontWeight.Bold)
                        Text(message.body)
                        if (message.mentions.isNotEmpty()) {
                            Text(
                                "Mention: " + message.mentions.joinToString(", ") { "@$it" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(formatDate(message.createdAt), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                SectionTitle("Polling ruangan")
                OutlinedTextField(
                    value = pollQuestion,
                    onValueChange = { pollQuestion = it },
                    label = { Text("Pertanyaan polling") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pollOptions,
                    onValueChange = { pollOptions = it },
                    label = { Text("Pilihan, pisahkan dengan koma") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val options = pollOptions.split(',')
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinct()
                        if (pollQuestion.isBlank() || options.size < 2) {
                            onStatus("Polling butuh pertanyaan dan minimal dua pilihan")
                        } else {
                            val poll = Poll(
                                roomId = selectedRoom.id,
                                question = pollQuestion.trim(),
                                options = options,
                                votes = options.associateWith { 0 }
                            )
                            onUpdate(
                                state.copy(polls = listOf(poll) + state.polls),
                                "polling_dibuat",
                                "Polling dibuat di ${selectedRoom.name}"
                            )
                            pollQuestion = ""
                            pollOptions = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Buat polling")
                }
            }

            items(
                state.polls.filter { it.roomId == selectedRoom.id },
                key = { it.id }
            ) { poll ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(poll.question, fontWeight = FontWeight.Bold)
                        poll.options.forEach { option ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "$option — ${poll.votes[option] ?: 0} suara",
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(onClick = {
                                    if (poll.votedOption == option) return@OutlinedButton
                                    val newVotes = poll.votes.toMutableMap()
                                    poll.votedOption?.let { old ->
                                        newVotes[old] = ((newVotes[old] ?: 1) - 1).coerceAtLeast(0)
                                    }
                                    newVotes[option] = (newVotes[option] ?: 0) + 1
                                    onUpdate(
                                        state.copy(
                                            polls = state.polls.map {
                                                if (it.id == poll.id) {
                                                    it.copy(votes = newVotes, votedOption = option)
                                                } else {
                                                    it
                                                }
                                            }
                                        ),
                                        "polling_dipilih",
                                        "Suara polling diberikan untuk $option"
                                    )
                                }) {
                                    Text(if (poll.votedOption == option) "Dipilih" else "Pilih")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            SectionTitle("Approval izin")
            OutlinedTextField(
                value = approvalTitle,
                onValueChange = { approvalTitle = it },
                label = { Text("Judul permintaan izin") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = approvalDetail,
                onValueChange = { approvalDetail = it },
                label = { Text("Detail tindakan yang diminta") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = approvalRequester,
                onValueChange = { approvalRequester = it },
                label = { Text("Peminta") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (approvalTitle.isBlank()) {
                        onStatus("Judul approval belum diisi")
                    } else {
                        val approval = ApprovalRequest(
                            title = approvalTitle.trim(),
                            detail = approvalDetail.trim(),
                            requester = approvalRequester.trim().ifBlank { "Koordinator" }
                        )
                        onUpdate(
                            state.copy(approvals = listOf(approval) + state.approvals),
                            "approval_dibuat",
                            "Approval ${approval.title} dibuat"
                        )
                        approvalTitle = ""
                        approvalDetail = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Minta approval")
            }
        }

        items(state.approvals, key = { it.id }) { approval ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(approval.title, fontWeight = FontWeight.Bold)
                    if (approval.detail.isNotBlank()) Text(approval.detail)
                    Text(
                        "Peminta: ${approval.requester} • Status: ${approval.status.name}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (approval.status == ApprovalStatus.PENDING) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onUpdate(
                                    state.copy(
                                        approvals = state.approvals.map {
                                            if (it.id == approval.id) {
                                                it.copy(
                                                    status = ApprovalStatus.APPROVED,
                                                    decidedAt = nowMs()
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                    ),
                                    "approval_disetujui",
                                    "Approval ${approval.title} disetujui"
                                )
                            }) {
                                Text("Setujui")
                            }
                            OutlinedButton(onClick = {
                                onUpdate(
                                    state.copy(
                                        approvals = state.approvals.map {
                                            if (it.id == approval.id) {
                                                it.copy(
                                                    status = ApprovalStatus.REJECTED,
                                                    decidedAt = nowMs()
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                    ),
                                    "approval_ditolak",
                                    "Approval ${approval.title} ditolak"
                                )
                            }) {
                                Text("Tolak")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContentScreen(
    state: AppState,
    onUpdate: (AppState, String?, String) -> Unit,
    onStatus: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Semua") }
    val statuses = listOf("Draft", "Siap", "Terposting")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle("Stok konten")
            Text("Simpan ide, caption, script, dan materi siap pakai secara lokal.")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul konten") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Isi konten") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Tag, pisahkan dengan koma") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (title.isBlank() || body.isBlank()) {
                        onStatus("Judul dan isi konten wajib diisi")
                    } else {
                        val item = ContentItem(
                            title = title.trim(),
                            body = body.trim(),
                            tags = tags.trim()
                        )
                        onUpdate(
                            state.copy(contents = listOf(item) + state.contents),
                            "konten_dibuat",
                            "Konten ${item.title} disimpan"
                        )
                        title = ""
                        body = ""
                        tags = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan ke stok konten")
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("Semua") + statuses).forEach { status ->
                    OutlinedButton(onClick = { filter = status }) {
                        Text(if (filter == status) "• $status" else status)
                    }
                }
            }
        }

        items(
            state.contents.filter { filter == "Semua" || it.status == filter },
            key = { it.id }
        ) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(item.title, fontWeight = FontWeight.Bold)
                    Text(item.body)
                    if (item.tags.isNotBlank()) {
                        Text("Tag: ${item.tags}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Status: ${item.status} • ${formatDate(item.createdAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(item.body))
                            onStatus("Isi konten disalin")
                        }) {
                            Text("Salin")
                        }
                        OutlinedButton(onClick = {
                            val next = when (item.status) {
                                "Draft" -> "Siap"
                                "Siap" -> "Terposting"
                                else -> "Draft"
                            }
                            onUpdate(
                                state.copy(
                                    contents = state.contents.map {
                                        if (it.id == item.id) it.copy(status = next) else it
                                    }
                                ),
                                "konten_status",
                                "Status ${item.title} menjadi $next"
                            )
                        }) {
                            Text("Ubah status")
                        }
                        OutlinedButton(onClick = {
                            onUpdate(
                                state.copy(contents = state.contents.filterNot { it.id == item.id }),
                                "konten_dihapus",
                                "Konten ${item.title} dihapus"
                            )
                        }) {
                            Text("Hapus")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SkillsScreen(
    state: AppState,
    onUpdate: (AppState, String?, String) -> Unit,
    onStatus: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1.0.0") }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle("Daftar skill")
            Text("Skill adalah paket instruksi lokal yang dapat diekspor dan diimpor sebagai JSON.")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama skill") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Deskripsi") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Instruksi skill") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 5
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = version,
                onValueChange = { version = it },
                label = { Text("Versi") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (name.isBlank() || instructions.isBlank()) {
                        onStatus("Nama dan instruksi skill wajib diisi")
                    } else {
                        val skill = SkillItem(
                            name = name.trim(),
                            description = description.trim(),
                            instructions = instructions.trim(),
                            version = version.trim().ifBlank { "1.0.0" }
                        )
                        onUpdate(
                            state.copy(skills = listOf(skill) + state.skills),
                            "skill_dibuat",
                            "Skill ${skill.name} dibuat"
                        )
                        name = ""
                        description = ""
                        instructions = ""
                        version = "1.0.0"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan skill")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val json = JSONArray(state.skills.map { it.toJson() }).toString(2)
                        clipboard.setText(AnnotatedString(json))
                        onStatus("Semua skill diekspor ke clipboard sebagai JSON")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Ekspor semua")
                }
                OutlinedButton(
                    onClick = { showImport = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Impor JSON")
                }
            }
        }

        items(state.skills, key = { it.id }) { skill ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${skill.name} • v${skill.version}", fontWeight = FontWeight.Bold)
                    if (skill.description.isNotBlank()) Text(skill.description)
                    Text(skill.instructions)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboard.setText(
                                AnnotatedString(JSONArray(listOf(skill.toJson())).toString(2))
                            )
                            onStatus("Skill ${skill.name} diekspor ke clipboard")
                        }) {
                            Text("Ekspor")
                        }
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(skill.instructions))
                            onStatus("Instruksi skill disalin")
                        }) {
                            Text("Salin instruksi")
                        }
                        OutlinedButton(onClick = {
                            onUpdate(
                                state.copy(skills = state.skills.filterNot { it.id == skill.id }),
                                "skill_dihapus",
                                "Skill ${skill.name} dihapus"
                            )
                        }) {
                            Text("Hapus")
                        }
                    }
                }
            }
        }
    }

    if (showImport) {
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Impor skill JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Tempel JSON skill") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 8
                )
            },
            confirmButton = {
                Button(onClick = {
                    val imported = runCatching { parseSkillImport(importText) }
                    imported.onSuccess { skills ->
                        if (skills.isEmpty()) {
                            onStatus("Tidak ada skill valid di JSON")
                        } else {
                            val existingIds = state.skills.map { it.id }.toSet()
                            val normalized = skills.map { skill ->
                                if (skill.id in existingIds) skill.copy(id = newId("skill")) else skill
                            }
                            onUpdate(
                                state.copy(skills = normalized + state.skills),
                                "skill_diimpor",
                                "${normalized.size} skill diimpor"
                            )
                            importText = ""
                            showImport = false
                            onStatus("${normalized.size} skill berhasil diimpor")
                        }
                    }.onFailure { error ->
                        onStatus("JSON skill tidak valid: ${error.message}")
                    }
                }) {
                    Text("Impor")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImport = false }) { Text("Batal") }
            }
        )
    }
}

private fun parseSkillImport(raw: String): List<SkillItem> {
    val trimmed = raw.trim()
    require(trimmed.isNotBlank()) { "JSON kosong" }
    return if (trimmed.startsWith("[")) {
        JSONArray(trimmed).toObjectList { SkillItem.fromJson(it) }
    } else {
        val obj = JSONObject(trimmed)
        val nested = obj.optJSONArray("skills")
        if (nested != null) {
            nested.toObjectList { SkillItem.fromJson(it) }
        } else {
            listOf(SkillItem.fromJson(obj))
        }
    }.filter { it.name.isNotBlank() && it.instructions.isNotBlank() }
}

@Composable
fun SystemScreen(
    state: AppState,
    manager: WebSlotManager,
    onUpdate: (AppState, String?, String) -> Unit,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    var globalProxyEnabled by remember(state.globalProxy) {
        mutableStateOf(state.globalProxy.enabled)
    }
    var globalProxyHost by remember(state.globalProxy) {
        mutableStateOf(state.globalProxy.host)
    }
    var globalProxyPort by remember(state.globalProxy) {
        mutableStateOf(state.globalProxy.port.toString())
    }
    var updateRepo by remember(state.updateRepo) { mutableStateOf(state.updateRepo) }
    var networkInfo by remember { mutableStateOf("Belum diperiksa") }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingNetwork by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle("Statistik aktivitas tim")
            Text("Statistik dihitung dari data lokal aplikasi, bukan dari server Muse.")
            Spacer(Modifier.height(10.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Slot akun: ${state.slots.size}")
                    Text("Total slot dibuka: ${state.slots.sumOf { it.openCount }}")
                    Text("Ruangan divisi: ${state.rooms.size}")
                    Text("Pesan tim: ${state.messages.size}")
                    Text("Mention tercatat: ${state.messages.sumOf { it.mentions.size }}")
                    Text("Polling: ${state.polls.size}")
                    Text(
                        "Approval menunggu: " +
                            state.approvals.count { it.status == ApprovalStatus.PENDING }
                    )
                    Text("Stok konten: ${state.contents.size}")
                    Text("Skill: ${state.skills.size}")
                    Text("Broadcast: ${state.broadcasts.size}")
                    Text("Peristiwa aktivitas: ${state.events.size}")
                }
            }
        }

        item {
            SectionTitle("Proxy manual")
            Text(
                if (manager.isProxyOverrideSupported) {
                    "ProxyController didukung. Karena API ini berlaku global untuk proses WebView, proxy yang aktif adalah proxy slot terakhir yang dibuka, bukan proxy berbeda yang berjalan bersamaan di semua slot."
                } else {
                    "ProxyController tidak didukung WebView perangkat ini. Konfigurasi tetap dapat disimpan, tetapi tidak diterapkan ke WebView."
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = globalProxyEnabled,
                    onCheckedChange = { globalProxyEnabled = it }
                )
                Text("Aktifkan proxy global")
            }
            OutlinedTextField(
                value = globalProxyHost,
                onValueChange = { globalProxyHost = it },
                label = { Text("Host proxy global") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = globalProxyPort,
                onValueChange = { value -> globalProxyPort = value.filter { it.isDigit() } },
                label = { Text("Port proxy global") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val proxy = ProxyConfigData(
                        enabled = globalProxyEnabled,
                        host = globalProxyHost.trim(),
                        port = globalProxyPort.toIntOrNull()?.coerceIn(1, 65535) ?: 8080
                    )
                    val newState = state.copy(globalProxy = proxy)
                    onUpdate(newState, "proxy_global", "Proxy global diperbarui")
                    val probeSlot = AccountSlot(
                        name = "Global",
                        proxyMode = ProxyMode.GLOBAL
                    )
                    manager.applyProxy(probeSlot, proxy) { message -> onStatus(message) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simpan dan terapkan proxy global")
            }
            Text(
                "Proxy per slot diatur dari tombol Ubah pada masing-masing slot.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        item {
            SectionTitle("VPN dan IP publik")
            Text(networkInfo)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    checkingNetwork = true
                    val vpn = NetworkUtils.isVpnActive(context)
                    NetworkUtils.fetchPublicIp { result ->
                        checkingNetwork = false
                        networkInfo = result.fold(
                            onSuccess = { ip ->
                                "VPN aktif: ${if (vpn) "ya" else "tidak"}\nIP publik: $ip"
                            },
                            onFailure = { error ->
                                "VPN aktif: ${if (vpn) "ya" else "tidak"}\n" +
                                    "IP publik gagal diperiksa: ${error.message}"
                            }
                        )
                    }
                },
                enabled = !checkingNetwork,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (checkingNetwork) "Memeriksa..." else "Cek VPN dan IP")
            }
        }

        item {
            SectionTitle("Update aplikasi")
            Text("Versi terpasang: ${BuildConfig.VERSION_NAME}")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = updateRepo,
                onValueChange = { updateRepo = it },
                label = { Text("Repo GitHub Releases, format owner/repo") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val repo = updateRepo.trim()
                    onUpdate(
                        state.copy(updateRepo = repo),
                        "repo_update",
                        "Repo update diatur ke $repo"
                    )
                    checkingUpdate = true
                    NetworkUtils.checkGithubUpdate(repo, BuildConfig.VERSION_NAME) { result ->
                        checkingUpdate = false
                        result.onSuccess { info ->
                            updateInfo = info
                            onStatus(
                                if (info.isNewer) {
                                    "Update tersedia: ${info.tagName}"
                                } else {
                                    "Belum ada versi lebih baru dari ${BuildConfig.VERSION_NAME}"
                                }
                            )
                        }.onFailure { error ->
                            updateInfo = null
                            onStatus("Gagal cek update: ${error.message}")
                        }
                    }
                },
                enabled = !checkingUpdate,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (checkingUpdate) "Memeriksa update..." else "Simpan repo dan cek update")
            }
            updateInfo?.let { info ->
                Spacer(Modifier.height(8.dp))
                Text("Release terbaru: ${info.name} (${info.tagName})")
                Text(
                    if (info.isNewer) "Versi ini lebih baru." else "Versi ini tidak lebih baru.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (info.htmlUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, info.htmlUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buka halaman release")
                    }
                }
            }
        }

        item {
            SectionTitle("Aktivitas terbaru")
            if (state.events.isEmpty()) {
                Text("Belum ada aktivitas tercatat.")
            }
        }
        items(state.events.take(50), key = { it.id }) { event ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(event.detail)
                    Text(
                        "${event.type} • ${formatDate(event.createdAt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
