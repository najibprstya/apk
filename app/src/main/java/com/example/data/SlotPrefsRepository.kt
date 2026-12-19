package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object SlotPrefsRepository {
    private const val PREF_NAME = "museng_slots_v2"
    const val TOTAL_SLOTS = 10

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private fun defaultSlot(id: Int): AccountSlot = when (id) {
        1 -> AccountSlot(1, "Akun 1", "https://web.whatsapp.com", OfficeZone.COMMAND, true, 0xFF2563EB, 0xFF1E293B, 0xFFF1C27D, "Lead")
        2 -> AccountSlot(2, "Akun 2", "https://web.telegram.org", OfficeZone.COMMAND, true, 0xFF4F46E5, 0xFF3E2723, 0xFFE0AC69, "Ops")
        3 -> AccountSlot(3, "Akun 3", "https://discord.com/app", OfficeZone.KERJA, false, 0xFF14B8A6, 0xFF111827, 0xFFF1C27D, "Dev")
        4 -> AccountSlot(4, "Akun 4", "https://mail.google.com", OfficeZone.KERJA, false, 0xFF0EA5E9, 0xFF4A2511, 0xFFC68642, "Admin")
        5 -> AccountSlot(5, "Akun 5", "https://www.instagram.com", OfficeZone.LOBBY, true, 0xFFEC4899, 0xFF2B1B17, 0xFFF1C27D, "Sosmed")
        6 -> AccountSlot(6, "Akun 6", "https://www.tiktok.com", OfficeZone.KAFE, false, 0xFFD97706, 0xFF1F2937, 0xFFE0AC69, "Konten")
        7 -> AccountSlot(7, "Akun 7", "https://x.com", OfficeZone.SERVER, false, 0xFF334155, 0xFF0F172A, 0xFFD29B6C, "Infra")
        8 -> AccountSlot(8, "Akun 8", "https://m.youtube.com", OfficeZone.MUSIK, false, 0xFFEA580C, 0xFF292524, 0xFFF1C27D, "Audio")
        9 -> AccountSlot(9, "Akun 9", "https://discord.com/app", OfficeZone.GAME, false, 0xFF8B5CF6, 0xFF1E1B4B, 0xFFE0AC69, "Stream")
        else -> AccountSlot(10, "Akun 10", "https://www.google.com", OfficeZone.KOLAM, false, 0xFF06B6D4, 0xFF374151, 0xFFC68642, "Santai")
    }

    fun loadAll(context: Context): List<AccountSlot> {
        val sp = prefs(context)
        return (1..TOTAL_SLOTS).map { id ->
            val def = defaultSlot(id)
            AccountSlot(
                id = id,
                name = sp.getString("name_$id", def.name)?.takeIf { it.isNotBlank() } ?: def.name,
                url = sanitizeUrl(sp.getString("url_$id", def.url) ?: def.url) ?: def.url,
                zone = OfficeZone.fromId(sp.getString("zone_$id", def.zone.id)),
                isFavorite = sp.getBoolean("fav_$id", def.isFavorite),
                shirtColorHex = sp.getLong("shirt_$id", def.shirtColorHex),
                hairColorHex = def.hairColorHex,
                skinToneHex = def.skinToneHex,
                roleLabel = sp.getString("role_$id", def.roleLabel)?.takeIf { it.isNotBlank() } ?: def.roleLabel,
            )
        }
    }

    fun urlForSlot(context: Context, slot: Int): String {
        val def = defaultSlot(slot)
        val raw = prefs(context).getString("url_$slot", def.url) ?: def.url
        return sanitizeUrl(raw) ?: def.url
    }

    fun nameForSlot(context: Context, slot: Int): String {
        val def = defaultSlot(slot)
        return prefs(context).getString("name_$slot", def.name)?.takeIf { it.isNotBlank() } ?: def.name
    }

    fun saveSlot(context: Context, slot: AccountSlot) {
        val safeUrl = sanitizeUrl(slot.url) ?: defaultSlot(slot.id).url
        prefs(context).edit {
            putString("name_${slot.id}", slot.name.trim().ifBlank { "Akun ${slot.id}" })
            putString("url_${slot.id}", safeUrl)
            putString("zone_${slot.id}", slot.zone.id)
            putBoolean("fav_${slot.id}", slot.isFavorite)
            putLong("shirt_${slot.id}", slot.shirtColorHex)
            putString("role_${slot.id}", slot.roleLabel.trim().ifBlank { "Tim" })
        }
    }

    fun setFavorite(context: Context, slotId: Int, favorite: Boolean) {
        prefs(context).edit { putBoolean("fav_$slotId", favorite) }
    }

    fun resetAll(context: Context) {
        prefs(context).edit { clear() }
    }

    fun sanitizeUrl(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val lowered = trimmed.lowercase()
        if (lowered.startsWith("javascript:") ||
            lowered.startsWith("file:") ||
            lowered.startsWith("data:") ||
            lowered.startsWith("content:")
        ) {
            return null
        }
        return if (lowered.startsWith("http://") || lowered.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
