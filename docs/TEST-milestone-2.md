# GT Player – Hướng dẫn test mốc 2 (lõi giả lập + tay cầm)

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug) · Máy test: máy ảo GT_Test (Android 16, x86_64)

## Đã làm
- Thư viện **LibretroDroid 0.14.0** (GPLv3, còn bảo trì, bản gần nhất 05/2026).
- Lõi: mGBA (GBA), Snes9x (SNES), FCEUmm (NES), Gambatte (GB/GBC), Beetle WonderSwan (WS/WSC); bản arm64-v8a + x86_64. Nguồn, phiên bản, giấy phép: `THIRD_PARTY.md`. Tải lại lõi: `tools/fetch-cores.sh`.
- Tay cầm cảm ứng **tự viết** theo mockup Play (không dùng RadialGamePad vì bỏ bảo trì từ 2022 và kiểu tròn khác mockup).
- Màn chơi ngang: game ở giữa đúng tỉ lệ (SNES/NES 8:7, GBA 3:2, GB/GBC 10:9, WS 14:9). Hệ thiếu L/R/X/Y thì ẩn nút, B/A đặt chéo.
- Save (chạm), Load (giữ 0,5 giây, có vòng chạy quanh nút), sao lưu trước mỗi Save/Load + thanh "Saved/Loaded slot N · Undo" 5 giây, Fast forward ×2 bấm bật/tắt, Menu (chọn ô 1–4, Reset, Quit), nút ẩn/hiện tay cầm.
- Save trong game (SRAM) tự ghi khi rời app, nạp lại khi mở game.
- Mở file: nút "Open a game file" (bộ chọn file Android, không xin quyền bộ nhớ), nhận cả `.zip` chứa 1 ROM. ROM được chép vào bộ nhớ riêng của app, file gốc không bị sửa.

## Kết quả em đã chạy trên máy ảo
| Mục | Kết quả |
|---|---|
| Build + cài | PASS |
| SNES (Albert Odyssey 2) lên hình | PASS |
| GBA (Super Robot Taisen R) lên hình | PASS |
| NES (Hiryuu no Ken III) lên hình | PASS |
| GB (Little Master) lên hình | PASS |
| GBC (Super Robot War X, bản Trung) lên hình | PASS |
| WS (SRT Compact 2) lên hình | PASS |
| WSC (Namco Super Wars) lên hình | PASS |
| Âm thanh: luồng âm thanh mở thành công (log AAudio OK) | PASS (log) |
| Âm thanh nghe thật | NOT_RUN (em không nghe được; anh nghe giúp) |
| D-pad phải đổi con trỏ menu (GB) | PASS |
| A, Start chuyển màn (GB) | PASS |
| Save → thanh "Saved to slot 1 · Undo" | PASS |
| Chạm nhanh Load không load | PASS |
| Giữ Load → "Loaded slot 1 · Undo", game quay về lúc lưu | PASS |
| Bấm Undo | NOT_RUN |
| Fast forward, Menu, ẩn tay cầm, L/R/X/Y/Select/B | NOT_RUN (anh dò) |
| SRAM ghi ra file khi rời app (GB: game.srm 8 KB) | PASS |
| Save trong game còn sau khi tắt mở lại | NOT_RUN |
| Mở ROM qua bộ chọn file, mở .zip | NOT_RUN (anh dò) |
| Gamepad Bluetooth / bàn phím | NOT_RUN |
| Điện thoại ARM thật | NOT_RUN (chưa có máy) |

Ảnh: `docs/m2-all-systems.png` (7 hệ + Load/Undo).

## Cách test
1. Mở máy ảo: `& "D:\Android\Sdk\emulator\emulator.exe" -avd GT_Test`
2. Cài bản mới: `cd "D:\GT Player"; .\gradlew.bat installDebug`
3. Kéo thả file ROM từ `D:\ROMS` vào cửa sổ máy ảo (nó vào thư mục Download), mở app GT Player → **Open a game file** → chọn file.
   Thử cả một file `.zip` chứa 1 ROM (anh tự nén một ROM).
4. Trong máy ảo, bấm nút bằng chuột; bàn phím PC cũng dùng được nếu bật "Enable keyboard input".

## Dò từng mục
- [ ] Mỗi hệ: có hình, **có tiếng**, không giật nặng.
- [ ] Hình đúng tỉ lệ, không méo, không chạm viền; tay cầm cân hai bên.
- [ ] D-pad: trượt ngón giữa các hướng, cả hướng chéo.
- [ ] Bấm 2 nút cùng lúc (ví dụ giữ B + bấm A).
- [ ] L/R (SNES, GBA), X/Y (SNES), Select (trừ WS).
- [ ] Save → thanh Undo 5 giây; bấm Undo → báo "Save undone".
- [ ] Load: chạm nhanh không làm gì; giữ ~0,5 giây có vòng chạy quanh nút rồi load; Undo đưa về trạng thái trước khi load.
- [ ] Menu ☰: đổi ô lưu 2–4, Save/Load theo ô mới; Reset; Quit.
- [ ] Fast forward ×2: bấm bật (nút sáng hơn, chữ "Fast forward on"), bấm lại tắt.
- [ ] Nút mắt: ẩn toàn bộ tay cầm, bấm lại hiện.
- [ ] Lưu trong game (save point của game) → Quit → mở lại → Continue vẫn còn.

## Điểm cần anh quyết / lưu ý
- **GBA và WS màn rộng**: trên điện thoại dài (như Pixel 7) không đủ chỗ cho cả game to nhất và tay cầm cỡ chuẩn. Em cho tay cầm thu nhỏ tối đa còn 85%, quá nữa thì game nhỏ lại chút (GBA ~4%, WS ~7%). SNES/NES/GB không bị ảnh hưởng.
- **Game WonderSwan chơi dọc** (một số game cầm máy xoay đứng) chưa hỗ trợ; bản này chỉ chế độ ngang.
- SNES Albert Odyssey 2: màn mở đầu có viền đen quanh hình, em đoán là do chính game (cảnh mở đầu dạng khung). Anh xem giúp vào game rồi còn viền không.
- Bỏ `armeabi-v7a` (máy 32-bit cũ) cho gọn; cần thì thêm lại sau.
