# Ảnh món trong nhật ký và APK 0.1.2 — 08/12/2026

Thẻ món trong Nhật ký và các món gần đây ở Trang chủ trước đây chỉ vẽ icon cố
định; danh sách món thì đã tải ảnh từ API. Bản sửa dùng chung bộ tải ảnh có xác
thực cho cả ba nơi. Món cá nhân ghi mới giữ thêm ID nguồn ở backend để tải đúng
ảnh, không ghép tên món. Ảnh tải tối đa 3 request đồng thời.

**Phải deploy backend mới với migration `20261208_0017` trước**, sau đó mới dùng
APK **0.1.2**, versionCode **3**. Hướng dẫn đầy đủ, gồm kiểm tra DB import và
Pre-deploy, nằm tại
[runbook backend](https://github.com/ngocly2005/App_Heathy_BE/blob/codex/railway-demo-setup/docs/DIARY_FOOD_IMAGES_20261208.md).
Không cần đổi key, URL hoặc import lại database. Dữ liệu Docker local vẫn độc lập.

Trên Railway, **App_Heathy_BE → Settings → Deploy → Pre-deploy Command**:

```text
python -m alembic upgrade head
```

Sau khi deploy commit backend mới, kiểm tra current và heads cùng
`20261208_0017`, API thực sự dùng database **`apphealth_l18_import`**.

Trên máy học sinh, lưu thay đổi riêng trước khi pull và dừng nếu Git báo lỗi:

```powershell
git -C 'D:\project-capstone\frontend' status --short --branch
git -C 'D:\project-capstone\frontend' switch codex/railway-demo-setup
git -C 'D:\project-capstone\frontend' pull --ff-only origin codex/railway-demo-setup
```

Mở repo frontend trong Android Studio → Sync Gradle. Giữ API URL Railway và
Google Web Client ID trong `local.properties`. Build → **Generate Signed App
Bundle or APK → APK → release**, dùng lại keystore
`D:\apphealth-signing\apphealth-release.jks`, alias `apphealth`. Cài APK cập nhật
lên điện thoại bằng cùng chữ ký. Không gỡ app để xử lý lỗi ảnh.

Kiểm tra Apple đã có trong nhật ký cũ, các món gần đây ở Trang chủ và thêm một
món mới có ảnh rồi mở lại app. Tạo món cá nhân có ảnh rồi thêm vào nhật ký để
kiểm tra liên kết mới; đổi tài khoản không được hiện ảnh riêng của người trước.

Log catalog cũ có `food_id` dùng ảnh ngay. Log cá nhân cũ chỉ còn tên/dinh dưỡng,
log AI/thủ công hoặc nguồn ảnh đã xóa giữ icon dự phòng; không đoán ảnh theo tên.
Ảnh hiển thị là ảnh hiện tại của món, không lưu thêm bản sao lịch sử. Lần sửa này
không bổ sung lưu ảnh chụp AI ban đầu. Số liệu nhật ký cũ được giữ nguyên.
