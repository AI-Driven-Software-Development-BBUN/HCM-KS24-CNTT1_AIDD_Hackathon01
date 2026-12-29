# Kế hoạch BookNest

Làm lần lượt từng mục; kế hoạch của mục sau được thêm khi đặc tả của mục đó đã duyệt.

| Mục | Tình trạng |
|---|---|
| 4.1 Tìm sách, lọc theo thành viên, nhận sách | Đã làm xong |
| 4.2 Gia hạn và lịch sử | Đã làm xong |
| 4.3 Trả sách và báo cáo | Chưa có |

---

# Mục 4.1: Tìm sách, lọc theo thành viên, nhận sách

> **Cho agent:** làm lần lượt từng việc bằng devloop:executing-plans, đánh dấu `- [x]` khi xong. Mỗi việc kết thúc bằng một commit.

**Mục tiêu:** thủ thư tìm được phiếu theo tên sách không cần đúng chữ hoa, lọc được theo thành viên, và bấm Nhận sách để chuyển phiếu `RESERVED` sang `BORROWED`.

**Cách làm:** giữ cấu trúc hiện có. Quy tắc đặt trong `LoanService`, controller chỉ chuyển tham số, lọc vẫn làm trong bộ nhớ. Không đổi cấu trúc bảng và không thêm thư viện.

**Đặc tả:** `spec/booknest-spec.md`, mục 4.1 (đã duyệt).

**Nhánh:** `feat/loan-search-pickup`, tách từ `master`.

**Lệnh kiểm toàn bộ:**

| Lệnh | Đạt khi |
|---|---|
| `.\gradlew.bat build` trong `backend/` | `BUILD SUCCESSFUL`, không test nào hỏng |
| `npm run build` trong `frontend/` | Kết thúc bằng `built in ...`, không lỗi |
| Chạy thật ở Việc 5 | Kết quả khớp bảng mong đợi |

**Điều kiện trước khi bắt đầu** (kiểm ngày 2026-12-29):

| Điều kiện | Tình trạng |
|---|---|
| Cây làm việc sạch (`git status --short`) | Đạt sau khi commit kế hoạch này |
| JDK 17 | Có, nhưng `JAVA_HOME` mặc định là Java 8. Người làm đặt lại `JAVA_HOME` trong phiên trước Việc 1 |
| Node.js, npm | Có |
| MySQL ở cổng 3306 | Đang chạy. Chưa thử đăng nhập bằng `.env`; người làm kiểm trước Việc 5 |
| CI | Repository chưa có remote và CI, chỉ kiểm trên máy |

## Ràng buộc chung

- Ngày hiện tại chỉ lấy từ `getToday()`. Không sửa `BOOKNEST_TODAY` trong `.env`.
- Không viết cứng id, ngày hay số tiền của dữ liệu mẫu trong mã chạy; trong test thì được.
- Lỗi luôn có dạng `{ "error": "..." }`. Thông báo của Backend viết tiếng Anh như các thông báo đang có.
- Không đụng tới `init.sql`, `sample-agent.diff`, `createLoan` và cột "Phạt".
- Không chạy `init.sql` lên `booknest_db`, vì tệp này xoá toàn bộ CSDL.

## Tệp thay đổi

| Tệp | Việc | Thay đổi |
|---|---|---|
| `backend/.../service/LoanService.java` | 1, 2, 3 | Tìm, lọc, nhận sách |
| `backend/.../controller/LoanController.java` | 2, 3 | Tham số `memberId`, endpoint nhận sách |
| `backend/.../exception/GlobalExceptionHandler.java` | 3 | Lỗi sai kiểu tham số |
| `backend/src/test/java/com/booknest/service/LoanServiceTest.java` | 1, 2, 3 | Tạo mới: test quy tắc |
| `backend/src/test/java/com/booknest/controller/LoanControllerTest.java` | 2, 3 | Tạo mới: test mã HTTP và body lỗi |
| `frontend/src/api/loansApi.js`, `frontend/src/App.jsx` | 4 | Ô lọc, nút Nhận sách |
| `AGENTS.md`, `submission.md`, tệp này | 3, 5 | Tài liệu và bằng chứng |
| `evidence/4.1/` | 5 | Tạo mới: script gọi API, bộ dữ liệu thứ hai và ảnh chụp giao diện |

Đường dẫn `backend/`, `frontend/` tính từ `booknest-library/`; `...` là `src/main/java/com/booknest`.

**Cách dựng test:** hai lớp test tạo `LoanService` thật, chỉ thay ba repository bằng Mockito, và truyền ngày vào constructor. Vì vậy test không cần MySQL và chạy được với nhiều giá trị `TODAY`. `LoanControllerTest` dùng `MockMvcBuilders.standaloneSetup` với controller thật và `GlobalExceptionHandler`.

## Trường hợp dễ sót

Đặc tả không nói tới, nhưng người dùng dễ gặp. Mỗi dòng đã có cách kiểm trong việc tương ứng.

1. **Gõ nhanh vào ô tìm:** phản hồi của từ khoá cũ có thể về sau và ghi đè kết quả mới. Bảng phải luôn theo bộ lọc cuối cùng (Việc 4).
2. **Bấm đúp nút Nhận sách:** lần hai nhận 409 và che mất thông báo thành công. Nút phải khoá trong lúc chờ (Việc 4).
3. **Tên sách tiếng Việt in hoa:** `đắc nhân tâm` phải tìm ra `ĐẮC NHÂN TÂM` (Việc 1).
4. **Khoảng giữ sách vắt qua tháng hoặc năm:** hẹn 2026-12-30 thì vẫn nhận được ngày 2027-01-01 (Việc 3).
5. **Đang lọc "Đã đặt" rồi nhận sách:** dòng đó biến mất khỏi bảng, nên thông báo phải nêu số phiếu và tên sách (Việc 4).

---

## Việc 1: Sửa tìm theo tên sách

**Tệp:** `LoanService.java` (`listLoans`), tạo `LoanServiceTest.java`.

**Giao diện mã:** giữ nguyên `List<Loan> listLoans(String statusFilter, String keywordFilter)`.

- [x] **1.1. Viết test.** Dữ liệu giả gồm bốn phiếu:

  | Phiếu | Tên sách | Trạng thái |
  |---|---|---|
  | 1 | `Harry Potter and the Chamber of Secrets` | RESERVED |
  | 2 | `Clean Code` | RESERVED |
  | 3 | `ĐẮC NHÂN TÂM` | BORROWED |
  | 4 | `100% Harry_Fan (Vol. 1)` | BORROWED |

  | Test | `status` | `keyword` | Id mong đợi |
  |---|---|---|---|
  | `keywordIgnoresCase` | – | `harry`, `HARRY`, `hArRy` | 1, 4 |
  | `keywordIsTrimmedAtBothEnds` | – | `" Clean Code"`, `"Clean Code  "`, `"\tclean code "` | 2 |
  | `blankKeywordMeansNoSearch` | – | `null`, `""`, `"   "`, `"\t"` | 1, 2, 3, 4 |
  | `blankKeywordKeepsStatusFilter` | RESERVED | `"   "` | 1, 2 |
  | `keywordIgnoresCaseForVietnameseTitles` | – | `đắc nhân` | 3 |
  | `innerSpacesArePreserved` | – | `clean  code` (hai dấu cách) | rỗng |
  | `specialCharactersAreLiteral` | – | `%`, `_`, `(vol. 1)` | 4 |
  | `unmatchedKeywordReturnsEmptyList` | – | `zzz` | rỗng |

- [x] **1.2. Chạy, thấy hỏng đúng lý do.** `.\gradlew.bat test --tests "com.booknest.service.LoanServiceTest"`. Các test về hoa thường, khoảng trắng và tiếng Việt phải hỏng. `innerSpacesArePreserved` và `unmatchedKeywordReturnsEmptyList` đạt ngay, vì chúng giữ hành vi đang đúng.
- [x] **1.3. Sửa mã.** Chuẩn hoá từ khoá một lần bằng `strip()` và `toLowerCase(Locale.ROOT)`; so với tên sách cũng đổi sang chữ thường bằng `Locale.ROOT`. Dùng `Locale.ROOT` để kết quả không phụ thuộc ngôn ngữ của máy chấm.
- [x] **1.4. Chạy lại** cả bộ test: đạt hết.
- [x] **1.5. Commit:** `fix: make title search case-insensitive and trim keyword`

## Việc 2: Lọc theo thành viên

**Tệp:** `LoanService.java`, `LoanController.java`, `LoanServiceTest.java`; tạo `LoanControllerTest.java`.

**Giao diện mã:**

- `List<Loan> listLoans(String statusFilter, String keywordFilter, String memberIdFilter)`; sửa các lời gọi hai tham số ở Việc 1.
- Controller nhận `@RequestParam(required = false) String memberId`. Dùng `String` chứ không dùng `Long`, để tự phân biệt giá trị sai (400) với số quá lớn (404).

- [x] **2.1. Viết test quy tắc** (`LoanServiceTest`). Thành viên 1 có phiếu 1 và 3, thành viên 2 có phiếu 2 và 4, thành viên 3 không có phiếu.

  | Test | Bộ lọc | Id mong đợi |
  |---|---|---|
  | `filtersByMember` | `memberId=1` | 1, 3 |
  | `combinesMemberStatusAndKeyword` | `memberId=1`, RESERVED, `harry` | 1 (phiếu 4 cũng khớp `harry` nhưng của người khác) |
  | `emptyMemberIdMeansNoFilter` | `null`, `""` | 1, 2, 3, 4 |
  | `leadingZerosAreStillAWholeNumber` | `memberId=001` | 1, 3 |
  | `memberWithoutLoansGetsEmptyList` | `memberId=3` | rỗng |

- [x] **2.2. Viết test HTTP** (`LoanControllerTest`), kiểm cả mã trạng thái và `$.error`.

  | Test | Yêu cầu | Kết quả |
  |---|---|---|
  | `rejectsMemberIdThatIsNotAPositiveWholeNumber` | `memberId` = `0`, `000`, `-1`, `1.5`, `abc`, `1abc`, `" "`, `" 1"`, `+1` | 400, `memberId must be a positive whole number` |
  | `returns404ForUnknownMember` | `memberId=99` | 404, `Member not found` |
  | `returns404ForMemberIdBeyondLongRange` | `memberId` = `9223372036854775808`, `99999999999999999999` | 404, `Member not found` |
  | `invalidStatusWinsOverUnknownMember` | `status=WRONG&memberId=99` | 400, `Invalid status filter` |
  | `invalidMemberIdIsRejectedEvenWhenNoLoanMatches` | `keyword=zzz&memberId=abc` | 400 |

- [x] **2.3. Chạy, thấy hỏng.** Trước tiên thêm tham số thứ ba nhưng chưa xử lý để mã biên dịch được; test phải hỏng vì sai kết quả, không phải vì lỗi biên dịch.
- [x] **2.4. Viết mã.** Kiểm theo thứ tự: `status` → định dạng `memberId` → thành viên có tồn tại → lọc. Chỉ nhận chuỗi khớp `[0-9]+` và khác 0. Dùng `BigInteger` để so với `Long.MAX_VALUE`; vượt quá thì trả 404, không để `NumberFormatException` thành lỗi 500. So sánh id bằng `equals`, vì `==` trên `Long` sai với giá trị trên 127.
- [x] **2.5. Chạy lại** cả bộ test: đạt hết.
- [x] **2.6. Commit:** `feat: filter loans by member`

## Việc 3: Nhận sách

**Tệp:** `LoanService.java`, `LoanController.java`, `GlobalExceptionHandler.java`, hai lớp test, `AGENTS.md`.

**Giao diện mã:**

- `public static final int HOLD_DAYS = 3;` Ngày giữ cuối cùng = `borrowDate + HOLD_DAYS − 1`.
- `Loan pickUpLoan(Long loanId)`
- `POST /api/loans/{id}/pickup` → 200, `{ "loan": {...} }`

- [x] **3.1. Viết test quy tắc.**

  Khoảng ngày (`picksUpWithinHoldPeriod`, `rejectsPickupOutsideHoldPeriod`):

  | `TODAY` | `borrowDate` | Kết quả |
  |---|---|---|
  | 2026-12-22 | 2026-12-23 | 409, `Loan cannot be picked up before 2026-12-23` |
  | 2026-12-22 | 2026-12-22 | Nhận được (ngày đầu) |
  | 2026-12-22 | 2026-12-21 | Nhận được (ngày giữa) |
  | 2026-12-22 | 2026-12-20 | Nhận được (ngày cuối) |
  | 2026-12-22 | 2026-12-19 | 409, `Hold period ended on 2026-12-21` |
  | 2027-01-01 | 2026-12-30 | Nhận được (vắt qua năm) |
  | 2027-01-02 | 2026-12-30 | 409, `Hold period ended on 2027-01-01` |
  | 2027-03-01 | 2027-02-27 | Nhận được (vắt qua cuối tháng 2) |

  Các test còn lại:

  | Test | Kiểm |
  |---|---|
  | `pickupOnlyChangesStatus` | `status` là BORROWED; `borrowDate`, `dueDate` và mọi trường tiền, điểm, gia hạn giữ nguyên |
  | `rejectsPickupWhenNotReserved` | BORROWED, RETURNED, CANCELLED, đều có `borrowDate = TODAY`: 409, `Only RESERVED loans can be picked up` |
  | `statusIsCheckedBeforeHoldPeriod` | BORROWED và đã quá hạn giữ: báo lỗi trạng thái, không phải lỗi ngày |
  | `secondPickupIsRejected` | Nhận hai lần liên tiếp: lần hai 409 |
  | `rejectedPickupIsNotSaved` | Mọi ca bị từ chối: phiếu giữ trạng thái cũ và không gọi `save` |

- [x] **3.2. Viết test HTTP.**

  | Yêu cầu | Kết quả |
  |---|---|
  | `POST /api/loans/1/pickup`, hợp lệ, không body | 200, `$.loan.status` = `BORROWED` |
  | `POST /api/loans/999/pickup`, và `/0/`, `/-1/` | 404, `Loan not found` |
  | `POST /api/loans/abc/pickup`, `/1.5/` | 400, `id has an invalid value` |

- [x] **3.3. Chạy, thấy hỏng.** Tạo khung `pickUpLoan` trả phiếu nguyên trạng và endpoint tương ứng để test hỏng vì sai hành vi.
- [x] **3.4. Viết mã.** Thứ tự kiểm: tồn tại → trạng thái → khoảng ngày. Trong `GlobalExceptionHandler`, bắt `MethodArgumentTypeMismatchException` và trả 400 với `<tên tham số> has an invalid value`. `id` vượt kiểu `long` cũng rơi vào lỗi này; chấp nhận 400 vì đây là đường dẫn sai, không phải bộ lọc.
- [x] **3.5. Chạy lại** `.\gradlew.bat build`: đạt hết.
- [x] **3.6. Cập nhật `AGENTS.md`:** bảng API (`memberId`, `pickup`) và câu mô tả những lỗi handler đang bắt.
- [x] **3.7. Commit:** `feat: add loan pickup within the hold period`

## Việc 4: Giao diện

**Tệp:** `loansApi.js`, `App.jsx`. Dự án chưa có công cụ test React và mục này không thêm, nên kiểm bằng build và thao tác thật.

**Giao diện mã:**

- `fetchLoans({ status, keyword, memberId })`: chỉ gửi `memberId` khi khác rỗng.
- `pickUpLoan(loanId)`: gọi `POST /api/loans/${loanId}/pickup`.

- [x] **4.1. Ô chọn thành viên** trong `filter-row`: mục đầu "Tất cả thành viên" có giá trị rỗng, các mục sau lấy từ `members`. Thêm `memberId: ""` vào state `filters`.
- [x] **4.2. Nút Nhận sách:** thêm cột "Thao tác", nút chỉ có ở phiếu `RESERVED`. Nút bị khoá trong lúc chờ phản hồi.
- [x] **4.3. Sau khi nhận:** hiện `Đã nhận sách phiếu #<id>: <tên sách>`, rồi gọi `refreshList()` với bộ lọc đang chọn. Khi lỗi, hiện thông báo của Backend và cũng tải lại bảng, vì phiếu có thể vừa đổi ở máy khác.
- [x] **4.4. Chống kết quả cũ ghi đè:** `refreshList` đánh số từng lần gọi bằng `useRef` và bỏ qua phản hồi, kể cả lỗi, không thuộc lần gọi mới nhất.
- [x] **4.5. Kiểm:** `npm run build` không lỗi. Trên trình duyệt:

  | Thao tác | Mong đợi |
  |---|---|
  | Chọn thành viên, trạng thái và gõ `harry` | Bảng khớp cả ba bộ lọc |
  | Chọn lại "Tất cả thành viên" | Hết lọc theo thành viên, giữ hai bộ lọc kia |
  | Lọc "Đã đặt", bấm Nhận sách ở phiếu hợp lệ | Thông báo có số phiếu và tên sách; dòng đó rời khỏi bảng |
  | Bấm Nhận sách ở phiếu chưa tới ngày | Thông báo lỗi đỏ; phiếu vẫn "Đã đặt" |
  | Bấm đúp nút Nhận sách | Chỉ một yêu cầu được gửi, không có lỗi 409 |
  | Làm chậm phản hồi của `h`, rồi gõ tiếp `harry` | Bảng giữ kết quả của `harry` |
  | Tạo phiếu mới | Chức năng cũ vẫn chạy |

- [x] **4.6. Commit:** `feat: add member filter and pickup button to loan table`

## Việc 5: Chạy thật và ghi bằng chứng

**Tệp:** `submission.md` (mục 2), tệp này.

- [x] **5.1. Dựng CSDL tạm** là một MySQL riêng ở cổng 3307, nạp `init.sql` nguyên bản. Chạy Backend với biến môi trường `DB_URL` trỏ vào đó, biến môi trường được ưu tiên hơn `.env`. `booknest_db` ở cổng 3306 không bị đụng tới. (Ban đầu định dùng schema tạm trên cổng 3306, nhưng `.env` còn mật khẩu mẫu nên không đăng nhập được.)
- [x] **5.2. Chạy trên dữ liệu mẫu** bằng `curl`, giữ nguyên đầu ra:

  | Ca | Mong đợi |
  |---|---|
  | `keyword=harry` | 1, 6, 10, 13, 14, 20 |
  | `keyword=%20Clean%20Code` | 2, 9, 15 |
  | `keyword=%20%20` | đủ 20 phiếu |
  | `memberId=1` | 1, 5, 13, 16, 19 |
  | `memberId=1&status=RESERVED` | 1, 19 |
  | `memberId=1&status=RESERVED&keyword=harry` | 1 |
  | `memberId=3&status=CANCELLED` | rỗng |
  | `memberId=abc`, `0`, `-1` | 400 |
  | `memberId=99` | 404 |
  | Nhận phiếu 1 (hẹn 12-22) | 200, hạn trả vẫn 2027-01-05 |
  | Nhận phiếu 4 (hẹn 12-20, ngày cuối) | 200, hạn trả vẫn 2027-01-03 |
  | Nhận phiếu 2 (hẹn 12-24) | 409, chưa tới ngày |
  | Nhận phiếu 3 (hẹn 12-18) | 409, hết hạn giữ |
  | Nhận phiếu 5, 13, 12 | 409, sai trạng thái |
  | Nhận lại phiếu 1 | 409, sai trạng thái |
  | Nhận phiếu 999 | 404 |
  | Nhận phiếu `abc` | 400 |

- [x] **5.3. Chạy trên bộ dữ liệu khác:** id không liên tục, có id trên 127, tên sách tiếng Việt, `BOOKNEST_TODAY=2027-03-01` đặt bằng biến môi trường. Lặp lại một ca tìm, một ca lọc kết hợp, bốn mốc ngày biên. Đạt thì mới chắc mã không viết cứng dữ liệu mẫu.
- [x] **5.4. Kiểm chức năng cũ:** `GET /api/health`, `/api/books`, `/api/members`; `POST /api/loans` thành công (201) và khi thành viên đã giữ đủ 3 phiếu (409).
- [x] **5.5. Ghi `submission.md`:** lệnh và đầu ra thật của 5.2. Kết quả khác bảng thì tìm nguyên nhân và sửa mã, không sửa bằng chứng.
- [ ] **5.6. Dọn dẹp:** tắt Backend và Frontend đã bật, tắt MySQL tạm.
- [x] **5.7. Kiểm phạm vi:** `git diff --stat master` chỉ có các tệp trong bảng "Tệp thay đổi" và `spec/`; `git status` sạch.
- [x] **5.8. Commit:** `docs: record test evidence for section 4.1`

---

# Mục 4.2: Gia hạn có phạt trễ và lưu lịch sử

> **Cho agent:** làm lần lượt từng việc bằng devloop:executing-plans, đánh dấu `- [x]` khi xong. Mỗi việc kết thúc bằng một commit.

**Mục tiêu:** thủ thư gia hạn được phiếu đang mượn, hệ thống tính đúng hạn mới và tiền phạt, và lưu lại từng lần gia hạn để xem sau.

**Cách làm:** thêm `RenewalService` và `RenewalController` riêng, không làm `LoanService` phình ra và không sửa constructor mà test 4.1 đang dùng. Công thức phạt tách thành lớp dùng chung với mục 4.3. Lịch sử nằm ở bảng mới do Hibernate tạo.

**Đặc tả:** `spec/booknest-spec.md`, mục 4.2 (đã duyệt).

**Nhánh:** `feat/loan-renewal`, tách từ `feat/loan-search-pickup`.

**Lệnh kiểm toàn bộ:** như mục 4.1. Mọi test của 4.1 phải tiếp tục đạt.

**Điều kiện trước khi bắt đầu** (kiểm ngày 2026-12-29):

| Điều kiện | Tình trạng |
|---|---|
| Cây làm việc sạch | Đạt sau khi commit kế hoạch này |
| Nhánh 4.1 đã gộp vào `master` | Chưa. Chấp nhận: gộp 4.1 trước rồi mới gộp 4.2 |
| CSDL để chạy thật | Dùng MySQL tạm ở cổng 3307, vì `.env` còn mật khẩu mẫu |
| JDK 17 | Có, phải đặt lại `JAVA_HOME` trong phiên |

## Ràng buộc riêng của mục này

- Các ràng buộc chung của mục 4.1 vẫn áp dụng.
- Hằng số nghiệp vụ đặt tên rõ ràng, khai báo một chỗ: 7 ngày mỗi lần, 5 ngày quá hạn, 2 lần, 10 ngày hạn mức.
- Không cộng số ngày hay đếm số lần từ bảng lịch sử; chỉ dùng `renewedDays` và `renewalCount` của phiếu.
- Không sửa `init.sql`; Backend phải tự tạo `loan_renewals` trên một CSDL chưa có bảng này.

## Tệp thay đổi

| Tệp | Việc | Thay đổi |
|---|---|---|
| `backend/.../service/LateFineCalculator.java` | 1 | Tạo mới: số ngày trễ và công thức phạt |
| `backend/.../model/LoanRenewal.java` | 2 | Tạo mới: bảng `loan_renewals` |
| `backend/.../repository/LoanRenewalRepository.java` | 2 | Tạo mới |
| `backend/.../dto/RenewalResult.java` | 2 | Tạo mới: `loan`, `fine`, `history` |
| `backend/.../service/RenewalService.java` | 2, 4 | Tạo mới: quy tắc gia hạn |
| `backend/.../repository/LoanRepository.java` | 2, 4 | Tìm phiếu theo thành viên và trạng thái; đọc có khoá |
| `backend/.../repository/MemberRepository.java` | 4 | Đọc có khoá |
| `backend/.../controller/RenewalController.java` | 3 | Tạo mới: hai endpoint |
| `backend/src/test/...` | 1, 2, 3 | `LateFineCalculatorTest`, `RenewalServiceTest`, `RenewalControllerTest` |
| `frontend/src/components/RenewalPanel.jsx` | 5 | Tạo mới: khung gia hạn và lịch sử |
| `frontend/src/format.js` | 5 | Tạo mới: hàm định dạng tiền dùng chung |
| `frontend/src/App.jsx`, `api/loansApi.js`, `styles.css` | 5 | Nút, hàm gọi API, thông báo luôn thấy được |
| `AGENTS.md`, `submission.md`, tệp này, `evidence/4.2/` | 3, 6 | Tài liệu và bằng chứng |

## Trường hợp dễ sót

1. **Bấm xác nhận hai lần, hoặc hai máy cùng gia hạn:** không được phạt hai lần, vượt 2 lần hay vượt 10 ngày (Việc 4, Việc 5).
2. **Lỗi giữa chừng:** đã đổi hạn trả mà không ghi được lịch sử thì phải hoàn lại tất cả (Việc 4).
3. **Thông báo nằm ngoài màn hình:** bảng dài, gia hạn ở dòng cuối thì không thấy tiền phạt hay lý do bị từ chối ở đầu trang (Việc 5).
4. **Lịch sử ghi nhầm hạn cũ:** phải lấy hạn cũ trước khi cập nhật phiếu, nếu không hạn cũ và hạn mới sẽ giống nhau (Việc 2).
5. **Mở phiếu khác khi lịch sử đang tải:** không được hiện lịch sử của phiếu trước (Việc 5).

---

## Việc 1: Công thức phạt trễ dùng chung

**Giao diện mã:** lớp `LateFineCalculator`, chỉ có hàm tĩnh.

- `static long lateDays(LocalDate dueDate, LocalDate today)`: không bao giờ âm.
- `static int lateFine(int dailyFine, int bookPrice, long lateDays)`

- [x] **1.1. Viết test.**

  `lateDays`:

  | Hạn trả | `TODAY` | Kết quả |
  |---|---|---|
  | 2026-12-24 | 2026-12-22 | 0 |
  | 2026-12-22 | 2026-12-22 | 0 |
  | 2026-12-21 | 2026-12-22 | 1 |
  | 2026-12-30 | 2027-01-02 | 3 |
  | 2027-02-25 | 2027-03-01 | 4 |

  `lateFine`:

  | Mức phạt ngày | Giá sách | Ngày trễ | Phạt | Lý do chọn ca |
  |---|---|---|---|---|
  | 5.000 | 160.000 | 0 | 0 | Không trễ |
  | 5.000 | 160.000 | 1, 2, 3 | 5.000, 10.000, 15.000 | Mỗi ngày 1 lần |
  | 5.000 | 160.000 | 4, 5 | 25.000, 35.000 | Từ ngày thứ 4 tính 2 lần |
  | 4.000 | 160.000 | 5 | 28.000 | Ví dụ của đề |
  | 8.000 | 240.000 | 4 | 40.000 | Phiếu 17 trong dữ liệu mẫu |
  | 10.000 | 320.000 | 5 | 70.000 | Phiếu 15 trong dữ liệu mẫu |
  | 5.000 | 35.000 | 5 | 35.000 | Đúng bằng giá sách |
  | 5.000 | 30.000 | 5 | 30.000 | Chạm trần |
  | 5.000 | 4.000 | 1 | 4.000 | Chạm trần ngay ngày đầu |
  | 1.000.000 | 500.000 | 100.000 | 500.000 | Không tràn số `int` |

- [x] **1.2. Chạy, thấy hỏng** với khung trả về 0.
- [x] **1.3. Viết mã.** Tính bằng `long`, so với giá sách rồi mới đổi về `int`.
- [x] **1.4. Chạy lại** cả bộ test: đạt hết.
- [x] **1.5. Commit:** `feat: add shared late fine calculation`

## Việc 2: Quy tắc gia hạn và bảng lịch sử

**Giao diện mã:**

- `LoanRenewal`: các cột như đặc tả. Quan hệ `@ManyToOne(LAZY)` tới `Loan` để có khoá ngoại, kèm `@JsonIgnore` để JSON không lồng cả phiếu.
- `LoanRenewalRepository`: `List<LoanRenewal> findByLoanIdOrderByIdAsc(Long loanId)`. Xếp theo `id`, vì hai lần gia hạn trong một ngày có cùng `renewedDate`.
- `LoanRepository`: `List<Loan> findByMemberIdAndStatus(Long memberId, LoanStatus status)`
- `RenewalResult(Loan loan, int fine, List<LoanRenewal> history)`: `record`.
- `RenewalService`: `RenewalResult renewLoan(Long loanId, int extraDays)` và `List<LoanRenewal> listRenewals(Long loanId)`. Ngày lấy từ `LoanService.getToday()`.

**Thông báo lỗi:**

| Quy tắc | Thông báo |
|---|---|
| Không tồn tại | `Loan not found` |
| Trạng thái | `Only BORROWED loans can be renewed` |
| Quá hạn | `Loan is 6 days overdue; only loans up to 5 days overdue can be renewed` |
| Số lần | `Loan has already been renewed 2 times` |
| Hạn mức | `Member has used 7 of 10 renewal days; at most 3 more can be added` |

- [x] **2.1. Viết test hạn mới và phạt** (mức phạt ngày 5.000, giá 160.000).

  | `TODAY` | Hạn cũ | `extraDays` | Hạn mới | Phạt |
  |---|---|---|---|---|
  | 2026-12-22 | 2026-12-24 | 3 | 2026-12-27 | 0 |
  | 2026-12-22 | 2026-12-22 | 1 | 2026-12-23 | 0 |
  | 2026-12-22 | 2026-12-21 | 1 | 2026-12-23 | 5.000 |
  | 2026-12-22 | 2026-12-19 | 7 | 2026-12-29 | 15.000 |
  | 2026-12-22 | 2026-12-18 | 2 | 2026-12-24 | 25.000 |
  | 2026-12-22 | 2026-12-17 | 1 | 2026-12-23 | 35.000 |
  | 2026-12-22 | 2026-12-30 | 7 | 2027-01-06 | 0 |
  | 2027-01-02 | 2026-12-30 | 3 | 2027-01-05 | 15.000 |
  | 2027-03-01 | 2027-02-25 | 1 | 2027-03-02 | 25.000 |

- [x] **2.2. Viết test cập nhật phiếu và lịch sử.**

  | Test | Kiểm |
  |---|---|
  | `accumulatesOnSecondRenewal` | Phiếu có 1 lần, 4 ngày, phạt 5.000, đang trễ 1 ngày; thêm 3 ngày → 2 lần, 7 ngày, `renewalFine` 10.000, còn `fine` trả về là 5.000 |
  | `overdueDaysDoNotCountAsRenewedDays` | Trễ 5 ngày, thêm 1 ngày → `renewedDays` là 1, không phải 6 |
  | `keepsOtherFieldsUnchanged` | `borrowDate`, `status`, `lateFine`, `pointsChange` và điểm thành viên không đổi |
  | `recordsDueDateBeforeTheChange` | Dòng lịch sử có hạn cũ 12-19, hạn mới 12-29, 7 ngày, phạt 15.000, ngày thực hiện 12-22 |

- [x] **2.3. Viết test hạn mức.** Repository giả lọc đúng theo thành viên và trạng thái được truyền vào, để phát hiện truyền sai.

  | Số ngày đã gia hạn | `extraDays` | Kết quả |
  |---|---|---|
  | Phiếu BORROWED khác: 7 | 3 | Được, đúng 10 |
  | Phiếu BORROWED khác: 7 | 4 | 409 |
  | Chính phiếu này: 5 (1 lần) | 5 | Được, đúng 10 |
  | Chính phiếu này: 5 (1 lần) | 6 | 409, chứng tỏ có tính chính phiếu này |
  | Hai phiếu BORROWED khác: 4 và 3 | 4 | 409, chứng tỏ cộng mọi phiếu |
  | Phiếu RETURNED: 7, CANCELLED: 7 | 7 | Được, không tính |
  | Phiếu BORROWED của thành viên khác: 7 | 7 | Được, không tính |
  | Dữ liệu nạp sẵn đã là 12 | 1 | 409, thông báo ghi `at most 0 more` |

- [x] **2.4. Viết test từ chối.** Mỗi ca kiểm đúng thông báo, phiếu giữ nguyên và không ghi gì xuống repository.

  | Test | Tình huống |
  |---|---|
  | `rejectsWhenNotBorrowed` | RESERVED, RETURNED, CANCELLED |
  | `rejectsWhenMoreThanFiveDaysOverdue` | Trễ 6 ngày và 22 ngày |
  | `allowsSecondRenewalButRejectsThird` | Đã 1 lần: được. Đã 2 lần: 409 |
  | `checksStatusBeforeOtherRules` | RETURNED, trễ 22 ngày, đã 2 lần → lỗi trạng thái |
  | `checksOverdueBeforeRenewalCount` | Trễ 6 ngày và đã 2 lần → lỗi quá hạn |
  | `checksRenewalCountBeforeQuota` | Đã 2 lần và thành viên hết hạn mức → lỗi số lần |
  | `rejectsUnknownLoan` | 404, cho cả gia hạn và xem lịch sử |

- [x] **2.5. Chạy, thấy hỏng** với khung trả phiếu nguyên trạng.
- [x] **2.6. Viết mã** theo đúng thứ tự kiểm của đặc tả. `renewLoan` có `@Transactional`.
- [x] **2.7. Chạy lại** cả bộ test: đạt hết.
- [x] **2.8. Commit:** `feat: add renewal rules and history table`

## Việc 3: API gia hạn và lịch sử

**Giao diện mã:** `RenewalController`, `@RequestMapping("/api/loans/{id}")`. Body nhận kiểu `JsonNode` với `required = false`, vì DTO kiểu `Integer` sẽ âm thầm đổi `2.5` thành `2`.

- [x] **3.1. Viết test HTTP.**

  | Yêu cầu `POST /api/loans/{id}/renew` | Kết quả |
  |---|---|
  | `{"extraDays":1}`, `{"extraDays":7}` | 200; có `$.loan`, `$.fine`, `$.history` |
  | `0`, `-1`, `8`, `99999999999`, `2.5`, `3.0`, `"3"`, `"abc"`, `true`, `null`, `[3]`, `{}` ở `extraDays` | 400, `extraDays must be a whole number from 1 to 7` |
  | Body rỗng, `{}`, `[]`, `3`, `null` | 400, cùng thông báo |
  | JSON hỏng `{"extraDays":` | 400, `Invalid JSON payload` |
  | Phiếu 999 với `{"extraDays":3}` | 404 |
  | Phiếu 999 với `{"extraDays":8}` | 400, vì kiểm dữ liệu trước |
  | Phiếu RETURNED với `{"extraDays":"3"}` | 400, không phải 409 |
  | `/api/loans/abc/renew` | 400, `id has an invalid value` |

  | Yêu cầu `GET /api/loans/{id}/renewals` | Kết quả |
  |---|---|
  | Phiếu có 2 lần gia hạn | 200, cũ trước mới sau, mỗi dòng đủ 6 trường và không có trường `loan` |
  | Phiếu chưa gia hạn | 200, `[]` |
  | Phiếu 999; `abc` | 404; 400 |

- [x] **3.2. Chạy, thấy hỏng.**
- [x] **3.3. Viết mã.** Chỉ nhận khi `isIntegralNumber()` và `canConvertToInt()` rồi mới so 1 đến 7.
- [x] **3.4. Chạy lại** `.\gradlew.bat build`: đạt hết.
- [x] **3.5. Cập nhật `AGENTS.md`:** hai API mới, `RenewalService`, `LateFineCalculator`, quy ước dùng transaction.
- [x] **3.6. Commit:** `feat: add renewal and history endpoints`

## Việc 4: Chống ghi đồng thời

Test với Mockito không chứng minh được khoá CSDL, nên việc này kiểm trên MySQL thật bằng script gửi nhiều yêu cầu cùng lúc.

- [x] **4.1. Viết script `evidence/4.2/concurrency.sh`** và chạy trước khi có khoá, để thấy lỗi thật:

  | Ca | Mong đợi sau khi có khoá |
  |---|---|
  | 10 yêu cầu cùng lúc trên một phiếu trễ 3 ngày, mỗi yêu cầu 1 ngày | Đúng 2 lần 200, 8 lần 409; đúng 2 dòng lịch sử; `renewalFine` 15.000, vì lần thứ hai đã hết quá hạn |
  | Hai phiếu của cùng thành viên, mỗi phiếu thêm 6 ngày, gửi cùng lúc | Đúng 1 lần 200; tổng là 6 |

- [x] **4.2. Thêm khoá.** Trong transaction, khoá dòng phiếu trước, rồi khoá dòng thành viên, sau đó mới đọc các phiếu của thành viên. Dùng `@Lock(PESSIMISTIC_WRITE)` qua `findByIdForUpdate` ở hai repository. Mức cô lập là `READ_COMMITTED`: mức mặc định của MySQL sẽ đọc bản chụp cũ, nên không thấy phần gia hạn vừa được yêu cầu khác ghi.
- [x] **4.3. Chạy lại script** ít nhất 5 lượt trên dữ liệu đặt lại: lượt nào cũng khớp, không có lỗi 500 hay khoá chết.
- [x] **4.4. Kiểm hoàn tác:** trên CSDL tạm, đổi tên bảng `loan_renewals` để bước ghi lịch sử hỏng, rồi gia hạn. Phiếu phải giữ nguyên hạn trả, số lần và tiền phạt. Đổi lại tên bảng sau khi kiểm.
- [x] **4.5. Chạy lại** cả bộ test, rồi **commit:** `fix: serialize renewals of the same member`

## Việc 5: Giao diện

**Giao diện mã:**

- `loansApi.js`: `renewLoan(loanId, extraDays)` và `fetchRenewals(loanId)`; `extraDays` gửi dạng số.
- `RenewalPanel({ loan, onDone })`; `onDone({ type, text })` để `App` hiện thông báo và gọi `refreshList()`.

- [x] **5.1. Nút và khung.** Phiếu `BORROWED` có nút Gia hạn và Lịch sử, phiếu khác chỉ có Lịch sử. Khung nằm trong một dòng phụ ngay dưới phiếu; bấm lại nút thì đóng; mở phiếu khác thì khung cũ đóng.
- [x] **5.2. Gia hạn.** Danh sách chọn 1 đến 7. Khoá nút trong lúc chờ. Thành công hiện `Đã gia hạn phiếu #<id>, hạn mới <ngày>, phạt cần thu <tiền>`; phạt 0 thì ghi `không phạt`.
- [x] **5.3. Lịch sử.** Tải mỗi khi mở khung; gắn `key={loan.id}` và bỏ qua phản hồi đến sau khi khung đã đóng.

  | Tình huống | Hiển thị |
  |---|---|
  | Chưa gia hạn lần nào | `Chưa có lần gia hạn nào` |
  | `renewalCount` lớn hơn số dòng lịch sử (phiếu 9, 15, 17) | `<n> lần gia hạn trước đây không có chi tiết` |
  | Không tải được | Báo lỗi, không hiện như thể chưa có lịch sử |

- [x] **5.4. Thông báo luôn thấy được:** cho `.banner` dính ở đầu màn hình khi cuộn (`position: sticky`).
- [x] **5.5. Kiểm:** `npm run build` không lỗi. Trên trình duyệt:

  | Thao tác | Mong đợi |
  |---|---|
  | Gia hạn phiếu 6 thêm 7 ngày | Hạn 2026-12-29, phạt 15.000 VND; bảng, khung và thông báo khớp nhau |
  | Tải lại trang, mở Lịch sử phiếu 6 | Dòng lịch sử vẫn còn |
  | Gia hạn phiếu 7 | Báo lý do quá hạn; khung vẫn mở |
  | Mở Lịch sử phiếu 9 | Ghi 2 lần không có chi tiết |
  | Mở Lịch sử phiếu 1 (`RESERVED`) | Có lịch sử rỗng, không có ô gia hạn |
  | Bấm đúp nút xác nhận | Chỉ một yêu cầu được gửi |
  | Gia hạn ở dòng cuối bảng | Thấy thông báo mà không cần cuộn |
  | Mở phiếu 5 rồi mở ngay phiếu 6 khi phản hồi chậm | Chỉ hiện lịch sử phiếu 6 |
  | Tìm, lọc, Nhận sách, tạo phiếu | Vẫn chạy như mục 4.1 |

- [x] **5.6. Commit:** `feat: add renewal panel with history`

## Việc 6: Chạy thật và ghi bằng chứng

Viết theo quy định bằng chứng trong `AGENTS.md`, lấy mục 2 của `submission.md` làm mẫu.

- [x] **6.1. Dữ liệu mẫu** (`evidence/4.2/api-cases.sh`), nạp `init.sql` mới rồi chạy theo thứ tự:

  | Ca thành công | Mong đợi |
  |---|---|
  | Phiếu 5 thêm 3 | Hạn 2026-12-27, phạt 0 |
  | Phiếu 5 thêm 7 (lần 2, tổng đúng 10) | Hạn 2027-01-03, phạt 0 |
  | Phiếu 20 thêm 1 (đúng ngày hạn trả) | Hạn 2026-12-23, phạt 0 |
  | Phiếu 6 thêm 7 (trễ 3 ngày) | Hạn 2026-12-29, phạt 15.000 |
  | Phiếu 10 thêm 3 (thành viên đã dùng 7) | Hạn 2026-12-29, phạt 0 |
  | Lịch sử phiếu 5 | 2 dòng, cũ trước |

  | Ca lỗi | Mong đợi |
  |---|---|
  | Phiếu 5 lần 3; phiếu 9 | 409, số lần |
  | Phiếu 7 (trễ 7), phiếu 8 (trễ 22) | 409, quá hạn |
  | Phiếu 10 thêm 4, chạy trước ca thêm 3 ở trên | 409, hạn mức |
  | Phiếu 1, 13, 12 | 409, trạng thái |
  | Phiếu 999 | 404 |
  | Phiếu 11 với `0`, `8`, `2.5`, `"3"`, `"abc"`, thiếu trường | 400; phiếu 11 không đổi |

- [x] **6.2. Bộ dữ liệu thứ hai** (`evidence/4.2/other-dataset.sql`), `BOOKNEST_TODAY=2027-03-01`. Bộ này chứng minh ý phạt 4–5 ngày, vì dữ liệu mẫu không có:

  | Ca | Mong đợi |
  |---|---|
  | Trễ 4 ngày, mức 2.500, thêm 3 | Hạn 2027-03-04, phạt 12.500 |
  | Trễ 5 ngày, mức 2.500, thêm 1 | Hạn 2027-03-02, phạt 17.500 |
  | Trễ 5 ngày, mức 6.000, giá 40.000, thêm 3 | Phạt 40.000, chạm trần |
  | Trễ 6 ngày | 409 |
  | Thành viên có phiếu RETURNED đã gia hạn 7 ngày, thêm 7 cho phiếu khác | Được, dù phiếu ở dòng trên đã dùng 3 ngày |
  | Thêm 1 ngày nữa | 409, hạn mức |

- [x] **6.3. Lịch sử nằm trong MySQL:** ghi kết quả `SELECT * FROM loan_renewals`; khởi động lại Backend, gọi lại API lịch sử và thấy cùng dữ liệu.
- [x] **6.4. Ảnh giao diện:** gia hạn có phạt, bị từ chối, lịch sử sau khi tải lại trang, phiếu 9 thiếu chi tiết.
- [x] **6.5. Chạy lại script 4.1** để chắc chức năng cũ không hỏng.
- [x] **6.6. Điền mục 3 của `submission.md`** và chạy lại các lệnh ở mục 6.
- [x] **6.7. Review cả nhánh, sửa nếu cần, rồi commit:** `docs: record test evidence for section 4.2`
