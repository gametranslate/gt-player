# GT Player – Hướng dẫn test mốc 5 (giao diện đầy đủ)

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug) · Máy test: máy ảo GT_Test (Android 16) · Site: site giả lập (`tools/mock_site.py`)

## Đã làm
- **Style mới** theo ảnh anh gửi: nền tím đậm, khung viền vàng, chữ kem, nút chính vàng, tiêu đề font pixel. Bố cục vẫn theo mockup. Icon vẽ bằng code (không thêm thư viện).
- **Khung app**: logo + GT PLAYER, nút làm mới danh sách, 3 tab Library / My games / Settings. Header và tab cuộn cùng trang, không dính.
- **Library**: ô tìm tên game, lọc hệ máy (All, GBA, SNES, NES, GB gồm cả GBC, WS gồm cả WSC), lưới thẻ 2 cột: ảnh bài dịch (tải và lưu sẵn trên máy), nhãn hệ máy, tên, trạng thái **Add your ROM** / **Ready to play** / **Update vX**. Mất mạng thì hiện danh sách lần trước kèm dòng báo.
- **Game page**: ảnh, tên, bản patch, WHAT YOU NEED, nút Add your ROM, HOW IT WORKS 3 bước, link bài dịch. Nếu game đã có: nút **Play**; có bản mới: **Update**; dòng **Remove from My games** (hỏi lại trước khi xóa).
- **My games**: banner **"patch vX is out"** + lưu ý save, nút **Update** vá lại từ ROM gốc đã lưu (không bắt chọn lại file). Danh sách game có nút Play. Game vá từ file riêng có nút xóa.
- **Settings**: độ trong của tay cầm (30–100%), rung khi bấm, **sao lưu / khôi phục save** ra 1 file zip (chỉ có save, không có ROM), ghi chú gamepad, công cụ vá từ file / mở game không vá, About (phiên bản, link site, forum, giấy phép mã nguồn mở).
- **Màn chơi**: đổi màu theo style mới, Save / Load / Fast forward có icon, độ trong và rung lấy từ Settings.

## Kết quả em đã chạy
| Mục | Kết quả |
|---|---|
| Build debug không lỗi | PASS |
| Library: thẻ game, nhãn hệ máy, trạng thái Ready to play | PASS |
| Game page khi game đã có: Play, link bài dịch, Remove | PASS |
| Banner Update (giả lập bản cũ v1.0.7) → bấm Update → lên v1.0.8, file save trong game còn nguyên | PASS |
| Settings hiện đủ mục | PASS |
| Sao lưu save ra zip → xóa save → khôi phục → save giống hệt (so MD5) | PASS |
| Vá từ file: ROM sai → NOT THIS ROM; ROM đúng → RIGHT ROM | PASS |
| Màn chơi: Save → "Saved to slot 1 · Undo"; menu chọn ô lưu | PASS |
| Độ trong tay cầm 40% áp dụng trong màn chơi | PASS |
| Ô tìm kiếm, nút lọc hệ máy | NOT_RUN (site giả lập chỉ có 1 game) |
| Ảnh thẻ từ bài dịch | NOT_RUN (site giả lập không có ảnh) |
| Rung khi bấm | NOT_RUN (máy ảo không rung) |
| Load giữ 0,5 giây, Undo, Fast forward trên giao diện mới | NOT_RUN lại (logic không đổi từ mốc 2) |
| Remove from My games | NOT_RUN |
| Gamepad Bluetooth | NOT_RUN (không có tay cầm) |
| Màn mất mạng | NOT_RUN |

Ảnh: `docs/m5-ui.png`.

## Cách test
1. Bật site giả lập: `cd "D:\GT Player"; python tools/mock_site.py D:\ROMS`
2. Cài app: `.\gradlew.bat installDebug`
3. Mở app trỏ vào site giả lập: `adb shell am start -n us.gametranslate.player/.MainActivity --es server http://10.0.2.2:8765`
4. Thử lần lượt: Library → bấm thẻ game → Add your ROM; My games → Play; Settings → kéo độ trong, Back up saves, Restore saves.
5. Thử Update: sửa `game.json` của game thành version cũ (em đã làm bằng adb), mở lại tab My games.

## Còn chờ
- Tranh nền pixel: prompt trong `docs/ART-PROMPTS-milestone-5.md`, anh nhờ ChatGPT vẽ rồi gửi em gắn vào.
- Giấy phép GPL: app dùng LibretroDroid (GPLv3) nên khi phát hành phải công bố mã nguồn app. Cần anh chốt nơi đặt mã nguồn (ví dụ GitHub) trước mốc 7.
