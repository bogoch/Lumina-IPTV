package com.example.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreErrorHandlerTest {

    @Test
    fun theLogLineDoesNotNameTheUser() {
        val error = IllegalStateException("No document to update: projects/p/documents/users/madeUpUid1/playlists/a")
        handleFirestoreError(error, OperationType.UPDATE, "users/madeUpUid1/playlists/a")
        val line = ShadowLog.getLogsForTag("FirestoreError").single().msg
        assertFalse(line.contains("madeUpUid1"))
        assertFalse(line.contains("email"))
        assertTrue(line.contains("No document to update") && line.contains("update"))
        assertEquals("users/***/playlists/a", withoutUserId("users/madeUpUid1/playlists/a"))
    }
}
