package com.app_health.app.core.network

import com.google.gson.JsonParser
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class ApiFailure(val statusCode: Int, message: String) : IOException(message)

/** Handles FastAPI detail as a string or as a list of validation errors. */
fun apiErrorMessage(statusCode: Int, errorBody: String?): String {
    val detail = runCatching {
        val value = JsonParser.parseString(errorBody ?: "{}").asJsonObject.get("detail")
        when {
            value == null || value.isJsonNull -> null
            value.isJsonPrimitive -> value.asString
            value.isJsonArray -> value.asJsonArray.mapNotNull { entry ->
                val error = entry.takeIf { it.isJsonObject }?.asJsonObject
                error?.get("msg")?.takeIf { it.isJsonPrimitive }?.asString
            }.distinct().joinToString("\n").takeIf { it.isNotBlank() }
            else -> null
        }
    }.getOrNull()
    val localized = when (detail) {
        "Configure GOOGLE_WEB_CLIENT_ID first" -> "Máy chủ chưa cấu hình đăng nhập Google. Vui lòng liên hệ quản trị viên."
        "Invalid Google ID token" -> "Máy chủ không chấp nhận thông tin Google. Cần kiểm tra Web Client ID của APK và server có trùng nhau không."
        "Google sign-in unavailable" -> "Máy chủ chưa xác minh được tài khoản với Google. Vui lòng thử lại sau."
        "Email already registered; sign in with your password, then link Google in Account security" ->
            "Email này đã có tài khoản mật khẩu. Hãy đăng nhập bằng mật khẩu, rồi liên kết Google trong bảo mật tài khoản."
        "Password reset email is not configured" -> "Máy chủ chưa cấu hình gửi email đặt lại mật khẩu. Vui lòng liên hệ quản trị viên."
        "Create a health profile first" -> "Bạn cần hoàn tất hồ sơ thể chất trước khi sử dụng tính năng này."
        else -> detail
    }
    return localized?.takeIf { it.isNotBlank() } ?: when (statusCode) {
        401 -> "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại."
        403 -> "Bạn không có quyền thực hiện thao tác này."
        404 -> "Không tìm thấy dữ liệu."
        409 -> "Dữ liệu đã thay đổi hoặc bị trùng. Vui lòng tải lại."
        422 -> "Thông tin gửi lên chưa hợp lệ."
        429 -> "Có quá nhiều yêu cầu. Vui lòng thử lại sau."
        in 500..599 -> "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
        else -> "Không thể hoàn thành yêu cầu (HTTP $statusCode)."
    }
}

fun Throwable.toUserMessage(): String = when (this) {
    is CancellationException -> throw this
    is ApiFailure -> message ?: "Yêu cầu thất bại."
    is HttpException -> apiErrorMessage(code(), runCatching { response()?.errorBody()?.string() }.getOrNull())
    is JsonParseException, is MalformedJsonException -> "Dữ liệu máy chủ trả về chưa hợp lệ. Vui lòng thử tải lại."
    is RequestNotSentIOException -> "Yêu cầu chưa được gửi tới máy chủ. ${cause?.toUserMessage() ?: "Kiểm tra kết nối rồi thử lại."}"
    is UnknownHostException -> "Không tìm thấy địa chỉ máy chủ. Kiểm tra mạng và địa chỉ backend rồi thử lại."
    is ConnectException -> "Không mở được kết nối tới máy chủ. Kiểm tra backend đã chạy, địa chỉ và cổng kết nối."
    is SocketTimeoutException -> "Máy chủ phản hồi quá lâu. Kiểm tra mạng và thử lại sau."
    is SSLException -> "Không thiết lập được kết nối bảo mật. Kiểm tra HTTPS và chứng chỉ của máy chủ."
    is IOException -> "Không kết nối được máy chủ. Kiểm tra mạng và địa chỉ backend rồi thử lại."
    else -> "Không thể xử lý dữ liệu. Vui lòng thử lại."
}
