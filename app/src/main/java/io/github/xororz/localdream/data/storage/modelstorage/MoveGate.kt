package io.github.xororz.localdream.data.storage.modelstorage

/**
 * Mutual exclusion between a storage move and anything that reads or writes
 * model files. [tryEnterMove] evaluates the busy predicate and runs [onEntered]
 * under the same lock [unlessMoving] holds while running its block.
 */
internal class MoveGate {
    private val lock = Any()
    private var moving = false

    fun <T> unlessMoving(block: () -> T): T? = synchronized(lock) {
        if (moving) null else block()
    }

    fun tryEnterMove(isBusy: () -> Boolean, onEntered: () -> Unit): Boolean = synchronized(lock) {
        if (moving || isBusy()) {
            false
        } else {
            moving = true
            onEntered()
            true
        }
    }

    fun exitMove(onExited: () -> Unit) {
        synchronized(lock) {
            moving = false
            onExited()
        }
    }
}
