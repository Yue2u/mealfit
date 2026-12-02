package com.mealfit.ui.screens.chef

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mealfit.R
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.ui.common.rememberFileSize

@Composable
fun ChefScreen(
    recipeId: String,
    onBack: () -> Unit,
) {
    val viewModel: ChefViewModel = viewModel(
        factory = remember(recipeId) { ChefViewModel.factory(recipeId) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0].language

    ChefContent(
        state = state,
        language = language,
        onBack = onBack,
        onInputChange = viewModel::onInputChange,
        onSend = { question -> viewModel.send(question, language) },
        onDownload = viewModel::downloadModel,
        onRetryDownload = viewModel::refreshModel,
    )
}

@Composable
private fun ChefContent(
    state: ChefUiState,
    language: String,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onDownload: () -> Unit,
    onRetryDownload: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lastMessage = state.messages.lastOrNull()
    val suggestions = suggestionPrompts()

    LaunchedEffect(state.messages.size, lastMessage?.text) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.recipe_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.chef_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                state.recipeName?.let { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        ModelCard(
            status = state.model,
            modelSpec = state.modelSpec,
            loading = state.engine.loading,
            error = state.engine.error,
            onDownload = onDownload,
            onRetry = onRetryDownload,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "intro") {
                    Text(
                        text = stringResource(R.string.chef_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(
                    items = suggestions,
                    key = { it },
                ) { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = { onSend(prompt) },
                        label = { Text(prompt) },
                    )
                }
            }

            items(items = state.messages, key = { it.id }) { message ->
                MessageBubble(message = message)
            }

            if (state.busy && state.messages.lastOrNull()?.text.isNullOrBlank()) {
                item(key = "thinking") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.chef_thinking),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                placeholder = { Text(stringResource(R.string.chef_input_hint)) },
            )
            IconButton(
                onClick = { onSend(state.input) },
                enabled = state.input.isNotBlank() && !state.busy && state.isReady,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.chef_send),
                )
            }
        }
    }
}

@Composable
private fun ModelCard(
    status: ModelStatus,
    modelSpec: ChefModel,
    loading: Boolean,
    error: String?,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.chef_model_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = modelSpec.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (status) {
                is ModelStatus.Missing -> {
                    Text(
                        text = stringResource(R.string.chef_model_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(
                                R.string.chef_model_download,
                                rememberFileSize(modelSpec.sizeBytes),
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
                            R.string.chef_model_downloading,
                            rememberFileSize(status.downloaded),
                            rememberFileSize(status.total),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                is ModelStatus.Ready -> {
                    Text(
                        text = stringResource(
                            R.string.chef_model_ready,
                            rememberFileSize(status.sizeBytes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (loading) {
                        Text(
                            text = stringResource(R.string.chef_model_loading),
                            style = MaterialTheme.typography.bodySmall,
                        )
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
            if (status !is ModelStatus.Ready && !loading && error == null) {
                Text(
                    text = stringResource(R.string.chef_offline_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChefMessage) {
    val isUser = message.fromUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.fillMaxWidth(0.9f),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isUser && message.source != null) {
                    Text(
                        text = stringResource(
                            if (message.source == ChefSource.Model) {
                                R.string.chef_source_model
                            } else {
                                R.string.chef_source_offline
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = message.text.ifBlank { "…" },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun suggestionPrompts(): List<String> = listOf(
    stringResource(R.string.chef_suggest_replace),
    stringResource(R.string.chef_suggest_kcal),
    stringResource(R.string.chef_suggest_cost),
    stringResource(R.string.chef_suggest_scale),
)
