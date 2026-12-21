package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AccountSlot
import com.example.data.DEFAULT_URL_PRESETS
import com.example.data.OUTFIT_PALETTE
import com.example.data.OfficeZone
import com.example.data.SlotPrefsRepository
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft

@Composable
fun ManageAccountsDialog(
    slots: List<AccountSlot>,
    isSlotSleeping: (Int) -> Boolean,
    onToggleSleep: (AccountSlot) -> Unit,
    onOpenSlot: (AccountSlot) -> Unit,
    onEditSlot: (AccountSlot) -> Unit,
    onChatSlot: (AccountSlot) -> Unit,
    onToggleFavorite: (AccountSlot) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 720.dp)
                .fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Kelola 10 Slot Akun Terisolasi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Setiap akun berjalan di proses & direktori WebView terpisah (:acc1–:acc10)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onResetDefaults,
                            modifier = Modifier.testTag("reset_slots_button"),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_manage_dialog")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 200.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 260.dp),
                ) {
                    items(slots, key = { it.id }) { slot ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(Color(slot.shirtColorHex)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = slot.id.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slot.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val slotSleeping = isSlotSleeping(slot.id)
                                            Text(
                                                text = if (slotSleeping) {
                                                    "${slot.zone.label} • tidur"
                                                } else {
                                                    "${slot.zone.label} • L${slot.zone.floor}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (slotSleeping) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    val isSleeping = isSlotSleeping(slot.id)
                                    IconButton(onClick = { onToggleSleep(slot) }) {
                                        Icon(
                                            imageVector = if (isSleeping) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                            contentDescription = if (isSleeping) "Bangunkan ${slot.name}" else "Tidurkan ${slot.name}",
                                            tint = if (isSleeping) AmberBadge else IndigoPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(onClick = { onToggleFavorite(slot) }) {
                                        Icon(
                                            imageVector = if (slot.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = "Favoritkan ${slot.name}",
                                            tint = if (slot.isFavorite) AmberBadge else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = slot.url.removePrefix("https://").removePrefix("http://"),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = IndigoPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = { onEditSlot(slot) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Nama", fontSize = 11.sp)
                                    }
                                    IconButton(
                                        onClick = { onChatSlot(slot) },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (slot.museAiLinked) EmeraldOnline.copy(alpha = 0.16f) else IndigoSoft),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Forum,
                                            contentDescription = "Obrolan ${slot.name}",
                                            tint = if (slot.museAiLinked) EmeraldOnline else IndigoPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Button(
                                        onClick = { onOpenSlot(slot) },
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Buka", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SlotEditorDialog(
    slot: AccountSlot,
    onSave: (AccountSlot) -> Unit,
    onOpenNow: (AccountSlot) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(slot.id) { mutableStateOf(slot.name) }
    var url by remember(slot.id) { mutableStateOf(slot.url) }
    var role by remember(slot.id) { mutableStateOf(slot.roleLabel) }
    var zone by remember(slot.id) { mutableStateOf(slot.zone) }
    var favorite by remember(slot.id) { mutableStateOf(slot.isFavorite) }
    var shirtHex by remember(slot.id) { mutableLongStateOf(slot.shirtColorHex) }
    var urlError by remember(slot.id) { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Atur Slot Akun #${slot.id}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup editor")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Panggilan") },
                        placeholder = { Text(SlotPrefsRepository.defaultNameFor(slot.id)) },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("edit_slot_name"),
                    )
                    OutlinedTextField(
                        value = role,
                        onValueChange = { role = it },
                        label = { Text("Label Peran") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                val previewName = name.trim().ifBlank { SlotPrefsRepository.defaultNameFor(slot.id) }
                    .let { raw ->
                        val parts = raw.split(Regex("\\s+")).filter { it.isNotBlank() }
                        if (parts.firstOrNull()?.equals("akun", ignoreCase = true) == true && parts.size >= 2) {
                            parts[1]
                        } else {
                            parts.firstOrNull() ?: raw
                        }
                    }
                Text(
                    text = "Contoh panggilan saat ngobrol: \"$previewName, udah baca berita hari ini?\"",
                    style = MaterialTheme.typography.labelSmall,
                    color = IndigoPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    listOf("Raka", "Nadia", "Bima", "Salsa", "Dika", "Clara", "Fajar", "Tania", "Gilang", "Alya").forEach { presetName ->
                        FilterChip(
                            selected = name.equals(presetName, ignoreCase = true),
                            onClick = { name = presetName },
                            label = { Text(presetName, fontSize = 10.5.sp) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        urlError = null
                    },
                    label = { Text("URL Situs WebView") },
                    isError = urlError != null,
                    supportingText = urlError?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_slot_url"),
                )

                Text(
                    text = "Preset cepat",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DEFAULT_URL_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = url.contains(preset.shortHost, ignoreCase = true),
                            onClick = {
                                url = preset.url
                                urlError = null
                            },
                            label = { Text(preset.label, fontSize = 11.sp) },
                        )
                    }
                }

                Text(
                    text = "Ruangan di Gedung 3D",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OfficeZone.roomZones.forEach { z ->
                        FilterChip(
                            selected = zone == z,
                            onClick = { zone = z },
                            label = { Text("${z.label} (L${z.floor})", fontSize = 11.sp) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OUTFIT_PALETTE.take(7).forEach { hex ->
                            val selected = shirtHex == hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White,
                                        shape = CircleShape,
                                    )
                                    .clickable { shirtHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Favorit", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(checked = favorite, onCheckedChange = { favorite = it })
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val safe = SlotPrefsRepository.sanitizeUrl(url)
                            if (safe == null) {
                                urlError = "Masukkan URL http/https yang valid"
                            } else {
                                onOpenNow(
                                    slot.copy(
                                        name = name.trim().ifBlank { SlotPrefsRepository.defaultNameFor(slot.id) },
                                        url = safe,
                                        roleLabel = role.trim().ifBlank { "Tim" },
                                        zone = zone,
                                        isFavorite = favorite,
                                        shirtColorHex = shirtHex,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Simpan & Buka")
                    }
                    Button(
                        onClick = {
                            val safe = SlotPrefsRepository.sanitizeUrl(url)
                            if (safe == null) {
                                urlError = "Masukkan URL http/https yang valid"
                            } else {
                                onSave(
                                    slot.copy(
                                        name = name.trim().ifBlank { SlotPrefsRepository.defaultNameFor(slot.id) },
                                        url = safe,
                                        roleLabel = role.trim().ifBlank { "Tim" },
                                        zone = zone,
                                        isFavorite = favorite,
                                        shirtColorHex = shirtHex,
                                    ),
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        modifier = Modifier.weight(1f).testTag("save_slot_button"),
                    ) {
                        Text("Simpan")
                    }
                }
            }
        }
    }
}

@Composable
fun AboutMusengDialog(
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(IndigoSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = IndigoPrimary,
                        )
                    }
                    Column {
                        Text("Kantor Museng", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Versi 24.0 • Arsitektur 3D Isometrik",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Mengelola 10 akun WebView terpisah dengan proses mandiri (:acc1 sampai :acc10) sehingga cookie dan sesi login tidak pernah tercampur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "• Ketuk karakter: Buka obrolan & hubungkan akun Muse AI slot tersebut",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• Tekan lama karakter: Edit nama, URL WebView, warna & ruangan",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• Cubit / geser layar: Zoom & jelajahi seluruh gedung",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• Sumber berita live: RSS publik ANTARA & CNN Indonesia",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldOnline,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Mengerti")
                }
            }
        }
    }
}
