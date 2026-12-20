package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AccountSlot
import com.example.data.ChatMessage
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft

@Composable
fun ChatSheetDialog(
    slots: List<AccountSlot>,
    activeSlotId: Int,
    messagesBySlot: Map<Int, List<ChatMessage>>,
    streamingTextBySlot: Map<Int, String>,
    isSendingSlotId: Int?,
    isNight: Boolean,
    clockText: String,
    onSelectSlot: (Int) -> Unit,
    onSendMessage: (AccountSlot, String) -> Unit,
    onLinkMuseAi: (slotId: Int, handle: String, optionalUrl: String?) -> Unit,
    onUnlinkMuseAi: (slotId: Int) -> Unit,
    onClearChat: (slotId: Int) -> Unit,
    onOpenSlotWebView: (AccountSlot) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeSlot = slots.firstOrNull { it.id == activeSlotId } ?: slots.firstOrNull() ?: return
    val messages = messagesBySlot[activeSlot.id].orEmpty()
    val streamingText = streamingTextBySlot[activeSlot.id].orEmpty()
    val isSending = isSendingSlotId == activeSlot.id
    val linkedCount = slots.count { it.museAiLinked }

    var draft by remember(activeSlot.id) { mutableStateOf("") }
    var showLinkForm by remember(activeSlot.id) { mutableStateOf(false) }
    var handleInput by remember(activeSlot.id) { mutableStateOf(activeSlot.museAiHandle) }
    var urlInput by remember(activeSlot.id) { mutableStateOf("") }
    var handleError by remember(activeSlot.id) { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamingText.length, activeSlot.id) {
        val total = messages.size + (if (isSending || streamingText.isNotBlank()) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val panelBg = if (isNight) Color(0xF50F172A) else Color(0xFAFFFFFF)
    val cardBg = if (isNight) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val borderCol = if (isNight) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textMain = if (isNight) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val textSub = if (isNight) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = panelBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 18.dp,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .widthIn(max = 780.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.95f)
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Compact Header (fits comfortably on landscape phones)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    Brush.linearGradient(listOf(IndigoPrimary, Color(0xFF7C3AED))),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Obrolan Muse AI",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Obrolan Muse AI",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = textMain,
                            )
                            Text(
                                text = "$linkedCount/10 karakter terhubung • $clockText WIB",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (linkedCount > 0) EmeraldOnline else textSub,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_chat_dialog"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup obrolan",
                            tint = textSub,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Compact single-line horizontal character thread switcher (Akun 1..10)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(slots, key = { it.id }) { slot ->
                        val selected = slot.id == activeSlot.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                selected && isNight -> Color(0xFF312E81)
                                selected -> IndigoSoft
                                else -> cardBg
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = when {
                                    selected -> IndigoPrimary
                                    slot.museAiLinked -> EmeraldOnline.copy(alpha = 0.5f)
                                    else -> borderCol
                                },
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectSlot(slot.id)
                                    showLinkForm = false
                                }
                                .testTag("chat_slot_chip_${slot.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(slot.shirtColorHex)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = slot.id.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = Color.White,
                                    )
                                }
                                Text(
                                    text = slot.name,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    ),
                                    color = textMain,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = if (slot.museAiLinked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                    contentDescription = if (slot.museAiLinked) "Terhubung" else "Belum terhubung",
                                    tint = if (slot.museAiLinked) EmeraldOnline else AmberBadge,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = borderCol, thickness = 0.8.dp)

                // Compact Active character sub-bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBg.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "${activeSlot.name} • ${activeSlot.roleLabel}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textMain,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (activeSlot.museAiLinked) EmeraldOnline.copy(alpha = 0.16f) else AmberBadge.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = if (activeSlot.museAiLinked) "Terhubung" else "Terkunci",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (activeSlot.museAiLinked) EmeraldOnline else AmberBadge,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = "• ${activeSlot.zone.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = textSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeSlot.museAiLinked) {
                            IconButton(
                                onClick = { onClearChat(activeSlot.id) },
                                modifier = Modifier.testTag("clear_chat_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus riwayat obrolan",
                                    tint = textSub,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = { onUnlinkMuseAi(activeSlot.id) },
                                modifier = Modifier.testTag("unlink_muse_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LinkOff,
                                    contentDescription = "Putuskan akun Muse AI",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { onOpenSlotWebView(activeSlot) },
                            modifier = Modifier.testTag("chat_open_webview_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Buka WebView ${activeSlot.name}",
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                HorizontalDivider(color = borderCol, thickness = 0.8.dp)

                // MAIN BODY: ALWAYS visible with generous room even in short landscape mode!
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (!activeSlot.museAiLinked) {
                        LockedMuseAiGate(
                            slot = activeSlot,
                            showForm = showLinkForm,
                            handleInput = handleInput,
                            urlInput = urlInput,
                            handleError = handleError,
                            isNight = isNight,
                            textMain = textMain,
                            textSub = textSub,
                            cardBg = cardBg,
                            borderCol = borderCol,
                            onShowFormChange = { showLinkForm = it },
                            onHandleChange = {
                                handleInput = it
                                handleError = null
                            },
                            onUrlChange = { urlInput = it },
                            onConfirmLink = {
                                val cleaned = handleInput.trim()
                                if (cleaned.length < 3) {
                                    handleError = "Masukkan username atau email akun Muse AI Anda"
                                } else {
                                    onLinkMuseAi(activeSlot.id, cleaned, urlInput.trim().ifBlank { null })
                                    showLinkForm = false
                                }
                            },
                            onQuickUnlock = {
                                onLinkMuseAi(activeSlot.id, activeSlot.museAiHandle.ifBlank { "muse.ai" }, null)
                                showLinkForm = false
                            },
                            onOpenWebView = { onOpenSlotWebView(activeSlot) },
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (messages.isEmpty() && !isSending) {
                                item {
                                    EmptyConnectedState(
                                        slot = activeSlot,
                                        textMain = textMain,
                                        textSub = textSub,
                                        cardBg = cardBg,
                                        borderCol = borderCol,
                                        onQuickPrompt = { prompt -> onSendMessage(activeSlot, prompt) },
                                    )
                                }
                            }
                            items(messages, key = { it.id }) { msg ->
                                ChatBubbleItem(
                                    msg = msg,
                                    slot = activeSlot,
                                    isNight = isNight,
                                    textMain = textMain,
                                    textSub = textSub,
                                    cardBg = cardBg,
                                    borderCol = borderCol,
                                )
                            }
                            if (isSending) {
                                item(key = "streaming_${activeSlot.id}") {
                                    StreamingBubbleItem(
                                        slot = activeSlot,
                                        text = streamingText,
                                        cardBg = cardBg,
                                        borderCol = borderCol,
                                        textMain = textMain,
                                        textSub = textSub,
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = borderCol, thickness = 0.8.dp)

                // COMPACT COMPOSER — crisp rounded pill that never clips text on landscape phones
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(
                                1.dp,
                                if (activeSlot.museAiLinked) borderCol else borderCol.copy(alpha = 0.6f),
                                RoundedCornerShape(16.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val isEmpty = !activeSlot.museAiLinked || draft.isEmpty()
                        if (isEmpty) {
                            Text(
                                text = if (activeSlot.museAiLinked) {
                                    "Kirim pesan ke ${activeSlot.name}..."
                                } else {
                                    "Aktifkan koneksi Muse AI di atas untuk mulai chat..."
                                },
                                fontSize = 12.sp,
                                color = textSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = if (activeSlot.museAiLinked) draft else "",
                            onValueChange = { if (activeSlot.museAiLinked) draft = it },
                            enabled = activeSlot.museAiLinked && !isSending,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.5.sp,
                                color = textMain,
                            ),
                            cursorBrush = SolidColor(IndigoPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val text = draft.trim()
                                    if (activeSlot.museAiLinked && !isSending && text.isNotEmpty()) {
                                        onSendMessage(activeSlot, text)
                                        draft = ""
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_message_input"),
                        )
                    }
                    Button(
                        onClick = {
                            val text = draft.trim()
                            if (activeSlot.museAiLinked && !isSending && text.isNotEmpty()) {
                                onSendMessage(activeSlot, text)
                                draft = ""
                            }
                        },
                        enabled = activeSlot.museAiLinked && !isSending && draft.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoPrimary,
                            disabledContainerColor = borderCol,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (activeSlot.museAiLinked) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Lock,
                                contentDescription = "Kirim pesan",
                                tint = if (activeSlot.museAiLinked && draft.isNotBlank()) Color.White else textSub,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedMuseAiGate(
    slot: AccountSlot,
    showForm: Boolean,
    handleInput: String,
    urlInput: String,
    handleError: String?,
    isNight: Boolean,
    textMain: Color,
    textSub: Color,
    cardBg: Color,
    borderCol: Color,
    onShowFormChange: (Boolean) -> Unit,
    onHandleChange: (String) -> Unit,
    onUrlChange: (String) -> Unit,
    onConfirmLink: () -> Unit,
    onQuickUnlock: () -> Unit,
    onOpenWebView: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.widthIn(max = 580.dp).fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(AmberBadge.copy(alpha = 0.16f))
                            .border(1.5.dp, AmberBadge.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Obrolan terkunci",
                            tint = AmberBadge,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${slot.name} Belum Terhubung ke Muse AI",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textMain,
                        )
                        Text(
                            text = "Jika sudah login di https://muse.ai/, klik \"Sudah Login? Aktifkan\" untuk langsung membuka obrolan.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = textSub,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!showForm) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onQuickUnlock,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("quick_unlock_muse_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Sudah Login? Aktifkan", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                        Button(
                            onClick = onOpenWebView,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("open_muse_login_webview_button"),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Buka https://muse.ai/", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onShowFormChange(true) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderCol),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("connect_muse_ai_button"),
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(14.dp), tint = textMain)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Manual", color = textMain, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = onHandleChange,
                        label = { Text("Email / Username Muse AI") },
                        placeholder = { Text("contoh: @najib atau email@domain.com") },
                        singleLine = true,
                        isError = handleError != null,
                        supportingText = handleError?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth().testTag("muse_handle_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlChange,
                        label = { Text("URL Muse AI WebView (Opsional)") },
                        placeholder = { Text("Kosongkan jika tetap pakai URL slot saat ini") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = { onShowFormChange(false) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Batal", color = if (isNight) Color(0xFFCBD5E1) else textSub)
                        }
                        Button(
                            onClick = onConfirmLink,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOnline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.4f).testTag("confirm_link_muse_button"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Simpan & Hubungkan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyConnectedState(
    slot: AccountSlot,
    textMain: Color,
    textSub: Color,
    cardBg: Color,
    borderCol: Color,
    onQuickPrompt: (String) -> Unit,
) {
    val prompts = listOf(
        "Halo ${slot.name}, lagi ngapain di ${slot.zone.label}?",
        "Ceritain berita viral terbaru hari ini dong!",
        "Kasih ide produktif singkat buat aku sekarang",
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = IndigoPrimary,
            modifier = Modifier.size(30.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${slot.name} siap mengobrol!",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = textMain,
        )
        Text(
            text = "Terhubung ke akun Muse AI (${slot.museAiHandle})",
            style = MaterialTheme.typography.bodySmall,
            color = textSub,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            prompts.forEach { p ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onQuickPrompt(p) },
                ) {
                    Text(
                        text = p,
                        style = MaterialTheme.typography.labelSmall,
                        color = textMain,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    msg: ChatMessage,
    slot: AccountSlot,
    isNight: Boolean,
    textMain: Color,
    textSub: Color,
    cardBg: Color,
    borderCol: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isFromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!msg.isFromUser) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(slot.shirtColorHex)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = slot.id.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isFromUser) 16.dp else 4.dp,
                bottomEnd = if (msg.isFromUser) 4.dp else 16.dp,
            ),
            color = when {
                msg.isError -> if (isNight) Color(0xFF450A0A) else Color(0xFFFEF2F2)
                msg.isFromUser -> IndigoPrimary
                else -> cardBg
            },
            border = if (msg.isFromUser) null else BorderStroke(
                1.dp,
                if (msg.isError) Color(0xFFEF4444).copy(alpha = 0.6f) else borderCol,
            ),
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = when {
                        msg.isError -> if (isNight) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                        msg.isFromUser -> Color.White
                        else -> textMain
                    },
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${msg.timestampText} WIB",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (msg.isFromUser) Color.White.copy(alpha = 0.72f) else textSub,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun StreamingBubbleItem(
    slot: AccountSlot,
    text: String,
    cardBg: Color,
    borderCol: Color,
    textMain: Color,
    textSub: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(slot.shirtColorHex)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = slot.id.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.45f)),
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (text.isBlank()) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = IndigoPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${slot.name} sedang mengetik...",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSub,
                    )
                } else {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = textMain,
                    )
                }
            }
        }
    }
}
