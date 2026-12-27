package com.kutchmuslim.enterprise.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

object KmcRoutes {

    @Serializable
    data object Splash : NavKey

    @Serializable
    data object Login : NavKey

    @Serializable
    data object Registration : NavKey

    @Serializable
    data object ForgotPassword : NavKey

    @Serializable
    data object Home : NavKey

    @Serializable
    data object Profile : NavKey

    @Serializable
    data class SpecializedDirectory(val type: String) : NavKey

    @Serializable
    data class MemberFeature(val section: String) : NavKey
}