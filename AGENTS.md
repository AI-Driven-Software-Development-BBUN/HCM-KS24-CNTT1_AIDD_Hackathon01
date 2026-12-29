# AGENTS.md

Hướng dẫn cho các agent (Antigravity, Claude Code, ...) làm việc trong repository này.

## Bối cảnh

`booknest-library/` là ứng dụng nội bộ để thủ thư BookNest quản lý phiếu mượn sách: Backend Java 17 + Spring Boot 3 + MySQL (cổng 8080), Frontend React + Vite (cổng 5173). Phần xem danh sách, tìm phiếu mượn và tạo phiếu đặt giữ đã có; việc cần làm là sửa các lỗi thủ thư báo và làm tiếp chức năng còn thiếu.

Đây là bài hackathon. **Giảng viên chấm bằng một bộ dữ liệu khác `init.sql`** (cùng cấu trúc bảng; khác sách, thành viên, ngày, số tiền, số điểm). Mã viết cứng id, ngày hay số tiền của dữ liệu mẫu, kể cả ở frontend, sẽ không có điểm.

## Lệnh thường dùng

Lệnh viết cho PowerShell, chạy từ `booknest-library/`.

```powershell
# Gradle 8.10.2 chạy được với JDK 17 đến 23 (JDK 24+ không hỗ trợ), và máy phải có JDK 17 cho toolchain.
# Nếu JAVA_HOME là Java 8, gradlew hỏng ngay ở bước tải Gradle với lỗi "PKIX path building failed".
$env:JAVA_HOME = "<đường dẫn JDK 17>"

# Backend (chạy từ backend/ vì application.properties đọc ../.env)
cd backend
.\gradlew.bat bootRun
.\gradlew.bat build
.\gradlew.bat test
.\gradlew.bat test --tests "com.booknest.service.LoanServiceTest.methodName"   # một test

# Frontend (chạy từ frontend/)
npm ci
npm run dev
npm run build

# Tạo lại CSDL (chạy từ booknest-library/): dừng Backend trước, chạy xong thì bật lại
cmd /c "mysql -u root -p --default-character-set=utf8mb4 < database\init.sql"
```

- `init.sql` **xoá toàn bộ `booknest_db`**, kể cả bảng tự tạo. Hỏi người dùng trước khi chạy.
- Lần đầu: chép `.env.example` thành `.env` rồi điền mật khẩu MySQL.
- Backend có test JUnit trong `src/test`. Dự án chưa cấu hình lint và frontend chưa có công cụ test. Kiểm tra frontend bằng `npm run build` và chạy thật.

## Kiến trúc

**Backend** (`com.booknest`): `controller` → `service/LoanService` → `repository` (Spring Data JPA) → `model`.

- `LoanService` lo danh sách, tạo phiếu, nhận sách và ngày hệ thống; `RenewalService` lo gia hạn và lịch sử; `ReturnService` lo trả sách, phí hỏng và điểm thưởng (quy tắc sách hỏng nhẹ do người dùng chốt, xem mục 4.3 của đặc tả); `MemberReportService` lo báo cáo. Phạt trễ chỉ tính bằng `LateFineCalculator`, dùng chung cho gia hạn và trả sách. Lọc `status`, `keyword` và `memberId` làm trong bộ nhớ, không phải bằng câu truy vấn.
- Ngày hiện tại luôn lấy từ `LoanService.getToday()` (`BOOKNEST_TODAY` trong `.env`). Không dùng `LocalDate.now()` hay `new Date()`. Frontend lấy ngày này từ `GET /api/health`.
- Lỗi nghiệp vụ: ném `ApiException(status, message)`, `GlobalExceptionHandler` đổi thành `{ "error": "..." }`. Handler còn bắt JSON hỏng và tham số sai kiểu (như `/api/loans/abc/pickup`). Loại lỗi khác vẫn trả body mặc định của Spring, sai quy ước.
- Jackson mặc định tự ép kiểu: `2.5` hay `"3"` gửi vào trường `Integer`/`Long` của DTO không gây lỗi. Trường cần số nguyên nghiêm ngặt phải nhận `JsonNode` và tự kiểm tra, như `RenewalController`.
- Response luôn bọc trong object có tên: `{ "loans": [...] }`, `{ "loan": {...} }`.
- `Loan` trả thẳng ra JSON kèm `book` và `member` lồng bên trong (EAGER). `open-in-view=false`, nên quan hệ LAZY mới thêm sẽ lỗi khi serialize ngoài transaction.
- Thao tác ghi nhiều bảng phải có `@Transactional`. Quy tắc cộng dồn theo thành viên còn cần khoá: xem `RenewalService.renewLoan`, khoá dòng phiếu rồi dòng thành viên, mức `READ_COMMITTED`. Thao tác mới đụng tới các dòng này phải khoá theo cùng thứ tự để tránh khoá chết. `Loan` nạp sẵn `member` trước khi có khoá thành viên, nên muốn sửa điểm phải `EntityManager.refresh(member, PESSIMISTIC_WRITE)` như `ReturnService`, nếu không sẽ ghi đè điểm vừa cộng. Mockito không kiểm được khoá; dùng `concurrency.sh` trong `evidence/4.2/`, `evidence/4.3/` và `evidence/4.3/same-member-returns.sh` trên MySQL thật.
- `LoanService` nhận repository và chuỗi ngày qua constructor, nên unit test được bằng Mockito, không cần Spring hay MySQL. Dự án không có H2: `@SpringBootTest` sẽ nối vào MySQL thật.

**CSDL**: `ddl-auto=update`, nên bảng của `@Entity` mới được Hibernate tạo khi Backend khởi động. Bộ dữ liệu chấm có thể không có bảng lịch sử gia hạn, và phiếu nạp sẵn có thể đã gia hạn mà không có dòng lịch sử nào. Vì vậy lấy số lần và số ngày đã gia hạn từ `loans.renewal_count` và `loans.renewed_days`, không đếm từ bảng lịch sử.

**Frontend**: toàn bộ giao diện và state nằm trong `src/App.jsx`, không dùng router hay thư viện state. Mọi lệnh gọi API đi qua `src/api/loansApi.js`; `parseResponse` ném `Error` với nội dung `error` của Backend để hiện lên banner. Sau khi ghi dữ liệu, gọi `refreshList()` để tải lại phiếu và điểm thành viên. Vite proxy `/api` sang cổng 8080, nên dùng đường dẫn tương đối. Chữ trên giao diện là tiếng Việt.

## Quy ước nghiệp vụ

- `TODAY = 2026-12-22`, đọc từ `BOOKNEST_TODAY`. Không sửa giá trị này.
- Mỗi đầu sách có nhiều bản; không quản lý số bản còn trong kho.
- Hạn trả = `borrowDate` + 14 ngày. Với phiếu `RESERVED`, `borrowDate` là ngày hẹn đến lấy sách.
- Trạng thái: `RESERVED` (đã đặt giữ, chưa lấy sách), `BORROWED` (đang mượn), `RETURNED` (đã trả), `CANCELLED` (đã huỷ). `RESERVED` và `BORROWED` là phiếu đang giữ; mỗi thành viên giữ tối đa 3 phiếu.
- Số ngày trễ = max(0, `TODAY` − `dueDate`). Trả đúng ngày hạn trả là trễ 0 ngày.
- Phạt trễ, dùng chung cho gia hạn (4.2) và trả sách (4.3), theo mức phạt ngày `daily_fine` của sách:
  - ngày trễ 1 đến 3: mỗi ngày 1 lần mức phạt; từ ngày thứ 4: mỗi ngày 2 lần;
  - mỗi lần tính phạt không vượt quá giá sách;
  - ví dụ mức phạt 4.000, trễ 5 ngày: 3 × 4.000 + 2 × 8.000 = 28.000.
- Tiền là số nguyên VND. Điểm thưởng là số nguyên, không bao giờ âm.
- Mã lỗi: 400 dữ liệu sai, 404 không tìm thấy, 409 vi phạm trạng thái hoặc quy tắc.
- Tên tệp, lớp, biến, hàm, bảng, cột mới đặt bằng tiếng Anh có nghĩa.

## API đã có (không được làm hỏng)

| API | Ghi chú |
|---|---|
| `GET /api/health` | `ok`, `today` |
| `GET /api/books`, `GET /api/members` | thành viên kèm `points` |
| `GET /api/loans?status=&keyword=&memberId=` | tăng dần theo id; `keyword` tìm theo tên sách, không phân biệt hoa thường |
| `POST /api/loans` | gửi `memberId`, `bookId`, `borrowDate`; tạo phiếu `RESERVED`, trả 201 |
| `POST /api/loans/{id}/pickup` | không body; `RESERVED` → `BORROWED` trong 3 ngày giữ sách |
| `POST /api/loans/{id}/renew` | gửi `extraDays` (1 đến 7); trả `loan`, `fine` của lần này, `history` |
| `GET /api/loans/{id}/renewals` | `history`, lần cũ nhất trước |
| `POST /api/loans/{id}/return` | `condition` tuỳ chọn: `GOOD` (mặc định) hoặc `MINOR_DAMAGE`; trả `loan` kèm phạt, phí hỏng, điểm thay đổi |
| `GET /api/reports/members?from=&to=` | `members`: số phiếu trả, số phiếu trễ, tổng phạt (không gồm phí hỏng) của từng thành viên theo ngày trả, tính cả hai đầu |

## Dữ liệu mẫu

`init.sql` nạp 7 sách, 5 thành viên, 20 phiếu. Lịch sử của các phiếu đã gia hạn hoặc đã trả (phiếu không có ở đây là chưa gia hạn lần nào):

| Phiếu | Diễn biến |
|---|---|
| 9 | Đã gia hạn 2 lần, tổng 7 ngày, không nộp phạt; đang mượn |
| 13 | Trả 2026-11-30, +10 điểm |
| 14 | Trả 2026-12-11, phạt trễ 10.000, 0 điểm |
| 15 | Gia hạn 1 lần, 4 ngày, không phạt; trả 2026-12-17, phạt trễ 70.000, −10 điểm |
| 16 | Trả 2026-12-12, +10 điểm |
| 17 | Gia hạn 2026-11-26 khi quá hạn 2 ngày: thêm 7 ngày, phạt 16.000; trả 2026-12-07, phạt trễ 40.000, −10 điểm |

Phiếu 17 cho thấy khi gia hạn lúc đã quá hạn, hạn trả mới tính từ **ngày gia hạn** (11-26 + 7 = 12-03), không phải từ hạn cũ. Các phiếu 14, 15 và 17 dùng được làm ca kiểm thử cho công thức phạt.

## Phạm vi và giới hạn

- Làm lần lượt từng mục 4.1, 4.2, 4.3. Đặc tả ở `spec/booknest-spec.md`, kế hoạch ở `plans/booknest-plan.md`; cập nhật cả hai trước khi viết mã của mục đó. Mục nào chưa có trong đặc tả thì hỏi người dùng quy tắc, không tự đoán.
- `sample-agent.diff` là mã có lỗi để phản biện ở mục 4.4. Không sửa, không `git apply`, không lấy làm đặc tả.
- `submission.md` là phiếu nộp bài: chỉ ghi kết quả đã chạy thật, không bịa đầu ra.
- Đường dẫn API mới, bảng lịch sử gia hạn và giao diện được tự thiết kế, đề không quy định sẵn. Mỗi chức năng phải làm đủ Backend, MySQL và React.
- Chỉ sửa tệp liên quan đến yêu cầu; bài nộp có xét `git diff --stat` để tìm tệp bị sửa ngoài phạm vi.

## Quy trình và bàn giao (mục 4.5)

- Trước khi viết mã phải có đủ: tệp quy ước này; đặc tả nêu trường hợp biên, phạm vi không làm và quy tắc tự quyết ở mục 4.3 (trả sách hỏng nhẹ); kế hoạch chia thành từng bước, mỗi bước có cách kiểm.
- Quy tắc trả sách hỏng nhẹ do người dùng quyết định. Agent được đề xuất phương án, không được tự chốt.
- Bằng chứng trong `submission.md` được chấm 3 điểm cho mỗi mục 4.1, 4.2, 4.3, và 3 điểm cho `git diff --stat` kèm nhận xét phạm vi. Cách viết, lấy mục 2 làm mẫu:
  - tách riêng ca thành công và ca lỗi; mỗi ca có kỳ vọng theo đề, lệnh đã chạy và đầu ra thật;
  - lệnh đặt trong script `evidence/<mục>/` để chạy lại được, kèm ảnh chụp giao diện;
  - chép nguyên đầu ra, không chép lời báo cáo của agent. Đầu ra khác kỳ vọng thì sửa mã, không sửa bằng chứng;
  - chạy lại các lệnh git và `npm run build` ở mục 6 sau commit mã cuối cùng, vì kết quả cũ sẽ thiếu tệp.
- Commit đầu tiên là starter-kit chưa sửa, sau đó có ít nhất 3 commit theo tiến độ.
- Khi nộp: `npm run build` trong `frontend/` không lỗi, `git status` sạch, `git diff --stat <commit đầu> HEAD` không có tệp ngoài phạm vi.
- Không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`.
