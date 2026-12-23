# Xác thực nguồn gốc ảnh bằng chữ ký số & Phát hiện ảnh giả mạo / AI

Đồ án môn học **Bảo mật thông tin** — Trường Đại học Công nghệ TP. Hồ Chí Minh (HUTECH).

* **Giảng viên hướng dẫn:** ThS. Đinh Phương Nam

* **Sinh viên thực hiện:**

  * Phùng Minh Khoa — Lớp `24TXTHM1` — MSSV: `2410060422`

  * Lê Ngọc Minh Trang — Lớp `24TXTHM1` — MSSV: `2410060435`

## 1. Giới thiệu

Ứng dụng Desktop viết bằng **Java Swing** (chỉ sử dụng thư viện chuẩn của JDK, không cần thư viện ngoài) gồm 3 chức năng chính, tương ứng 3 tab trên giao diện:

1. **Tab 1 — Ký số ảnh / chữ ký:** Chuẩn hóa ảnh về định dạng `TYPE_INT_ARGB`, tính mã băm `SHA-256` trên toàn bộ điểm ảnh, ký số bằng `RSASSA-PSS` (RSA 2048-bit, MGF1-SHA256, salt 32 byte) và nhúng 3 chunk `tEXt` (`PIXEL_SHA256`, `RSA_PSS_SIG`, `PKI_CERT_ID`) kèm mã kiểm lỗi `CRC-32` vào ngay trước chunk `IEND` của tệp PNG.

2. **Tab 2 — Kiểm tra & Thử giả mạo:** Đọc các chunk `tEXt`, kiểm tra định danh chứng thư PKI, xác minh chữ ký `RSA-PSS` và đối chiếu `PIXEL_SHA256`. Hỗ trợ mô phỏng 2 kịch bản tấn công: sửa 1 điểm ảnh (`+1 LSB` kênh Blue tại tâm ảnh) và cắt ảnh (`Crop`, tỷ lệ giữ lại từ 20% đến 100%, mặc định 80%).

3. **Tab 3 — Ảnh thật & Ảnh nghi ngờ AI:** Đánh giá mức độ nghi ngờ bằng thuật toán sai phân cường độ điểm ảnh cục bộ (heuristic minh họa), hiển thị bản đồ nhiệt mô phỏng Grad-CAM và khoanh vùng vị trí nghi ngờ.

## 2. Cấu trúc mã nguồn

```
src/
└── xacminhanhthat/
    ├── XacMinhAnhThat.java          # Lớp khởi chạy chính (main) trên Swing EDT
    ├── XacMinhAnh.java              # Giao diện JFrame gồm 3 tab chức năng
    ├── XacMinhAnh.form              # Tệp form của NetBeans (giao diện được dựng bằng mã)
    ├── CryptoPngService.java        # Sinh khóa RSA-2048, băm SHA-256, ký/xác minh, đọc/ghi chunk tEXt
    ├── TamperAndAiAnalyzer.java     # Giả lập +1 LSB, Crop, phân tích heuristic & tạo ảnh mẫu
    └── TaoMinhChungChuaBaoVe.java   # Tiện ích tạo bộ ảnh PNG thường (chưa ký) để đối chứng
```

## 3. Yêu cầu môi trường & Cài đặt

* **Java Development Kit (JDK):** Phiên bản **JDK 11 trở lên** (khuyến nghị JDK 17 hoặc JDK 21, vì mã nguồn sử dụng `Signature "RSASSA-PSS"` và `String.isBlank()`, đều có từ Java 11).

* **IDE (khuyến nghị):** Apache NetBeans IDE (hoặc IntelliJ IDEA / Eclipse). Dự án là dạng Ant của NetBeans (có `build.xml`, `nbproject/`).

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

Lớp `TaoMinhChungChuaBaoVe` tạo bộ ảnh PNG thường (chưa ký số) gồm ảnh gốc (`chuky_chuaky.png`), ảnh sửa 1 pixel `+1 LSB` (`chuky_chuaky_1px.png`), ảnh lưu rồi mở lại (`chuky_chuaky_1px_luulai.png`) và ảnh cắt 80% (`chuky_chuaky_crop80.png`), đồng thời in danh sách chunk, các khóa `tEXt` và `PIXEL_SHA256` của từng ảnh ra console:

```
java -cp out xacminhanhthat.TaoMinhChungChuaBaoVe
```

Ảnh xuất ra được lưu tại thư mục `~/MinhChung_ChuaBaoVe` (nằm ngoài thư mục repo Git để tránh làm bẩn kho mã nguồn). Sau khi chạy xong, chương trình tự mở thư mục này trong File Explorer (nếu hệ điều hành hỗ trợ).

## 5. Tài khoản demo & Dữ liệu kiểm thử

Ứng dụng là phần mềm Desktop chạy cục bộ (**không có hệ thống đăng nhập / cơ sở dữ liệu**), nên **không cần tài khoản hay mật khẩu** để sử dụng.

Nhóm đã tích hợp sẵn dữ liệu demo trực tiếp trên giao diện để kiểm thử nhanh:

| Thành phần | Giá trị / Nút thao tác demo | Mục đích |
| ----- | ----- | ----- |
| **Định danh chứng thư PKI demo** | Chuỗi cố định `CN=HUTECH-Forensics-CA, O=PKI-Demo, C=VN` trong `CryptoPngService.java` (không có nút hay ô nhập trên giao diện); hiện ở khung kết quả Tab 1 sau khi bấm **Ký số & xuất file ảnh** | Nhúng vào chunk `PKI_CERT_ID` khi ký số; Tab 2 đối chiếu chuỗi này khi xác minh |
| **Ảnh chữ ký mẫu (Tab 1)** | Nút **Dùng chữ ký mẫu** (`480×200` ARGB); sau đó **Ký số & xuất file ảnh** và **Tải file ảnh đã ký (.png)** | Ký số và xuất tệp `.png` thử nghiệm (hoặc dùng **Tải ảnh chữ ký lên...** để ký ảnh của bạn) |
| **Kiểm tra nhanh (Tab 2)** | Nút **Lấy file vừa ký ở Tab 1** (hoặc **Tải file .png đã ký...**), rồi **Xác minh tính toàn vẹn** | Xác minh ảnh nguyên bản (`VALID_IMAGE`), sau đó thử **Sửa 1 điểm ảnh (+1 LSB)** và **Cắt ảnh (Crop)** (`TAMPERED_IMAGE`) |
| **Ảnh chân dung mẫu (Tab 3)** | Nút **Mẫu Ảnh thật (Real)** & **Mẫu Ảnh nghi ngờ AI (Fake)** (hoặc **Tải ảnh lên kiểm tra...**) | Minh họa luồng phân tích sai phân cục bộ, bản đồ nhiệt và khoanh vùng nghi ngờ |

> **Lưu ý khi thử nghiệm Tab 1 & Tab 2:** Cặp khóa RSA-2048 được sinh mới trong bộ nhớ mỗi lần khởi chạy ứng dụng. Do đó, tệp `.png` đã ký ở một phiên chạy chỉ xác minh thành công trong **cùng phiên chạy đó** (nếu tắt ứng dụng và mở lại, cặp khóa mới sẽ khác nên xác minh tệp cũ sẽ báo không hợp lệ).
>
> Ngoài ra, nếu mở ảnh đã ký bằng một phần mềm khác rồi lưu đè, các chunk `tEXt` có thể bị mất và ảnh sẽ báo `TAMPERED_IMAGE` do thiếu chữ ký.

## 6. Giới hạn của phiên bản hiện tại

* **Chứng thư PKI chỉ ở mức minh họa:** bước kiểm tra `PKI_CERT_ID` mới đối chiếu chuỗi định danh (có chứa `HUTECH-Forensics-CA`), chưa xác thực chuỗi chứng thư X.509 hai cấp, CRL hay OCSP.

* **Tab 3 là heuristic minh họa:** chưa dùng mô hình CNN thật; bản đồ nhiệt chỉ mô phỏng Grad-CAM và các ảnh mẫu do chương trình tự tạo.

## 7. Lưu ý bảo mật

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

# Tệp build
out/
build/
dist/
```

* **Ảnh PNG xuất khi thử nghiệm:** nên lưu ngoài thư mục dự án (như `~/MinhChung_ChuaBaoVe`). Nếu muốn bỏ qua mọi tệp `*.png` trong repo thì thêm dòng `*.png` vào `.gitignore`, nhưng khi cần đưa ảnh minh họa lên repo thì phải thêm ngoại lệ, ví dụ `!docs/*.png`.
