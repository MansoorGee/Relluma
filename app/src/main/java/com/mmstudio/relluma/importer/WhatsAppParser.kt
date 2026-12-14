package com.mmstudio.relluma.importer

import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Parses WhatsApp "Export chat" text files. Handles the Android format
 *   13/12/2026, 10:29 pm - Mansoor: text
 * and the iPhone format
 *   [13/12/2026, 10:29:15 PM] Mansoor: text
 * with day/month order detected automatically. Lines without a date header
 * belong to the previous message (multi-line messages).
 */
object WhatsAppParser {

    data class Message(val time: Long, val sender: String?, val text: String)

    private val HEADER = Regex(
        """^\[?(\d{1,4})[/.\-](\d{1,2})[/.\-](\d{1,4}),?\s+(\d{1,2})[:.](\d{2})(?:[:.](\d{2}))?\s*([AaPp]\.?\s?[Mm]\.?)?\]?\s*(?:[-–]\s+)?(.*)$"""
    )

    private class Raw(
        val a: Int, val aLen: Int, val b: Int, val c: Int,
        val h: Int, val m: Int, val s: Int, val ampm: String?,
        val sender: String?, val system: Boolean, val text: StringBuilder,
    )

    private enum class Order { DMY, MDY, YMD }

    fun parse(content: String, zone: ZoneId = ZoneId.systemDefault()): List<Message> {
        val raws = ArrayList<Raw>()
        content.lineSequence().forEach { rawLine ->
            val line = rawLine
                .replace(' ', ' ').replace(' ', ' ')
                .replace("‎", "").replace("‏", "").replace("﻿", "")
            val m = HEADER.matchEntire(line)
            if (m != null) {
                val g = m.groupValues
                val rest = g[8]
                val idx = rest.indexOf(": ")
                val hasSender = idx in 1..80
                raws.add(
                    Raw(
                        a = g[1].toInt(), aLen = g[1].length, b = g[2].toInt(), c = g[3].toInt(),
                        h = g[4].toInt(), m = g[5].toInt(), s = g[6].toIntOrNull() ?: 0,
                        ampm = g[7].ifBlank { null },
                        sender = if (hasSender) rest.substring(0, idx) else null,
                        system = !hasSender,
                        text = StringBuilder(if (hasSender) rest.substring(idx + 2) else rest),
                    )
                )
            } else if (raws.isNotEmpty()) {
                raws.last().text.append('\n').append(line)
            }
        }
        if (raws.isEmpty()) return emptyList()
        val order = detectOrder(raws)
        return raws.filter { !it.system }.mapNotNull { r ->
            toMillis(r, order, zone)?.let { Message(it, r.sender, r.text.toString().trim()) }
        }
    }

    private fun detectOrder(raws: List<Raw>): Order = when {
        raws.any { it.aLen == 4 } -> Order.YMD
        raws.any { it.a > 12 } -> Order.DMY
        raws.any { it.b > 12 } -> Order.MDY
        else -> Order.DMY
    }

    private fun toMillis(r: Raw, order: Order, zone: ZoneId): Long? {
        val (y0, mo, d) = when (order) {
            Order.DMY -> Triple(r.c, r.b, r.a)
            Order.MDY -> Triple(r.c, r.a, r.b)
            Order.YMD -> Triple(r.a, r.b, r.c)
        }
        val y = if (y0 < 100) 2000 + y0 else y0
        var h = r.h
        r.ampm?.lowercase()?.let { ap ->
            val pm = ap.startsWith("p")
            if (pm && h < 12) h += 12
            if (!pm && h == 12) h = 0
        }
        return try {
            LocalDateTime.of(y, mo, d, h, r.m, r.s).atZone(zone).toInstant().toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }
}
