package com.kutchmuslim.enterprise.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PACKAGE = "com.kutchmuslim.enterprise"

/** Use a dedicated verified test account and previously synchronized Home. Fail if Home is not reached. */
@RunWith(AndroidJUnit4::class)
class StartupBenchmarks {
    @get:Rule val rule = MacrobenchmarkRule()
    @Test fun coldNoProfile() = measure(StartupMode.COLD, CompilationMode.None())
    @Test fun coldWithProfile() = measure(StartupMode.COLD, CompilationMode.Partial())
    @Test fun warmWithProfile() = measure(StartupMode.WARM, CompilationMode.Partial())
    private fun measure(mode: StartupMode, compilation: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE, metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation, startupMode = mode, iterations = 10,
        setupBlock = { pressHome() }
    ) {
        startActivityAndWait()
        check(device.wait(Until.hasObject(By.res("kmc_home_ready")), 25_000)) {
            "Verified Home not reached. Check test account, App Check, network and cached data."
        }
    }
}

/** Run on API 33+ or supported rooted device, with kmcGenerateProfiles=true. */
@RunWith(AndroidJUnit4::class)
class StartupProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()
    @Test fun startup() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        check(device.wait(Until.hasObject(By.res("kmc_home_ready")), 25_000)) {
            "Verified Home not reached; do not generate a misleading profile."
        }
    }
}
