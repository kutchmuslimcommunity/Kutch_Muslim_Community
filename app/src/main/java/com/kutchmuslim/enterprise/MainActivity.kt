package com.kutchmuslim.enterprise

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.core.authentication.MemberLoginRepository

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding

import androidx.compose.material3.Scaffold

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

import androidx.compose.ui.Modifier

import com.kutchmuslim.enterprise.app.navigation.KmcNavigation
import com.kutchmuslim.enterprise.core.designsystem.KutchTheme
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage

class MainActivity : ComponentActivity() {

    companion object {
        private const val PREF_NAME = "kmc_language_preferences"
        private const val LANGUAGE_KEY = "selected_language"
    }

    private var activityStartedAt = 0L
    private var homeDrawLogged = false
    private var cachedHomeDrawLogged = false

    override fun onCreate(savedInstanceState: Bundle?) {
        activityStartedAt = SystemClock.elapsedRealtime()
        super.onCreate(savedInstanceState)

        // The navigation startup controller owns the bounded local lease and online verification.
        val repository = MemberLoginRepository()
        val initialUid = FirebaseAuth.getInstance().currentUser?.uid

        enableEdgeToEdge()

        val preferences = getSharedPreferences(
            PREF_NAME,
            Context.MODE_PRIVATE
        )

        val savedLanguage = preferences.getString(
            LANGUAGE_KEY,
            "en"
        )

        val initialLanguage = when (savedLanguage) {
            "gu" -> "gu"
            else -> "en"
        }

        setContent {

            var languageTag by rememberSaveable {
                mutableStateOf(initialLanguage)
            }

            CompositionLocalProvider(
                LocalKmcLanguage provides languageTag
            ) {

                KutchTheme {

                    Scaffold(
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->

                        KmcNavigation(
                            repository = repository,
                            initialRestoreUid = initialUid,
                            onHomeDrawn = ::recordHomeDraw,
                            onCachedHomeDrawn = ::recordCachedHomeDraw,
                            modifier = Modifier.padding(innerPadding),
                            onLanguageChange = { newLanguage ->

                                if (
                                    newLanguage == "en" ||
                                    newLanguage == "gu"
                                ) {

                                    languageTag = newLanguage

                                    preferences.edit()
                                        .putString(
                                            LANGUAGE_KEY,
                                            newLanguage
                                        )
                                        .apply()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
    private fun recordHomeDraw() {
        if (homeDrawLogged || isFinishing || isDestroyed) return
        homeDrawLogged = true
        Log.i("KMCStartup", "activity_to_home_draw_ms=${SystemClock.elapsedRealtime() - activityStartedAt}")
        // This marks the first authorized Home draw, not completion of all network data.
        (application as? KmcApplication)?.enableFirestoreIndexingAfterHome()
    }

    private fun recordCachedHomeDraw() {
        if (cachedHomeDrawLogged || isFinishing || isDestroyed) return
        cachedHomeDrawLogged = true
        Log.i("KMCStartup", "activity_to_cached_home_draw_ms=${SystemClock.elapsedRealtime() - activityStartedAt}")
    }

    override fun onResume() {
        super.onResume()
        Log.i("KMCStartup", "activity_resumed=true")
    }
}
