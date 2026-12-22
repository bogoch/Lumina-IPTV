package com.example.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteOrderTest {
    private val order = listOf("a", "b", "c", "d")

    @Test
    fun movesOneStep() {
        assertEquals(listOf("b", "a", "c", "d"), FavoriteOrder.move(order, order.toSet(), "b", up = true))
        assertEquals(listOf("a", "c", "b", "d"), FavoriteOrder.move(order, order.toSet(), "b", up = false))
        assertNull(FavoriteOrder.move(order, order.toSet(), "a", up = true))
        assertNull(FavoriteOrder.move(order, order.toSet(), "x", up = true))
    }

    @Test
    fun aHiddenFavouriteStaysInTheSharedOrderAndIsSteppedOver() {
        assertEquals(listOf("c", "a", "b", "d"), FavoriteOrder.move(order, setOf("a", "c", "d"), "c", up = true))
        assertNull(FavoriteOrder.move(order, setOf("b", "c", "d"), "b", up = true))
    }
}
