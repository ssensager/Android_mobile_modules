package com.example.lab3

import android.os.Bundle
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.lab3.data.FinanceSampleData
import com.example.lab3.data.FinanceUiState
import com.example.lab3.data.ThemeMode
import com.example.lab3.data.ThemePreferences

import com.example.lab3.ui.screens.FinanceOverviewScreen
import com.example.lab3.ui.screens.TransactionDetailScreen
import com.example.lab3.ui.theme.FinanceTheme

/**
 * Точка входа приложения на Jetpack Compose.
 * Храню здесь верхнеуровневое состояние (режим темы, Material You, текущее состояние данных
 * и выбранную операцию) и передаю всё вниз в экранные функции.
 */
class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val startedAt = android.os.SystemClock.elapsedRealtime()
        val themePrefs = ThemePreferences(this)

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            var themeMode by remember { mutableStateOf(themePrefs.loadThemeMode()) }
            var dynamicColor by remember { mutableStateOf(themePrefs.loadDynamicColor()) }
            var stateTab by rememberSaveable { mutableStateOf("startup") }
            // Локальные данные из ТЗ. Задержка позволяет показать этапы загрузки без сервера.
            LaunchedEffect(stateTab) {
                val network = getSystemService(ConnectivityManager::class.java)
                fun connected() = network.getNetworkCapabilities(network.activeNetwork)
                    ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

                when (stateTab) {
                    "startup", "retry", "loading" -> {
                        val slowLaunch = stateTab == "startup" &&
                            android.os.SystemClock.elapsedRealtime() - startedAt > 2500
                        delay(1400)
                        stateTab = when {
                            network.activeNetwork == null -> "offline"
                            !connected() || slowLaunch || stateTab == "loading" -> "slow"
                            else -> "content"
                        }
                    }
                    "slow" -> {
                        delay(4500)
                        stateTab = if (connected()) "content" else "offline"
                    }
                }
            }
            var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
            val selectedTx = FinanceSampleData.sampleContent.transactions.find { it.id == selectedId }
            val uiState = when (stateTab) {
                "startup", "retry", "loading" -> FinanceUiState.Loading()
                "slow" -> FinanceUiState.Loading(slow = true)
                "offline" -> FinanceUiState.Offline
                "empty" -> FinanceUiState.Empty
                else -> FinanceSampleData.sampleContent
            }

            val isWide = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

            // На телефоне кнопка «Назад» закрывает экран деталей и возвращает на обзор
            BackHandler(enabled = !isWide && selectedTx != null) {
                selectedId = null
            }

            FinanceTheme(
                themeMode = themeMode,
                dynamicColor = dynamicColor
            ) {
                val showSeparateDetailScreen = !isWide && selectedTx != null

                // Делаю плавный переход со сдвигом между списком и экраном деталей
                AnimatedContent(
                    targetState = selectedTx.takeIf { showSeparateDetailScreen },
                    transitionSpec = {
                        if (targetState != null) {
                            (slideInHorizontally { it / 3 } + fadeIn()) togetherWith fadeOut()
                        } else {
                            fadeIn() togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                        }
                    },
                    label = "screen_navigation"
                ) { currentTx ->

                    if (currentTx != null) {
                        TransactionDetailScreen(
                            item = currentTx,
                            onBack = { selectedId = null }
                        )
                    } else {
                        FinanceOverviewScreen(
                            uiState = uiState,
                            windowWidthSizeClass = windowSizeClass.widthSizeClass,
                            themeMode = themeMode,
                            dynamicColor = dynamicColor,
                            selectedTransaction = selectedTx,
                            onCycleThemeMode = {
                                val next = when (themeMode) {
                                    ThemeMode.SYSTEM -> ThemeMode.DARK
                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                    ThemeMode.LIGHT -> ThemeMode.SYSTEM
                                }
                                themeMode = next
                                themePrefs.saveThemeMode(next)
                            },
                            onToggleDynamicColor = {
                                val next = !dynamicColor
                                dynamicColor = next
                                themePrefs.saveDynamicColor(next)
                            },
                            onSelectStateTab = { tab ->
                                stateTab = tab
                                if (tab != "content") selectedId = null
                            },
                            onTransactionClick = { tx ->
                                selectedId = tx.id
                            }
                        )
                    }
                }
            }
        }
    }
}
