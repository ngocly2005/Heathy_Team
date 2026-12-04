# AppHealth — tạo APK trên máy học sinh khi backend Railway đã chạy

Cập nhật **04/12/2026**, theo kết quả người triển khai đã xác nhận trong phiên hướng dẫn. Backend đã hoàn tất; APK release vẫn cần build, ký, cài và kiểm thử thực tế.

## Điểm bắt đầu và flow cần làm

Hai repo trên **máy học sinh** đã có và đã chạy được trước đó:

```text
D:\project-capstone\
├── backend\        Source backend đã dùng để triển khai
├── frontend\       Source Android và admin-web; build APK từ đây
└── railway-check\  Thư mục đã liên kết Railway CLI để kiểm tra/SSH
```

| Hạng mục | Trạng thái đã xác nhận |
|---|---|
| Railway project / environment | `proactive-delight` / `production` |
| Backend service | `App_Heathy_BE`, đã deploy thành công |
| PostgreSQL service | `apphealth-db`, đã Online và có volume |
| API origin | `https://appheathybe-production.up.railway.app` |
| `/health` và `/ready` | Đã kiểm tra thành công |
| Migration trong container API | `current` và `heads` cùng `20261119_0016 (head)` |
| Tài khoản Admin | Đã đăng ký trên DB Railway và cấp quyền thành công |
| APK release trên điện thoại | Bước tiếp theo, chưa xác nhận hoàn tất |
| Email / AI / Google | Kiểm tra riêng nếu có trong demo; API Online không xác nhận các tích hợp này |

**Mục tiêu:** build APK có ký trên máy học sinh, chép sang điện thoại Android và dùng backend Railway qua Internet. Điện thoại không cần source, JDK, PostgreSQL hoặc keystore.

Trong phần đăng nhập app, dùng **tài khoản AppHealth lưu trong database Railway**, không phải tài khoản đăng nhập website Railway.com.

**Flow chính: mục 1 → mục 2 → mục 3 → mục 5 → mục 7.** Mục 4 là cách build CLI thay cho mục 3; mục 6 chỉ làm khi cần web Admin. Mục 8 dành cho xử lý lỗi.

Không clone lại hai repo, tạo lại project/DB, chạy lại backend local hoặc làm lại migration/cấp Admin chỉ để build APK. Backend Railway lấy source GitHub theo branch service đã cấu hình. Không triển khai trên máy nguồn của người hướng dẫn; các lệnh bên dưới dành cho **máy học sinh**.

## 1. Mở frontend hiện có và kiểm tra môi trường build

Nếu terminal đang hiện `root@...:/app#` thì còn ở SSH backend; gõ `exit` để về PowerShell Windows. Thoát SSH không dừng backend Railway.

Trong **PowerShell máy học sinh**:

```powershell
Set-Location -LiteralPath 'D:\project-capstone\frontend'
git status --short --branch
git branch --show-current
git rev-parse HEAD
```

Branch chứa phần chuẩn bị APK là `codex/railway-demo-setup`. Ghi SHA thực tế để bàn giao. Nếu đã đúng branch thì tiếp tục; không clone lại hoặc chuyển về `main`. Nếu khác branch/có thay đổi cá nhân, giữ lại và kiểm tra trước khi chuyển; không dùng `reset --hard` hay `clean` để ép đồng bộ. Khi cần lấy tài liệu mới từ GitHub, chỉ `git pull --ff-only` sau khi xác nhận đúng branch và working tree cho phép cập nhật.

Trong Android Studio, **Open** thư mục `D:\project-capstone\frontend` chứa `settings.gradle.kts`, không mở `backend`, `railway-check` hoặc riêng thư mục `app`.

Repo đã chạy được nên giữ nguyên cấu hình còn phù hợp. Kiểm tra:

- Android SDK Platform **36** và Build-Tools theo Gradle. Điện thoại cần **Android 8.0/API 26 trở lên**.
- **Gradle JDK 21** là lựa chọn đã kiểm chứng cho source này. PowerShell máy học sinh trước đó hiện Java 26; Java hệ thống không nhất thiết là Java mà Android Studio dùng build.
- Trong Android Studio: **File → Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**, chọn JDK 21 hoặc tải/thêm JDK 21 nếu chưa có. Giữ JDK chạy IDE theo cấu hình Android Studio.

Nếu chỉ build qua giao diện IDE thì chọn đúng Gradle JDK tại đó. Nếu chạy Gradle/keytool trong terminal, cấu hình cho **terminal hiện tại**:

```powershell
$jdkHome = Read-Host 'Duong dan thu muc JDK 21 tren may hoc sinh'
if (-not (Test-Path -LiteralPath (Join-Path $jdkHome 'bin\java.exe'))) { throw 'Khong tim thay JDK' }
$env:JAVA_HOME = $jdkHome
$env:Path = "$jdkHome\bin;$env:Path"
java -version
```

Kết quả terminal phải là Java 21 nếu dùng CLI. Không cần gỡ Java 26 hoặc sửa Java toàn hệ thống. Xem [JDK trong Android builds](https://developer.android.com/build/jdks).

**Đạt:** mở đúng project, Gradle sync thành công với JDK/SDK phù hợp. Không cần bật backend/Docker/PostgreSQL local. Sang mục 2.

## 2. Cấu hình API Railway hiện có

Mở **`D:\project-capstone\frontend\local.properties`**, giữ nguyên `sdk.dir` và các cấu hình của máy học sinh. Không chép file này từ máy khác. Thêm hoặc cập nhật, mỗi tên biến chỉ giữ một dòng:

```properties
HEALTH_API_BASE_URL=https://appheathybe-production.up.railway.app/
HEALTH_API_RELEASE_BASE_URL=https://appheathybe-production.up.railway.app/
```

| Biến | Dùng cho |
|---|---|
| `HEALTH_API_BASE_URL` | Bản debug chạy thử từ Android Studio |
| `HEALTH_API_RELEASE_BASE_URL` | Bản release xuất APK demo |

Chỉ sửa biến release không đổi URL debug; debug mặc định gọi `http://10.0.2.2:8000/` nếu chưa cấu hình. Code ưu tiên Gradle `-P` hơn `local.properties`; kiểm tra cả tham số `-P` nếu app vẫn dùng URL khác.

URL phải có **HTTPS và dấu `/` cuối**, không thêm `/api/v1`, `:8080`, query hoặc token. Các khai báo API trong code đã chứa prefix `api/v1`; `8080` là cổng nội bộ backend trên Railway. URL được đưa vào APK lúc build, nên sau khi đổi phải build/cài lại app.

Kiểm tra lại kết nối hiện tại trong **PowerShell máy học sinh**, không tạo hoặc deploy thêm:

```powershell
$apiOrigin = 'https://appheathybe-production.up.railway.app'
Invoke-RestMethod -Uri "$apiOrigin/health"
Invoke-RestMethod -Uri "$apiOrigin/ready"
```

Cả hai cần trả `status: ok`; `/health` phải báo môi trường `production`. Nếu lỗi, kiểm tra backend Railway trước khi build; không đổi sang IP laptop để che lỗi cloud.

**Chạy debug trước nếu muốn:** lưu file → Sync Gradle → chọn build variant `debug` → Run lại trên emulator/điện thoại có Internet. Dùng tài khoản trong **database Railway**; tài khoản DB local không tự chuyển. Thử Admin, tải danh sách và thêm/đọc lại dữ liệu. Debug chạy được vẫn chưa thay thế việc kiểm thử APK release trên điện thoại demo.

Nếu demo Google, điền `GOOGLE_WEB_CLIENT_ID` public đúng ID backend đang dùng; cấu hình certificate ở mục 5. Không đưa JWT secret, Groq key, Resend key hoặc mật khẩu DB vào app. `local.properties` đã bị Git bỏ qua và không cần push.

**Đạt:** release đã cấu hình URL cloud; debug nếu chạy thử cũng gọi Railway. Sang mục 3.

## 3. Tạo hoặc chọn keystore và xuất APK bằng Android Studio — luồng chính

**Keystore ký APK khác SSH key đã tạo để vào Railway.** Không dùng `id_ed25519`, file `.pub` hay mật khẩu database làm khóa ký APK.

1. Mở **Build → Generate Signed Bundle / APK** (có thể hiện **Generate Signed App Bundle or APK**).
2. Chọn **APK**, không chọn Android App Bundle `.aab`; module là `app`.
3. Nếu cập nhật APK cũ, dùng đúng keystore/alias đã ký bản đó. Nếu chưa có keystore, chọn **Create new**, lưu ngoài repo; ví dụ tạo thư mục riêng `D:\apphealth-signing` rồi lưu `D:\apphealth-signing\apphealth-release.jks`.
4. Nhập mật khẩu keystore, alias và mật khẩu key. Với khóa mới trong wizard, dùng cùng mật khẩu key và keystore theo hướng dẫn Android; giữ file và các thông tin này riêng để ký bản cập nhật.
5. Chọn variant **release**. Xác nhận đã lưu `HEALTH_API_RELEASE_BASE_URL` ở mục 2 rồi hoàn tất wizard.
6. Đợi build thành công, dùng **Locate**/đường dẫn output trong thông báo để tìm đúng APK vừa tạo. Đường dẫn wizard có thể khác CLI; không lấy nhầm APK cũ trong thư mục build.

Không cần bốn biến môi trường ký của mục 4 khi dùng wizard. Không commit keystore, mật khẩu, `signing.properties` hoặc `local.properties`. Sao lưu keystore; chỉ chuyển APK sang điện thoại. Không dùng khóa debug làm khóa phân phối cố định.

**Đạt:** có APK release vừa build bằng keystore đã chọn. Chuyển thẳng **mục 5**, bỏ qua mục 4. Xem [ký ứng dụng Android](https://developer.android.com/studio/publish/app-signing).

## 4. Build release có ký bằng CLI — tùy chọn thay mục 3

**Bỏ qua nếu đã xuất APK bằng Android Studio.** Chỉ dùng CLI khi mục 1–2 đã đạt, terminal dùng JDK 21 và đã có keystore riêng ngoài repo.

Nếu chưa có keystore và chọn CLI, tạo khóa mới trước. Không chạy tạo khóa khi cần dùng lại khóa cũ:

```powershell
$keystorePath = Read-Host 'Duong dan keystore MOI ngoai repo, thu muc cha da ton tai'
if (Test-Path -LiteralPath $keystorePath) { throw 'File da co: dung khoa hien tai, khong tao de' }
keytool -genkeypair -v -keystore $keystorePath -alias apphealth -keyalg RSA -keysize 2048 -validity 10000
if ($LASTEXITCODE -ne 0) { throw 'Tao keystore that bai' }
```

Keytool hỏi mật khẩu trực tiếp. Dùng đúng alias đã tạo khi build. Khối dưới tự đặt đường dẫn và API origin, không phụ thuộc biến terminal trước:

```powershell
Set-Location -LiteralPath 'D:\project-capstone\frontend'
$apiOrigin = 'https://appheathybe-production.up.railway.app'
$env:HEALTH_RELEASE_STORE_FILE = Read-Host 'Duong dan keystore hien co ngoai repo'
$env:HEALTH_RELEASE_KEY_ALIAS = Read-Host 'Alias cua khoa ky'
$storeSecret = Read-Host 'Keystore password' -AsSecureString
$keySecret = Read-Host 'Key password' -AsSecureString
$env:HEALTH_RELEASE_STORE_PASSWORD = [System.Net.NetworkCredential]::new('', $storeSecret).Password
$env:HEALTH_RELEASE_KEY_PASSWORD = [System.Net.NetworkCredential]::new('', $keySecret).Password
try {
    .\gradlew.bat --no-daemon :app:assembleRelease "-PHEALTH_API_RELEASE_BASE_URL=$apiOrigin/"
    if ($LASTEXITCODE -ne 0) { throw 'Build release that bai; doc loi phia tren' }
} finally {
    foreach ($settingName in @('HEALTH_RELEASE_STORE_FILE','HEALTH_RELEASE_KEY_ALIAS','HEALTH_RELEASE_STORE_PASSWORD','HEALTH_RELEASE_KEY_PASSWORD')) {
        [Environment]::SetEnvironmentVariable($settingName, $null, 'Process')
    }
    $storeSecret = $null
    $keySecret = $null
}
$apkPath = Join-Path (Get-Location) 'app\build\outputs\apk\release\app-release.apk'
if (-not (Test-Path -LiteralPath $apkPath)) { throw 'Khong tim thay APK signed; kiem tra output Gradle' }
Get-FileHash -Algorithm SHA256 -LiteralPath $apkPath
```

Thiếu cấu hình ký và không dùng wizard thì `assembleRelease` có thể chỉ tạo **unsigned APK**, chưa sẵn sàng cài. Không đưa mật khẩu vào tham số `-P` hoặc bật log debug khi ký. Các biến ký ở tiến trình terminal được xóa sau lệnh build; đóng terminal sau khi xong. Sang mục 5.

## 5. Xác minh APK, chép sang điện thoại và cài đặt

### 5.1. Kiểm tra đúng file release đã ký

Lấy đường dẫn APK từ **Locate** của wizard hoặc output CLI. Trong PowerShell máy học sinh, chạy khối độc lập sau; không cần có sẵn biến `$apkPath` của mục 4:

```powershell
$apkPath = Read-Host 'Dan duong dan day du APK release vua build, khong them dau ngoac kep'
if (-not (Test-Path -LiteralPath $apkPath)) { throw 'Khong tim thay APK' }
$sdkRoot = Read-Host 'Duong dan Android SDK tren may hoc sinh'
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdkRoot 'build-tools') -Directory |
    Where-Object Name -Match '^\d+\.\d+\.\d+$' | Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if ($null -eq $buildTools) { throw 'Chua co Android build-tools' }
& (Join-Path $buildTools.FullName 'apksigner.bat') verify --verbose --print-certs $apkPath
if ($LASTEXITCODE -ne 0) { throw 'Chu ky APK khong hop le' }
Get-FileHash -Algorithm SHA256 -LiteralPath $apkPath
```

Lấy đường dẫn SDK từ SDK Manager/Android Studio máy học sinh. `apksigner` phải xác minh thành công; đối chiếu certificate với keystore release đã chọn. Ghi hash APK và SHA source để nhận biết đúng bản bàn giao.

### 5.2. Chép APK và cài trực tiếp — phù hợp demo

1. Chép **file `.apk` đã kiểm tra** sang điện thoại qua USB truyền file hoặc kênh riêng. Không cần gửi thư mục `frontend`, keystore hay file cấu hình.
2. Mở APK trên điện thoại. Nếu được hỏi, cấp quyền cài từ nguồn đang dùng theo giao diện/chính sách thiết bị; thiết bị có thể yêu cầu xác minh nhà phát triển. Thử trên chính điện thoại demo trước buổi bảo vệ.
3. Cài, mở AppHealth và bật Internet. Luồng là **APK → HTTPS Railway → PostgreSQL Railway**; không cần cùng Wi-Fi với laptop, `adb reverse`, IP LAN hoặc backend local.
4. Đăng nhập tài khoản AppHealth đã có trong DB Railway; Admin dùng cùng tài khoản/phương thức đăng nhập đã được cấp quyền. Không cần tạo lại hoặc cấp quyền lại chỉ vì chuyển từ Swagger sang APK.

Nếu báo khác chữ ký với app đang cài, dùng đúng keystore bản cũ để cập nhật. Không tự gỡ app làm mất dữ liệu local; chỉ gỡ khi dữ liệu cần giữ đã được bảo vệ và người dùng đồng ý.

**ADB là lựa chọn thay cách chép file, không bắt buộc.** Bật USB debugging, chấp nhận máy học sinh; sau mục 5.1 trong cùng terminal:

```powershell
& (Join-Path $sdkRoot 'platform-tools\adb.exe') devices
$deviceSerial = Read-Host 'Serial dung dien thoai muon cai tu danh sach tren'
if ([string]::IsNullOrWhiteSpace($deviceSerial)) { throw 'Can chon thiet bi' }
& (Join-Path $sdkRoot 'platform-tools\adb.exe') -s $deviceSerial install -r $apkPath
if ($LASTEXITCODE -ne 0) { throw 'Cai APK that bai; doc loi ADB' }
```

### 5.3. Google Sign-In nếu có trong demo

Email/mật khẩu có thể kiểm thử trước. Nếu demo Google, Google Cloud cần:

- OAuth client loại Web application; public client ID khớp `GOOGLE_WEB_CLIENT_ID` ở Android và backend.
- Android OAuth client với package **`com.app_health.app`** và **SHA-1 đúng certificate ký APK đang cài**, lấy từ mục 5.1. Debug và release thường có SHA-1 khác nhau.
- Consent screen/test users phù hợp trạng thái ứng dụng; thử bằng tài khoản thật đã được phép.

Google lỗi riêng trên release thì kiểm tra certificate/package/client ID; không đổi role trong DB hay nới CORS để xử lý lỗi OAuth.

**Đạt:** APK release cài và đăng nhập được trên điện thoại. Chuyển **mục 7**, bỏ qua mục 6 nếu chỉ demo APK.

## 6. Web Admin trên Railway — tùy chọn, bỏ qua với phạm vi APK hiện tại

Admin Android gọi cùng backend; không cần thêm service web để tạo/cài APK. Phần này chỉ làm nếu giáo viên yêu cầu web Admin. Service web riêng tăng usage và chưa được xem là đã triển khai trong phiên này.

Khi cần, dùng cùng project `proactive-delight` / environment `production`, service `apphealth-admin`, repo `ngocly2005/Heathy_Team`, branch `codex/railway-demo-setup`.

| Dashboard web service → Settings | Giá trị |
|---|---|
| Root Directory | `/admin-web` |
| Builder / Dockerfile | Dockerfile trong source root đã chọn |
| Build Command | Để trống |
| Start Command | Để trống: Nginx production từ Docker CMD |
| Pre-deploy Command | Để trống, web không migrate DB |
| Healthcheck | `/healthz`, timeout 60 giây |
| Restart | On Failure, tối đa 3 |
| Replicas / Volume | 1 / không volume |
| `VITE_API_BASE_URL` | `https://appheathybe-production.up.railway.app` |
| `VITE_GOOGLE_WEB_CLIENT_ID` | Web client ID nếu dùng Google |
| PORT | Railway cấp, Nginx template đọc; mặc định image 8080 |

Đối chiếu `admin-web/deploy/railway-dashboard.json`: bảng nhập tay, không phải file Railway tự áp dụng. Nguồn cấu hình luồng này là Dashboard; không thêm railway.toml/json cũ để ghi đè. Railway cung cấp biến cho Docker build qua ARG đã khai báo. VITE nằm trong JS lúc build; đổi URL phải rebuild/redeploy. Xem [Docker build variables](https://docs.railway.com/builds/dockerfiles).

Chuẩn bị variables trước, review **Apply … changes → Details**, rồi **Deploy** trên project canvas. Generate Domain khi web chạy thành công, chọn cổng thực tế; `/healthz` trả `ok`, `/` thấy login. React Admin dùng HashRouter, URL màn hình sau `#`; Nginx phục vụ file tĩnh, không dùng Vite dev/preview làm production server.

API service → Variables: thêm origin HTTPS thật của web vào mảng JSON `CORS_ORIGINS`, không slash cuối/wildcard; review và deploy thay đổi. Google web nếu dùng cần origin trong Authorized JavaScript origins. Android native không cần thêm CORS origin chỉ vì cài APK.

Đăng nhập tài khoản đã cấp Admin; tài khoản thường phải bị từ chối. CORS không cấp quyền Admin. Tài liệu BE: [App_Heathy_BE](https://github.com/ngocly2005/App_Heathy_BE/tree/codex/railway-demo-setup).

## 7. Nghiệm thu APK và bàn giao demo

Chỉ hoàn tất khi đã thử **APK release trên điện thoại thật**, không chỉ thấy Gradle build thành công hoặc backend Online.

- Dùng 4G/5G, đăng nhập tài khoản AppHealth trong DB Railway, mở đúng giao diện Admin; tài khoản thường không được quyền Admin.
- Đọc catalog/ảnh, tạo hồ sơ/mục tiêu, thêm món/nước/vận động/cân nặng rồi mở lại app để xác nhận dữ liệu đã lưu.
- Hai tài khoản không đọc/sửa dữ liệu riêng của nhau.
- Nếu demo upload ảnh, AI chat/vision, email reset hoặc Google, thử từng tính năng thật. Chưa có key/sender/quyền OAuth thì ghi rõ chưa nghiệm thu; APK đã ký không có nghĩa các tích hợp đã hoạt động.
- Đóng SSH, tắt backend/Docker local rồi tắt cả laptop nguồn và máy học sinh; APK vẫn đọc/ghi được khi có Internet và Railway đang chạy. Không dừng service Railway trong lần kiểm tra này.
- Nếu kiểm thử độ bền dữ liệu, restart/redeploy API có kiểm soát phải vẫn còn ảnh và DB; không xóa volume.
- Chỉ thử web nếu đã chọn mục 6.

Bàn giao APK có ký, hash SHA-256, SHA source FE, URL API, package và kết quả/thời điểm kiểm thử. Giữ keystore/mật khẩu riêng cho người quản lý; không đưa vào APK, Git hoặc ảnh chụp. Bản cập nhật cần giữ khóa ký và quản lý `versionCode`/`versionName`; source hiện `versionCode=1`, `versionName=0.1.0`.

Android chờ đọc API 45 giây, backend Groq timeout 30 giây; không bảo đảm mọi cold start dưới 45 giây. Trước demo, kiểm tra GET `/ready` và thao tác thật một lượt. POST timeout thì đọc lại dữ liệu trước khi thử gửi lại để tránh tạo trùng.

Sau nghiệm thu, dùng `docs/RAILWAY_OPERATIONS.md` trong repo **backend** để dừng/bật và sao lưu Railway. Tắt laptop không tự dừng compute hoặc chi phí cloud. Không tự merge `main` hay đổi branch Railway trong lúc demo.

## 8. Lỗi thường gặp và cách xử lý

| Lỗi | Xử lý |
|---|---|
| Không tìm thấy `Heathy_Team` | Máy này dùng `D:\project-capstone\frontend`; không clone lại chỉ để khớp tên tài liệu cũ |
| Terminal đang là `root@...:/app#` | Đang ở SSH backend; `exit` rồi mới chạy PowerShell/Gradle trên máy học sinh |
| Gradle báo Java 26/SDK | Chọn Gradle JDK 21 và SDK 36; CLI cần `JAVA_HOME` đúng |
| Debug vẫn gọi `10.0.2.2` | Cấu hình `HEALTH_API_BASE_URL`, Sync/build/cài lại debug; biến release không thay debug |
| Release báo `validateReleaseApiUrl` | HTTPS origin thật có `/` cuối, không `/api/v1`, query/credential; kiểm tra cả `-P` nếu có |
| APK gọi server cũ | URL nằm trong BuildConfig lúc build; build và cài đúng file APK mới |
| Không có signed APK | Hoàn tất wizard hoặc đủ bốn biến ký CLI; không gửi `app-release-unsigned.apk` |
| Không thấy APK sau wizard | Dùng Locate/output wizard; mục 5 hỏi đường dẫn thật, không phụ thuộc output CLI |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Kiểm tra khác chữ ký debug/release hoặc khác keystore trước khi cân nhắc gỡ app |
| Không cài được dù chữ ký hợp lệ | Kiểm tra Android tối thiểu API 26 và thông báo chính sách/cài từ nguồn đó của thiết bị |
| Tài khoản local không đăng nhập được | DB Railway riêng; dùng tài khoản AppHealth đã đăng ký qua API Railway |
| Đăng nhập được nhưng chưa thấy Admin | Đăng xuất/đăng nhập lại; kiểm tra đúng tài khoản đã cấp quyền trên Railway |
| Google lỗi trên release | SHA-1 certificate release/package/Web Client ID và consent/test users |
| AI/email lỗi nhưng đăng nhập được | Kiểm tra provider/key/sender/quota backend; build APK không tự cấu hình chúng |
| Web dùng URL cũ/không fetch | Chỉ mục 6: kiểm tra VITE lúc build, rebuild/cache và CORS exact origin |
| Ảnh mất sau deploy API | Kiểm tra volume API `/data/food`; đọc Operations BE, không xóa volume để ép chạy |

Không cần sửa code nghiệp vụ Android chỉ để dùng domain Railway này: cấu hình URL/keystore trên máy học sinh và build lại là luồng đã được source hỗ trợ. Nếu cần đổi tính năng hoặc phát hiện lỗi thật, sửa source, kiểm tra và push riêng; không đưa secrets hay đường dẫn riêng máy vào commit.
