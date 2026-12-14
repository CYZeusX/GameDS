package com.infinovus.gameds.platform

import android.content.Context

object AndroidAppContext {
    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context {
        return checkNotNull(appContext) {
            "AndroidAppContext.initialize(context) must be called before accessing platform drivers."
        }
    }
}
