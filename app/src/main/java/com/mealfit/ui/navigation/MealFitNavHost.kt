package com.mealfit.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.mealfit.ui.screens.discover.DiscoverScreen
import com.mealfit.ui.screens.pantry.PantryScreen
import com.mealfit.ui.screens.plan.PlanScreen
import com.mealfit.ui.screens.profile.ProfileScreen
import com.mealfit.ui.screens.shopping.ShoppingScreen

@Composable
fun MealFitNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = PantryRoute,
        modifier = modifier,
    ) {
        composable<PantryRoute> { PantryScreen() }
        composable<DiscoverRoute> { DiscoverScreen() }
        composable<PlanRoute> { PlanScreen() }
        composable<ShoppingRoute> { ShoppingScreen() }
        composable<ProfileRoute> { ProfileScreen() }
    }
}
