# Nhà Mình Vui — Sân Chơi Gameshow Gia Đình Việt Nam

Nền tảng gameshow riêng tư dành cho gia đình, hỗ trợ **chơi 1 mình** và **nhiều điện thoại vào phòng bằng mã 6 ký tự (realtime WebSocket/STOMP)**, xây dựng trên **Java 21, Spring Boot 3.4.3, PostgreSQL 16, Flyway và HTML/CSS/JS thuần**.

## 5 Gameshow Việt Nam đã hoàn thiện
1. **Ai là triệu phú** (VTV3): Bản nhanh (10 câu) / Bản chuẩn (15 câu), 2 mốc an toàn, 4 quyền trợ giúp (`50:50`, `Gọi người thân`, `Người đồng hành` bình chọn realtime, `Nhà thông thái` từ câu 6), dừng cuộc chơi.
2. **Nhìn hình bắt chữ** (HanoiTV): Tái sử dụng 90+ hình SVG có sẵn, 4 vòng, gợi ý, phát hiện đáp án gần đúng/không dấu, chủ phòng bấm *"Tính đúng!"*.
3. **Vua Tiếng Việt** (VTV3): 4 vòng (*Phản xạ*, *Giải nghĩa 4→1 điểm*, *Xâu chuỗi chạm thẻ âm tiết*, *Soán ngôi*), reset điểm mỗi vòng.
4. **Nhanh như chớp** (HTV7): 2 phút trên con dốc trượt 10 nấc, sai rớt về nấc 0, tính chuỗi trả lời đúng liên tiếp dài nhất.
5. **Chiếc nón kỳ diệu** (VTV3): Vòng quay Canvas 14 ô (điểm số & ô đặc biệt), lật chữ cái tiếng Việt, 3 lỗi mất điểm vòng, giải ô chữ.

## Bảo mật riêng tư 3 lớp
- Chặn bot tìm kiếm: `robots.txt` (`Disallow: /`), header `X-Robots-Tag: noindex, nofollow, noarchive`, và thẻ meta `noindex`.
- Tùy chọn **Invite Token** qua URL (`?k=MA_BI_MAT`). Bật bằng `FAMILY_REQUIRE_INVITE_TOKEN=true` và `FAMILY_INVITE_TOKEN=...` trong `.env`.
- **Mã PIN gia đình 4–6 số** (không cần đăng ký tài khoản), giới hạn 5 lần thử sai/phút. Trang quản trị `/api/admin/**` vẫn tách riêng bằng tài khoản `ADMIN`.

## Cách chạy nhanh tại máy
1. Sao chép `.env.example` thành `.env` và đổi `POSTGRES_PASSWORD`, `FAMILY_PIN`, `ADMIN_BOOTSTRAP_PASSWORD`.
2. Khởi động PostgreSQL:
   ```powershell
   docker compose up -d --wait
   ```
3. Chạy ứng dụng:
   ```powershell
   mvn spring-boot:run
   ```
   (Hoặc đóng gói: `mvn package -DskipTests` rồi chạy `java -jar target/viet-quiz-game-0.1.0-SNAPSHOT.jar`.)
4. Mở `http://localhost:8080/` → nhập **Mã PIN gia đình** (mặc định dev là `2026` nếu chưa đổi) + tên hiển thị → tạo phòng & chia sẻ **mã 6 ký tự** cho người nhà.

## Cách chia sẻ link cho người nhà
- **Chơi chung Wi-Fi ở nhà (LAN):** Xem IP máy tính bằng `ipconfig`, gửi người nhà địa chỉ `http://<IP-MAY-TINH>:8080/`.
- **Chơi từ xa qua Internet (an toàn, có HTTPS miễn phí):** Cài `cloudflared` và chạy Cloudflare Tunnel trỏ về `http://localhost:8080`, sau đó bật `FAMILY_REQUIRE_INVITE_TOKEN=true` và chỉ gửi link `https://<ten-mien-cua-ban>/?k=<MA_BI_MAT>` kèm mã PIN cho người thân. Nếu nghi ngờ lộ link, đổi `FAMILY_PIN` hoặc `FAMILY_INVITE_TOKEN` và khởi động lại ứng dụng.

## Backup database
- Windows: `.\scripts\backup-db.ps1`
- Linux/macOS: `./scripts/backup-db.sh`
