# GT Player – Hướng dẫn test mốc 4 (catalog từ site)

Ngày: 2026-12-10 · Bản app: 0.1.0 (debug) · Plugin: GT Playground 1.16.0 · Máy test: máy ảo GT_Test (Android 16)

Anh chọn: **chỉ test phía app với site giả lập**. Code PHP chưa chạy lần nào, chưa deploy lên site thật.

## Đã làm
### Site (plugin GT Playground 1.16.0)
- File mới `includes/app-api.php`, 2 endpoint REST:
  - `GET /wp-json/gt/v1/app-catalog`: danh sách bản dịch cho app. Mỗi game có id, tên, version, hệ máy, ảnh, link, ROM cần (CRC32, cỡ, tên file) và patch (định dạng, CRC sau vá, cỡ, SHA-256, link tải). Cache 12 giờ, tự xóa cache khi lưu bài.
  - `GET /wp-json/gt/v1/app-patch/{id}`: trả đúng file patch (BPS/UPS/IPS), **không bao giờ trả ROM**. Giới hạn 60 lượt/giờ cho mỗi mạng (đổi bằng filter `gtpg_app_patches_per_hour`). Lỗi: 404 không có, 429 tải quá nhiều, 409 patch vừa đổi.
- Admin: thêm hệ WS/WSC (ghi chú "GT Player app only") và ô **Original ROM file name** để app hiện đúng tên ROM cần tìm.
- `readme.txt`: changelog 1.16.0.
- Gói: `dist/gt-playground-1.16.0.zip` (không có ROM, không có thư mục `.local`).

### App
- Trang chủ có nút **Translations from the site** → danh sách bản dịch → trang game (WHAT YOU NEED: tên ROM, CRC32, cỡ) → **Add your ROM**.
- App kiểm ROM **trước**, chỉ tải patch khi ROM đúng. Patch tải về được kiểm cỡ + SHA-256, lưu cache.
- Danh sách được lưu lại, mất mạng vẫn mở được bản đã tải lần trước.
- `game.json` lưu thêm catalogId, version, SHA-256 patch, để mốc 5 làm thông báo **Update**.
- Bản release chỉ gọi `https://gametranslate.us`, chỉ HTTPS. Bản debug cho đổi địa chỉ site để test.
- `tools/mock_site.py`: site giả lập 2 endpoint trên máy (cổng 8765), phát patch từ một thư mục.

## Kết quả em đã chạy
| Mục | Kết quả |
|---|---|
| Site giả lập trả catalog đúng định dạng (Gokinjo: CRC 33374F65, 2621440 byte) | PASS |
| App: Translations from the site → hiện 1 game, nhãn SNES, v1.0.8 | PASS |
| Trang game hiện WHAT YOU NEED đúng tên, CRC, cỡ | PASS |
| ROM sai (Albert Odyssey 2) → NOT THIS ROM, NEEDED hiện "Gokinjo Boukentai (Japan).sfc"; **không tải patch** (log site không có request) | PASS |
| ROM đúng → app tải `app-patch/123` → RIGHT ROM, 3 dòng DONE | PASS |
| Play now → game chạy | PASS |
| game.json có catalogId 123 + SHA-256 patch | PASS |
| Mở lại game từ MY GAMES | PASS |
| Unit test bộ vá (10 test) | PASS (mốc 3, không đổi) |
| Endpoint PHP thật (WordPress) | NOT_RUN (anh chọn không chạy PHP) |
| Giới hạn 60 lượt/giờ, lỗi 429/409 | NOT_RUN (chỉ có trong PHP) |
| Trang admin: ô WS/WSC, Original ROM file name | NOT_RUN |
| Mất mạng → mở danh sách đã lưu | NOT_RUN |
| Patch tải về sai SHA-256 → báo lỗi | NOT_RUN (có code, chưa thử) |

Ảnh: `docs/m4-catalog-flow.png` (danh sách → trang game → RIGHT ROM → NOT THIS ROM → game chạy).

## Cách test phía app (như em đã làm)
1. Bật site giả lập (cần Python):
   `cd "D:\GT Player"; python tools/mock_site.py D:\ROMS`
   (thư mục chứa file `Gokinjo_Boukentai_EN_v1.0.8.bps`; site chỉ phát patch.)
2. Cài app: `.\gradlew.bat installDebug`
3. Mở app trỏ vào site giả lập:
   `adb shell am start -n us.gametranslate.player/.MainActivity --es server http://10.0.2.2:8765`
4. **Translations from the site** → **Gokinjo Boukentai** → **Add your ROM** → chọn ROM trong Download.
   (Bộ chọn file: chạm vào **tên file**, đừng chạm biểu tượng phóng to.)
5. Thử cả ROM sai để thấy NOT THIS ROM.

## Khi anh muốn test PHP thật (sau này)
- Cài `dist/gt-playground-1.16.0.zip` lên **staging**, không lên site thật.
- Vào một bài game: chọn hệ máy, tải patch BPS/UPS/IPS, điền CRC ROM gốc + **Original ROM file name**, lưu.
- Mở `https://<staging>/wp-json/gt/v1/app-catalog`: phải thấy game đó.
- Mở link `patch.url`: phải tải về đúng file patch.
- Mở app bản debug với `--es server https://<staging>`.

## Lưu ý
- Patch là file tải công khai (anh đã chọn). ROM không bao giờ lên site.
- Không có ROM nào trong repo hay trong zip.
