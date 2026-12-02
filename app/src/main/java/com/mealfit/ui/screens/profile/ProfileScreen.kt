package com.mealfit.ui.screens.profile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelTier
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.domain.location.Region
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
        onRefreshRates = viewModel::refreshRates,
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
    onRefreshRates: () -> Unit,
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
                    CityPicker(
                        cities = region.cities,
                        selectedCity = state.city,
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
        )
    }
}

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
private fun CityPicker(
    cities: List<String>,
    selectedCity: String,
    onCitySelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(selectedCity)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            cities.forEach { city ->
                DropdownMenuItem(
                    text = { Text(city) },
                    onClick = {
                        expanded = false
                        onCitySelected(city)
                    },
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
