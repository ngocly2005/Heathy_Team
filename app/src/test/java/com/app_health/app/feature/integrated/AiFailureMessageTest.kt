package com.app_health.app.feature.integrated

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class AiFailureMessageTest {
    @Test fun reconciledHistoryKeepsTheServersExplanation() {
        val json = """{"id":1,"question":"Bữa tối","response":null,"status":"error","error_code":503,"created_at":"2026-12-07","error_message":"Dịch vụ AI đang hết hạn mức."}"""
        val row = Gson().fromJson(json, ChatHistoryDto::class.java)
        assertNull(row.response)
        assertEquals("Dịch vụ AI đang hết hạn mức.", aiFailureMessage(row.error_code, row.error_message))
        val photo = Gson().fromJson("""{"id":2,"status":"error","analysis":null,"error_code":504,"request_id":"test"}""", PhotoHistoryDto::class.java)
        assertNull(photo.analysis)
        assertTrue(aiFailureMessage(photo.error_code, photo.error_message).contains("quá lâu"))
    }

    @Test fun legacyHistoryStillHasAUsefulFallback() {
        assertTrue(aiFailureMessage(429).contains("một phút"))
        assertTrue(aiFailureMessage(503).contains("cấu hình"))
        assertTrue(aiFailureMessage(502).contains("HTTP 502"))
    }
}
