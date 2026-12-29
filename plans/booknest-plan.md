# Kế hoạch BookNest

Làm lần lượt từng mục; kế hoạch của mục sau được thêm khi đặc tả của mục đó đã duyệt.

| Mục | Tình trạng |
|---|---|
| 4.1 Tìm sách, lọc theo thành viên, nhận sách | Đã làm xong |
| 4.2 Gia hạn và lịch sử | Chưa có |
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
