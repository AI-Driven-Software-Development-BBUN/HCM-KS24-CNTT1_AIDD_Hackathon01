# Đặc tả BookNest

Tài liệu này được bổ sung dần, mỗi mục một lần. Quy ước nền (ngày hệ thống, hạn trả, trạng thái, mã lỗi) nằm trong `AGENTS.md`.

| Mục | Tình trạng |
|---|---|
| 4.1 Tìm sách, lọc theo thành viên, nhận sách | Đã đặc tả |
| 4.2 Gia hạn và lịch sử | Đã đặc tả |
| 4.3 Trả sách và báo cáo | Đã đặc tả |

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
- Form tạo phiếu mặc định chọn thành viên đầu tiên, sách đầu tiên và ngày hệ thống, không viết cứng theo dữ liệu mẫu. Quy tắc tạo phiếu giữ nguyên.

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

## Mục 4.3: Trả sách, điểm thưởng và báo cáo theo thành viên

### Trả sách

`POST /api/loans/{id}/return`, body không bắt buộc: `{ "condition": "MINOR_DAMAGE" }`.

Kiểm tra theo thứ tự, dừng ở lỗi đầu tiên. Bị từ chối thì không có gì thay đổi trong CSDL.

| # | Điều kiện sai | Mã |
|---|---|---|
| 1 | `id` không phải số | 400 |
| 2 | `condition` không hợp lệ (bảng dưới) | 400 |
| 3 | Phiếu không tồn tại | 404 |
| 4 | Trạng thái khác `BORROWED`, kể cả phiếu vừa trả xong | 409 |

| Body gửi lên | Kết quả |
|---|---|
| Không có body, `{}`, `{"condition":null}` | `GOOD` |
| `"GOOD"`, `"MINOR_DAMAGE"` | Đúng giá trị đó |
| `""`, `"good"`, `" GOOD"`, `"LOST"`, `1`, `true`, `["GOOD"]` | 400 |
| Body không phải object (`"GOOD"`, `[]`), JSON hỏng | 400 |

### Phạt trễ khi trả

Tính trên hạn trả hiện tại của phiếu, tức là hạn mới nếu phiếu đã gia hạn. Dùng chung công thức với mục 4.2, gồm cả trần bằng giá sách.

- `lateFine` là phạt của riêng lần trả. `renewalFine` đã thu khi gia hạn giữ nguyên và không cộng vào `lateFine`.
- Trần giá sách áp dụng cho từng lần tính, nên `renewalFine + lateFine` có thể lớn hơn giá sách.

### Điểm thưởng khi sách bình thường

| Trả trễ | Điểm |
|---|---|
| 0 ngày (đúng hạn hoặc trước hạn) | +10 |
| 1 đến 3 ngày | 0 |
| Từ 4 ngày | −10, không xuống dưới 0 |

`pointsChange` là số điểm **thực sự** thay đổi, không phải số điểm theo quy tắc:

| Điểm hiện có | Trễ từ 4 ngày | `pointsChange` | Còn lại |
|---|---|---|---|
| 25 | −10 | −10 | 15 |
| 10 | −10 | −10 | 0 |
| 8 | −10 | −8 | 0 |
| 0 | −10 | 0 | 0 |

### Quyết định: trả sách hỏng nhẹ (mục 4.3)

**Câu hỏi:** khi sách trả về bị hỏng nhẹ, thư viện có thu phí không, thu bao nhiêu, và điểm thưởng của thành viên có bị ảnh hưởng không?

**Quyết định:**

- Thu phí `damageFee` = 20% giá sách, làm tròn xuống tới đồng.
- Phí này độc lập với phạt trễ: cộng thêm vào số tiền phải thu và không tính vào trần giá sách của phạt trễ.
- Trả không trễ thì không được cộng 10 điểm. Trả trễ thì điểm tính như sách bình thường, không trừ thêm vì hỏng.

| Trả trễ | Sách bình thường | Sách hỏng nhẹ |
|---|---|---|
| 0 ngày | +10 | 0 |
| 1 đến 3 ngày | 0 | 0 |
| Từ 4 ngày | −10 | −10 |

**Lý do:**

- Tính theo tỷ lệ thì sách đắt đền nhiều, sách rẻ đền ít. Một mức cố định sẽ quá nặng với sách 45.000 và quá nhẹ với sách 320.000.
- Mức 20% đủ để thành viên giữ gìn sách mà chưa phải đền cả cuốn, vì sách vẫn cho mượn tiếp được.
- Điểm +10 là thưởng cho việc trả sách tốt, nên sách hỏng thì không thưởng. Đã thu phí rồi thì không trừ thêm điểm, để một lỗi không bị phạt hai lần.

**Ca kiểm:** phiếu 5 (giá sách 86.000, chưa quá hạn, thành viên 1 đang có 40 điểm) trả với `MINOR_DAMAGE`: `lateFine` 0, `damageFee` 17.200, `pointsChange` 0, thành viên vẫn 40 điểm.

### Khi trả thành công

Mọi thay đổi nằm trong một transaction.

- Phiếu: `status` = `RETURNED`; `returnedDate` = `TODAY`; ghi `returnCondition`, `lateFine`, `damageFee`, `pointsChange`. Không gửi tình trạng thì `returnCondition` là `GOOD`.
- Thành viên: cập nhật `points`.
- Giữ nguyên `borrowDate`, `dueDate`, các trường gia hạn và lịch sử gia hạn.
- Trả 200 và `{ "loan": {...} }`; `loan.member.points` là số điểm mới.
- Phiếu đã trả không còn tính vào giới hạn 3 phiếu và hạn mức 10 ngày gia hạn của thành viên. Gia hạn, nhận sách hoặc trả lại phiếu đó đều nhận 409.

Yêu cầu gửi cùng lúc:

- Hai lần trả cùng một phiếu: chỉ một lần thành công, điểm chỉ đổi một lần.
- Trả hai phiếu khác nhau của cùng một thành viên: cả hai thành công và điểm cộng đủ, không lần nào ghi đè lần kia.
- Trả và gia hạn cùng một phiếu: xử lý lần lượt. Trả trước thì gia hạn nhận 409.

### Báo cáo theo thành viên

`GET /api/reports/members?from=2026-12-01&to=2026-12-21`

Trả 400 khi:

- thiếu hoặc để rỗng `from` hay `to`;
- sai dạng `YYYY-MM-DD`, VD `2026-12-1`, `01/12/2026`, có khoảng trắng;
- ngày không có thật, VD `2026-02-30`, `2027-02-29`;
- `from` sau `to`. Hai ngày bằng nhau thì hợp lệ.

Thành công trả 200 và danh sách tăng dần theo mã thành viên:

```json
{ "members": [
  { "memberId": 3, "memberName": "Pham Bao Ngoc", "returnedCount": 1, "lateCount": 1, "totalFine": 56000 }
] }
```

- Chỉ lấy phiếu `RETURNED` có `returnedDate` trong khoảng, tính cả hai đầu.
- `lateCount`: số phiếu có `returnedDate` sau `dueDate`. Trả đúng ngày hạn trả không tính là trễ.
- `totalFine` = tổng `renewalFine + lateFine`, không cộng `damageFee`. Phạt gia hạn tính theo ngày trả sách, không theo ngày gia hạn; phiếu chưa trả thì chưa vào báo cáo.
- Thành viên không có phiếu trả trong khoảng thì không có dòng. Không có ai thì trả danh sách rỗng, không phải 404.

### Giao diện

- Nút **Trả sách** hiện trên phiếu `BORROWED`, mở khung ngay dưới dòng phiếu như Gia hạn. Trả sách không hoàn tác được nên cần bước xác nhận.

```text
| 7 | The Little Prince | Vo Thanh Tam | ... | [Gia hạn] [Trả sách] [Lịch sử] |
|   Tình trạng sách [ Bình thường v ]  [Xác nhận trả sách]                    |
```

- Tình trạng gồm "Bình thường" và "Hỏng nhẹ". Nút xác nhận bị khoá trong lúc chờ, kể cả khi đóng rồi mở lại khung.
- Thành công: báo số phiếu, phạt trễ, phí hỏng và số điểm thay đổi, VD `Đã trả sách phiếu #7: phạt trễ 33.000 VND, điểm −8`. Bảng và điểm thành viên cập nhật ngay.
- Cột "Phạt" giữ nguyên là phạt gia hạn cộng phạt trễ, khớp với báo cáo. Phiếu có phí hỏng hiện thêm một dòng riêng trong cột này.
- Phần **Báo cáo trả sách** nằm dưới bảng phiếu, có hai ô chọn ngày và nút Xem báo cáo. Mặc định từ đầu tháng tới ngày hiện tại, lấy theo ngày hệ thống.
- Bảng báo cáo ghi rõ khoảng ngày đang hiện. Không có dữ liệu thì ghi "Không có phiếu trả trong khoảng này"; ngày sai thì hiện lỗi và bỏ bảng cũ.

### Đối chiếu với dữ liệu mẫu

Mỗi dòng tính trên dữ liệu vừa nạp, sách bình thường:

| Phiếu | Trễ | `lateFine` | Điểm thành viên | `pointsChange` |
|---|---|---|---|---|
| 5 | 0 | 0 | 40 → 50 | +10 |
| 20 (đúng ngày hạn trả) | 0 | 0 | 8 → 18 | +10 |
| 6 | 3 | 15.000 | 15 → 15 | 0 |
| 7 | 7 | 33.000 | 8 → 0 | −8 |
| 8 | 22 | 79.000 (tính ra 123.000) | 25 → 15 | −10 |

Báo cáo từ 2026-12-01 đến 2026-12-21, trước khi trả thêm phiếu nào:

| Thành viên | Đã trả | Trả trễ | Tổng phạt |
|---|---|---|---|
| 1 Nguyen Thu Trang | 1 | 0 | 0 |
| 2 Le Minh Khoa | 1 | 1 | 70.000 |
| 3 Pham Bao Ngoc | 1 | 1 | 56.000 |
| 4 Tran Duc Huy | 1 | 1 | 10.000 |

Phiếu 13 trả ngày 2026-11-30 nên không nằm trong khoảng này; từ 2026-11-30 đến 2026-11-30 thì báo cáo chỉ có phiếu đó.

### Không làm trong mục này

- Không xử lý sách mất hoặc hỏng nặng.
- Không hoàn tác việc trả sách, không chọn ngày trả khác `TODAY`.
- Không theo dõi thành viên đã nộp tiền hay chưa.
- Không xếp hạng, không xuất tệp báo cáo, không thêm cột phí hỏng vào báo cáo.
- Không đổi điểm khi huỷ phiếu hoặc gia hạn.
