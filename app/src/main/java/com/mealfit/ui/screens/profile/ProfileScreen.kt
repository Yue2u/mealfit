package com.mealfit.ui.screens.profile

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.ai.ModelSpec
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.domain.location.Region
import com.mealfit.ui.common.rememberFileSize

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
        onDownloadModel = viewModel::downloadModel,
        onDeleteModel = viewModel::deleteModel,
        onRetryModel = viewModel::retryModel,
    )
}

@Composable
private fun ProfileContent(
    state: ProfileUiState,
    onRegionSelected: (Region) -> Unit,
    onCitySelected: (String) -> Unit,
    onDetect: () -> Unit,
    onMessageShown: () -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onRetryModel: () -> Unit,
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

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.profile_prices_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }

        ModelCard(
            status = state.model,
            onDownload = onDownloadModel,
            onRetry = onRetryModel,
            onDelete = onDeleteModel,
        )
    }
}

@Composable
private fun ModelCard(
    status: ModelStatus,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.profile_ai_title),
                style = MaterialTheme.typography.titleMedium,
            )
            when (status) {
                is ModelStatus.Missing -> {
                    Text(
                        text = stringResource(R.string.profile_ai_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(
                                R.string.profile_ai_download,
                                rememberFileSize(ModelSpec.SIZE_BYTES),
                            ),
                        )
                    }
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
                            ModelSpec.DISPLAY_NAME,
                            rememberFileSize(status.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.profile_ai_delete))
                    }
                }

                is ModelStatus.Failed -> {
                    Text(
                        text = stringResource(R.string.chef_model_failed, status.message.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chef_model_retry))
                    }
                }
            }
        }
    }
}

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
