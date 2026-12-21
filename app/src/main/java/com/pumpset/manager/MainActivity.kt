package com.pumpset.manager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.glass.GlasmioBackdropHost
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        setContent {
            val dark = when (store.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            GlasmioTheme(isDark = dark) {
                val bg = GlasmioTheme.colors.groupedBackground
                GlasmioBackdropHost(
                    modifier = Modifier.fillMaxSize(),
                    sampledContent = { Box(Modifier.fillMaxSize().background(bg)) },
                    overlayContent = { App(store) },
                )
            }
        }
    }
}

@Composable fun App(s: Store) {
    var tab by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf("") }
    var arg by remember { mutableStateOf<String?>(null) }
    val stack = remember { mutableStateListOf<Pair<String, String?>>() }
    val go: Go = { p, a -> stack.add(page to arg); page = p; arg = a }
    val back: () -> Unit = {
        if (stack.isNotEmpty()) { val prev = stack.removeAt(stack.lastIndex); page = prev.first; arg = prev.second }
        else { page = ""; arg = null }
    }
    BackHandler(page != "") { back() }
    val compact = remember { mutableStateOf(0f) }
    val items = remember {
        listOf(
            GlasmioTabItem(0, "Home", SfSymbol.House), GlasmioTabItem(1, "Customers", SfSymbol.PersonFilled),
            GlasmioTabItem(2, "Jobs", SfSymbol.Clock), GlasmioTabItem(3, "Bills", SfSymbol.SquareStack),
            GlasmioTabItem(4, "More", SfSymbol.Ellipsis),
        )
    }
    Box(Modifier.fillMaxSize()) {
        when (page) {
            "" -> when (tab) {
                0 -> HomePage(s, go); 1 -> CustomersPage(s, go); 2 -> JobsPage(s, go); 3 -> BillsPage(s, go); else -> MorePage(go)
            }
            "custForm" -> CustForm(s, arg) { back() }
            "custDetail" -> CustDetail(s, arg ?: "", go) { back() }
            "jobForm" -> JobForm(s, arg, go) { back() }
            "bill" -> BillPage(s, arg ?: "") { back() }
            "time" -> TimePage { back() }
            "exp" -> ExpensesPage(s, go) { back() }
            "expForm" -> ExpForm(s) { back() }
            "reports" -> ReportsPage(s) { back() }
            else -> SettingsPage(s) { back() }
        }
        if (page == "") {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 8.dp)) {
                GlasmioNavigationBar(items = items, selectedKey = tab, onSelected = { tab = it }, onExpand = {},
                    compactProgress = compact, compactSize = 48.dp, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
