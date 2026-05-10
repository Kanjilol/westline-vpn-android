package io.nekohasekai.sfa.compose.screen.profileoverride

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.nekohasekai.sfa.compose.shared.PackageCache
import io.nekohasekai.sfa.compose.shared.SortMode
import io.nekohasekai.sfa.compose.shared.buildDisplayPackages
import io.nekohasekai.sfa.constant.SettingsKey
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SimplePerAppProxyRouteMode {
    ViaVpn,
    Direct,
}

data class SimplePerAppProxyUiState(
    val routeMode: SimplePerAppProxyRouteMode = SimplePerAppProxyRouteMode.ViaVpn,
    val displayPackages: List<PackageCache> = emptyList(),
    val selectedPackageNames: Set<String> = emptySet(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val hideSystemApps: Boolean = true,
)

class SimplePerAppProxyViewModel : ViewModel() {
    private var packages: List<PackageCache> = emptyList()
    private var rebuildJob: Job? = null
    private var persistSelectionJob: Job? = null
    private var persistRouteModeJob: Job? = null

    private val _uiState = MutableStateFlow(loadInitialSimplePerAppProxyUiState())
    val uiState: StateFlow<SimplePerAppProxyUiState> = _uiState.asStateFlow()

    fun onPackagesLoaded(loadedPackages: List<PackageCache>) {
        packages = loadedPackages
        val installedPackageNames = loadedPackages.map { it.packageName }.toSet()
        val selectedPackageNames =
            filterSimplePerAppProxySelection(
                savedPackageNames = Settings.perAppProxyList,
                installedPackageNames = installedPackageNames,
            )
        _uiState.update {
            it.copy(
                selectedPackageNames = selectedPackageNames,
                isLoading = true,
            )
        }
        rebuildDisplayList(finishInitialLoad = true)
    }

    fun onPackagesLoadFailed() {
        _uiState.update {
            it.copy(
                isLoading = false,
                displayPackages = emptyList(),
            )
        }
    }

    fun setRouteMode(routeMode: SimplePerAppProxyRouteMode) {
        _uiState.update { it.copy(routeMode = routeMode) }
        persistRouteModeJob?.cancel()
        persistRouteModeJob =
            viewModelScope.launch(Dispatchers.IO) {
                Settings.perAppProxyMode = routeMode.toSettingsMode()
            }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        rebuildDisplayList()
    }

    fun setHideSystemApps(hideSystemApps: Boolean) {
        _uiState.update { it.copy(hideSystemApps = hideSystemApps) }
        rebuildDisplayList()
    }

    fun setPackageSelected(packageName: String, selected: Boolean) {
        val currentState = _uiState.value
        val newSelectedPackageNames =
            resolveSimplePerAppProxySelection(
                currentPackageNames = currentState.selectedPackageNames,
                packageName = packageName,
                selected = selected,
            )
        _uiState.update {
            it.copy(
                selectedPackageNames = newSelectedPackageNames,
                displayPackages =
                reorderSimplePerAppProxyDisplayPackages(
                    displayPackages = it.displayPackages,
                    changedPackageName = packageName,
                    selectedPackageNames = newSelectedPackageNames,
                ),
            )
        }

        persistSelectionJob?.cancel()
        persistSelectionJob =
            viewModelScope.launch(Dispatchers.IO) {
                Settings.perAppProxyList = newSelectedPackageNames
                Settings.perAppProxyEnabled = resolveSimplePerAppProxyEnabled(newSelectedPackageNames)
            }
    }

    private fun rebuildDisplayList(finishInitialLoad: Boolean = false) {
        val packagesSnapshot = packages
        val stateSnapshot = _uiState.value
        rebuildJob?.cancel()
        rebuildJob =
            viewModelScope.launch(Dispatchers.Default) {
                val displayPackages =
                    buildSimplePerAppProxyDisplayPackages(
                        packages = packagesSnapshot,
                        selectedPackageNames = stateSnapshot.selectedPackageNames,
                        searchQuery = stateSnapshot.searchQuery,
                        hideSystemApps = stateSnapshot.hideSystemApps,
                    )
                _uiState.update {
                    it.copy(
                        displayPackages = displayPackages,
                        isLoading = if (finishInitialLoad) false else it.isLoading,
                    )
                }
            }
    }
}

internal fun loadInitialSimplePerAppProxyUiState(): SimplePerAppProxyUiState {
    val migration =
        resolveSimplePerAppProxyMigration(
            migrated = Settings.dataStore.getBoolean(SettingsKey.SIMPLE_PER_APP_PROXY_MODE_MIGRATED) == true,
            savedSettingsMode = Settings.perAppProxyMode,
        )
    if (migration.shouldPersist) {
        Settings.perAppProxyMode = migration.routeMode.toSettingsMode()
        Settings.dataStore.putBoolean(SettingsKey.SIMPLE_PER_APP_PROXY_MODE_MIGRATED, true)
    }
    return SimplePerAppProxyUiState(routeMode = migration.routeMode)
}

internal data class SimplePerAppProxyMigrationResult(
    val routeMode: SimplePerAppProxyRouteMode,
    val shouldPersist: Boolean,
)

internal fun resolveSimplePerAppProxyMigration(
    migrated: Boolean,
    savedSettingsMode: Int,
): SimplePerAppProxyMigrationResult {
    val routeMode = savedSettingsMode.toSimplePerAppProxyRouteMode()
    return if (migrated) {
        SimplePerAppProxyMigrationResult(
            routeMode = routeMode,
            shouldPersist = savedSettingsMode != routeMode.toSettingsMode(),
        )
    } else {
        SimplePerAppProxyMigrationResult(
            routeMode = SimplePerAppProxyRouteMode.ViaVpn,
            shouldPersist = true,
        )
    }
}

internal fun Int.toSimplePerAppProxyRouteMode(): SimplePerAppProxyRouteMode =
    if (this == Settings.PER_APP_PROXY_EXCLUDE) {
        SimplePerAppProxyRouteMode.Direct
    } else {
        SimplePerAppProxyRouteMode.ViaVpn
    }

internal fun SimplePerAppProxyRouteMode.toSettingsMode(): Int =
    when (this) {
        SimplePerAppProxyRouteMode.ViaVpn -> Settings.PER_APP_PROXY_INCLUDE
        SimplePerAppProxyRouteMode.Direct -> Settings.PER_APP_PROXY_EXCLUDE
    }

internal fun filterSimplePerAppProxySelection(
    savedPackageNames: Set<String>,
    installedPackageNames: Set<String>,
): Set<String> = savedPackageNames.intersect(installedPackageNames)

internal fun resolveSimplePerAppProxySelection(
    currentPackageNames: Set<String>,
    packageName: String,
    selected: Boolean,
): Set<String> =
    if (selected) {
        currentPackageNames + packageName
    } else {
        currentPackageNames - packageName
    }

internal fun resolveSimplePerAppProxyEnabled(packageNames: Set<String>): Boolean =
    packageNames.isNotEmpty()

internal fun buildSimplePerAppProxyDisplayPackages(
    packages: List<PackageCache>,
    selectedPackageNames: Set<String>,
    searchQuery: String,
    hideSystemApps: Boolean,
): List<PackageCache> {
    val sortedPackages =
        buildDisplayPackages(
            packages = packages,
            selectedPackageNames = selectedPackageNames,
            selectedFirst = true,
            hideSystemApps = hideSystemApps,
            hideOfflineApps = false,
            hideDisabledApps = false,
            sortMode = SortMode.NAME,
            sortReverse = false,
        )
    return if (searchQuery.isBlank()) {
        sortedPackages
    } else {
        sortedPackages.filter {
            it.applicationLabel.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }
}

private fun reorderSimplePerAppProxyDisplayPackages(
    displayPackages: List<PackageCache>,
    changedPackageName: String,
    selectedPackageNames: Set<String>,
): List<PackageCache> {
    if (displayPackages.isEmpty()) return displayPackages
    val currentIndex = displayPackages.indexOfFirst { it.packageName == changedPackageName }
    if (currentIndex == -1) return displayPackages

    val mutable = displayPackages.toMutableList()
    val item = mutable.removeAt(currentIndex)
    val insertAt =
        mutable.indexOfFirst { !selectedPackageNames.contains(it.packageName) }
            .let { if (it == -1) mutable.size else it }
    mutable.add(insertAt.coerceIn(0, mutable.size), item)
    return mutable
}
