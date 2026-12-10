# GT Player – Hướng dẫn test mốc 3 (vá patch offline)

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug) · Máy test: máy ảo GT_Test (Android 16)

## Đã làm
- Bộ vá **BPS / UPS / IPS** tự viết bằng Kotlin (`app/src/main/java/.../patch/Patcher.kt`), không thư viện ngoài.
  - BPS/UPS: kiểm CRC của file patch, của ROM nguồn và của game sau khi vá.
  - IPS: có cả bản ghi RLE và cắt cỡ file; IPS không có CRC nên không kiểm được đúng ROM.
- Kiểm ROM: CRC32 + kích thước; SNES có `size % 1024 == 512` thì bỏ 512 byte header copier rồi mới tính.
- Màn **RIGHT ROM** và **NOT THIS ROM** theo mockup (YOUR FILE vs NEEDED, lý do thường gặp, Pick another file, Ask on the forum).
- Game đã vá lưu ở bộ nhớ riêng của app: `files/games/<tên>/game.sfc` + `original.sfc` (ROM gốc đã bỏ header, để sau này vá lại khi có bản patch mới mà không bắt chọn lại file) + `game.json` + `saves/`. File gốc của người chơi không bị sửa.
- Trang chủ (tạm, đến mốc 5 thay bằng Library): nút **Patch a game (offline test)**, mục **MY GAMES**.
- Font thật: Inter + Press Start 2P (OFL) đã gắn vào app.
- Sửa thêm: SNES giờ hiện đúng 8:7 (trước đó Snes9x mặc định 4:3 nên có viền đen); nút giữ tối thiểu 60 ms để chạm rất nhanh vẫn ăn.

## Kết quả em đã chạy
| Mục | Kết quả |
|---|---|
| Unit test bộ vá (BPS đủ 4 loại lệnh, UPS, IPS thường + RLE, patch hỏng, sai ROM, header SNES, so CRC): 10 test | PASS |
| Vá thật Gokinjo Boukentai v1.0.8 (BPS) trên PC, ra đúng CRC B821BC20 | PASS |
| Trong app: chọn patch qua bộ chọn file | PASS |
| Chọn ROM sai (Albert Odyssey 2) → NOT THIS ROM, hiện đúng 2 CRC | PASS |
| Pick another file → ROM đúng → RIGHT ROM, 3 dòng DONE | PASS |
| Play now → game chạy, menu hiện chữ tiếng Anh + gametranslate.us | PASS |
| Game có trong MY GAMES, mở lại từ đó | PASS |
| SNES hiện 8:7 không viền | PASS |
| ROM SNES có header 512 byte | NOT_RUN trong app (chỉ unit test); anh có file .smc có header thì thử |
| Patch UPS / IPS thật | NOT_RUN (chưa có file thật; unit test PASS) |
| ROM trong .zip | NOT_RUN trong luồng vá |

Ảnh: `docs/m3-patch-flow.png`.

## Cách test
1. Mở máy ảo, cài bản mới: `cd "D:\GT Player"; .\gradlew.bat installDebug`
2. Kéo thả vào cửa sổ máy ảo: file patch `.bps` và ROM (vào thư mục Download).
3. App → **Patch a game (offline test)** → **Pick patch file** → chọn patch → **Add your ROM** → chọn ROM.
   (Trong bộ chọn file: bấm ☰ → Downloads, chạm vào **tên file**, đừng chạm biểu tượng phóng to ở góc thẻ.)
4. Chạy unit test (tùy chọn): `.\gradlew.bat testDebugUnitTest`. Thêm biến `GT_LOCAL_ROMS=D:\ROMS` để chạy cả bài vá Gokinjo thật.

## Dò từng mục
- [ ] Chọn ROM sai → NOT THIS ROM, 2 ô YOUR FILE / NEEDED cao bằng nhau.
- [ ] Pick another file → chọn đúng → RIGHT ROM → Play now → chơi được, chữ tiếng Anh.
- [ ] Thoát ra, mở lại từ MY GAMES; save trong game còn.
- [ ] Vá lại cùng game lần nữa: không lỗi (ghi đè bản cũ, giữ save).
- [ ] Thử 1 file .zip chứa ROM ở bước Add your ROM.
- [ ] Thử 1 patch .ips hoặc .ups nếu anh có (màn sẽ ghi "ROM ADDED" thay vì "RIGHT ROM" với IPS vì không kiểm được).

## Cần anh quyết
- **Giữ bản ROM gốc trong app** để cập nhật patch sau này không phải chọn lại file (tốn thêm dung lượng bằng 1 ROM mỗi game, SNES ~1–4 MB, GBA tới 32 MB). Em đang để **giữ**. Anh muốn giữ, hay bỏ và khi có bản mới thì bắt chọn lại file?
- Link **Ask on the forum** đang trỏ tạm về trang chủ gametranslate.us. Anh cho em link diễn đàn đúng.
