# APK 0.1.1: cập nhật và kiểm tra 5 lỗi deploy

Máy học sinh đã có repo tại `D:\project-capstone\frontend`; backend đã deploy.
Làm theo [runbook 5 tính năng của backend](https://github.com/ngocly2005/App_Heathy_BE/blob/codex/railway-demo-setup/docs/RAILWAY_FIX_5_FEATURES_STUDENT.md)
hoặc mở file `D:\project-capstone\backend\docs\RAILWAY_FIX_5_FEATURES_STUDENT.md` sau pull.

Thứ tự: cập nhật hai repo → deploy **commit API mới nhất** → chạy chẩn đoán chỉ đọc
trong API, xác nhận DB `apphealth_l18_import` → cấu hình Google/Resend/Groq →
build/ký/cài APK 0.1.1 → kiểm tra 5 luồng và dữ liệu cloud.

## Đăng nhập Google

API và `frontend\local.properties` phải dùng cùng **Web Client ID**.
Android OAuth client phải dùng package `com.app_health.app` và SHA-1 của
`D:\apphealth-signing\apphealth-release.jks`, alias `apphealth`.
SHA-1 release khác debug và khác SSH fingerprint. Xem mục 3 runbook cho lệnh đọc
certificate và hướng dẫn tài khoản mật khẩu cần liên kết Google.

APK mới hiện thông báo khi trình xác thực đóng; Logcat lọc
`package:com.app_health.app tag:HealthGoogle` cho biết giai đoạn lỗi. Log không ghi
token/email/body. Việc thêm log không tự đăng ký OAuth client trên Google Cloud.

## Quên mật khẩu

Railway Free/Trial/Hobby cần email qua HTTPS; backend đã hỗ trợ Resend.
Thiết lập `MAIL_PROVIDER`, `RESEND_API_KEY`, `MAIL_FROM_EMAIL` trong **API service**,
không trong APK/DB. Sender thử `resend.dev` chỉ gửi đến chủ tài khoản Resend;
gửi email khác cần domain đã xác minh. Mục 4 runbook có bước nhận/đổi mã thực tế.

## Chat tư vấn bữa ăn

Backend bỏ tham số reasoning ép cho mọi model, phân loại lỗi provider; prompt chat
yêu cầu tất cả nội dung hiển thị bằng tiếng Việt. Tin nhắn lịch sử cũ không tự dịch.
APK hiển thị thông báo an toàn server đã lưu sau khi đối chiếu lịch sử lỗi.
Chạy probe ở mục 5 runbook để kiểm tra key/model/quota trên server.

## Chụp/chọn ảnh

Phân tích ảnh dùng vision model; chat chạy được chưa chứng minh vision chạy được.
APK mới giữ nguyên nhân lỗi khi lấy lại kết quả thay cho thông báo chung.
Phân tích xong cần **Lưu vào nhật ký** để tạo `food_logs`; không tự tạo `foods`.
Prompt ảnh tiếng Việt đã được sửa ở backend trước đợt này và được giữ lại.

## Dữ liệu đăng ký, món riêng và vận động

Xem `users`, `user_foods`, `activity_logs` của `apphealth_l18_import` tương ứng.
`foods`/`activity_types` là danh mục khác. Code hiện có gọi API ghi thật; test
backend xác nhận commit qua DB session mới. Mục 8 runbook hướng dẫn đối chiếu
API chạy đúng DB và SQL trước/sau; Docker local không tự đồng bộ với cloud.

## Build lại APK

Pull branch `codex/railway-demo-setup`, giữ `local.properties` và keystore của mình.
Gradle JDK 21, hai biến URL trong local.properties:

```properties
HEALTH_API_BASE_URL=https://appheathybe-production.up.railway.app/
HEALTH_API_RELEASE_BASE_URL=https://appheathybe-production.up.railway.app/
```

Điền Web Client ID đúng → Sync → Generate Signed App Bundle or APK → APK →
chọn **keystore cũ**, alias `apphealth` → release. Locate đúng APK mới, kiểm tra
certificate bằng `apksigner` theo mục 7 runbook, copy/cài cập nhật trên điện thoại.
App info phải hiện **0.1.1**, versionCode **2**; redeploy backend không thay APK cũ.
