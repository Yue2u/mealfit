package com.mealfit.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.ai.AuxModelManager
import com.mealfit.data.ai.ModelManager
import com.mealfit.data.location.LocationRepository
import com.mealfit.data.location.RegionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.ai.AuxModelCatalog
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.DeviceSpecs
import com.mealfit.domain.ai.ModelCatalog
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.domain.location.Region
import com.mealfit.domain.pricing.CurrencyRates
import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.domain.search.UnitSystem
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
    val model: ModelStatus = ModelStatus.Missing,
    val modelSpec: ChefModel = ModelCatalog.lite,
    val models: List<ChefModel> = ModelCatalog.all,
    val device: DeviceSpecs? = null,
    val recommendedModelId: String? = null,
    val canDownloadSelected: Boolean = true,
    val wifiOnly: Boolean = true,
    val routerModel: ModelStatus = ModelStatus.Missing,
    val routerName: String = AuxModelCatalog.router.displayName,
    val routerSizeBytes: Long = AuxModelCatalog.router.sizeBytes,
    val embedderModel: ModelStatus = ModelStatus.Missing,
    val embedderName: String = AuxModelCatalog.embedder.displayName,
    val embedderSizeBytes: Long = AuxModelCatalog.embedder.sizeBytes,
    val weeklyBudget: Double = 0.0,
    val eaters: Int = 1,
    val diet: Diet = Diet.Any,
    val allergies: Set<Allergen> = emptySet(),
    val units: UnitSystem = UnitSystem.Metric,
    val targetKcal: Int = 2000,
    val targetProtein: Double = 100.0,
    val targetFat: Double = 70.0,
    val targetCarbs: Double = 250.0,
    val rates: CurrencyRates? = null,
    val ratesRefreshing: Boolean = false,
    val ratesError: String? = null,
)

private data class RegionUi(
    val region: Region?,
    val city: String,
    val regions: List<Region>,
    val detecting: Boolean,
    val message: ProfileMessage?,
    val weeklyBudget: Double,
    val eaters: Int,
    val diet: Diet,
    val allergies: Set<Allergen>,
    val units: UnitSystem,
    val targetKcal: Int,
    val targetProtein: Double,
    val targetFat: Double,
    val targetCarbs: Double,
)

private data class ModelUi(
    val status: ModelStatus,
    val selected: ChefModel,
    val wifiOnly: Boolean,
    val router: ModelStatus,
    val embedder: ModelStatus,
)

private data class RatesUi(
    val rates: CurrencyRates?,
    val refreshing: Boolean,
    val error: String?,
)

class ProfileViewModel(
    private val settingsRepository: SettingsRepository,
    private val locationRepository: LocationRepository,
    regionRepository: RegionRepository,
    private val modelManager: ModelManager,
    private val routerModelManager: AuxModelManager,
    private val embedderModelManager: AuxModelManager,
    private val priceRepository: PriceRepository,
) : ViewModel() {

    private val regions = MutableStateFlow<List<Region>>(emptyList())
    private val detecting = MutableStateFlow(false)
    private val message = MutableStateFlow<ProfileMessage?>(null)
    private val ratesRefreshing = MutableStateFlow(false)
    private val ratesError = MutableStateFlow<String?>(null)

    private val regionUi = combine(
        settingsRepository.settings,
        regions,
        detecting,
        message,
    ) { settings, regions, detecting, message ->
        RegionUi(
            region = settings.region,
            city = settings.city,
            regions = regions,
            detecting = detecting,
            message = message,
            weeklyBudget = settings.weeklyBudget,
            eaters = settings.eaters,
            diet = settings.diet,
            allergies = settings.allergies,
            units = settings.units,
            targetKcal = settings.targetKcal,
            targetProtein = settings.targetProtein,
            targetFat = settings.targetFat,
            targetCarbs = settings.targetCarbs,
        )
    }

    private val modelUi = combine(
        modelManager.status,
        modelManager.selected,
        modelManager.wifiOnly,
        routerModelManager.status,
        embedderModelManager.status,
    ) { status, selected, wifiOnly, router, embedder ->
        ModelUi(status, selected, wifiOnly, router, embedder)
    }

    private val ratesUi = combine(
        priceRepository.rates,
        ratesRefreshing,
        ratesError,
    ) { rates, refreshing, error ->
        RatesUi(rates, refreshing, error)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        regionUi,
        modelUi,
        ratesUi,
    ) { region, model, rates ->
        ProfileUiState(
            region = region.region,
            city = region.city,
            regions = region.regions,
            detecting = region.detecting,
            message = region.message,
            weeklyBudget = region.weeklyBudget,
            eaters = region.eaters,
            diet = region.diet,
            allergies = region.allergies,
            units = region.units,
            targetKcal = region.targetKcal,
            targetProtein = region.targetProtein,
            targetFat = region.targetFat,
            targetCarbs = region.targetCarbs,
            model = model.status,
            modelSpec = model.selected,
            models = modelManager.models,
            device = modelManager.device,
            recommendedModelId = modelManager.recommended.id,
            canDownloadSelected = modelManager.fitsStorage(model.selected),
            wifiOnly = model.wifiOnly,
            routerModel = model.router,
            embedderModel = model.embedder,
            rates = rates.rates,
            ratesRefreshing = rates.refreshing,
            ratesError = rates.error,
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
            val place = runCatching { locationRepository.detectRegion() }.getOrNull()
            if (place == null) {
                message.value = ProfileMessage.Unavailable
            } else {
                settingsRepository.setRegion(
                    place.region.code,
                    place.city ?: place.region.defaultCity,
                )
                message.value = ProfileMessage.Detected
            }
            detecting.value = false
        }
    }

    fun consumeMessage() {
        message.value = null
    }

    fun selectModel(model: ChefModel) = modelManager.select(model)

    fun setWifiOnly(enabled: Boolean) = modelManager.setWifiOnly(enabled)

    fun setEaters(count: Int) {
        viewModelScope.launch { settingsRepository.setEaters(count) }
    }

    fun setDiet(diet: Diet) {
        viewModelScope.launch { settingsRepository.setDiet(diet) }
    }

    fun toggleAllergy(allergen: Allergen) {
        val current = uiState.value.allergies
        val next = if (allergen in current) current - allergen else current + allergen
        viewModelScope.launch { settingsRepository.setAllergies(next) }
    }

    fun setUnits(units: UnitSystem) {
        viewModelScope.launch { settingsRepository.setUnits(units) }
    }

    fun setDailyTargets(kcal: Int, protein: Double, fat: Double, carbs: Double) {
        viewModelScope.launch {
            settingsRepository.setDailyTargets(kcal, protein, fat, carbs)
        }
    }

    fun setWeeklyBudget(text: String) {
        val amount = text.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0 } ?: return
        val currency = uiState.value.region?.currency ?: return
        viewModelScope.launch { settingsRepository.setBudget(amount, currency) }
    }

    fun downloadModel() = modelManager.download()

    fun deleteModel() = modelManager.delete()

    fun downloadRouterModel() = routerModelManager.download()

    fun deleteRouterModel() = routerModelManager.delete()

    fun downloadEmbedderModel() = embedderModelManager.download()

    fun deleteEmbedderModel() = embedderModelManager.delete()

    fun retryModel() = modelManager.download()

    fun refreshRates() {
        if (ratesRefreshing.value) return
        viewModelScope.launch {
            ratesRefreshing.value = true
            ratesError.value = null
            priceRepository.refreshRates().onFailure { error ->
                ratesError.value = error.message
            }
            ratesRefreshing.value = false
        }
    }

    companion object {
        val Factory = appViewModelFactory { container ->
            ProfileViewModel(
                settingsRepository = container.settingsRepository,
                locationRepository = container.locationRepository,
                regionRepository = container.regionRepository,
                modelManager = container.modelManager,
                routerModelManager = container.routerModelManager,
                embedderModelManager = container.embedderModelManager,
                priceRepository = container.priceRepository,
            )
        }
    }
}
