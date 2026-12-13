package com.stuckpipe.pro.core.state

/**
 * Immutable command/state-history stack providing persistent Save, Undo, and Redo
 * across every calculator, drill-string builder, and report editor screen.
 */
data class UndoRedoHistory<T>(
    val past: List<T> = emptyList(),
    val present: T,
    val future: List<T> = emptyList(),
    val lastSaved: T = present,
    val maxDepth: Int = 100
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()
    val hasUnsavedChanges: Boolean get() = present != lastSaved

    fun push(newState: T): UndoRedoHistory<T> {
        if (newState == present) return this
        val updatedPast = (past + present).takeLast(maxDepth)
        return copy(
            past = updatedPast,
            present = newState,
            future = emptyList()
        )
    }

    fun undo(): UndoRedoHistory<T> {
        if (!canUndo) return this
        val previous = past.last()
        return copy(
            past = past.dropLast(1),
            present = previous,
            future = listOf(present) + future
        )
    }

    fun redo(): UndoRedoHistory<T> {
        if (!canRedo) return this
        val next = future.first()
        return copy(
            past = (past + present).takeLast(maxDepth),
            present = next,
            future = future.drop(1)
        )
    }

    fun markSaved(): UndoRedoHistory<T> = copy(lastSaved = present)

    fun resetTo(state: T): UndoRedoHistory<T> = UndoRedoHistory(
        past = emptyList(),
        present = state,
        future = emptyList(),
        lastSaved = state,
        maxDepth = maxDepth
    )
}
