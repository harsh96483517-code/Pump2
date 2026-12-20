package com.pumpset.manager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import io.github.neoruaa.glasmio.core.GlasmioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        setContent {
            val dark = when (store.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            GlasmioTheme(isDark = dark) { App(store) }
        }
    }
}

@Composable fun App(s: Store) {
    var tab by remember { mutableIntStateOf(0) }
    AppBg {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                AnimatedContent(tab, transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 16 }) togetherWith fadeOut(tween(120)) }, label = "page") { t ->
                    when (t) {
                        0 -> Home(s); 1 -> TimeCalc(); 2 -> Customers(s); 3 -> Records(s)
                        4 -> Expenses(s); 5 -> Bills(s); 6 -> Reports(s); else -> SettingsScreen(s)
                    }
                }
            }
            NavBar(tab) { tab = it }
        }
    }
}
