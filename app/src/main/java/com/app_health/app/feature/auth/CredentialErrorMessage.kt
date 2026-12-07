package com.app_health.app.feature.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.app_health.app.core.network.ApiFailure
import com.app_health.app.core.network.toUserMessage
import retrofit2.HttpException

/** Cancellation can also be returned by the Google provider after account selection. */
fun googleCredentialErrorMessage(error: Exception): String = when (error) {
    is GetCredentialCancellationException -> "Đăng nhập Google chưa hoàn tất vì cửa sổ xác thực đã đóng. Hãy thử lại; nếu lặp lại sau khi chọn tài khoản, cần kiểm tra cấu hình Google của bản APK."
    is NoCredentialException -> "Chưa có tài khoản Google khả dụng. Kiểm tra tài khoản và Google Play services trên thiết bị."
    is GetCredentialException -> "Không thể đăng nhập Google. Cần kiểm tra Web Client ID, Android OAuth Client và SHA-1 của bản APK."
    else -> error.toUserMessage()
}

/** Credential-specific messages; never include submitted passwords or echo validation input. */
fun credentialErrorMessage(error: Exception): String {
    val status = when (error) { is HttpException -> error.code(); is ApiFailure -> error.statusCode; else -> null }
    return when (status) {
        401 -> "Email hoặc mật khẩu không đúng. Vui lòng kiểm tra lại."
        403 -> "Tài khoản chưa được phép đăng nhập. Vui lòng liên hệ quản trị viên."
        409 -> "Email này đã có tài khoản. Hãy đăng nhập bằng phương thức đã đăng ký."
        422 -> "Thông tin chưa được máy chủ chấp nhận. Kiểm tra email, họ tên và quy tắc mật khẩu."
        else -> error.toUserMessage()
    }
}
