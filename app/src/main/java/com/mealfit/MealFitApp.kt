package com.mealfit

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.mealfit.di.AppContainer

class MealFitApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context).build()
        }
    }
}
