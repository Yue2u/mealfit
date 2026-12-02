package com.mealfit.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector
import com.mealfit.R
import kotlinx.serialization.Serializable

@Serializable
data object PantryRoute

@Serializable
data object DiscoverRoute

@Serializable
data object PlanRoute

@Serializable
data object ShoppingRoute

@Serializable
data object ProfileRoute

@Serializable
data class RecipeRoute(val id: String)

@Serializable
data class ChefRoute(val id: String)

/**
 * Bottom-navigation destinations. Order defines the tab order.
 */
enum class TopLevelDestination(
    val route: Any,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Pantry(PantryRoute, R.string.nav_pantry, Icons.Filled.Home),
    Discover(DiscoverRoute, R.string.nav_discover, Icons.Filled.Search),
    Plan(PlanRoute, R.string.nav_plan, Icons.Filled.DateRange),
    Shopping(ShoppingRoute, R.string.nav_shopping, Icons.Filled.ShoppingCart),
    Profile(ProfileRoute, R.string.nav_profile, Icons.Filled.Person),
}
