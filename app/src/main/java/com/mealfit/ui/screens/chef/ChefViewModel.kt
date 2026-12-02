package com.mealfit.ui.screens.chef

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mealfit.data.ai.LocalChefEngine
import com.mealfit.data.ai.ModelManager
import com.mealfit.data.nutrition.NutritionRepository
import com.mealfit.data.pricing.PriceRepository
import com.mealfit.data.repository.RecipeRepository
import com.mealfit.data.settings.SettingsRepository
import com.mealfit.domain.ai.ChefEngineState
import com.mealfit.domain.ai.ChefModel
import com.mealfit.domain.ai.ChefPrompt
import com.mealfit.domain.ai.HeuristicChef
import com.mealfit.domain.ai.ModelCatalog
import com.mealfit.domain.ai.ModelStatus
import com.mealfit.domain.model.Recipe
import com.mealfit.domain.nutrition.NutritionCalculator
import com.mealfit.domain.nutrition.RecipeNutrition
import com.mealfit.domain.pricing.PriceCalculator
import com.mealfit.domain.pricing.RecipeCost
import com.mealfit.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

enum class ChefSource {
    Model,
    Heuristic,
}

data class ChefMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val source: ChefSource? = null,
)

data class ChefUiState(
    val recipeName: String? = null,
    val messages: List<ChefMessage> = emptyList(),
    val input: String = "",
    val busy: Boolean = false,
    val model: ModelStatus = ModelStatus.Missing,
    val modelSpec: ChefModel = ModelCatalog.lite,
    val engine: ChefEngineState = ChefEngineState(),
    val isReady: Boolean = false,
)

private data class ChefData(
    val recipe: Recipe,
    val nutrition: RecipeNutrition?,
    val cost: RecipeCost?,
)

private data class ChatState(
    val messages: List<ChefMessage>,
    val input: String,
    val busy: Boolean,
)

private data class EngineUi(
    val model: ModelStatus,
    val modelSpec: ChefModel,
    val engine: ChefEngineState,
)

class ChefViewModel(
    repository: RecipeRepository,
    nutritionRepository: NutritionRepository,
    priceRepository: PriceRepository,
    settingsRepository: SettingsRepository,
    private val modelManager: ModelManager,
    private val chefEngine: LocalChefEngine,
    recipeId: String,
) : ViewModel() {

    private val heuristic = HeuristicChef()
    private val nutritionCalculator = NutritionCalculator()
    private val priceCalculator = PriceCalculator()

    private val tables = MutableStateFlow<Tables?>(null)
    private val messages = MutableStateFlow<List<ChefMessage>>(emptyList())
    private val input = MutableStateFlow("")
    private val busy = MutableStateFlow(false)
    private val nextId = AtomicLong(1)

    private val data = combine(
        repository.observeRecipe(recipeId),
        tables,
        settingsRepository.settings,
        priceRepository.rates,
    ) { recipe, tables, settings, rates ->
        if (recipe == null || tables == null) {
            null
        } else {
            ChefData(
                recipe = recipe,
                nutrition = nutritionCalculator.perServing(recipe, tables.nutrition),
                cost = priceCalculator.perServing(
                    recipe,
                    tables.prices.localized(
                        region = settings.region,
                        rateOverride = rates?.rateFor(settings.region.currency),
                    ),
                    tables.nutrition,
                ),
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    private val chat = combine(messages, input, busy) { messages, input, busy ->
        ChatState(messages, input, busy)
    }

    private val engineUi = combine(
        modelManager.status,
        modelManager.selected,
        chefEngine.state,
    ) { model, modelSpec, engine ->
        EngineUi(model, modelSpec, engine)
    }

    val uiState: StateFlow<ChefUiState> = combine(data, chat, engineUi) { data, chat, engine ->
        ChefUiState(
            recipeName = data?.recipe?.name,
            messages = chat.messages,
            input = chat.input,
            busy = chat.busy,
            model = engine.model,
            modelSpec = engine.modelSpec,
            engine = engine.engine,
            isReady = data != null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChefUiState(),
    )

    init {
        viewModelScope.launch {
            tables.value = Tables(
                nutrition = nutritionRepository.table(),
                prices = priceRepository.table(),
            )
        }
        viewModelScope.launch {
            modelManager.status.collect { status ->
                if (status is ModelStatus.Ready) {
                    val path = modelManager.modelPath()
                    if (path != null) chefEngine.ensureLoaded(path)
                }
            }
        }
    }

    fun onInputChange(value: String) {
        input.value = value
    }

    fun send(question: String, language: String) {
        val text = question.trim()
        if (text.isEmpty() || busy.value) return
        input.value = ""
        addMessage(fromUser = true, text = text)
        busy.value = true
        viewModelScope.launch {
            try {
                val snapshot = data.value
                if (snapshot == null) {
                    addMessage(
                        fromUser = false,
                        text = if (language.startsWith("ru")) {
                            "Рецепт ещё загружается, попробуйте через секунду."
                        } else {
                            "The recipe is still loading, try again in a second."
                        },
                    )
                    return@launch
                }

                val path = modelManager.modelPath()
                val useModel = path != null && chefEngine.ensureLoaded(path)
                if (!useModel) {
                    addMessage(
                        fromUser = false,
                        text = heuristic.answer(
                            recipe = snapshot.recipe,
                            nutrition = snapshot.nutrition,
                            cost = snapshot.cost,
                            question = text,
                            language = language,
                        ),
                        source = ChefSource.Heuristic,
                    )
                    return@launch
                }

                val messageId = addMessage(
                    fromUser = false,
                    text = "",
                    source = ChefSource.Model,
                )
                try {
                    chefEngine.generate(
                        systemPrompt = ChefPrompt.system(language),
                        userPrompt = ChefPrompt.user(
                            recipe = snapshot.recipe,
                            nutrition = snapshot.nutrition,
                            cost = snapshot.cost,
                            question = text,
                        ),
                    ) { partial ->
                        updateMessage(messageId, partial, ChefSource.Model)
                    }
                } catch (error: Throwable) {
                    updateMessage(
                        id = messageId,
                        text = heuristic.answer(
                            recipe = snapshot.recipe,
                            nutrition = snapshot.nutrition,
                            cost = snapshot.cost,
                            question = text,
                            language = language,
                        ),
                        source = ChefSource.Heuristic,
                    )
                }
            } finally {
                busy.value = false
            }
        }
    }

    fun downloadModel() = modelManager.download()

    fun deleteModel() {
        modelManager.delete()
        messages.update { current ->
            current.filterNot { it.source == ChefSource.Model }
        }
    }

    fun refreshModel() = modelManager.download()

    override fun onCleared() {
        chefEngine.unload()
        super.onCleared()
    }

    private fun addMessage(
        fromUser: Boolean,
        text: String,
        source: ChefSource? = null,
    ): Long {
        val id = nextId.getAndIncrement()
        messages.update { current ->
            current + ChefMessage(id = id, fromUser = fromUser, text = text, source = source)
        }
        return id
    }

    private fun updateMessage(id: Long, text: String, source: ChefSource?) {
        messages.update { current ->
            current.map { message ->
                if (message.id == id) message.copy(text = text, source = source) else message
            }
        }
    }

    private data class Tables(
        val nutrition: com.mealfit.domain.nutrition.NutritionTable,
        val prices: com.mealfit.domain.pricing.PriceTable,
    )

    companion object {
        fun factory(recipeId: String) = appViewModelFactory { container ->
            ChefViewModel(
                repository = container.recipeRepository,
                nutritionRepository = container.nutritionRepository,
                priceRepository = container.priceRepository,
                settingsRepository = container.settingsRepository,
                modelManager = container.modelManager,
                chefEngine = container.chefEngine,
                recipeId = recipeId,
            )
        }
    }
}
