package com.mealfit.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.location.LocationRepository
import com.mealfit.data.location.RegionRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.location.Region
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ProfileMessage {
    Detected,
    PermissionDenied,
    Unavailable,
}

data class ProfileUiState(
    val region: Region? = null,
    val city: String = "",
    val regions: List<Region> = emptyList(),
    val detecting: Boolean = false,
    val message: ProfileMessage? = null,
)

class ProfileViewModel(
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
    regionRepository: RegionRepository,
) : ViewModel() {

    private val regions = MutableStateFlow<List<Region>>(emptyList())
    private val detecting = MutableStateFlow(false)
    private val message = MutableStateFlow<ProfileMessage?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        settingsRepository.settings,
        regions,
        detecting,
        message,
    ) { settings, regions, detecting, message ->
        ProfileUiState(
            region = settings.region,
            city = settings.city,
            regions = regions,
            detecting = detecting,
            message = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    init {
        viewModelScope.launch { regions.value = regionRepository.catalog().regions }
    }

    fun selectRegion(region: Region) {
        viewModelScope.launch {
            settingsRepository.setRegion(region.code, region.defaultCity)
        }
    }

    fun selectCity(city: String) {
        viewModelScope.launch { settingsRepository.setCity(city) }
    }

    fun onLocationResult(permissionGranted: Boolean) {
        if (!permissionGranted) {
            message.value = ProfileMessage.PermissionDenied
            return
        }
        viewModelScope.launch {
            detecting.value = true
            message.value = null
            val region = runCatching { locationRepository.detectRegion() }.getOrNull()
            if (region == null) {
                message.value = ProfileMessage.Unavailable
            } else {
                settingsRepository.setRegion(region.code, region.defaultCity)
                message.value = ProfileMessage.Detected
            }
            detecting.value = false
        }
    }

    fun consumeMessage() {
        message.value = null
    }

    companion object {
        val Factory = appViewModelFactory { container ->
            ProfileViewModel(
                settingsRepository = container.settingsRepository,
                locationRepository = container.locationRepository,
                regionRepository = container.regionRepository,
            )
        }
    }
}
