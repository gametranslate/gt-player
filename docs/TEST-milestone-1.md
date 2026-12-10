# GT Player – Hướng dẫn test mốc 1 (môi trường + app rỗng)

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug)

## Đã cài trên máy
| Thứ | Vị trí |
|---|---|
| Android SDK (platform-tools, build-tools 36.1 / 37, platform 36 + 37.2, emulator) | `D:\Android\Sdk` |
| Ảnh hệ thống Android 16 x86_64 (Google APIs) | `D:\Android\Sdk\system-images\android-36\...` |
| Máy ảo `GT_Test` (Pixel 7) | `C:\Users\Admin\.android\avd\GT_Test.avd` |
| Cache Gradle | `C:\Users\Admin\.gradle` |
| Project | `D:\GT Player` |

## Trạng thái kiểm thử
| Mục | Kết quả |
|---|---|
| Cài SDK + tạo máy ảo | PASS |
| Build `assembleDebug` → `app\build\outputs\apk\debug\app-debug.apk` | PASS |
| Mở máy ảo (WHPX) | PASS (boot ~40 giây) |
| Cài + mở app trên máy ảo, hiện đúng nội dung | PASS (ảnh `docs/m1-screenshot.png`) |
| Xoay ngang | NOT_RUN (anh dò) |

## Bước 0 (một lần): bật Windows Hypervisor Platform
PowerShell "Run as administrator":
```powershell
Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform -All
```
Khởi động lại máy. Kiểm tra: lệnh dưới phải in "WHPX ... is installed and usable".
```powershell
& "D:\Android\Sdk\emulator\emulator.exe" -accel-check
```

## Bước 1: mở máy ảo
```powershell
& "D:\Android\Sdk\emulator\emulator.exe" -avd GT_Test
```
Chờ tới màn hình chính Android (lần đầu 1–2 phút).

## Bước 2: build + cài app (cửa sổ PowerShell khác)
```powershell
cd "D:\GT Player"; .\gradlew.bat installDebug
```
```powershell
& "D:\Android\Sdk\platform-tools\adb.exe" shell am start -n us.gametranslate.player/.MainActivity
```

## Dò từng mục
- [ ] Máy ảo mở được, không báo lỗi tăng tốc (acceleration).
- [ ] App "GT Player" có trong danh sách app, icon vàng + tay cầm navy (icon tạm).
- [ ] Mở app: nền xám nhạt `#f4f6f9`, tiêu đề "GT PLAYER", dòng "Build environment OK…".
- [ ] Hộp thông tin: App version 0.1.0, Android 16 (API 36), Device, CPU ABIs có `x86_64`.
- [ ] Xoay ngang (Ctrl+← trong máy ảo): nội dung không bị che, không chạm viền, cuộn được.
- [ ] Không có thông báo xin quyền nào.

## Ghi chú kỹ thuật
- compileSdk 37.2 (thư viện AndroidX mới bắt buộc), targetSdk 36 (Google Play đang yêu cầu), minSdk 24.
- ABI: arm64-v8a, armeabi-v7a, x86_64 (x86_64 để test lõi giả lập trên máy ảo PC ở mốc 2).
- Chưa có git; chưa đẩy đi đâu cả.
