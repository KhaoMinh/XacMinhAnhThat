# Xác thực nguồn gốc ảnh bằng chữ ký số & Phát hiện ảnh giả mạo / AI

Đồ án môn học **Bảo mật thông tin** — Trường Đại học Công nghệ TP. Hồ Chí Minh (HUTECH).

* **Giảng viên hướng dẫn:** ThS. Đinh Phương Nam

* **Sinh viên thực hiện:**

  * Phùng Minh Khoa — Lớp `24TXTHM1` — MSSV: `2410060422`

  * Lê Ngọc Minh Trang — Lớp `24TXTHM1` — MSSV: `2410060435`

## 1. Giới thiệu

Ứng dụng Desktop viết bằng **Java Swing** (chỉ sử dụng thư viện chuẩn của JDK, không cần thư viện ngoài) gồm 3 chức năng chính:

1. **Tab 1 — Ký số ảnh / chữ ký:** Chuẩn hóa ảnh về định dạng `TYPE_INT_ARGB`, tính mã băm `SHA-256` trên toàn bộ điểm ảnh, ký số bằng `RSASSA-PSS` (RSA 2048-bit, MGF1-SHA256, salt 32 byte) và nhúng 3 chunk `tEXt` (`PIXEL_SHA256`, `RSA_PSS_SIG`, `PKI_CERT_ID`) kèm mã kiểm lỗi `CRC-32` vào ngay trước chunk `IEND` của tệp PNG.

2. **Tab 2 — Kiểm tra & Thử giả mạo:** Đọc các chunk `tEXt`, kiểm tra định danh chứng thư PKI, xác minh chữ ký `RSA-PSS` và đối chiếu `PIXEL_SHA256`. Hỗ trợ mô phỏng 2 kịch bản tấn công: sửa 1 điểm ảnh (`+1 LSB` kênh Blue tại tâm ảnh) và cắt ảnh (`Crop`).

3. **Tab 3 — Ảnh thật & Ảnh nghi ngờ AI:** Đánh giá mức độ nghi ngờ bằng thuật toán sai phân cường độ điểm ảnh cục bộ (heuristic minh họa), hiển thị bản đồ nhiệt mô phỏng Grad-CAM và khoanh vùng vị trí nghi ngờ.

## 2. Cấu trúc mã nguồn

```
src/
└── xacminhanhthat/
    ├── XacMinhAnhThat.java          # Lớp khởi chạy chính (main) trên Swing EDT
    ├── XacMinhAnh.java              # Giao diện JFrame gồm 3 tab chức năng
    ├── CryptoPngService.java        # Sinh khóa RSA-2048, băm SHA-256, ký/xác minh, đọc/ghi chunk tEXt
    ├── TamperAndAiAnalyzer.java     # Giả lập +1 LSB, Crop, phân tích heuristic & tạo ảnh mẫu
    └── TaoMinhChungChuaBaoVe.java   # Tiện ích tạo bộ ảnh PNG thường (chưa ký) để đối chứng

```

## 3. Yêu cầu môi trường & Cài đặt

* **Java Development Kit (JDK):** Phiên bản **JDK 11 trở lên** (khuyến nghị JDK 17 hoặc JDK 21, vì mã nguồn sử dụng `RSASSA-PSS` và `String.isBlank()`).

* **IDE (khuyến nghị):** Apache NetBeans IDE (hoặc IntelliJ IDEA / Eclipse).

* **Thư viện ngoài:** Không yêu cầu (100% thư viện chuẩn JDK: `java.security`, `javax.imageio`, `javax.swing`, `java.awt`, `java.util.zip.CRC32`).

### Tải mã nguồn

```
git clone https://github.com/KhaoMinh/XacMinhAnhThat.git
cd XacMinhAnhThat

```

## 4. Hướng dẫn chạy ứng dụng

### Cách 1: Chạy bằng NetBeans IDE (khuyến nghị)

1. Mở **NetBeans IDE** → chọn **File → Open Project...** và trỏ tới thư mục dự án.

2. Kiểm tra JDK của dự án là **JDK 11+** (chuột phải vào dự án → **Properties → Libraries / Sources**).

3. Nhấn **F6** (hoặc nút **Run Project**) để khởi chạy lớp chính `xacminhanhthat.XacMinhAnhThat`.

### Cách 2: Biên dịch và chạy bằng dòng lệnh (CLI)

Từ thư mục gốc của dự án (chứa thư mục `src/`):

```
# Biên dịch toàn bộ mã nguồn
mkdir -p out
javac -encoding UTF-8 -d out src/xacminhanhthat/*.java

# Chạy ứng dụng giao diện chính
java -cp out xacminhanhthat.XacMinhAnhThat

```

### Chạy tiện ích tạo ảnh đối chứng "Chưa bảo vệ" (tùy chọn)

Lớp `TaoMinhChungChuaBaoVe` tạo bộ ảnh PNG thường (chưa ký số) gồm ảnh gốc, ảnh sửa 1 pixel (`+1 LSB`), ảnh lưu rồi mở lại và ảnh cắt 80%, đồng thời in danh sách chunk và `PIXEL_SHA256` ra console:

```
java -cp out xacminhanhthat.TaoMinhChungChuaBaoVe

```

Ảnh xuất ra sẽ được lưu tại thư mục `~/MinhChung_ChuaBaoVe` (nằm ngoài thư mục repo Git để tránh làm bẩn kho mã nguồn).

## 5. Tài khoản demo & Dữ liệu kiểm thử

Ứng dụng là phần mềm Desktop chạy cục bộ (**không có hệ thống đăng nhập / cơ sở dữ liệu**), nên **không cần tài khoản hay mật khẩu** để sử dụng.

Nhóm đã tích hợp sẵn dữ liệu demo trực tiếp trên giao diện để kiểm thử nhanh:

| Thành phần | Giá trị / Nút thao tác demo | Mục đích | 
| ----- | ----- | ----- | 
| **Định danh chứng thư PKI demo** | `CN=HUTECH-Forensics-CA, O=PKI-Demo, C=VN` | Nhúng vào chunk `PKI_CERT_ID` khi ký số | 
| **Ảnh chữ ký mẫu (Tab 1)** | Nút **Dùng chữ ký mẫu** (`480×200` ARGB) | Ký số và xuất tệp `.png` thử nghiệm | 
| **Kiểm tra nhanh (Tab 2)** | Nút **Lấy file vừa ký ở Tab 1** | Xác minh ảnh nguyên bản (`VALID_IMAGE`), sau đó thử **Sửa 1 điểm ảnh (+1 LSB)** và **Cắt ảnh (Crop)** (`TAMPERED_IMAGE`) | 
| **Ảnh chân dung mẫu (Tab 3)** | Nút **Mẫu Ảnh thật (Real)** & **Mẫu Ảnh nghi ngờ AI (Fake)** | Minh họa luồng phân tích sai phân cục bộ, bản đồ nhiệt và khoanh vùng nghi ngờ | 

> **Lưu ý khi thử nghiệm Tab 1 & Tab 2:** Cặp khóa RSA-2048 được sinh mới trong bộ nhớ mỗi lần khởi chạy ứng dụng. Do đó, tệp `.png` đã ký ở một phiên chạy chỉ xác minh thành công trong **cùng phiên chạy đó** (nếu tắt ứng dụng và mở lại, cặp khóa mới sẽ khác nên xác minh tệp cũ sẽ báo không hợp lệ).

## 6. Lưu ý bảo mật 

* **Không có khóa bí mật cứng trong mã nguồn:** Trong `CryptoPngService.java`, cặp khóa `rsaKeyPair` (RSA 2048-bit) được tạo động trong bộ nhớ bằng `KeyPairGenerator` mỗi khi chạy ứng dụng và **không** được lưu trữ hay commit lên Git.

* **Không commit tệp khóa hoặc cấu hình nhạy cảm:** Nếu mở rộng dự án sang lưu trữ chứng thư/khóa lâu dài (`.p12`, `.jks`, `.pem`, `.key`, `.env`), tuyệt đối không đưa các tệp này và mật khẩu thật lên repository. Hãy bổ sung các dòng sau vào `.gitignore`:

```
# Tệp khóa mật mã, chứng thư và biến môi trường
*.p12
*.pfx
*.jks
*.keystore
*.pem
*.key
*.crt
.env
*.secret

# Tệp build và tệp ảnh xuất tạm khi thử nghiệm
out/
build/
dist/
*.png

```