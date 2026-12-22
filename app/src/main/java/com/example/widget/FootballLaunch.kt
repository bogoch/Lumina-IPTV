package com.example.widget

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A tap on the widget, waiting for the signed-in screen to open the football center. */
object FootballLaunch {
    const val ACTION_OPEN_FOOTBALL = "com.example.action.OPEN_FOOTBALL"

    private val _requested = MutableStateFlow(false)
    val requested: StateFlow<Boolean> = _requested.asStateFlow()

    /** True when [intent] was the widget's. MainActivity is exported, so the token is checked. */
    fun handle(intent: Intent?, expectedToken: String, tokenExtra: String): Boolean {
        if (intent?.action != ACTION_OPEN_FOOTBALL || intent.getStringExtra(tokenExtra) != expectedToken) return false
        _requested.value = true
        return true
    }

    fun consume() {
        _requested.value = false
    }
}
