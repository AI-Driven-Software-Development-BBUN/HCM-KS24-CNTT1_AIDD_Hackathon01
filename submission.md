# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 04
- **Họ và tên:** Trần Võ Hữu Tài
- **Lớp:** HCM-KS24-CNTT1
- **Link repository GitHub:**
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:**
java version : 1.8.0_51
node -v :v26.13.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp trả sách bị hỏng nhẹ (mục 4.3):

```text
Tệp quy ước dự án cho agent: AGENTS.md (CLAUDE.md chỉ import lại tệp này)
Đặc tả: spec/booknest-spec.md (đã có mục 4.1, 4.2; 4.3 bổ sung khi làm tới)
Kế hoạch: plans/booknest-plan.md (đã có mục 4.1, 4.2; 4.3 bổ sung khi làm tới)
Quyết định trả sách hỏng nhẹ (mục 4.3): spec/booknest-spec.md, mục "Quyết định: trả sách hỏng nhẹ (mục 4.3)" [CHƯA VIẾT]
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm sách, lọc theo thành viên, nhận sách)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `harry`, tìm có khoảng trắng ở đầu, lọc thành viên kết hợp trạng thái, `memberId` sai, nhận sách chưa tới ngày, nhận sách hết hạn giữ, phiếu không tồn tại).

**Môi trường:** Backend cổng 8080, Frontend cổng 5173, MySQL 9.7 tạm ở cổng 3307 với dữ liệu của `init.sql`, `BOOKNEST_TODAY=2026-12-22`.

Lệnh chạy từ thư mục gốc repository bằng Git Bash. Dòng `#` là kỳ vọng theo đề, dòng `$` là lệnh, dòng dưới cùng là mã HTTP và kết quả thật. Danh sách phiếu rút gọn thành số lượng và id, phiếu đơn chỉ in 4 trường, body lỗi giữ nguyên.

### 2.1. Ca thành công

```shell
export API=http://localhost:8080/api
bash evidence/4.1/api-cases.sh success
```

```text
# Không lọc: đủ 20 phiếu
$ curl "$API/loans"
200 count=20 ids=[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20]

# Tìm harry (chữ thường): thấy phiếu 1 và 6
$ curl "$API/loans?keyword=harry"
200 count=6 ids=[1,6,10,13,14,20]

# Tìm HARRY (chữ hoa): giống harry
$ curl "$API/loans?keyword=HARRY"
200 count=6 ids=[1,6,10,13,14,20]

# Tìm " Clean Code" (dấu cách ở đầu): thấy phiếu 2
$ curl "$API/loans?keyword=%20Clean%20Code"
200 count=3 ids=[2,9,15]

# Từ khoá chỉ có khoảng trắng: coi như không tìm
$ curl "$API/loans?keyword=%20%20"
200 count=20 ids=[1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20]

# Lọc thành viên 1
$ curl "$API/loans?memberId=1"
200 count=5 ids=[1,5,13,16,19]

# Thành viên 1 + trạng thái RESERVED
$ curl "$API/loans?memberId=1&status=RESERVED"
200 count=2 ids=[1,19]

# Thành viên 1 + trạng thái RESERVED + tên sách harry
$ curl "$API/loans?memberId=1&status=RESERVED&keyword=harry"
200 count=1 ids=[1]

# Thành viên có thật nhưng không có phiếu khớp: danh sách rỗng
$ curl "$API/loans?memberId=3&status=CANCELLED"
200 count=0 ids=[]

# Nhận phiếu 1, hẹn 12-22 (ngày giữ đầu tiên): BORROWED, hạn trả vẫn 2027-01-05
$ curl -X POST "$API/loans/1/pickup"
200 {"id":1,"status":"BORROWED","borrowDate":"2026-12-22","dueDate":"2027-01-05"}

# Nhận phiếu 4, hẹn 12-20 (ngày giữ cuối cùng): BORROWED, hạn trả vẫn 2027-01-03
$ curl -X POST "$API/loans/4/pickup"
200 {"id":4,"status":"BORROWED","borrowDate":"2026-12-20","dueDate":"2027-01-03"}

# Chức năng cũ: tạo phiếu đặt giữ, 201
$ curl -X POST "$API/loans" -H 'Content-Type: application/json' -d '{"memberId":2,"bookId":1,"borrowDate":"2026-12-24"}'
201 {"id":21,"status":"RESERVED","borrowDate":"2026-12-24","dueDate":"2027-01-07"}
```

### 2.2. Ca lỗi

Chạy ngay sau các ca thành công, vì có ca nhận lại phiếu 1.

```shell
bash evidence/4.1/api-cases.sh error
```

```text
# memberId là chữ: 400
$ curl "$API/loans?memberId=abc"
400 {"error":"memberId must be a positive whole number"}

# memberId bằng 0: 400
$ curl "$API/loans?memberId=0"
400 {"error":"memberId must be a positive whole number"}

# memberId âm: 400
$ curl "$API/loans?memberId=-1"
400 {"error":"memberId must be a positive whole number"}

# memberId là số thập phân: 400
$ curl "$API/loans?memberId=1.5"
400 {"error":"memberId must be a positive whole number"}

# Thành viên không tồn tại: 404
$ curl "$API/loans?memberId=99"
404 {"error":"Member not found"}

# memberId vượt kiểu long: 404, không phải 500
$ curl "$API/loans?memberId=99999999999999999999"
404 {"error":"Member not found"}

# Chức năng cũ: status sai, 400
$ curl "$API/loans?status=WRONG"
400 {"error":"Invalid status filter"}

# Nhận phiếu 2, hẹn 12-24, chưa tới ngày: 409
$ curl -X POST "$API/loans/2/pickup"
409 {"error":"Loan cannot be picked up before 2026-12-24"}

# Nhận phiếu 3, hẹn 12-18, hết hạn giữ: 409
$ curl -X POST "$API/loans/3/pickup"
409 {"error":"Hold period ended on 2026-12-20"}

# Nhận phiếu 5 đang BORROWED: 409
$ curl -X POST "$API/loans/5/pickup"
409 {"error":"Only RESERVED loans can be picked up"}

# Nhận phiếu 13 đã RETURNED: 409
$ curl -X POST "$API/loans/13/pickup"
409 {"error":"Only RESERVED loans can be picked up"}

# Nhận phiếu 12 đã CANCELLED: 409
$ curl -X POST "$API/loans/12/pickup"
409 {"error":"Only RESERVED loans can be picked up"}

# Nhận lại phiếu 1 vừa nhận: 409
$ curl -X POST "$API/loans/1/pickup"
409 {"error":"Only RESERVED loans can be picked up"}

# Phiếu không tồn tại: 404
$ curl -X POST "$API/loans/999/pickup"
404 {"error":"Loan not found"}

# Mã phiếu không phải số: 400
$ curl -X POST "$API/loans/abc/pickup"
400 {"error":"id has an invalid value"}

# Phiếu 2 và 3 bị từ chối ở trên vẫn là RESERVED
$ curl "$API/loans?status=RESERVED"
200 count=4 ids=[2,3,19,21]

# Chức năng cũ: thành viên đã giữ đủ 3 phiếu, 409
$ curl -X POST "$API/loans" -H 'Content-Type: application/json' -d '{"memberId":1,"bookId":1,"borrowDate":"2026-12-24"}'
409 {"error":"A member holds at most 3 loans (RESERVED or BORROWED)"}
```

### 2.3. Chạy trên bộ dữ liệu khác

Kiểm tra mã không viết cứng dữ liệu mẫu. Dữ liệu nạp từ `evidence/4.1/other-dataset.sql`, Backend chạy ở cổng 8081 với biến môi trường `BOOKNEST_TODAY=2027-03-01`. Gọi bằng `curl`; `GET` và `POST` dưới đây là đường dẫn sau `http://localhost:8081/api`. Từ khoá là `đắc nhân` và ` ĐẮC` đã mã hoá URL.

```shell
mysql -u root -p --default-character-set=utf8mb4 < evidence/4.1/other-dataset.sql
cd booknest-library/backend
DB_URL="jdbc:mysql://localhost:3306/booknest_other?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" BOOKNEST_TODAY=2027-03-01 SERVER_PORT=8081 ./gradlew bootRun
```

| Phiếu | Sách | Thành viên | Ngày hẹn lấy | Trạng thái |
|---|---|---|---|---|
| 900 | ĐẮC NHÂN TÂM | 1200 | 2027-03-02 | RESERVED |
| 901 | ĐẮC NHÂN TÂM | 1200 | 2027-03-01 | RESERVED |
| 902 | Dế Mèn Phiêu Lưu Ký | 1200 | 2027-02-27 | RESERVED |
| 903 | ĐẮC NHÂN TÂM | 1201 | 2027-02-26 | RESERVED |
| 904 | Dế Mèn Phiêu Lưu Ký | 1201 | 2027-02-20 | BORROWED |

```text
{"ok":true,"today":"2027-03-01"}
$ GET /loans?keyword=%C4%91%E1%BA%AFc%20nh%C3%A2n
200 count=3 ids=[900,901,903]
$ GET /loans?memberId=1200&status=RESERVED&keyword=%20%C4%90%E1%BA%AEC
200 count=2 ids=[900,901]
$ GET /loans?memberId=1
404 {"error":"Member not found"}
$ POST /loans/900/pickup
409 {"error":"Loan cannot be picked up before 2027-03-02"}
$ POST /loans/901/pickup
200 {"id":901,"status":"BORROWED","borrowDate":"2027-03-01","dueDate":"2027-03-15"}
$ POST /loans/902/pickup
200 {"id":902,"status":"BORROWED","borrowDate":"2027-02-27","dueDate":"2027-03-13"}
$ POST /loans/903/pickup
409 {"error":"Hold period ended on 2027-02-28"}
$ POST /loans/904/pickup
409 {"error":"Only RESERVED loans can be picked up"}
$ POST /loans/1/pickup
404 {"error":"Loan not found"}
```

### 2.4. Ảnh chụp giao diện

Tìm `harry`: ra 6 phiếu Harry Potter.

![Tìm harry: ra 6 phiếu Harry Potter](evidence/4.1/01-search-harry.png)

Tìm ` Clean Code` có dấu cách ở đầu: ra phiếu 2, 9, 15.

![Tìm  Clean Code có dấu cách ở đầu: ra phiếu 2, 9, 15](evidence/4.1/02-search-leading-space.png)

Lọc cùng lúc trạng thái Đã đặt, thành viên Nguyen Thu Trang và từ khoá `harry`: còn phiếu 1.

![Lọc cùng lúc trạng thái Đã đặt, thành viên Nguyen Thu Trang và từ khoá harry: còn phiếu 1](evidence/4.1/03-combined-filters.png)

Nhận sách phiếu 1 thành công: phiếu rời khỏi danh sách Đã đặt.

![Nhận sách phiếu 1 thành công: phiếu rời khỏi danh sách Đã đặt](evidence/4.1/04-pickup-success.png)

Nhận phiếu 2 (hẹn 2026-12-24): bị từ chối vì chưa tới ngày.

![Nhận phiếu 2 (hẹn 2026-12-24): bị từ chối vì chưa tới ngày](evidence/4.1/05-pickup-too-early.png)

Nhận phiếu 3 (hẹn 2026-12-18): bị từ chối vì hết hạn giữ.

![Nhận phiếu 3 (hẹn 2026-12-18): bị từ chối vì hết hạn giữ](evidence/4.1/06-pickup-hold-expired.png)

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: gia hạn phiếu chưa quá hạn, phiếu quá hạn 1–3 ngày, quá hạn 4–5 ngày, quá hạn trên 5 ngày, vượt hạn mức 10 ngày của thành viên, gia hạn lần 3, `extraDays` sai, xem lịch sử.

**Môi trường:** như mục 2. Lệnh chạy từ thư mục gốc repository bằng Git Bash, trên dữ liệu vừa nạp từ `init.sql`, theo đúng thứ tự 3.1, 3.2, 3.3. Dòng `#` là kỳ vọng theo đề, dòng `$` là lệnh, dòng cuối là mã HTTP và kết quả thật; phiếu chỉ in các trường liên quan tới gia hạn.

### 3.1. Ca thành công

```shell
export API=http://localhost:8080/api
bash evidence/4.2/api-cases.sh success
```

```text
# Phiếu 5 chưa gia hạn: lịch sử rỗng
$ curl "$API/loans/5/renewals"
200 {"history":[]}

# Phiếu 5 chưa quá hạn, thêm 3 ngày: hạn 12-24 -> 12-27, phạt 0
$ curl -X POST "$API/loans/5/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
200 {"loan":{"id":5,"dueDate":"2026-12-27","renewalCount":1,"renewedDays":3,"renewalFine":0},"fine":0,"history":[{"id":1,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"renewedDate":"2026-12-22"}]}

# Phiếu 5 lần 2, thêm 7 ngày, tổng đúng 10: hạn mới 2027-01-03, phạt 0
$ curl -X POST "$API/loans/5/renew" -H 'Content-Type: application/json' -d '{"extraDays":7}'
200 {"loan":{"id":5,"dueDate":"2027-01-03","renewalCount":2,"renewedDays":10,"renewalFine":0},"fine":0,"history":[{"id":1,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"renewedDate":"2026-12-22"},{"id":2,"oldDueDate":"2026-12-27","newDueDate":"2027-01-03","extraDays":7,"fine":0,"renewedDate":"2026-12-22"}]}

# Phiếu 20 đúng ngày hạn trả, thêm 1 ngày: hạn mới 12-23, phạt 0
$ curl -X POST "$API/loans/20/renew" -H 'Content-Type: application/json' -d '{"extraDays":1}'
200 {"loan":{"id":20,"dueDate":"2026-12-23","renewalCount":1,"renewedDays":1,"renewalFine":0},"fine":0,"history":[{"id":3,"oldDueDate":"2026-12-22","newDueDate":"2026-12-23","extraDays":1,"fine":0,"renewedDate":"2026-12-22"}]}

# Phiếu 6 quá hạn 3 ngày, thêm 7 ngày: hạn mới 12-29, phạt 3 x 5.000 = 15.000
$ curl -X POST "$API/loans/6/renew" -H 'Content-Type: application/json' -d '{"extraDays":7}'
200 {"loan":{"id":6,"dueDate":"2026-12-29","renewalCount":1,"renewedDays":7,"renewalFine":15000},"fine":15000,"history":[{"id":4,"oldDueDate":"2026-12-19","newDueDate":"2026-12-29","extraDays":7,"fine":15000,"renewedDate":"2026-12-22"}]}

# Lịch sử phiếu 5: 2 dòng, lần cũ trước
$ curl "$API/loans/5/renewals"
200 {"history":[{"id":1,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"renewedDate":"2026-12-22"},{"id":2,"oldDueDate":"2026-12-27","newDueDate":"2027-01-03","extraDays":7,"fine":0,"renewedDate":"2026-12-22"}]}
```

### 3.2. Hạn mức 10 ngày của thành viên

```shell
bash evidence/4.2/api-cases.sh quota
```

```text
# Thành viên 3 đã dùng 7 ngày ở phiếu 9; phiếu 10 thêm 4 ngày (tổng 11): 409
$ curl -X POST "$API/loans/10/renew" -H 'Content-Type: application/json' -d '{"extraDays":4}'
409 {"error":"Member has used 7 of 10 renewal days; at most 3 more can be added"}

# Phiếu 10 thêm 3 ngày (tổng đúng 10): được, hạn 12-26 -> 12-29
$ curl -X POST "$API/loans/10/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
200 {"loan":{"id":10,"dueDate":"2026-12-29","renewalCount":1,"renewedDays":3,"renewalFine":0},"fine":0,"history":[{"id":5,"oldDueDate":"2026-12-26","newDueDate":"2026-12-29","extraDays":3,"fine":0,"renewedDate":"2026-12-22"}]}
```

### 3.3. Ca lỗi

```shell
bash evidence/4.2/api-cases.sh error
```

```text
# Phiếu 5 gia hạn lần 3: 409
$ curl -X POST "$API/loans/5/renew" -H 'Content-Type: application/json' -d '{"extraDays":1}'
409 {"error":"Loan has already been renewed 2 times"}

# Phiếu 7 quá hạn 7 ngày: 409
$ curl -X POST "$API/loans/7/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
409 {"error":"Loan is 7 days overdue; only loans up to 5 days overdue can be renewed"}

# Phiếu 8 quá hạn 22 ngày: 409
$ curl -X POST "$API/loans/8/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
409 {"error":"Loan is 22 days overdue; only loans up to 5 days overdue can be renewed"}

# Phiếu 1 RESERVED: 409
$ curl -X POST "$API/loans/1/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
409 {"error":"Only BORROWED loans can be renewed"}

# Phiếu 13 RETURNED: 409
$ curl -X POST "$API/loans/13/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
409 {"error":"Only BORROWED loans can be renewed"}

# Phiếu 12 CANCELLED: 409
$ curl -X POST "$API/loans/12/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
409 {"error":"Only BORROWED loans can be renewed"}

# Phiếu không tồn tại: 404
$ curl -X POST "$API/loans/999/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
404 {"error":"Loan not found"}

# extraDays bằng 0: 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{"extraDays":0}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# extraDays bằng 8: 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{"extraDays":8}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# extraDays là 2.5: 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{"extraDays":2.5}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# extraDays là chuỗi "3": 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{"extraDays":"3"}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# extraDays là chuỗi "abc": 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{"extraDays":"abc"}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# Thiếu extraDays: 400
$ curl -X POST "$API/loans/11/renew" -H 'Content-Type: application/json' -d '{}'
400 {"error":"extraDays must be a whole number from 1 to 7"}

# Phiếu 11 không đổi sau các ca 400
$ curl "$API/loans"   (chỉ in phiếu 11)
200 {"loans":[{"id":11,"dueDate":"2026-12-28","renewalCount":0,"renewedDays":0,"renewalFine":0}]}

# Lịch sử của phiếu không tồn tại: 404
$ curl "$API/loans/999/renewals"
404 {"error":"Loan not found"}
```

### 3.4. Quá hạn 4–5 ngày, phạt chạm trần, phiếu đã trả không tính hạn mức

`init.sql` không có phiếu quá hạn 4–5 ngày, nên dùng bộ dữ liệu `evidence/4.2/other-dataset.sql` với một Backend ở cổng 8081, đặt biến môi trường `BOOKNEST_TODAY=2027-03-01`.

```shell
mysql -u root -p --default-character-set=utf8mb4 < evidence/4.2/other-dataset.sql
cd booknest-library/backend
DB_URL="jdbc:mysql://localhost:3306/booknest_other?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" BOOKNEST_TODAY=2027-03-01 SERVER_PORT=8081 ./gradlew bootRun
# mở cửa sổ Git Bash khác, tại thư mục gốc repository
API=http://localhost:8081/api bash evidence/4.2/other-dataset-cases.sh
```

```text
# Quá hạn 4 ngày, mức 2.500: phạt 3 x 2.500 + 1 x 5.000 = 12.500; hạn mới 03-04
$ curl -X POST "$API/loans/910/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
200 {"id":910,"dueDate":"2027-03-04","renewedDays":3,"fine":12500}

# Quá hạn 5 ngày, mức 2.500: phạt 3 x 2.500 + 2 x 5.000 = 17.500; hạn mới 03-02
$ curl -X POST "$API/loans/911/renew" -H 'Content-Type: application/json' -d '{"extraDays":1}'
200 {"id":911,"dueDate":"2027-03-02","renewedDays":1,"fine":17500}

# Quá hạn 5 ngày, mức 6.000: 42.000 vượt giá sách 40.000 nên phạt 40.000
$ curl -X POST "$API/loans/912/renew" -H 'Content-Type: application/json' -d '{"extraDays":3}'
200 {"id":912,"dueDate":"2027-03-04","renewedDays":3,"fine":40000}

# Quá hạn 6 ngày: 409
$ curl -X POST "$API/loans/913/renew" -H 'Content-Type: application/json' -d '{"extraDays":1}'
409 {"error":"Loan is 6 days overdue; only loans up to 5 days overdue can be renewed"}

# Thành viên 1201 đã dùng 3 ngày (phiếu 912); phiếu 914 đã trả có 7 ngày không tính: thêm 7 được
$ curl -X POST "$API/loans/915/renew" -H 'Content-Type: application/json' -d '{"extraDays":7}'
200 {"id":915,"dueDate":"2027-03-13","renewedDays":7,"fine":0}

# Thành viên 1201 đã dùng đủ 10 ngày: 409
$ curl -X POST "$API/loans/915/renew" -H 'Content-Type: application/json' -d '{"extraDays":1}'
409 {"error":"Member has used 10 of 10 renewal days; at most 0 more can be added"}
```

### 3.5. Lịch sử lưu trong MySQL

Bảng `loan_renewals` sau khi chạy mục 3.1 đến 3.3:

```sql
SELECT * FROM loan_renewals;
```

```text
+----+------------+-------+--------------+--------------+--------------+---------+
| id | extra_days | fine  | new_due_date | old_due_date | renewed_date | loan_id |
+----+------------+-------+--------------+--------------+--------------+---------+
|  1 |          3 |     0 | 2026-12-27   | 2026-12-24   | 2026-12-22   |       5 |
|  2 |          7 |     0 | 2027-01-03   | 2026-12-27   | 2026-12-22   |       5 |
|  3 |          1 |     0 | 2026-12-23   | 2026-12-22   | 2026-12-22   |      20 |
|  4 |          7 | 15000 | 2026-12-29   | 2026-12-19   | 2026-12-22   |       6 |
|  5 |          3 |     0 | 2026-12-29   | 2026-12-26   | 2026-12-22   |      10 |
+----+------------+-------+--------------+--------------+--------------+---------+
```

Khởi động lại Backend rồi gọi lại, lịch sử vẫn còn:

```text
$ curl "$API/loans/5/renewals"
{"history":[{"id":1,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"renewedDate":"2026-12-22"},{"id":2,"oldDueDate":"2026-12-27","newDueDate":"2027-01-03","extraDays":7,"fine":0,"renewedDate":"2026-12-22"}]}
$ curl "$API/loans/6/renewals"
{"history":[{"id":4,"oldDueDate":"2026-12-19","newDueDate":"2026-12-29","extraDays":7,"fine":15000,"renewedDate":"2026-12-22"}]}
```

### 3.6. Nhiều yêu cầu cùng lúc

Chạy trên dữ liệu vừa nạp lại. Dòng `2 200` nghĩa là có 2 yêu cầu trả mã 200.

```shell
bash evidence/4.2/concurrency.sh
```

```text
# 10 yêu cầu cùng lúc trên phiếu 6 (trễ 3 ngày), mỗi yêu cầu 1 ngày: 2 lần 200, 8 lần 409, phạt 15.000 một lần
      2 200
      8 409
{"id":6,"dueDate":"2026-12-24","renewalCount":2,"renewedDays":2,"renewalFine":15000}
history rows: 2
# Phiếu 11 và 20 của thành viên 5, mỗi phiếu 6 ngày, gửi cùng lúc: chỉ 1 phiếu được gia hạn
      1 200
      1 409
{"id":11,"dueDate":"2027-01-03","renewalCount":1,"renewedDays":6,"renewalFine":0}
{"id":20,"dueDate":"2026-12-22","renewalCount":0,"renewedDays":0,"renewalFine":0}
```

### 3.7. Ảnh chụp giao diện

Gia hạn phiếu 6 quá hạn 3 ngày: hạn mới 2026-12-29, phạt 15.000 VND, lịch sử cập nhật ngay.

![Gia hạn phiếu 6 quá hạn 3 ngày: hạn mới 2026-12-29, phạt 15.000 VND, lịch sử cập nhật ngay](evidence/4.2/01-renew-with-fine.png)

Tải lại trang rồi mở Lịch sử phiếu 6: dữ liệu vẫn còn.

![Tải lại trang rồi mở Lịch sử phiếu 6: dữ liệu vẫn còn](evidence/4.2/02-history-after-reload.png)

Phiếu 7 quá hạn 7 ngày: bị từ chối.

![Phiếu 7 quá hạn 7 ngày: bị từ chối](evidence/4.2/03-rejected-too-overdue.png)

Phiếu 10 thêm 4 ngày: vượt hạn mức 10 ngày của thành viên.

![Phiếu 10 thêm 4 ngày: vượt hạn mức 10 ngày của thành viên](evidence/4.2/04-rejected-member-quota.png)

Phiếu 9 đã gia hạn 2 lần từ trước khi có bảng lịch sử: giao diện ghi rõ là không có chi tiết.

![Phiếu 9 đã gia hạn 2 lần từ trước khi có bảng lịch sử: giao diện ghi rõ là không có chi tiết](evidence/4.2/05-imported-renewals-without-details.png)

Gia hạn phiếu cuối bảng: thông báo vẫn thấy được khi đã cuộn xuống.

![Gia hạn phiếu cuối bảng: thông báo vẫn thấy được khi đã cuộn xuống](evidence/4.2/06-message-visible-on-last-row.png)

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả sách và báo cáo)

Ghi các ca: trả đúng hạn (cộng điểm), trả trễ 1–3 ngày, trả trễ từ 4 ngày, phạt chạm trần giá sách, điểm về 0, `condition` sai, trả phiếu chưa nhận sách, trả sách hỏng nhẹ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | | | |
| 2 | | | |
| 3 | | | |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

Kết quả dưới đây lấy tại commit `28bcfd7`, khi xong mục 4.1 và 4.2. Cần chạy lại sau commit mã cuối cùng.

```text
$ git log --oneline
28bcfd7 fix: keep renewal locked while pending and panel open across buttons
17fbebf docs: record test evidence for section 4.2
1bbcd0c feat: add renewal panel with history
cda21c9 fix: serialize renewals of the same member
82d0788 feat: add renewal and history endpoints
287cc8e feat: add renewal rules and history table
29053ba feat: add shared late fine calculation
c5ebad6 docs: add plan for loan renewal and history
5aebd65 docs: add spec for loan renewal and history
bdf6240 docs: record git diff, build output and scope review
03f4859 docs: split 4.1 evidence into success and error cases
0b1def6 docs: make second dataset evidence reproducible
309ff4a docs: record test evidence for section 4.1
ab02233 docs: fix database reset command for mysql client 9
da9fa50 feat: add member filter and pickup button to loan table
419f7b9 feat: add loan pickup within the hold period
6f69baf feat: filter loans by member
f822731 fix: make title search case-insensitive and trim keyword
ce9f2a4 docs: detail plan for section 4.1
3fee16c docs: add spec and plan for loan search, member filter and pickup
8c7c09d docs: add agent conventions and fill in submission info
68126b7 init project

$ git diff --stat=120 68126b7 HEAD
 AGENTS.md                                                                   | 118 ++++++++
 CLAUDE.md                                                                   |   7 +
 .../backend/src/main/java/com/booknest/controller/LoanController.java       |  10 +-
 .../backend/src/main/java/com/booknest/controller/RenewalController.java    |  42 +++
 booknest-library/backend/src/main/java/com/booknest/dto/RenewalResult.java  |   8 +
 .../src/main/java/com/booknest/exception/GlobalExceptionHandler.java        |   7 +
 booknest-library/backend/src/main/java/com/booknest/model/LoanRenewal.java  |  54 ++++
 .../src/main/java/com/booknest/repository/LoanRenewalRepository.java        |   9 +
 .../backend/src/main/java/com/booknest/repository/LoanRepository.java       |  10 +
 .../backend/src/main/java/com/booknest/repository/MemberRepository.java     |   8 +
 .../backend/src/main/java/com/booknest/service/LateFineCalculator.java      |  23 ++
 .../backend/src/main/java/com/booknest/service/LoanService.java             |  49 +++-
 .../backend/src/main/java/com/booknest/service/RenewalService.java          | 113 ++++++++
 .../backend/src/test/java/com/booknest/controller/LoanControllerTest.java   |  95 +++++++
 .../src/test/java/com/booknest/controller/RenewalControllerTest.java        | 185 ++++++++++++
 .../backend/src/test/java/com/booknest/service/LateFineCalculatorTest.java  |  45 +++
 .../backend/src/test/java/com/booknest/service/LoanServiceTest.java         | 245 ++++++++++++++++
 .../backend/src/test/java/com/booknest/service/RenewalServiceTest.java      | 324 +++++++++++++++++++++
 booknest-library/frontend/src/App.jsx                                       | 111 ++++++--
 booknest-library/frontend/src/api/loansApi.js                               |  21 +-
 booknest-library/frontend/src/components/RenewalPanel.jsx                   |  83 ++++++
 booknest-library/frontend/src/format.js                                     |   1 +
 booknest-library/frontend/src/styles.css                                    |   4 +-
 evidence/4.1/01-search-harry.png                                            | Bin 0 -> 50989 bytes
 evidence/4.1/02-search-leading-space.png                                    | Bin 0 -> 36408 bytes
 evidence/4.1/03-combined-filters.png                                        | Bin 0 -> 31058 bytes
 evidence/4.1/04-pickup-success.png                                          | Bin 0 -> 45432 bytes
 evidence/4.1/05-pickup-too-early.png                                        | Bin 0 -> 44499 bytes
 evidence/4.1/06-pickup-hold-expired.png                                     | Bin 0 -> 43998 bytes
 evidence/4.1/api-cases.sh                                                   |  61 ++++
 evidence/4.1/other-dataset.sql                                              |  51 ++++
 evidence/4.2/01-renew-with-fine.png                                         | Bin 0 -> 71932 bytes
 evidence/4.2/02-history-after-reload.png                                    | Bin 0 -> 73338 bytes
 evidence/4.2/03-rejected-too-overdue.png                                    | Bin 0 -> 69160 bytes
 evidence/4.2/04-rejected-member-quota.png                                   | Bin 0 -> 65348 bytes
 evidence/4.2/05-imported-renewals-without-details.png                       | Bin 0 -> 69112 bytes
 evidence/4.2/06-message-visible-on-last-row.png                             | Bin 0 -> 61755 bytes
 evidence/4.2/api-cases.sh                                                   |  59 ++++
 evidence/4.2/concurrency.sh                                                 |  20 ++
 evidence/4.2/other-dataset-cases.sh                                         |  18 ++
 evidence/4.2/other-dataset.sql                                              |  54 ++++
 plans/booknest-plan.md                                                      | 545 ++++++++++++++++++++++++++++++++++++
 spec/booknest-spec.md                                                       | 191 +++++++++++++
 submission.md                                                               | 504 ++++++++++++++++++++++++++++++++-
 44 files changed, 3040 insertions(+), 35 deletions(-)

$ git status
On branch feat/loan-renewal
nothing to commit, working tree clean

$ git ls-files | grep -E "\.env$|/build/|\.gradle/|node_modules/"
(không có kết quả)

$ npm run build
> booknest-frontend@1.0.0 build
> vite build
vite v5.4.21 building for production...
transforming...
✓ 34 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-qRZOAeLi.css    1.14 kB │ gzip:  0.53 kB
dist/assets/index-CzHNS-Ti.js   149.83 kB │ gzip: 48.36 kB
✓ built in 438ms
```

**Nhận xét phạm vi:** không có tệp nào bị sửa ngoài phạm vi.

- Mục 4.1 (tìm, lọc, nhận sách) đổi `LoanService.java`, `LoanController.java`, `GlobalExceptionHandler.java`, `App.jsx` và `loansApi.js`.
- Mục 4.2 (gia hạn, lịch sử) chủ yếu là tệp mới: `RenewalService`, `RenewalController`, `LateFineCalculator`, `LoanRenewal`, `LoanRenewalRepository`, `RenewalResult`, `RenewalPanel.jsx`, `format.js`. Các tệp có sẵn chỉ thêm truy vấn vào `LoanRepository`, `MemberRepository`, thêm nút trong `App.jsx`, hàm gọi API trong `loansApi.js` và kiểu dáng trong `styles.css`.
- Các tệp còn lại là test, tài liệu và bằng chứng. `init.sql`, `sample-agent.diff` và cấu hình build giữ nguyên.
