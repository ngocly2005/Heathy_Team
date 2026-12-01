# Tải lại, kết nối và mục tiêu calo — 01/12/2026

## Nguyên nhân và cách sửa

Lỗi chuyển màn từng được sửa ngày 06/11, mở rộng khôi phục GET ngày 15/11;
các bản sửa đã có trong `main` trước đợt này. Ảnh Uống nước đi qua nhánh khác:
lệnh ghi lỗi mạng/mất phản hồi, sau đó GET chưa khớp kết quả dự kiến. App
giữ cảnh báo để người dùng đối chiếu trước khi ghi tiếp.

Code cũ cũng coi lỗi DNS/mở kết nối **trước khi gửi** là chưa rõ kết quả.
Nay network interceptor đánh dấu trước bước gửi; chỉ thử kết nối lại một lần
khi chưa tới bước đó. Nếu vẫn lỗi, báo **Yêu cầu chưa được gửi**, không khóa
app chờ đối chiếu. Khi đã có thể gửi, không tự phát lại POST/PUT/DELETE;
mất phản hồi vẫn cần GET đối chiếu để tránh ghi trùng, đặc biệt lượng nước.
Không thể loại bỏ mọi cảnh báo khi kết nối thực sự bị gián đoạn.

Các lượt tải hồ sơ/tổng ngày/dinh dưỡng/nước trước đây chạy nối tiếp, cộng
dồn thời gian chờ và retry. Nay các nguồn độc lập tải đồng thời, cache riêng.
Dinh dưỡng được tải cả khi vào trực tiếp hồ sơ hoặc Nhật ký. Lưu dinh dưỡng
có bộ đối chiếu riêng cho calo, macro và cân nặng, thay vì chỉ kiểm tra GET
tổng ngày đã thành công.

Debug Logcat: `HealthRead`, `HealthWrite`; chỉ method/path/loại lỗi, không body,
token, mật khẩu hoặc query. `not-sent` là chưa bắt đầu gửi, `send-started` là
cần đối chiếu kết quả. Lỗi đọc body có thể xảy ra sau khi interceptor trả
response nên cần cả backend log. Chưa có log của thiết bị trong ảnh để kết
luận lần lỗi đó xảy ra trước hay sau khi gửi; không khẳng định chỉ do device.

## Ảnh lỗi đăng nhập

Thông báo cũ ứng với lỗi I/O, tách với HTTP 401 sai thông tin đăng nhập.
Thông báo mới phân biệt DNS, mở kết nối, timeout và HTTPS/chứng chỉ.
Ảnh có thông báo chung nên chưa xác định được host, port hoặc mạng nào sai.

1. Chạy BE: `uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload`.
2. Máy BE mở `http://127.0.0.1:8000/health`; Android Studio Emulator mở
   `http://10.0.2.2:8000/health`. Điện thoại thật dùng IP LAN của máy BE,
   cùng mạng và cổng được firewall cho phép. `localhost` trên điện thoại
   là chính điện thoại đó.
3. Điền origin đúng vào `HEALTH_API_BASE_URL` trong `local.properties`, có `/`
   cuối, không thêm `api/v1`. URL được đóng vào APK lúc build.
4. Pull cả FE/BE, khởi động lại API và **Run** Android Studio để build/cài APK
   mới. Apply Changes hoặc mở lại app không thay BuildConfig trong APK cũ.
   Không cần Wipe Data hoặc tạo lại device để áp bản sửa.

Máy rà soát không có `local.properties` nên debug mặc định `10.0.2.2:8000`,
không có BE nghe cổng 8000 và không có thiết bị trong `adb devices`. Đây là
trạng thái máy kiểm tra, không phải bằng chứng về máy học sinh trong ảnh.

## Quy tắc mục tiêu

| Cân nặng mong muốn so với hiện tại | Mục tiêu | Calo tự động |
|---|---|---|
| Nhỏ hơn | Giảm cân | TDEE − 500 kcal/ngày |
| Bằng | Giữ cân | TDEE |
| Lớn hơn | Tăng cân | TDEE + 300 kcal/ngày |

TDEE 2.135 kcal cho ba mức 1.635 / 2.135 / 2.435 kcal/ngày. Đây là mặc định
sản phẩm theo yêu cầu. Giữ cảnh báo sức khỏe và giới hạn dữ liệu 500–10.000
kcal của API. TDEE trong hồ sơ vẫn có nghĩa mức duy trì.

Đổi cân nặng mong muốn sẽ đưa calo về tự động; sau đó **Tùy chỉnh mục tiêu**
cho phép thay calo/macro trước khi **Lưu mục tiêu**. Giữ tỷ lệ macro đã chọn,
tính lại gram theo calo mới. Phản hồi BE cập nhật ngay các tổng ngày đã tải
trong bộ nhớ; các nguồn khác được tải lại khi cần. BE dùng chung phép tính
cho dinh dưỡng, dashboard, lịch sử, lịch và AI; trả thêm `goal` trong settings.

Chỉ đổi hồ sơ/cân nặng thực tế: mục tiêu tự động theo TDEE mới, calo tùy chỉnh
vẫn giữ. Chưa nhập cân nặng mong muốn: dùng mục tiêu trong hồ sơ. Không cần
migration mới; head vẫn `20261119_0016`. Không chạy DB/provider thật trong đợt này.
