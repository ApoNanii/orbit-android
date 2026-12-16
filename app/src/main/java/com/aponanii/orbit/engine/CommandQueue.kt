package com.aponanii.orbit.engine

/**
 * File circulaire de commandes primitives (Int + arg) sans allocation pour relier
 * le thread UI/tactile au thread de simulation/rendu 60/120 Hz.
 */
class CommandQueue(capacity: Int = 32) {
    private val cmds = IntArray(capacity)
    private val args = IntArray(capacity)
    private var head = 0
    private var tail = 0
    private var count = 0

    @Volatile
    var lastArg: Int = 0
        private set

    @Synchronized
    fun enqueue(command: Int, arg: Int = 0) {
        if (count == cmds.size) {
            head = (head + 1) % cmds.size
            count--
        }
        cmds[tail] = command
        args[tail] = arg
        tail = (tail + 1) % cmds.size
        count++
    }

    @Synchronized
    fun poll(): Int {
        if (count == 0) return CMD_NONE
        val cmd = cmds[head]
        lastArg = args[head]
        head = (head + 1) % cmds.size
        count--
        return cmd
    }

    @Synchronized
    fun clear() {
        head = 0
        tail = 0
        count = 0
        lastArg = 0
    }

    companion object {
        const val CMD_NONE = 0
        const val CMD_SHIFT_OUT = 1
        const val CMD_SHIFT_IN = 2
        const val CMD_TRIGGER_OVERDRIVE = 3
        const val CMD_START_CAMPAIGN = 4
        const val CMD_START_ENDLESS = 5
        const val CMD_START_DAILY = 6
        const val CMD_PAUSE = 7
        const val CMD_RESUME = 8
        const val CMD_GO_MENU = 9
        const val CMD_RESTART = 10
        const val CMD_SELECT_LEVEL = 11
        const val CMD_FINISH_TUTORIAL = 12
        const val CMD_REPLAY_TUTORIAL = 13
    }
}
