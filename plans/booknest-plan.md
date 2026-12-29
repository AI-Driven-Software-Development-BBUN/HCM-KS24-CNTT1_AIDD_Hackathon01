# Kế hoạch BookNest

Làm lần lượt từng mục. Kế hoạch của mục sau được thêm khi bắt đầu mục đó. Đặc tả: `spec/booknest-spec.md`.

Lệnh kiểm chạy theo `AGENTS.md`. Mỗi bước Backend viết test trước, thấy test hỏng đúng lý do rồi mới viết mã.

## Mục 4.1: Tìm sách, lọc theo thành viên, nhận sách

- [ ] **Bước 1. Sửa tìm theo tên sách.** `LoanService.listLoans`.
  - Kiểm: test với `harry`, ` Clean Code`, từ khoá chỉ có khoảng trắng.
- [ ] **Bước 2. Lọc theo `memberId`.** `LoanController`, `LoanService.listLoans`.
  - Kiểm: test kết hợp ba bộ lọc; `0`, `-1`, `1.5`, `abc` trả 400; thành viên lạ và số quá lớn trả 404.
- [ ] **Bước 3. Nhận sách.** `POST /api/loans/{id}/pickup`; thêm lỗi sai kiểu tham số vào `GlobalExceptionHandler`.
  - Kiểm: test bốn mốc ngày biên, cả ba trạng thái không hợp lệ, phiếu lạ, `id` không phải số; `borrowDate` và `dueDate` không đổi.
- [ ] **Bước 4. Giao diện.** Ô chọn thành viên và nút Nhận sách trong `App.jsx`, hàm gọi API trong `loansApi.js`.
  - Kiểm: `npm run build` không lỗi; thao tác thật trên trình duyệt.
- [ ] **Bước 5. Chạy thật và ghi bằng chứng** vào mục 2 của `submission.md`.
  - Kiểm: chạy trên dữ liệu `init.sql`, rồi trên một bộ dữ liệu khác để chắc chắn không viết cứng giá trị mẫu.
