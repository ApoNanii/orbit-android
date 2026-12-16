package com.aponanii.orbit.platform

import android.view.MotionEvent
import com.aponanii.orbit.engine.CommandQueue
import com.aponanii.orbit.engine.ControlMode
import com.aponanii.orbit.engine.SwipeSensitivity
import kotlin.math.abs

/**
 * Contrôleur tactile 100 % multi-touch sans allocation mémoire.
 * Supporte 3 modes ergonomiques configurables en paramètres :
 * - HYBRID (Tap haut/bas + Swipe ↑↓)
 * - SWIPE_ONLY (Swipe vertical pur)
 * - TAP_ZONES (Réponse instantanée au toucher haut/bas)
 */
class TouchInputController(
    private val density: Float,
    private val commandQueue: CommandQueue
) {
    @Volatile
    var controlMode: ControlMode = ControlMode.HYBRID

    @Volatile
    var swipeSensitivity: SwipeSensitivity = SwipeSensitivity.NORMAL

    @Volatile
    var acceptGameplayInput: Boolean = true

    private val maxPointers = 8
    private val pointerIds = IntArray(maxPointers) { INVALID_ID }
    private val startX = FloatArray(maxPointers)
    private val startY = FloatArray(maxPointers)
    private val swiped = BooleanArray(maxPointers)

    fun onTouchEvent(event: MotionEvent, viewHeightPx: Int): Boolean {
        if (!acceptGameplayInput) {
            if (event.actionMasked == MotionEvent.ACTION_CANCEL || event.actionMasked == MotionEvent.ACTION_UP) {
                resetPointers()
            }
            return false
        }

        val thresholdPx = swipeSensitivity.thresholdDp * density
        val halfH = viewHeightPx * 0.5f

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val x = event.getX(idx)
                val y = event.getY(idx)

                if (controlMode == ControlMode.TAP_ZONES) {
                    // Latence minimale : déclenchement immédiat au contact du doigt
                    enqueueShift(if (y < halfH) 1 else -1)
                } else {
                    trackPointer(pid, x, y)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (controlMode != ControlMode.TAP_ZONES) {
                    val count = event.pointerCount
                    for (i in 0 until count) {
                        val pid = event.getPointerId(i)
                        val slot = findSlot(pid)
                        if (slot < 0 || swiped[slot]) continue

                        val dx = event.getX(i) - startX[slot]
                        val dy = event.getY(i) - startY[slot]
                        if (abs(dy) >= thresholdPx && abs(dy) >= abs(dx) * 0.75f) {
                            swiped[slot] = true
                            enqueueShift(if (dy < 0f) 1 else -1)
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pid = event.getPointerId(idx)
                val slot = findSlot(pid)
                if (slot >= 0) {
                    val didSwipe = swiped[slot]
                    releaseSlot(slot)
                    if (!didSwipe && controlMode == ControlMode.HYBRID) {
                        val y = event.getY(idx)
                        enqueueShift(if (y < halfH) 1 else -1)
                    }
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                resetPointers()
            }
        }
        return true
    }

    fun resetPointers() {
        for (i in 0 until maxPointers) {
            pointerIds[i] = INVALID_ID
            swiped[i] = false
        }
    }

    private fun enqueueShift(dir: Int) {
        commandQueue.enqueue(
            if (dir > 0) CommandQueue.CMD_SHIFT_OUT else CommandQueue.CMD_SHIFT_IN
        )
    }

    private fun trackPointer(pid: Int, x: Float, y: Float) {
        val existing = findSlot(pid)
        val slot = if (existing >= 0) existing else findFreeSlot()
        if (slot < 0) return
        pointerIds[slot] = pid
        startX[slot] = x
        startY[slot] = y
        swiped[slot] = false
    }

    private fun findSlot(pid: Int): Int {
        for (i in 0 until maxPointers) {
            if (pointerIds[i] == pid) return i
        }
        return -1
    }

    private fun findFreeSlot(): Int {
        for (i in 0 until maxPointers) {
            if (pointerIds[i] == INVALID_ID) return i
        }
        return -1
    }

    private fun releaseSlot(slot: Int) {
        pointerIds[slot] = INVALID_ID
        swiped[slot] = false
    }

    companion object {
        private const val INVALID_ID = -1
    }
}
