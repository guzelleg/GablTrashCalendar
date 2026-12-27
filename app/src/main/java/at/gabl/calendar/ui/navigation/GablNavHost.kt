package at.gabl.calendar.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import at.gabl.calendar.R
import at.gabl.calendar.data.model.AppLanguage
import at.gabl.calendar.data.model.AppThemeMode
import at.gabl.calendar.domain.SearchableAddress
import at.gabl.calendar.ui.AppUiState
import at.gabl.calendar.ui.GablViewModel
import at.gabl.calendar.ui.WasteSetupTarget
import at.gabl.calendar.ui.calendar.CalendarScreen
import at.gabl.calendar.ui.components.GablSplashScreen
import at.gabl.calendar.ui.onboarding.AddressLookupScreen
import at.gabl.calendar.ui.onboarding.WasteSetupScreen
import at.gabl.calendar.ui.settings.SettingsScreen
import at.gabl.calendar.ui.theme.GablCalendarTheme
import at.gabl.calendar.ui.theme.appString
import kotlinx.coroutines.delay

private object OnboardingRoutes {
    const val ADDRESS = "onboarding_address"
    const val WASTE_SETUP = "onboarding_waste_setup"
}

private object MainRoutes {
    const val CALENDAR = "calendar"
    const val SETTINGS = "settings"
    const val ADD_ADDRESS = "add_address"
    const val WASTE_SETUP = "waste_setup"
}

@Composable
fun GablAppRoot(viewModel: GablViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val wasteSetupTarget by viewModel.wasteSetupTarget.collectAsStateWithLifecycle()

    val readyPrefs = (uiState as? AppUiState.Ready)?.preferences
    val appLanguage = readyPrefs?.language ?: AppLanguage.SYSTEM
    val themeMode = readyPrefs?.themeMode ?: AppThemeMode.SYSTEM

    var splashDelayCompleted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!splashDelayCompleted) {
            delay(1100L)
            splashDelayCompleted = true
        }
    }

    GablCalendarTheme(
        appLanguage = appLanguage,
        themeMode = themeMode
    ) {
        val colors = MaterialTheme.colorScheme
        val showSplash = !splashDelayCompleted || uiState is AppUiState.Loading

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background
        ) {
            Crossfade(
                targetState = showSplash,
                animationSpec = tween(durationMillis = 300),
                label = "splash_crossfade"
            ) { isSplashVisible ->
                if (isSplashVisible) {
                    GablSplashScreen()
                } else {
                    val state = uiState as? AppUiState.Ready
                    if (state != null) {
                        val hasSavedAddresses = state.preferences.savedAddresses.isNotEmpty()
                        if (!hasSavedAddresses) {
                            OnboardingNavHost(
                                viewModel = viewModel,
                                searchResults = searchResults,
                                wasteSetupTarget = wasteSetupTarget
                            )
                        } else {
                            MainAppNavHost(
                                state = state,
                                viewModel = viewModel,
                                searchResults = searchResults,
                                wasteSetupTarget = wasteSetupTarget
                            )
                        }
                    } else {
                        GablSplashScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingNavHost(
    viewModel: GablViewModel,
    searchResults: List<SearchableAddress>,
    wasteSetupTarget: WasteSetupTarget?
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = OnboardingRoutes.ADDRESS,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(OnboardingRoutes.ADDRESS) {
            AddressLookupScreen(
                isAddingAdditional = false,
                searchResults = searchResults,
                onQueryChanged = viewModel::updateSearchQuery,
                onBack = null,
                onSetLanguage = viewModel::setLanguage,
                onAddressSelected = { chosen ->
                    viewModel.prepareNewAddressSetup(chosen) {
                        navController.navigate(OnboardingRoutes.WASTE_SETUP)
                    }
                }
            )
        }

        composable(OnboardingRoutes.WASTE_SETUP) {
            val target = wasteSetupTarget
            if (target != null) {
                WasteSetupScreen(
                    calendar = target.calendar,
                    address = target.address,
                    initialSelections = target.initialSelections,
                    isEditingExisting = false,
                    onBack = { navController.popBackStack() },
                    onSave = { selections ->
                        viewModel.saveWasteSetup(selections) {}
                    }
                )
            }
        }
    }
}

@Composable
private fun MainAppNavHost(
    state: AppUiState.Ready,
    viewModel: GablViewModel,
    searchResults: List<SearchableAddress>,
    wasteSetupTarget: WasteSetupTarget?
) {
    val colors = MaterialTheme.colorScheme
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute == MainRoutes.CALENDAR || currentRoute == MainRoutes.SETTINGS

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = colors.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = currentRoute == MainRoutes.CALENDAR,
                        onClick = {
                            if (currentRoute != MainRoutes.CALENDAR) {
                                navController.navigate(MainRoutes.CALENDAR) {
                                    popUpTo(MainRoutes.CALENDAR) {
                                        inclusive = false
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = appString(R.string.nav_calendar)
                            )
                        },
                        label = { Text(appString(R.string.nav_calendar)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.onPrimaryContainer,
                            selectedTextColor = colors.primary,
                            indicatorColor = colors.primaryContainer,
                            unselectedIconColor = colors.onSurfaceVariant,
                            unselectedTextColor = colors.onSurfaceVariant
                        )
                    )

                    NavigationBarItem(
                        selected = currentRoute == MainRoutes.SETTINGS,
                        onClick = {
                            if (currentRoute != MainRoutes.SETTINGS) {
                                navController.navigate(MainRoutes.SETTINGS) {
                                    popUpTo(MainRoutes.CALENDAR) {
                                        inclusive = false
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = appString(R.string.nav_settings)
                            )
                        },
                        label = { Text(appString(R.string.nav_settings)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.onPrimaryContainer,
                            selectedTextColor = colors.primary,
                            indicatorColor = colors.primaryContainer,
                            unselectedIconColor = colors.onSurfaceVariant,
                            unselectedTextColor = colors.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainRoutes.CALENDAR,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(MainRoutes.CALENDAR) {
                val activeAddr = state.preferences.activeAddress
                val schedule = state.activeSchedule
                val today by viewModel.today.collectAsStateWithLifecycle()
                if (activeAddr != null && schedule != null) {
                    CalendarScreen(
                        savedAddresses = state.preferences.savedAddresses,
                        activeAddress = activeAddr,
                        schedule = schedule,
                        today = today,
                        onSelectAddress = viewModel::selectActiveAddress,
                        onAddAddressClick = {
                            viewModel.updateSearchQuery("")
                            navController.navigate(MainRoutes.ADD_ADDRESS)
                        },
                        onChooseRoute = {
                            viewModel.prepareEditAddressSetup(activeAddr.id) {
                                navController.navigate(MainRoutes.WASTE_SETUP)
                            }
                        },
                        onSetLanguage = viewModel::setLanguage
                    )
                }
            }

            composable(MainRoutes.SETTINGS) {
                val activeAddr = state.preferences.activeAddress
                if (activeAddr != null) {
                    SettingsScreen(
                        savedAddresses = state.preferences.savedAddresses,
                        activeAddress = activeAddr,
                        themeMode = state.preferences.themeMode,
                        onSelectAddress = viewModel::selectActiveAddress,
                        onAddAddress = {
                            viewModel.updateSearchQuery("")
                            navController.navigate(MainRoutes.ADD_ADDRESS)
                        },
                        onEditAddressWaste = { addrId ->
                            viewModel.prepareEditAddressSetup(addrId) {
                                navController.navigate(MainRoutes.WASTE_SETUP)
                            }
                        },
                        onDeleteAddress = { addrId ->
                            viewModel.deleteAddress(addrId)
                        },
                        onSetLanguage = viewModel::setLanguage,
                        onSetThemeMode = viewModel::setThemeMode,
                        onSaveReminders = { config -> viewModel.saveReminders(activeAddr.id, config) },
                        onRemoveReminders = { viewModel.removeReminders(activeAddr.id) }
                    )
                }
            }

            composable(MainRoutes.ADD_ADDRESS) {
                AddressLookupScreen(
                    isAddingAdditional = true,
                    searchResults = searchResults,
                    onQueryChanged = viewModel::updateSearchQuery,
                    onBack = { navController.popBackStack() },
                    onAddressSelected = { chosen ->
                        viewModel.prepareNewAddressSetup(chosen) {
                            navController.navigate(MainRoutes.WASTE_SETUP)
                        }
                    }
                )
            }

            composable(MainRoutes.WASTE_SETUP) {
                val target = wasteSetupTarget
                if (target != null) {
                    WasteSetupScreen(
                        calendar = target.calendar,
                        address = target.address,
                        initialSelections = target.initialSelections,
                        isEditingExisting = target.existingSavedId != null,
                        onBack = { navController.popBackStack() },
                        onSave = { selections ->
                            val wasEditing = target.existingSavedId != null
                            viewModel.saveWasteSetup(selections) {
                                if (wasEditing) {
                                    navController.popBackStack()
                                } else {
                                    navController.navigate(MainRoutes.CALENDAR) {
                                        popUpTo(MainRoutes.CALENDAR) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}
