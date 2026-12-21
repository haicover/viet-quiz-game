# Hội Trí Việt — Quiz Game Tiếng Việt (Bản chạy thử nội bộ)

Game đố vui tiếng Việt nội bộ (4 chế độ: Ca dao tục ngữ, Sắp xếp chữ cái, Nhìn hình đoán chữ, Đố mẹo 4 lựa chọn), xây dựng trên Java 21, Spring Boot, PostgreSQL, Flyway và HTML/CSS/JS thuần.

## Yêu cầu môi trường
- JDK 21 (`JAVA_HOME` trỏ tới JDK 21)
- Maven 3.9+
- Docker & Docker Compose

## Chạy bản Dev tại máy
1. Sao chép `.env.example` thành `.env` và đổi mật khẩu nội bộ.
2. Khởi động PostgreSQL:
   ```powershell
   docker compose up -d --wait
   ```
3. Chạy kiểm thử (JUnit 5 + Testcontainers):
   ```powershell
   mvn test
   ```
4. Chạy ứng dụng:
   ```powershell
   mvn spring-boot:run
   ```
   Mở trình duyệt tại `http://localhost:8080/` và đăng nhập bằng tài khoản admin đã cấu hình trong `.env` (`ADMIN_BOOTSTRAP_USERNAME` / `ADMIN_BOOTSTRAP_PASSWORD`).

## Đóng gói & Chạy bản thử (`staging`)
```powershell
mvn package -DskipTests
$env:SPRING_PROFILES_ACTIVE="staging"
java -jar target/viet-quiz-game-0.1.0-SNAPSHOT.jar
```

## Backup database hằng ngày
- Windows: `.\scripts\backup-db.ps1`
- Linux/macOS: `./scripts/backup-db.sh`

## Lưu ý quan trọng trước khi mở công khai (Production Checklist)
Bản hiện tại chỉ dùng **nội bộ có mời**. Trước khi mở công khai cho người dùng bên ngoài, **bắt buộc** rà soát và bổ sung:

### 1. Pháp lý & Tuân thủ (rà lại cùng luật sư)
- Xác thực **OTP** (số điện thoại/email) nếu chuyển sang mô hình tài khoản công khai.
- **Giới hạn giờ chơi** theo quy định hiện hành.
- **Phân loại độ tuổi** hiển thị rõ ràng trước khi vào game.
- **Hồ sơ cấp phép** phát hành trò chơi điện tử trên mạng.
- Rà soát lại **nguồn & giấy phép** toàn bộ câu ca dao, tục ngữ, hình ảnh trước khi bật `active = true`.

### 2. Kỹ thuật & Vận hành
- Chuyển từ Docker Compose local sang PostgreSQL managed/production có **HTTPS/TLS** (bật `Secure` cookie).
- Cấu hình Redis/distributed rate limiter nếu chạy nhiều instance backend.
- Thiết lập lịch chạy tự động hằng ngày cho `scripts/backup-db.ps1` hoặc `scripts/backup-db.sh`.
