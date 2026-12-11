# LAN MONITOR & ONLINE EXAM SYSTEM (HỆ THỐNG THI VÀ GIÁM SÁT PHÒNG MÁY LAN)

Hệ thống quản lý phòng máy và tổ chức thi trắc nghiệm trực tuyến trong mạng cục bộ (LAN), tích hợp cơ chế phát hiện gian lận và giám sát thời gian thực qua giao thức TCP Socket.

---

## 1. Cấu trúc các phân hệ (Modules)

| Phân hệ (Module) | Vai trò & Trách nhiệm | Công nghệ |
| :--- | :--- | :--- |
| **`lan-server`** | **Máy chủ trung tâm (Server Hub):** Mở `ServerSocket` cổng `9999`, quản lý phiên kết nối đa luồng (`ThreadPool`), xác thực tài khoản, chấm thi trắc nghiệm và điều phối dữ liệu vi phạm. | Java 21, Spring Boot, TCP Socket |
| **`lan-admin`** | **Bảng điều khiển Giám thị:** Dành cho cán bộ coi thi để quan sát trạng thái máy trạm trực tuyến, nhận cảnh báo vi phạm thẻ đỏ, xem màn hình trực tiếp, chụp ảnh minh chứng và quản lý đề thi. | Java Swing (Modern UI), Maven |
| **`lan-student`** | **Giao diện Làm bài thi Sinh viên:** Đăng nhập mã số sinh viên, nhận đề thi từ Server, đếm ngược thời gian, bảng điều hướng câu hỏi trực quan và nộp bài tự động chấm điểm. | Java Swing (Modern UI), Maven |
| **`lan-client`** | **Tiến trình Giám sát ngầm (Client Agent):** Tự động chạy ẩn dưới nền máy sinh viên (`javaw`), định kỳ 1 giây quét tiêu đề cửa sổ (qua Windows JNA) đối chiếu với `Whitelist`, phát hiện chuyển tab lạ và chụp ảnh màn hình bằng Java Robot. | Java, Windows JNA, Robot API |
| **`launcher`** | **Trình khởi chạy Windows GUI (`.exe`):** Khởi động ngầm toàn bộ hệ thống qua `javaw.exe` hoàn toàn không bật cửa sổ Console đen. | C# WinForms (`/target:winexe`) |

---

## 2. Yêu cầu môi trường

- **Hệ điều hành:** Windows 10/11 (hỗ trợ thư viện JNA quét cửa sổ hệ điều hành và trình chạy `.exe`).
- **Java Development Kit (JDK):**
  - Khuyến nghị: Cài đặt **JDK 21** (tương thích toàn bộ hệ thống từ `lan-server` đến các máy trạm).
  - Tối thiểu: JDK 21 cho máy chủ `lan-server`, JDK 17 trở lên cho máy trạm (`lan-admin`, `lan-student`, `lan-client`).

---

## 3. Cách 1: Khởi động nhanh bằng File thực thi (.exe) — Không bật Console [KHUYÊN DÙNG]

Hệ thống cung cấp sẵn 2 file thực thi Windows GUI (`.exe`) tại thư mục gốc, khởi chạy trực tiếp giao diện đồ họa mượt mà, **hoàn toàn không bật cửa sổ dòng lệnh (Console/CMD)**:

### Bước 1: Khởi động Phía Giám thị & Máy chủ (`RunServer.exe`)
Nhấp đúp chuột vào file **`RunServer.exe`**:
- Trình khởi chạy sẽ tự động kiểm tra và bật ngầm **Server Hub** tại cổng `9999` (bằng `javaw.exe`).
- Ngay khi cổng `9999` sẵn sàng, giao diện **LAN Admin Dashboard** (Giám thị) sẽ tự động mở lên.
- **Thông tin đăng nhập mặc định:**
  - **Tài khoản:** `admin`
  - **Mật khẩu:** `123456`
  - **Server IP:** `localhost` (hoặc IP LAN của máy chủ nếu đăng nhập từ máy khác).

> **Lưu ý khi tắt hệ thống:** Vì Server chạy ẩn hoàn toàn không có cửa sổ Console, khi đóng giao diện Giám thị (`Admin Dashboard`), bạn có thể chọn **"Yes"** ở hộp thoại thoát (hoặc bấm nút **"Tắt Server"** trên thanh công cụ) để tắt luôn tiến trình Server ngầm.

### Bước 2: Khởi động Phía Sinh viên (`Quiz.exe`)
Trên máy trạm của thí sinh, nhấp đúp chuột vào file **`Quiz.exe`**:
- Giao diện đăng nhập thi trắc nghiệm sẽ hiển thị ngay lập tức (không có cửa sổ Console).
- Nhập thông tin:
  - **Mã số sinh viên:** Nhập mã thí sinh (ví dụ: `SV01`, `24ITB217`...).
  - **Mật khẩu phòng thi:** `123456`
  - **Địa chỉ IP Máy chủ:** Nhập IP LAN của máy chủ Server (ví dụ: `192.168.1.100`, hoặc `localhost` nếu thử nghiệm trên cùng 1 máy).
- Ngay khi đăng nhập thành công, hệ thống tự động kích hoạt ngầm tiến trình giám sát chống gian lận (`lan-client`) bằng `javaw.exe` và tự động đóng tiến trình này khi sinh viên thoát ứng dụng thi.

---

## 4. Cách 2: Khởi động thủ công bằng dòng lệnh (Command Line)

Nếu muốn chạy từng phân hệ qua Terminal để theo dõi log trực tiếp:

```bash
# 1. Khởi động Máy chủ (Yêu cầu Java 21)
java -jar lan-server/target/lan-server-0.0.3-SNAPSHOT.jar

# 2. Khởi động Bảng điều khiển Giám thị (Admin)
javaw -jar lan-admin/target/lan-admin-1.0.1-jar-with-dependencies.jar

# 3. Khởi động Ứng dụng thi của Sinh viên (Student)
javaw -jar lan-student/target/lan-student-1.0.1-jar-with-dependencies.jar
```

---

## 5. Hướng dẫn Build lại dự án từ mã nguồn

### Build các phân hệ Java (Maven)
```bash
# 1. Build lan-server (JDK 21)
cd lan-server
mvn clean package -DskipTests

# 2. Build lan-admin
cd ../lan-admin
mvn clean package -DskipTests

# 3. Build lan-student
cd ../lan-student
mvn clean package -DskipTests

# 4. Build lan-client
cd ../lan-client
mvn clean package -DskipTests
```

### Build lại 2 file thực thi `.exe` (Windows .NET Framework `csc.exe`)
```powershell
C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /target:winexe /optimize+ /win32icon:launcher\server.ico /out:RunServer.exe /r:System.Windows.Forms.dll launcher\RunServer.cs
C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /target:winexe /optimize+ /win32icon:launcher\quiz.ico /out:Quiz.exe /r:System.Windows.Forms.dll launcher\Quiz.cs
```

---

## 6. Kịch bản kiểm thử quy trình thực tế

1. **Khởi động Giám thị:** Chạy **`RunServer.exe`** $\rightarrow$ Nhấn **ĐĂNG NHẬP** (`admin` / `123456`).
2. **Thí sinh vào phòng thi:** Chạy **`Quiz.exe`** $\rightarrow$ Nhập MSSV, mật khẩu `123456` và IP Server $\rightarrow$ Máy trạm lập tức xuất hiện trạng thái **Online (`●`)** trên danh sách của Giám thị.
3. **Làm bài thi trắc nghiệm:** Sinh viên chọn đề thi trong phòng chờ $\rightarrow$ Chọn đáp án, theo dõi tiến độ trên bảng câu hỏi $\rightarrow$ Nhấn **NỘP BÀI THI** $\rightarrow$ Xem điểm số, đáp án đối chiếu và giải thích chi tiết.
4. **Kiểm tra chống gian lận & Chụp ảnh minh chứng:**
   - Khi sinh viên mở trình duyệt web (Google Chrome, Edge...) hoặc phần mềm ngoài danh mục `Whitelist`, cột bên phải của Giám thị lập tức hiện **Thẻ cảnh báo đỏ** kèm thời gian và tên cửa sổ vi phạm.
   - Giám thị nhấp đúp vào máy sinh viên để **Xem màn hình trực tiếp (Livestream)** hoặc nhấn **"Chụp ảnh"** để lưu ảnh bằng chứng vi phạm vào thư mục `images/`.
