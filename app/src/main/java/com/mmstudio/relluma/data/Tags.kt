package com.mmstudio.relluma.data

/** A tag with its colour (ARGB). Counts are worked out from the items. */
data class TagRow(val name: String, val color: Long)

object TagColors {
    /** Colours offered in the picker; new tags get one picked from their name. */
    val PALETTE: List<Long> = listOf(
        0xFF7F77DD, // purple
        0xFF1D9E75, // teal
        0xFFBA7517, // amber
        0xFF378ADD, // blue
        0xFFD85A30, // coral
        0xFFD4537E, // pink
        0xFF639922, // green
        0xFFE24B4A, // red
        0xFF0891B2, // cyan
        0xFF8B5CF6, // violet
        0xFFB45309, // brown
        0xFF6B7280, // grey
    )

    fun auto(name: String): Long = PALETTE[Math.floorMod(name.trim().lowercase().hashCode(), PALETTE.size)]
}

/** A collection (board) of items, e.g. "Edinburgh trip". */
data class CollectionRow(val id: Long, val name: String, val createdAt: Long)
