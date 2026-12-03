package com.mealfit.ui.screens.profile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelTier
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.domain.location.Region
import com.mealfit.domain.search.Allergen
import com.mealfit.domain.search.Diet
import com.mealfit.domain.search.UnitSystem
import com.mealfit.ui.common.rememberFileSize
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        viewModel::onLocationResult,
    )
    // The download itself continues without the notification permission; this
    // only lets the foreground progress be visible in the shade.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.downloadModel() }

    ProfileContent(
        state = state,
        onRegionSelected = viewModel::selectRegion,
        onCitySelected = viewModel::selectCity,
        onDetect = {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.onLocationResult(permissionGranted = true)
            } else {
                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        },
        onMessageShown = viewModel::consumeMessage,
        onSelectModel = viewModel::selectModel,
        onDownloadModel = {
            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.downloadModel()
            }
        },
        onWifiOnlyChange = viewModel::setWifiOnly,
        onDeleteModel = viewModel::deleteModel,
        onRetryModel = viewModel::retryModel,
        onDownloadRouter = viewModel::downloadRouterModel,
        onDeleteRouter = viewModel::deleteRouterModel,
        onDownloadEmbedder = viewModel::downloadEmbedderModel,
        onDeleteEmbedder = viewModel::deleteEmbedderModel,
        onRefreshRates = viewModel::refreshRates,
        onEatersChange = viewModel::setEaters,
        onDietChange = viewModel::setDiet,
        onAllergyToggle = viewModel::toggleAllergy,
        onUnitsChange = viewModel::setUnits,
        onBudgetSave = viewModel::setWeeklyBudget,
        onTargetsSave = viewModel::setDailyTargets,
    )
}

@Composable
private fun ProfileContent(
    state: ProfileUiState,
    onRegionSelected: (Region) -> Unit,
    onCitySelected: (String) -> Unit,
    onDetect: () -> Unit,
    onMessageShown: () -> Unit,
    onSelectModel: (ChefModel) -> Unit,
    onDownloadModel: () -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onDeleteModel: () -> Unit,
    onRetryModel: () -> Unit,
    onDownloadRouter: () -> Unit,
    onDeleteRouter: () -> Unit,
    onDownloadEmbedder: () -> Unit,
    onDeleteEmbedder: () -> Unit,
    onRefreshRates: () -> Unit,
    onEatersChange: (Int) -> Unit,
    onDietChange: (Diet) -> Unit,
    onAllergyToggle: (Allergen) -> Unit,
    onUnitsChange: (UnitSystem) -> Unit,
    onBudgetSave: (String) -> Unit,
    onTargetsSave: (Int, Double, Double, Double) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.profile_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.profile_location_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                state.region?.let { region ->
                    Text(
                        text = "${state.city} · ${region.currency}",
                        style = MaterialTheme.typography.titleLarge,
                    )

                    Text(
                        text = stringResource(R.string.profile_region_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.regions.forEach { candidate ->
                            FilterChip(
                                selected = candidate.code == region.code,
                                onClick = { onRegionSelected(candidate) },
                                label = { Text("${candidate.code} · ${candidate.currency}") },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.profile_city_label),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    CityField(
                        city = state.city,
                        suggestions = region.cities,
                        onCitySelected = onCitySelected,
                    )
                }

                Button(
                    onClick = onDetect,
                    enabled = !state.detecting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.detecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                    Text(
                        text = stringResource(
                            if (state.detecting) {
                                R.string.profile_detecting
                            } else {
                                R.string.profile_detect
                            },
                        ),
                    )
                }

                state.message?.let { message ->
                    Text(
                        text = message.toText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (message == ProfileMessage.Detected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    // The message is informational; tapping it clears the state.
                    OutlinedButton(onClick = onMessageShown) {
                        Text(stringResource(R.string.profile_message_dismiss))
                    }
                }
            }
        }

        PreferencesCard(
            state = state,
            onEatersChange = onEatersChange,
            onDietChange = onDietChange,
            onAllergyToggle = onAllergyToggle,
            onUnitsChange = onUnitsChange,
            onBudgetSave = onBudgetSave,
            onTargetsSave = onTargetsSave,
        )

        PricesCard(
            state = state,
            onRefreshRates = onRefreshRates,
        )

        ModelPickerCard(
            state = state,
            onSelectModel = onSelectModel,
            onDownloadModel = onDownloadModel,
            onWifiOnlyChange = onWifiOnlyChange,
            onDeleteModel = onDeleteModel,
            onRetryModel = onRetryModel,
            onDownloadRouter = onDownloadRouter,
            onDeleteRouter = onDeleteRouter,
            onDownloadEmbedder = onDownloadEmbedder,
            onDeleteEmbedder = onDeleteEmbedder,
        )
    }
}

@Composable
private fun PreferencesCard(
    state: ProfileUiState,
    onEatersChange: (Int) -> Unit,
    onDietChange: (Diet) -> Unit,
    onAllergyToggle: (Allergen) -> Unit,
    onUnitsChange: (UnitSystem) -> Unit,
    onBudgetSave: (String) -> Unit,
    onTargetsSave: (Int, Double, Double, Double) -> Unit,
) {
    val currency = state.region?.currency.orEmpty()
    var budgetText by remember(state.weeklyBudget) {
        mutableStateOf(
            if (state.weeklyBudget > 0) String.format(Locale.getDefault(), "%.0f", state.weeklyBudget)
            else "",
        )
    }
    val languageTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    var targetKcal by remember(state.targetKcal) {
        mutableStateOf(state.targetKcal.toString())
    }
    var targetProtein by remember(state.targetProtein) {
        mutableStateOf(String.format(Locale.getDefault(), "%.0f", state.targetProtein))
    }
    var targetFat by remember(state.targetFat) {
        mutableStateOf(String.format(Locale.getDefault(), "%.0f", state.targetFat))
    }
    var targetCarbs by remember(state.targetCarbs) {
        mutableStateOf(String.format(Locale.getDefault(), "%.0f", state.targetCarbs))
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.preferences_title),
                style = MaterialTheme.typography.titleMedium,
            )

            Text(
                text = stringResource(R.string.preferences_budget, currency),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { value ->
                        budgetText = value.filter { it.isDigit() || it == '.' || it == ',' }
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                Button(onClick = { onBudgetSave(budgetText) }) {
                    Text(stringResource(R.string.preferences_budget_save))
                }
            }

            Text(
                text = stringResource(R.string.preferences_eaters),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (1..8).forEach { count ->
                    FilterChip(
                        selected = state.eaters == count,
                        onClick = { onEatersChange(count) },
                        label = { Text(count.toString()) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.preferences_diet),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Diet.entries.forEach { diet ->
                    FilterChip(
                        selected = state.diet == diet,
                        onClick = { onDietChange(diet) },
                        label = { Text(diet.label()) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.preferences_allergies),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Allergen.entries.forEach { allergen ->
                    FilterChip(
                        selected = allergen in state.allergies,
                        onClick = { onAllergyToggle(allergen) },
                        label = { Text(allergen.label()) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.preferences_units),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UnitSystem.entries.forEach { units ->
                    FilterChip(
                        selected = state.units == units,
                        onClick = { onUnitsChange(units) },
                        label = { Text(units.label()) },
                    )
                }
            }

            Text(
                text = stringResource(R.string.preferences_language),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = languageTag.isEmpty(),
                    onClick = {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                    },
                    label = { Text(stringResource(R.string.language_system)) },
                )
                FilterChip(
                    selected = languageTag.startsWith("en"),
                    onClick = {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                    },
                    label = { Text(stringResource(R.string.language_english)) },
                )
                FilterChip(
                    selected = languageTag.startsWith("ru"),
                    onClick = {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ru"))
                    },
                    label = { Text(stringResource(R.string.language_russian)) },
                )
            }

            Text(
                text = stringResource(R.string.preferences_targets),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = targetKcal,
                    onValueChange = { value -> targetKcal = value.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.preferences_target_kcal)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = targetProtein,
                    onValueChange = { value -> targetProtein = value.toDecimalInput() },
                    label = { Text(stringResource(R.string.preferences_target_protein)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = targetFat,
                    onValueChange = { value -> targetFat = value.toDecimalInput() },
                    label = { Text(stringResource(R.string.preferences_target_fat)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = targetCarbs,
                    onValueChange = { value -> targetCarbs = value.toDecimalInput() },
                    label = { Text(stringResource(R.string.preferences_target_carbs)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val kcal = targetKcal.toIntOrNull() ?: 0
                        if (kcal > 0) {
                            targetProtein = String.format(Locale.getDefault(), "%.0f", kcal * 0.25 / 4)
                            targetFat = String.format(Locale.getDefault(), "%.0f", kcal * 0.30 / 9)
                            targetCarbs = String.format(Locale.getDefault(), "%.0f", kcal * 0.45 / 4)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.preferences_targets_auto))
                }
                Button(
                    onClick = {
                        onTargetsSave(
                            targetKcal.toIntOrNull() ?: 2000,
                            targetProtein.replace(',', '.').toDoubleOrNull() ?: 100.0,
                            targetFat.replace(',', '.').toDoubleOrNull() ?: 70.0,
                            targetCarbs.replace(',', '.').toDoubleOrNull() ?: 250.0,
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.preferences_targets_save))
                }
            }
        }
    }
}

/** Keeps digits and a single decimal separator while the user types. */
private fun String.toDecimalInput(): String {
    var separator = false
    return filter { char ->
        when {
            char.isDigit() -> true
            (char == '.' || char == ',') && !separator -> {
                separator = true
                true
            }
            else -> false
        }
    }.take(6)
}

@Composable
private fun Diet.label(): String = stringResource(
    when (this) {
        Diet.Any -> R.string.diet_any
        Diet.Vegetarian -> R.string.diet_vegetarian
        Diet.Vegan -> R.string.diet_vegan
    },
)

@Composable
private fun Allergen.label(): String = stringResource(
    when (this) {
        Allergen.Gluten -> R.string.allergen_gluten
        Allergen.Dairy -> R.string.allergen_dairy
        Allergen.Eggs -> R.string.allergen_eggs
        Allergen.Nuts -> R.string.allergen_nuts
        Allergen.Fish -> R.string.allergen_fish
        Allergen.Shellfish -> R.string.allergen_shellfish
        Allergen.Soy -> R.string.allergen_soy
    },
)

@Composable
private fun UnitSystem.label(): String = stringResource(
    when (this) {
        UnitSystem.Metric -> R.string.units_metric
        UnitSystem.Imperial -> R.string.units_imperial
    },
)

@Composable
private fun PricesCard(
    state: ProfileUiState,
    onRefreshRates: () -> Unit,
) {
    val region = state.region
    val liveRate = region?.let { state.rates?.rateFor(it.currency) }
    val rate = liveRate ?: region?.currencyRate ?: 1.0
    val rateText = String.format(Locale.getDefault(), "%.2f", rate)
    val updatedText = state.rates?.fetchedAtEpochMillis
        ?.takeIf { it > 0 }
        ?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.profile_prices_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.profile_prices_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (region != null) {
                Text(
                    text = stringResource(
                        if (liveRate != null) R.string.profile_prices_live
                        else R.string.profile_prices_bundled,
                        rateText,
                        region.currency,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                updatedText?.let {
                    Text(
                        text = stringResource(R.string.profile_prices_updated, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onRefreshRates,
                enabled = !state.ratesRefreshing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.ratesRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                }
                Text(
                    text = stringResource(
                        if (state.ratesRefreshing) R.string.profile_prices_refreshing
                        else R.string.profile_prices_refresh,
                    ),
                )
            }
            state.ratesError?.let { error ->
                Text(
                    text = stringResource(R.string.profile_prices_failed, error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(R.string.profile_prices_level_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ModelPickerCard(
    state: ProfileUiState,
    onSelectModel: (ChefModel) -> Unit,
    onDownloadModel: () -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onDeleteModel: () -> Unit,
    onRetryModel: () -> Unit,
    onDownloadRouter: () -> Unit,
    onDeleteRouter: () -> Unit,
    onDownloadEmbedder: () -> Unit,
    onDeleteEmbedder: () -> Unit,
) {
    val device = state.device
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.profile_ai_title),
                style = MaterialTheme.typography.titleMedium,
            )
            device?.let {
                Text(
                    text = stringResource(
                        R.string.profile_ai_device,
                        it.ramGb,
                        it.freeStorageGb,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.profile_ai_choose),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.model_wifi_only),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = state.wifiOnly,
                    onCheckedChange = onWifiOnlyChange,
                )
            }

            state.models.forEach { model ->
                val canRun = device?.let { model.fitsRam(it.totalRamBytes) } ?: true
                ModelRow(
                    model = model,
                    selected = model.id == state.modelSpec.id,
                    // Do not advertise a smaller tier than the one already
                    // installed: the recommendation then only reflects the
                    // temporary free space, not the device specs.
                    recommended = model.id == state.recommendedModelId &&
                        model.tier.ordinal >= state.modelSpec.tier.ordinal,
                    canRun = canRun,
                    onSelect = { onSelectModel(model) },
                )
            }

            when (val status = state.model) {
                is ModelStatus.Missing -> {
                    val hasSpace = state.canDownloadSelected
                    val hasRam = device?.let { state.modelSpec.fitsRam(it.totalRamBytes) } ?: true
                    if (!hasSpace) {
                        Text(
                            text = stringResource(R.string.profile_ai_no_space),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = onDownloadModel,
                        enabled = hasSpace && hasRam,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.profile_ai_download,
                                rememberFileSize(state.modelSpec.sizeBytes),
                            ),
                        )
                    }
                }

                is ModelStatus.Waiting -> {
                    Text(
                        text = stringResource(
                            if (status.needsWifi) R.string.model_waiting_wifi
                            else R.string.model_waiting_network,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is ModelStatus.Downloading -> {
                    LinearProgressIndicator(
                        progress = { status.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.profile_ai_downloading,
                            rememberFileSize(status.downloaded),
                            rememberFileSize(status.total),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                is ModelStatus.Ready -> {
                    Text(
                        text = stringResource(
                            R.string.profile_ai_ready,
                            state.modelSpec.displayName,
                            rememberFileSize(status.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(onClick = onDeleteModel, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.profile_ai_delete))
                    }
                }

                is ModelStatus.Failed -> {
                    Text(
                        text = stringResource(R.string.chef_model_failed, status.message.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetryModel, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chef_model_retry))
                    }
                }
            }

            Text(
                text = stringResource(R.string.profile_ai_one_at_a_time),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider()

            Text(
                text = stringResource(R.string.router_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.router_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (val router = state.routerModel) {
                is ModelStatus.Missing -> Button(
                    onClick = onDownloadRouter,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.router_download,
                            rememberFileSize(state.routerSizeBytes),
                        ),
                    )
                }

                is ModelStatus.Waiting -> Text(
                    text = stringResource(
                        if (router.needsWifi) R.string.model_waiting_wifi
                        else R.string.model_waiting_network,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is ModelStatus.Downloading -> {
                    LinearProgressIndicator(
                        progress = { router.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.profile_ai_downloading,
                            rememberFileSize(router.downloaded),
                            rememberFileSize(router.total),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                is ModelStatus.Ready -> {
                    Text(
                        text = stringResource(
                            R.string.router_ready,
                            state.routerName,
                            rememberFileSize(router.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(onClick = onDeleteRouter, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.router_delete))
                    }
                }

                is ModelStatus.Failed -> {
                    Text(
                        text = stringResource(R.string.chef_model_failed, router.message.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onDownloadRouter, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chef_model_retry))
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.embedder_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.embedder_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (val embedder = state.embedderModel) {
                is ModelStatus.Missing -> Button(
                    onClick = onDownloadEmbedder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            R.string.embedder_download,
                            rememberFileSize(state.embedderSizeBytes),
                        ),
                    )
                }

                is ModelStatus.Waiting -> Text(
                    text = stringResource(
                        if (embedder.needsWifi) R.string.model_waiting_wifi
                        else R.string.model_waiting_network,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                is ModelStatus.Downloading -> {
                    LinearProgressIndicator(
                        progress = { embedder.progress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(
                            R.string.profile_ai_downloading,
                            rememberFileSize(embedder.downloaded),
                            rememberFileSize(embedder.total),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                is ModelStatus.Ready -> {
                    Text(
                        text = stringResource(
                            R.string.embedder_ready,
                            state.embedderName,
                            rememberFileSize(embedder.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(onClick = onDeleteEmbedder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.embedder_delete))
                    }
                }

                is ModelStatus.Failed -> {
                    Text(
                        text = stringResource(R.string.chef_model_failed, embedder.message.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onDownloadEmbedder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chef_model_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelRow(
    model: ChefModel,
    selected: Boolean,
    recommended: Boolean,
    canRun: Boolean,
    onSelect: () -> Unit,
) {
    val border = if (selected) {
        Modifier.border(
            width = 2.dp,
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(16.dp),
        )
    } else {
        Modifier
    }
    Surface(
        onClick = onSelect,
        enabled = canRun,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                enabled = canRun,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (recommended) {
                        Text(
                            text = stringResource(R.string.profile_ai_recommended),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50),
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.profile_ai_size,
                        rememberFileSize(model.sizeBytes),
                        model.minRamGb,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = model.summaryText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!canRun) {
                    Text(
                        text = stringResource(R.string.profile_ai_needs_ram, model.minRamGb),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChefModel.summaryText(): String = stringResource(
    when (tier) {
        ModelTier.LITE -> R.string.model_tier_lite_summary
        ModelTier.BALANCED -> R.string.model_tier_balanced_summary
        ModelTier.QUALITY -> R.string.model_tier_quality_summary
    },
)

@Composable
private fun CityField(
    city: String,
    suggestions: List<String>,
    onCitySelected: (String) -> Unit,
) {
    var text by remember(city) { mutableStateOf(city) }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        trailingIcon = {
            TextButton(
                onClick = { onCitySelected(text.trim()) },
                enabled = text.isNotBlank() && text.trim() != city,
            ) {
                Text(stringResource(R.string.profile_city_save))
            }
        },
    )
    if (suggestions.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            suggestions.forEach { suggestion ->
                FilterChip(
                    selected = suggestion == city,
                    onClick = {
                        text = suggestion
                        onCitySelected(suggestion)
                    },
                    label = { Text(suggestion) },
                )
            }
        }
    }
}

@Composable
private fun ProfileMessage.toText(): String = when (this) {
    ProfileMessage.Detected -> stringResource(R.string.profile_message_detected)
    ProfileMessage.PermissionDenied -> stringResource(R.string.profile_message_denied)
    ProfileMessage.Unavailable -> stringResource(R.string.profile_message_unavailable)
}
