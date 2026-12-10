# GT Player – Hướng dẫn test: theme tay cầm + tự sửa layout

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug) · Máy test: máy ảo GT_Test (Android 16), game SNES

## Đã làm
- **4 theme tay cầm**: Night Gold (mặc định), Classic Gray, Super 16, Famicom Red. Đổi theme trong **Settings → Controller theme** hoặc trong **menu ☰ lúc chơi** (đổi ngay, không cần thoát game).
- **Sửa layout** (menu ☰ → **Edit layout**):
  - Kéo một nút để di chuyển. Chạm để chọn, rồi **Smaller / Bigger** đổi cỡ (70%–150%).
  - **Reset** về layout gốc, **Done** để lưu.
  - Mỗi hệ máy (SNES, GBA, NES…) có layout riêng. Nút không ra khỏi cột bên trái/phải, nên không che màn game.
- **Settings**: **Export layouts** (1 file `.json` gồm theme và layout mọi hệ máy), **Import layouts**, **Reset layouts** (hỏi lại trước khi xóa).
- Icon app mới, màn khởi động tím.
- Mã nguồn công khai: https://github.com/gametranslate/gt-player

## Kết quả em đã chạy
| Mục | Kết quả |
|---|---|
| Đổi theme trong menu lúc chơi | PASS |
| 4 theme hiển thị đúng màu | PASS (ảnh `docs/screenshots/controller-themes.png`) |
| Edit layout: kéo d-pad lên, phóng to 120%, Done | PASS |
| Thoát hẳn app, mở lại game: layout vẫn giữ | PASS |
| Export layouts ra file JSON | PASS |
| Reset layouts → layout về mặc định | PASS |
| Import lại file → layout và theme quay lại | PASS |
| Build từ clone sạch trên GitHub + unit test | PASS |
| Layout riêng cho GBA / NES / GB / WS | NOT_RUN (chỉ thử SNES) |
| Nhập file layout hỏng hoặc sai định dạng | NOT_RUN (có code chặn, chưa thử) |
| Máy thật nhiều cỡ màn hình | NOT_RUN |

## Cách test
1. Cài bản mới: `cd "D:\GT Player"; .\gradlew.bat installDebug`
2. Mở một game → bấm ☰ → chọn theme → **Edit layout** → kéo, đổi cỡ → **Done**.
3. Thoát game, mở lại: layout phải giữ nguyên.
4. Settings → **Export layouts** → **Reset layouts** → **Import layouts** chọn file vừa xuất.

## Ghi chú
- Lúc sửa layout game vẫn chạy phía sau, các nút không bấm được cho tới khi bấm Done.
- Layout màn dọc chưa có (để mốc sau nếu anh cần).
