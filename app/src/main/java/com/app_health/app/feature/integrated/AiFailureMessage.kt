package com.app_health.app.feature.integrated

/** Old history has only HTTP codes; new history also contains a safe server explanation. */
internal fun aiFailureMessage(statusCode: Int?, serverMessage: String? = null): String =
    serverMessage?.takeIf { it.isNotBlank() } ?: when (statusCode) {
        429 -> "Bạn đã gửi nhiều yêu cầu AI. Hãy đợi một phút rồi thử lại."
        503 -> "Dịch vụ AI chưa sẵn sàng. Quản trị viên cần kiểm tra cấu hình và hạn mức trên server."
        504 -> "Dịch vụ AI phản hồi quá lâu. Vui lòng thử lại sau."
        else -> "AI chưa trả về kết quả hợp lệ${statusCode?.let { " (HTTP $it)" } ?: ""}. Vui lòng thử lại."
    }
