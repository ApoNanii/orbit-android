package com.aponanii.orbit.platform

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration

/**
 * Détection fiable Smartphone vs Tablette (standard Android sw600dp)
 * et verrouillage d'orientation optimal :
 * - Smartphone (smallestScreenWidthDp < 600) : Portrait
 * - Tablette (smallestScreenWidthDp >= 600) : Paysage (les deux sens paysage)
 */
object DeviceDisplayProfile {

    const val TABLET_MIN_SMALLEST_WIDTH_DP = 600

    fun isTabletSmallestWidth(smallestScreenWidthDp: Int): Boolean {
        return smallestScreenWidthDp >= TABLET_MIN_SMALLEST_WIDTH_DP
    }

    fun isTablet(configuration: Configuration): Boolean {
        return isTabletSmallestWidth(configuration.smallestScreenWidthDp)
    }

    fun preferredOrientationFor(smallestScreenWidthDp: Int): Int {
        return if (isTabletSmallestWidth(smallestScreenWidthDp)) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    fun applyOptimalOrientation(activity: Activity): Boolean {
        val swDp = activity.resources.configuration.smallestScreenWidthDp
        val tablet = isTabletSmallestWidth(swDp)
        val target = preferredOrientationFor(swDp)
        if (activity.requestedOrientation != target) {
            activity.requestedOrientation = target
        }
        return tablet
    }
}
