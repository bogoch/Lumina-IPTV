package com.example.viewmodel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OverlayLoadingTest {

    private val state = MutableStateFlow<DetailOverlayState>(DetailOverlayState.None)
    private fun result(text: String) = DetailOverlayState.Error(text)

    @Test
    fun showsTheResultWhileStillLoading() = runTest {
        state.showLoaded(DetailOverlayState.Loading("סרט", "a")) { result("a") }
        assertEquals(result("a"), state.value)
    }

    @Test
    fun closedScreenDoesNotPopBack() = runTest {
        val reply = CompletableDeferred<DetailOverlayState>()
        launch { state.showLoaded(DetailOverlayState.Loading("סרט", "a")) { reply.await() } }
        runCurrent()
        assertEquals(DetailOverlayState.Loading("סרט", "a"), state.value)
        state.value = DetailOverlayState.None
        reply.complete(result("a"))
        runCurrent()
        assertEquals(DetailOverlayState.None, state.value)
    }

    @Test
    fun lateReplyDoesNotReplaceAnotherItemWithTheSameName() = runTest {
        val reply = CompletableDeferred<DetailOverlayState>()
        launch { state.showLoaded(DetailOverlayState.Loading("סרט", "a")) { reply.await() } }
        runCurrent()
        state.value = DetailOverlayState.Loading("סרט", "b")
        reply.complete(result("a"))
        runCurrent()
        assertEquals(DetailOverlayState.Loading("סרט", "b"), state.value)
    }
}
