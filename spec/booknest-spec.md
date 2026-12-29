# Đặc tả BookNest

Tài liệu này được bổ sung dần, mỗi mục một lần. Quy ước nền (ngày hệ thống, hạn trả, trạng thái, mã lỗi) nằm trong `AGENTS.md`.

| Mục | Tình trạng |
|---|---|
| 4.1 Tìm sách, lọc theo thành viên, nhận sách | Đã đặc tả |
| 4.2 Gia hạn và lịch sử | Chưa đặc tả |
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
