package com.micon.app

import android.app.Application

/**
 * The Application object: Android creates it once, before any screen.
 * It holds the [AppContainer] with the app's shared objects.
 */
class MicOnApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
