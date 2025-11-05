package com.example.testapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.testapp.ui.screens.*
import com.example.testapp.ui.theme.NMEATerminalTheme
import com.example.testapp.viewmodels.ListenerViewModel
import com.example.testapp.viewmodels.ListenerViewModelFactory
import com.example.testapp.viewmodels.TransmitterViewModel
import com.example.testapp.viewmodels.TransmitterViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen before calling super.onCreate()
        installSplashScreen()

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NMEATerminalTheme {
                NMEATerminalApp()
            }
        }
    }
}

@Composable
fun NMEATerminalApp() {
    var selectedScreen by remember { mutableStateOf(Screen.LISTENER) }

    // Create ViewModels
    val context = androidx.compose.ui.platform.LocalContext.current
    val listenerViewModel: ListenerViewModel = viewModel(
        factory = ListenerViewModelFactory(context)
    )
    val transmitterViewModel: TransmitterViewModel = viewModel(
        factory = TransmitterViewModelFactory(context)
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                BottomNavItem(
                    screen = Screen.LISTENER,
                    selectedScreen = selectedScreen,
                    icon = Icons.Default.Wifi,
                    onClick = { selectedScreen = Screen.LISTENER }
                )
                BottomNavItem(
                    screen = Screen.TRANSMITTER,
                    selectedScreen = selectedScreen,
                    icon = Icons.Default.Send,
                    onClick = { selectedScreen = Screen.TRANSMITTER }
                )
                BottomNavItem(
                    screen = Screen.PACKETS,
                    selectedScreen = selectedScreen,
                    icon = Icons.Default.List,
                    onClick = { selectedScreen = Screen.PACKETS }
                )
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedScreen) {
                Screen.LISTENER -> ListenerScreen(listenerViewModel)
                Screen.TRANSMITTER -> TransmitterScreen(transmitterViewModel)
                Screen.PACKETS -> PacketsScreen(listenerViewModel)
            }
        }
    }
}

@Composable
private fun RowScope.BottomNavItem(
    screen: Screen,
    selectedScreen: Screen,
    icon: ImageVector,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selectedScreen == screen,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = screen.title) },
        label = { Text(screen.title) }
    )
}
