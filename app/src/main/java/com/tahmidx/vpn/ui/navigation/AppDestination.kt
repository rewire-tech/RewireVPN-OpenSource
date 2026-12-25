package com.tahmidx.vpn.ui.navigation

import androidx.annotation.DrawableRes
import com.tahmidx.vpn.R

enum class AppDestination(val label: String, @DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_nav_home),
    Locations("Locations", R.drawable.ic_nav_globe),
    Insights("Insights", R.drawable.ic_nav_insights),
    Settings("Settings", R.drawable.ic_nav_settings),
}
