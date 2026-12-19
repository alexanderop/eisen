package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.TodayLayout

/** All addresses refer to the unchanged draft, including the boundary after the last row. */
internal sealed interface TodayDrop {
    data class Swap(val slot: TodaySlot) : TodayDrop
    data class Beside(val gap: TodaySlot) : TodayDrop
    data class NewRow(val boundary: Int) : TodayDrop
    data class Row(val boundary: Int) : TodayDrop
    data class Resize(val columns: Int) : TodayDrop
    data object Remove : TodayDrop
}

internal data class TodayChange(val layout: TodayLayout, val landing: TodaySlot?)

/** The picker, the hover preview and the final drop use the same insertion rules. */
internal fun TodayLayout.insertCard(target: TodayDrop, key: String, from: TodaySlot? = null): TodayChange? {
    if (key.isEmpty()) return null
    val next = rows.toMutableList()
    if (from != null) {
        val old = next.getOrNull(from.row)?.toMutableList() ?: return null
        if (old.getOrNull(from.column) != key) return null
        old.removeAt(from.column)
        next[from.row] = old
    }
    val slot = when (target) {
        is TodayDrop.NewRow -> {
            if (target.boundary !in 0..rows.size) return null
            next.add(target.boundary, listOf(key))
            TodaySlot(target.boundary, 0)
        }
        is TodayDrop.Beside -> {
            val (r, c) = target.gap
            val row = next.getOrNull(r)?.toMutableList() ?: return null
            if (c !in 0..rows[r].size || row.size >= 3) return null
            val index = if (from != null && from.row == r && from.column < c) c - 1 else c
            row.add(index, key)
            next[r] = row
            TodaySlot(r, index)
        }
        else -> return null
    }
    val landing = slot.copy(row = slot.row - next.take(slot.row).count { it.isEmpty() })
    return TodayChange(copy(rows = next.filter { it.isNotEmpty() }), landing)
}

internal fun TodayLayout.drop(from: TodaySlot, target: TodayDrop): TodayChange? {
    val key = rows.getOrNull(from.row)?.getOrNull(from.column) ?: return null
    if (key.isEmpty() && target !is TodayDrop.Row && target !is TodayDrop.Resize) return null
    val change = when (target) {
        is TodayDrop.Swap -> TodayChange(swap(from, target.slot), target.slot)
        is TodayDrop.Beside, is TodayDrop.NewRow -> insertCard(target, key, from)
        is TodayDrop.Row -> {
            if (target.boundary !in 0..rows.size) return null
            val to = if (target.boundary > from.row) target.boundary - 1 else target.boundary
            TodayChange(moveRow(from.row, to), from.copy(row = to))
        }
        is TodayDrop.Resize -> {
            val width = target.columns
            if (width !in 1..3) return null
            // Narrowing the cards draws in neighbours from below. Widening spills in reading order.
            val next = rows.toMutableList()
            val row = next[from.row].filter { it.isNotEmpty() }.toMutableList()
            while (row.size < width && from.row < next.lastIndex) {
                val below = next.removeAt(from.row + 1).filter { it.isNotEmpty() }
                val take = minOf(width - row.size, below.size)
                row.addAll(below.take(take))
                if (take < below.size) next.add(from.row + 1, below.drop(take))
            }
            next[from.row] = row
            TodayChange(copy(rows = next).resizeRow(from.row, width), TodaySlot(from.row, 0))
        }
        TodayDrop.Remove -> TodayChange(removeCard(from), null)
    }
    return change?.takeUnless { it.layout == this }
}
