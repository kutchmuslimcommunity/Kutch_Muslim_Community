package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Instrumented checks: run in an Android emulator or test phone, not in Node. */
@RunWith(AndroidJUnit4::class)
class SafetyManifestDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun locationSharingServiceIsNotExternallyAccessible() {
        val manager = context.packageManager
        val component = ComponentName(context, SafetyLocationService::class.java)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            manager.getServiceInfo(component, PackageManager.ComponentInfoFlags.of(0))
        else @Suppress("DEPRECATION") manager.getServiceInfo(component, 0)
        assertFalse("Only the KMC app may control this service", info.exported)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertTrue(info.foregroundServiceType and
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION != 0)
        }
    }

    @Test
    fun manifestDoesNotRequestCovertBackgroundLocation() {
        val permissions = context.packageManager.getPackageInfo(
            context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertTrue(permissions.contains(Manifest.permission.ACCESS_FINE_LOCATION))
        assertTrue(permissions.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            assertFalse(permissions.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
        }
    }
}
