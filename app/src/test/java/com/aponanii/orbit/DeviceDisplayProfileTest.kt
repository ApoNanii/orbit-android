package com.aponanii.orbit

import android.content.pm.ActivityInfo
import com.aponanii.orbit.platform.DeviceDisplayProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceDisplayProfileTest {

    @Test
    fun smartphonesStayPortraitAndAllTabletsUseLandscape() {
        // Smartphones typiques (360dp, 412dp, 480dp, 599dp)
        assertFalse(DeviceDisplayProfile.isTabletSmallestWidth(360))
        assertFalse(DeviceDisplayProfile.isTabletSmallestWidth(412))
        assertFalse(DeviceDisplayProfile.isTabletSmallestWidth(599))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, DeviceDisplayProfile.preferredOrientationFor(412))

        // Tablettes (7" = 600dp, 8" = 640dp, 10" = 800dp, 12.4" = 960dp)
        assertTrue(DeviceDisplayProfile.isTabletSmallestWidth(600))
        assertTrue(DeviceDisplayProfile.isTabletSmallestWidth(800))
        assertTrue(DeviceDisplayProfile.isTabletSmallestWidth(960))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, DeviceDisplayProfile.preferredOrientationFor(600))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, DeviceDisplayProfile.preferredOrientationFor(800))
    }
}
