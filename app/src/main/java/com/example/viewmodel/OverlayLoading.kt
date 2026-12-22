package com.example.viewmodel

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Shows [loading], then what [load] returns, but only if [loading] is still what is shown: a
 * screen the viewer already closed (or replaced with another item) must not pop back.
 */
internal suspend fun <T> MutableStateFlow<T>.showLoaded(loading: T, load: suspend () -> T) {
    value = loading
    compareAndSet(loading, load())
}
