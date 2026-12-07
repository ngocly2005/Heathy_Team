package com.app_health.app.feature.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.app_health.app.core.network.apiErrorMessage
import org.junit.Assert.*
import org.junit.Test

class GoogleCredentialErrorTest {
    @Test fun chooserClosingDoesNotSilentlyEraseFeedbackOrEchoSdkDetails() {
        val message = googleCredentialErrorMessage(GetCredentialCancellationException("CANARY provider detail"))
        assertTrue(message.contains("chưa hoàn tất"))
        assertFalse(message.contains("CANARY"))
        assertTrue(googleCredentialErrorMessage(NoCredentialException()).contains("Google Play services"))
    }

    @Test fun existingPasswordAccountsGetLinkingInstructionsInVietnamese() {
        val body = """{"detail":"Email already registered; sign in with your password, then link Google in Account security"}"""
        assertTrue(apiErrorMessage(409, body).contains("liên kết Google"))
        assertTrue(apiErrorMessage(401, """{"detail":"Invalid Google ID token"}""").contains("Web Client ID"))
    }
}
