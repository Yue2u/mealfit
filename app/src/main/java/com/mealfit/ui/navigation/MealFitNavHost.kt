package com.mealfit.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.mealfit.ui.screens.discover.DiscoverScreen
import com.mealfit.ui.screens.chef.ChefScreen
import com.mealfit.ui.screens.pantry.PantryScreen
import com.mealfit.ui.screens.plan.PlanScreen
import com.mealfit.ui.screens.profile.ProfileScreen
import com.mealfit.ui.screens.recipe.RecipeScreen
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
        composable<DiscoverRoute> {
            DiscoverScreen(
                onRecipeClick = { id -> navController.navigate(RecipeRoute(id)) },
            )
        }
        composable<PlanRoute> {
            PlanScreen(
                onRecipeClick = { id -> navController.navigate(RecipeRoute(id)) },
            )
        }
        composable<ShoppingRoute> { ShoppingScreen() }
        composable<ProfileRoute> { ProfileScreen() }
        composable<RecipeRoute> { entry ->
            val route = entry.toRoute<RecipeRoute>()
            RecipeScreen(
                recipeId = route.id,
                onBack = { navController.popBackStack() },
                onAskChef = { navController.navigate(ChefRoute(route.id)) },
            )
        }
        composable<ChefRoute> { entry ->
            val route = entry.toRoute<ChefRoute>()
            ChefScreen(
                recipeId = route.id,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
