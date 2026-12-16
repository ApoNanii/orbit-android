package com.aponanii.orbit.engine

/**
 * File circulaire de commandes primitives (Int) sans allocation pour relier
 * le thread UI/tactile au thread de simulation/rendu 60/120 Hz.
 */
class CommandQueue(capacity: Int = 32) {
    private val buffer = IntArray(capacity)
    private var head = 0
    private var tail = 0
    private var count = 0

    @Synchronized
    fun enqueue(command: Int) {
        if (count == buffer.size) {
            // Écrase la commande la plus ancienne si saturé
            head = (head + 1) % buffer.size
            count--
        }
        buffer[tail] = command
        tail = (tail + 1) % buffer.size
        count++
    }

    @Synchronized
    fun poll(): Int {
        if (count == 0) return CMD_NONE
        val cmd = buffer[head]
        head = (head + 1) % buffer.size
        count--
        return cmd
    }

    @Synchronized
    fun clear() {
        head = 0
        tail = 0
        count = 0
    }

    companion object {
        const val CMD_NONE = 0
        const val CMD_SHIFT_OUT = 1
        const val CMD_SHIFT_IN = 2
        const val CMD_TRIGGER_OVERDRIVE = 3
        const val CMD_START_PLAYING = 4
        const val CMD_PAUSE = 5
        const val CMD_RESUME = 6
        const val CMD_GO_MENU = 7
        const val CMD_RESTART = 8
    }
}
