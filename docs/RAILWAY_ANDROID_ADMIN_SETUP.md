# AppHealth — APK Android và web Admin dùng Railway

Ngày soạn 02/12/2026. Source đã chuẩn bị ở branch `codex/railway-demo-setup`. **Giai đoạn A chưa deploy Railway, chưa ký APK phát hành và chưa kiểm tra điện thoại/OAuth thật.** Làm các bước dưới trên máy học sinh ở giai đoạn B sau khi có API HTTPS hoạt động.

BE tương ứng: [App_Heathy_BE](https://github.com/ngocly2005/App_Heathy_BE/tree/codex/railway-demo-setup), đọc `docs/RAILWAY_DEPLOY_STUDENT.md` và `docs/RAILWAY_OPERATIONS.md`. App và web gọi API; PostgreSQL và ảnh upload ở Railway, không nằm trong APK.

## 1. Lấy source và kiểm tra công cụ

**PowerShell máy học sinh:**

```powershell
$studentFolder = Read-Host 'Thư mục đã clone hai repo App_Heathy_BE và Heathy_Team'
Set-Location -LiteralPath (Join-Path $studentFolder 'Heathy_Team')
git status --short --branch
git fetch origin
git branch --show-current
git rev-parse HEAD
java -version
```

Nếu chưa clone: `git clone --branch codex/railway-demo-setup https://github.com/ngocly2005/Heathy_Team.git`. Nếu có thay đổi local, giữ lại và xử lý trước khi đổi branch; không reset hard. Đối chiếu SHA với báo cáo bàn giao. `main` chưa mặc nhiên có những thay đổi chuẩn bị này.

Android cần Android Studio, Android SDK platform 36/build tools theo Gradle và JDK tương thích; ưu tiên JDK 21 đã có bằng chứng build, không dùng Java 26. Node không bắt buộc khi Railway build web; Python, Docker và PostgreSQL local không bắt buộc để build APK.

Trong Android Studio: mở root repo chứa `settings.gradle.kts`; SDK Manager cài Android 36/platform tools; Settings → Build Tools → Gradle chọn Gradle JDK 21. Nếu dùng CLI trong terminal hiện tại:

```powershell
$jdkHome = Read-Host 'Đường dẫn JDK 21 đang có trên máy học sinh'
if (-not (Test-Path -LiteralPath (Join-Path $jdkHome 'bin\java.exe'))) { throw 'Không tìm thấy JDK' }
$env:JAVA_HOME = $jdkHome
$env:Path = "$jdkHome\bin;$env:Path"
java -version
```

Chỉ đổi môi trường của terminal, không sửa Java toàn hệ thống. Đường dẫn SDK do Android Studio ghi vào `local.properties` riêng máy; không chép file đó từ máy giáo viên. **Đạt:** Gradle sync dùng đúng JDK/SDK. Nếu báo không đọc được version Java hoặc SDK missing, sửa JDK/SDK trước, không nâng Gradle/dependency hàng loạt.

## 2. Nhận API origin thật

Sau khi BE `/ready` đã ok:

```powershell
$apiOrigin = (Read-Host 'Dán origin HTTPS API Railway, không thêm api/v1').TrimEnd('/')
$apiUri = [uri]$apiOrigin
if ($apiUri.Scheme -ne 'https' -or $apiUri.AbsolutePath -ne '/' -or $apiUri.UserInfo -or $apiUri.Query -or $apiUri.Fragment) { throw 'Cần HTTPS origin thật' }
Invoke-RestMethod -Uri "$apiOrigin/ready"
```

Không dùng domain web Admin thay cho API. Không thêm `/api/v1`; Retrofit tự thêm phần đó. Android dùng dấu `/` cuối. Có hai cách truyền cấu hình:

- Sửa `local.properties` ngoài Git, thêm `HEALTH_API_RELEASE_BASE_URL=` rồi dán origin thật có `/` cuối. Giữ nguyên `sdk.dir` và các thuộc tính khác. Dòng này là URL công khai, không chứa token.
- Hoặc truyền Gradle `-PHEALTH_API_RELEASE_BASE_URL` như các lệnh dưới; không cần sửa `local.properties`.

Debug giữ biến `HEALTH_API_BASE_URL` hiện có. Nếu muốn debug cũng gọi cloud, đặt biến đó bằng cùng HTTPS origin. `GOOGLE_WEB_CLIENT_ID` là public client ID, cùng ID BE và web khi dùng Google. Không đặt Groq/JWT/email secret vào app.

Bản release sẽ dừng build khi URL còn mẫu `api.example.invalid`, HTTP, có credential/query/path sai hoặc thiếu `/` cuối. Debug local vẫn build được mà chưa phải tạo domain Railway. **Đạt:** đọc `/ready` bằng URL nhận từ Railway, sau đó sang bước 3.

## 3. Tạo hoặc chọn khóa ký APK

Ưu tiên Android Studio: **Build → Generate Signed App Bundle or APK → APK**. Chọn module app. Dùng keystore đã có nếu cập nhật bản cũ; nếu chưa có thì Create new, lưu ngoài repo vào thư mục riêng tư của học sinh. Đặt alias/password và sao lưu keystore an toàn. Chọn release, kiểm tra API URL đã truyền qua local.properties trước khi build trong IDE.

Không commit keystore, password, signing.properties hoặc local.properties. Repo bỏ qua `.jks/.keystore/.p12`, nhưng vẫn tự kiểm tra Git trước khi push. Dữ liệu trong keystore không tự phục hồi nếu mất file/password. Không dùng khóa debug làm khóa phân phối cố định.

CLI tùy chọn để tạo khóa mới, chỉ khi **chưa có khóa**:

```powershell
$keystorePath = Read-Host 'Đường dẫn file keystore MỚI ngoài repo'
if (Test-Path -LiteralPath $keystorePath) { throw 'File đã có: dùng khóa hiện tại, không tạo đè' }
keytool -genkeypair -v -keystore $keystorePath -alias apphealth -keyalg RSA -keysize 2048 -validity 10000
```

Keytool hỏi password trực tiếp; không ghi password trong command/history. Nếu đã có APK học sinh/thầy dùng, đối chiếu đúng khóa trước; đổi khóa có thể làm `adb install -r` từ chối cập nhật.

## 4. Build release có ký bằng CLI nếu cần

**PowerShell máy học sinh, root repo FE**, dùng lại `$apiOrigin` đã kiểm tra và keystore ngoài Git. Gradle hỗ trợ bốn biến môi trường dành cho ký; đây là lựa chọn thay cho wizard IDE:

```powershell
$env:HEALTH_RELEASE_STORE_FILE = Read-Host 'Đường dẫn keystore hiện có ngoài repo'
$env:HEALTH_RELEASE_KEY_ALIAS = Read-Host 'Alias của khóa ký'
$storeSecret = Read-Host 'Keystore password' -AsSecureString
$keySecret = Read-Host 'Key password' -AsSecureString
$env:HEALTH_RELEASE_STORE_PASSWORD = [System.Net.NetworkCredential]::new('', $storeSecret).Password
$env:HEALTH_RELEASE_KEY_PASSWORD = [System.Net.NetworkCredential]::new('', $keySecret).Password
try {
    .\gradlew.bat --no-daemon :app:assembleRelease "-PHEALTH_API_RELEASE_BASE_URL=$apiOrigin/"
    if ($LASTEXITCODE -ne 0) { throw 'Build release thất bại; đọc lỗi phía trên' }
} finally {
    foreach ($settingName in @('HEALTH_RELEASE_STORE_FILE','HEALTH_RELEASE_KEY_ALIAS','HEALTH_RELEASE_STORE_PASSWORD','HEALTH_RELEASE_KEY_PASSWORD')) {
        [Environment]::SetEnvironmentVariable($settingName, $null, 'Process')
    }
    $storeSecret = $null
    $keySecret = $null
}
$apkPath = Join-Path (Get-Location) 'app\build\outputs\apk\release\app-release.apk'
if (-not (Test-Path -LiteralPath $apkPath)) { throw 'Chưa tìm thấy APK signed; kiểm tra đường dẫn output của Gradle/IDE' }
Get-FileHash -Algorithm SHA256 -LiteralPath $apkPath
```

Không có bốn biến và không dùng wizard thì Gradle có thể tạo **unsigned APK**; đó không phải APK sẵn sàng gửi giáo viên. Không đưa secret vào `-P` hoặc bật Gradle debug log khi ký. Script dùng biến tiến trình vì công cụ ký cần mật khẩu trong bộ nhớ; đóng terminal sau khi xong. Nếu giữ secret trong password manager thì dùng đúng chính sách của học sinh.

**Đạt:** build thành công, APK đã ký, có checksum. Khi chuẩn bị bản cập nhật sau này, quản lý versionCode/versionName và giữ khóa ký. Nguồn hiện `versionCode=1`, `versionName=0.1.0`; chưa có kế hoạch Play Store.

## 5. Xác minh chữ ký, OAuth và cài điện thoại

Android SDK build-tools có `apksigner.bat`. Mở terminal root FE, tìm SDK trong Android Studio rồi:

```powershell
$sdkRoot = Read-Host 'Đường dẫn Android SDK trên máy học sinh'
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdkRoot 'build-tools') -Directory |
    Where-Object Name -Match '^\d+\.\d+\.\d+$' | Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if ($null -eq $buildTools) { throw 'Chưa có Android build-tools' }
& (Join-Path $buildTools.FullName 'apksigner.bat') verify --verbose --print-certs $apkPath
if ($LASTEXITCODE -ne 0) { throw 'Chữ ký APK không hợp lệ' }
& (Join-Path $sdkRoot 'platform-tools\adb.exe') devices
& (Join-Path $sdkRoot 'platform-tools\adb.exe') install -r $apkPath
```

Chỉ dùng lệnh install khi đã chọn đúng thiết bị; nếu nhiều thiết bị, dùng `adb -s` với serial đã xác nhận. Bật USB debugging và chấp nhận máy tính nếu cần cài qua ADB. Có thể gửi APK qua kênh riêng và mở file cài trên điện thoại; thiết bị/chính sách quản lý có thể yêu cầu cho phép cài từ nguồn đó hoặc xác minh nhà phát triển. Kiểm tra trên chính thiết bị demo trước buổi bảo vệ. [Android phát hành APK](https://developer.android.com/studio/publish/preparing).

Nếu `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: thường khác chữ ký debug/release hoặc khóa cũ; kiểm tra cert trước. Không tự gỡ app làm mất dữ liệu local. Chỉ gỡ sau khi người dùng đồng ý và dữ liệu cần giữ đã được bảo vệ.

Google Cloud cần:
- OAuth client loại Web application; ID này dùng chung cho BE/Android/web.
- Android OAuth client với package `com.app_health.app` và SHA-1 của **đúng cert ký APK này**. SHA-1 debug khác release; mỗi bạn dùng khóa riêng thì cần đăng ký đúng khóa.
- Nếu dùng web, thêm origin HTTPS web vào Authorized JavaScript origins, không có path hoặc `/#/login`.
- Consent screen/test users phù hợp trạng thái ứng dụng; thử bằng tài khoản thật đã được phép.

Mở app qua 4G, tạo tài khoản demo/profile và ghi nhật ký. Không dùng `adb reverse`, IP LAN hay `10.0.2.2` khi nghiệm thu cloud. **Đạt:** điện thoại đọc/ghi thành công dù hai laptop đã tắt. Nếu email/password được nhưng Google lỗi, chẩn đoán OAuth riêng thay vì đổi role DB hoặc CORS để né.

## 6. Web Admin trên Railway nếu nằm trong phạm vi chấm

Service web riêng làm tăng usage. Nếu chỉ demo Admin Android thì có thể chưa tạo service này. Khi cần web, dùng cùng project/environment, tên `apphealth-admin`, GitHub source repo FE, branch `codex/railway-demo-setup`.

**Dashboard web service → Settings:**

| Setting | Giá trị |
|---|---|
| Root Directory | `/admin-web` |
| Builder / Dockerfile | Dockerfile trong source root đã chọn |
| Build Command | Để trống |
| Start Command | Để trống: Nginx production từ Docker CMD |
| Pre-deploy Command | Để trống, web không migrate DB |
| Healthcheck | `/healthz`, timeout 60 giây |
| Restart | On Failure, tối đa 3 |
| Replicas / Volume | 1 / không volume |
| `VITE_API_BASE_URL` | Origin HTTPS API thật, không thêm `/api/v1` |
| `VITE_GOOGLE_WEB_CLIENT_ID` | Web client ID nếu dùng Google; trống vẫn đăng nhập email được |
| PORT | Railway cấp, Nginx template đọc; mặc định image 8080 |

Đối chiếu `admin-web/deploy/railway-dashboard.json`: đây là bảng nhập tay, không phải file Railway tự áp dụng. Không dùng railway.toml/json cũ; xem [IaC](https://docs.railway.com/infrastructure-as-code). Docker multi-stage cài Node 22 để build, image cuối chỉ có Nginx và dist. Nginx entrypoint chính thức thay PORT rồi chạy foreground, nhận SIGTERM bình thường.

Railway cung cấp variables cho Docker build khi Dockerfile khai báo ARG. VITE được **đóng gói vào JS lúc build**, đổi runtime variable không tự sửa bundle; sau khi đổi URL phải rebuild/redeploy. Script build deployment từ chối thiếu URL hoặc URL localhost/mẫu/path sai. `npm run build` local vẫn dùng được theo luồng phát triển hiện có. [Docker build variables](https://docs.railway.com/builds/dockerfiles).

Generate Domain sau khi build thành công, chọn PORT web thực tế. Mở `/healthz` trả `ok`, mở `/` thấy login. React Admin đang dùng HashRouter: URL màn hình ở sau `#`, nên Nginx phục vụ file tĩnh, không tự rewrite mọi path lỗi về index. Không dùng Vite dev/preview làm production server.

**API service → Variables:** đổi CORS_ORIGINS thành mảng JSON chứa chính xác origin web HTTPS mới, không slash cuối. Có thể giữ nhiều origin demo có chủ đích; không wildcard. Cập nhật Google JS origins đúng origin web. Apply/redeploy API và thử web.

Đăng nhập bằng tài khoản đã được module app.admin_setup cấp Admin ở BE. Tài khoản thường phải bị từ chối. CORS chỉ cho trình duyệt gọi API, không cấp quyền Admin. Chưa có tài khoản thì đăng ký ở Android rồi cấp quyền qua SSH như runbook BE.

## 7. Kiểm thử từ đầu tới cuối

- Điện thoại qua 4G: đăng nhập email/Google, tạo hồ sơ, mục tiêu, thêm món/nước/vận động/cân nặng; đọc lại sau mở app.
- Thử ảnh upload, AI chat/vision và email reset thật; nếu chưa có key/sender thì ghi rõ chưa nghiệm thu.
- Web: đăng nhập Admin, xem users/catalog/analytics và ảnh, tài khoản thường bị từ chối.
- Hai user không đọc/sửa dữ liệu riêng của nhau.
- Restart/redeploy API vẫn còn ảnh và dữ liệu DB.
- Tắt laptop nguồn và laptop học sinh; giáo viên vẫn dùng APK/web được.
- Ghi SHA code, hash APK, thời điểm, kết quả và khoản chi phí; không chụp token/password.

Android hiện chờ đọc 45 giây, backend Groq timeout 30 giây; phần dư dành cho xử lý/DB. Điều này không bảo đảm mọi cold start đều dưới 45 giây. Trước demo warm-up GET `/ready`, đợi ok rồi thao tác ghi. Giữ nguyên cơ chế không phát lại ghi đã gửi/không rõ kết quả.

## 8. Lỗi thường gặp và bước tiếp

| Lỗi | Xử lý |
|---|---|
| Gradle báo Java 26/SDK | Chọn JDK 21 và SDK 36 cho project/terminal |
| validateReleaseApiUrl thất bại | Dùng API HTTPS thật, có `/` cuối, không path/query/credential |
| Không tìm thấy signed APK | Wizard/env ký chưa đủ; không gửi unsigned APK |
| App vẫn gọi server cũ | URL đã compile vào BuildConfig; build/cài lại đúng APK |
| 4G không được, LAN được | Đang dùng IP LAN hoặc backend chưa lên Railway; kiểm tra origin trong build |
| Google lỗi trên release | SHA-1 khóa release/package/Web Client ID và consent/test users |
| Web vẫn dùng URL cũ | Đổi VITE trong build rồi rebuild, kiểm tra bundle mới/cache |
| Web không fetch API | HTTPS, CORS exact origin, endpoint và role |
| Web 403 tài khoản thường | Đúng kiểm soát quyền; cấp Admin qua BE cho tài khoản được phép |
| Ảnh mất sau deploy | Volume API sai/thiếu, đọc Operations BE để restore |

Sau nghiệm thu, dùng runbook Operations BE để tắt/bật và sao lưu. Giữ branch chuẩn bị và commit SHA đã kiểm chứng; chưa tự merge main hoặc đổi branch Railway khi giáo viên đang dùng.
