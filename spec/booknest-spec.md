# Đặc tả BookNest

Tài liệu này được bổ sung dần, mỗi mục một lần. Quy ước nền (ngày hệ thống, hạn trả, trạng thái, mã lỗi) nằm trong `AGENTS.md`.

| Mục | Tình trạng |
|---|---|
| 4.1 Tìm sách, lọc theo thành viên, nhận sách | Đã đặc tả |
| 4.2 Gia hạn và lịch sử | Đã đặc tả |
| 4.3 Trả sách và báo cáo | Chưa đặc tả |

## Mục 4.1: Tìm sách, lọc theo thành viên, nhận sách

### Tìm theo tên sách

`GET /api/loans?keyword=`

- Không phân biệt chữ hoa, chữ thường; bỏ khoảng trắng ở hai đầu từ khoá. Khoảng trắng ở giữa giữ nguyên.
- Từ khoá rỗng hoặc chỉ có khoảng trắng: coi như không tìm, trả về mọi phiếu khớp các bộ lọc còn lại.
- Ký tự như `%` và `_` là ký tự thường, không phải ký tự đại diện.

### Lọc theo thành viên

`GET /api/loans?memberId=`, dùng được cùng lúc với `status` và `keyword`. Phiếu phải khớp tất cả bộ lọc, kết quả vẫn tăng dần theo id.

| `memberId` | Kết quả |
|---|---|
| Không gửi, hoặc rỗng (`memberId=`) | Không lọc, giống `status` rỗng |
| `0`, `-1`, `1.5`, `abc`, chỉ có khoảng trắng | 400 |
| Số nguyên dương nhưng không có thành viên, kể cả số vượt quá kiểu `long` | 404 |
| Thành viên có thật nhưng không có phiếu khớp | 200, danh sách rỗng |

`status` sai và `memberId` không tồn tại cùng lúc: trả 400, vì kiểm tra dữ liệu đầu vào trước khi tra CSDL.

### Nhận sách

`POST /api/loans/{id}/pickup`, không có body. Thành công trả 200 và `{ "loan": {...} }`.

Kiểm tra theo thứ tự:

1. `id` không phải số: 400.
2. Phiếu không tồn tại: 404.
3. Trạng thái khác `RESERVED`: 409. Nhận lại một phiếu vừa nhận cũng rơi vào đây.
4. Ngoài khoảng `borrowDate ≤ TODAY ≤ borrowDate + 2`: 409. Thông báo phân biệt chưa tới ngày hẹn và đã hết hạn giữ.

Khi thành công chỉ `status` đổi sang `BORROWED`; `borrowDate` và `dueDate` giữ nguyên.

Biên với `TODAY = 2026-12-22`:

| `borrowDate` | Kết quả |
|---|---|
| 2026-12-23 | 409, chưa tới ngày |
| 2026-12-22 | Nhận được, ngày giữ đầu tiên |
| 2026-12-20 | Nhận được, ngày giữ cuối cùng |
| 2026-12-19 | 409, hết hạn giữ |

### Giao diện

- Ô chọn thành viên nằm cạnh ô trạng thái và ô tìm tên sách, mặc định "Tất cả thành viên". Danh sách lấy từ `GET /api/members`.
- Nút **Nhận sách** hiện trên mọi phiếu `RESERVED`. Phiếu ngoài khoảng ngày vẫn có nút: Backend là nơi duy nhất giữ quy tắc ngày, bấm vào sẽ thấy lý do bị từ chối.
- Nhận xong, bảng tải lại với bộ lọc đang chọn.

### Không làm trong mục này

- Không tự huỷ phiếu `RESERVED` đã hết hạn giữ; đề không yêu cầu.
- Không thêm chức năng huỷ phiếu, phân trang hay tìm không dấu.
- Không đổi quy tắc tạo phiếu.

## Mục 4.2: Gia hạn có phạt trễ và lưu lịch sử

### Gia hạn

`POST /api/loans/{id}/renew`, body `{ "extraDays": 3 }`.

Kiểm tra theo thứ tự, dừng ở lỗi đầu tiên. Bị từ chối thì không có gì thay đổi trong CSDL.

| # | Điều kiện sai | Mã |
|---|---|---|
| 1 | `id` không phải số | 400 |
| 2 | `extraDays` không hợp lệ (bảng dưới) | 400 |
| 3 | Phiếu không tồn tại | 404 |
| 4 | Trạng thái khác `BORROWED` | 409 |
| 5 | Quá hạn từ 6 ngày trở lên | 409 |
| 6 | Phiếu đã gia hạn 2 lần | 409 |
| 7 | Tổng số ngày gia hạn của thành viên vượt quá 10 | 409 |

Các lỗi 409 có thông báo khác nhau, để thủ thư biết vướng quy tắc nào.

**`extraDays`** phải là số nguyên JSON từ 1 đến 7.

| Giá trị | Kết quả |
|---|---|
| `1`, `7` | Hợp lệ |
| `0`, `-1`, `8`, `99999999999` | 400 |
| `2.5`, `3.0` | 400, vì không viết ở dạng số nguyên |
| `"3"`, `"abc"`, `true`, `null`, `[3]` | 400 |
| Thiếu `extraDays`, body rỗng, body không phải object, JSON hỏng | 400 |

Jackson mặc định tự đổi `2.5` thành `2` và `"3"` thành `3`, nên phải tự kiểm tra kiểu dữ liệu.

### Hạn mức 10 ngày của thành viên

Tổng = `renewedDays` của mọi phiếu `BORROWED` của thành viên, gồm cả phiếu đang gia hạn, cộng `extraDays` lần này.

- Tổng đúng bằng 10 thì được; từ 11 trở lên là 409.
- Phiếu `RETURNED` và `CANCELLED` không tính. Trả một phiếu là lấy lại phần hạn mức của phiếu đó.
- Lấy số ngày từ `loans.renewed_days`, không cộng từ bảng lịch sử, vì phiếu nạp sẵn có thể đã gia hạn mà không có dòng lịch sử.

### Hạn trả mới và tiền phạt

Số ngày trễ và công thức phạt theo quy ước nền trong `AGENTS.md`, gồm cả trần bằng giá sách. Công thức là một hàm dùng chung với mục 4.3.

| Tình trạng | Hạn trả mới | Phạt |
|---|---|---|
| Chưa quá hạn, kể cả đúng ngày hạn trả | Hạn cũ + `extraDays` | 0 |
| Quá hạn 1 đến 5 ngày | `TODAY` + `extraDays` | Theo số ngày trễ |

Ví dụ với mức phạt ngày 5.000 và giá sách 160.000:

| Quá hạn | Cách tính | Phạt |
|---|---|---|
| 1 ngày | 1 × 5.000 | 5.000 |
| 3 ngày | 3 × 5.000 | 15.000 |
| 4 ngày | 3 × 5.000 + 1 × 10.000 | 25.000 |
| 5 ngày | 3 × 5.000 + 2 × 10.000 | 35.000 |
| 5 ngày, giá sách 30.000 | 35.000 vượt giá sách | 30.000 |
| 6 ngày | Không gia hạn được | 409 |

### Khi gia hạn thành công

Mọi thay đổi nằm trong một transaction: hoặc lưu hết, hoặc không lưu gì.

- Phiếu: đổi `dueDate`; `renewalCount` tăng 1; `renewedDays` cộng `extraDays`; `renewalFine` cộng phạt lần này. `borrowDate`, trạng thái và điểm của thành viên giữ nguyên.
- `renewedDays` chỉ cộng `extraDays`, không cộng những ngày đã quá hạn.
- Thêm một dòng lịch sử.
- Trả 200 và `{ "loan": {...}, "fine": 15000, "history": [...] }`; `fine` là phạt của riêng lần này.

Hai yêu cầu gia hạn gửi cùng lúc cho cùng một thành viên phải được xử lý lần lượt. Nếu không, cả hai có thể cùng qua bước kiểm tra, dẫn tới vượt 2 lần, vượt 10 ngày hoặc phạt hai lần.

### Lịch sử gia hạn

`GET /api/loans/{id}/renewals` trả 200 và `{ "history": [...] }`, lần cũ nhất đứng trước. Phiếu chưa gia hạn trả danh sách rỗng; phiếu không tồn tại 404; `id` không phải số 400.

Bảng mới `loan_renewals`, do Hibernate tạo khi Backend khởi động:

| Cột | Ý nghĩa |
|---|---|
| `id` | Khoá chính |
| `loan_id` | Khoá ngoại tới `loans` |
| `old_due_date`, `new_due_date` | Hạn trả trước và sau khi gia hạn |
| `extra_days` | Số ngày thêm |
| `fine` | Phạt của lần này |
| `renewed_date` | Ngày thực hiện, lấy từ `TODAY` |

Phiếu nạp sẵn có thể đã gia hạn trước khi có bảng này (VD phiếu 9). Lần gia hạn cũ không được tự điền vào lịch sử, vì không có dữ liệu gốc. Giao diện ghi rõ số lần không có chi tiết.

### Giao diện

- Nút **Gia hạn** hiện trên mọi phiếu `BORROWED`, kể cả phiếu sẽ bị từ chối; Backend là nơi duy nhất giữ quy tắc. Nút **Lịch sử** hiện trên mọi phiếu.
- Cả hai mở cùng một khung ngay dưới dòng của phiếu. Mỗi lúc chỉ mở một khung.

```text
| 6 | Harry Potter and the Prisoner... | Le Minh Khoa | ... | [Gia hạn] [Lịch sử] |
|   Đã gia hạn 1/2 lần, tổng 7 ngày                                               |
|   Thêm [ 3 v] ngày  [Xác nhận gia hạn]                                          |
|   Ngày thực hiện | Hạn cũ     | Hạn mới    | Số ngày | Phạt                     |
|   2026-12-22     | 2026-12-19 | 2026-12-29 | 7       | 15.000 VND               |
```

- Số ngày chọn từ danh sách 1 đến 7. Nút xác nhận bị khoá trong lúc chờ.
- Thành công: báo số phiếu, hạn mới và tiền phạt cần thu; bảng và lịch sử cập nhật ngay.
- Lịch sử luôn đọc từ Backend, nên tải lại trang vẫn còn.

### Đối chiếu với dữ liệu mẫu

| Phiếu | Tình trạng | Kết quả mong đợi |
|---|---|---|
| 5 | Chưa quá hạn, thêm 3 ngày | Hạn mới 2026-12-27, phạt 0 |
| 20 | Đúng ngày hạn trả, thêm 1 ngày | Hạn mới 2026-12-23, phạt 0 |
| 6 | Quá hạn 3 ngày, thêm 7 ngày | Hạn mới 2026-12-29, phạt 15.000 |
| 7, 8 | Quá hạn 7 và 22 ngày | 409 |
| 9 | Đã gia hạn 2 lần | 409 |
| 10 | Thành viên 3 đã dùng 7 ngày | Thêm 4 ngày: 409; thêm 3 ngày: được |

Dữ liệu mẫu không có phiếu quá hạn 4 đến 5 ngày hay phạt chạm trần, nên các ca này kiểm bằng test và bộ dữ liệu thứ hai.

### Không làm trong mục này

- Không huỷ hay sửa một lần gia hạn đã ghi.
- Không theo dõi thành viên đã nộp tiền phạt hay chưa.
- Không hiện trước tiền phạt, để công thức chỉ nằm ở Backend.
- Không sửa `init.sql`.
