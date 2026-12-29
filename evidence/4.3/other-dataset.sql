-- Second dataset for section 4.3: other ids, prices, points and dates than init.sql.
-- Creates booknest_other only. Run the backend with BOOKNEST_TODAY=2027-03-01.
DROP DATABASE IF EXISTS booknest_other;
CREATE DATABASE booknest_other CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE booknest_other;

CREATE TABLE books (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(150) NOT NULL,
  author VARCHAR(100) NOT NULL,
  price INT NOT NULL,
  daily_fine INT NOT NULL
);

CREATE TABLE members (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(100) NOT NULL,
  points INT NOT NULL DEFAULT 0
);

CREATE TABLE loans (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  book_id BIGINT NOT NULL,
  member_id BIGINT NOT NULL,
  borrow_date DATE NOT NULL,
  due_date DATE NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'RESERVED',
  renewal_count INT NOT NULL DEFAULT 0,
  renewed_days INT NOT NULL DEFAULT 0,
  renewal_fine INT NOT NULL DEFAULT 0,
  late_fine INT NOT NULL DEFAULT 0,
  damage_fee INT NOT NULL DEFAULT 0,
  points_change INT NOT NULL DEFAULT 0,
  return_condition VARCHAR(20) NULL,
  returned_date DATE NULL,
  CONSTRAINT fk_loans_book FOREIGN KEY (book_id) REFERENCES books(id),
  CONSTRAINT fk_loans_member FOREIGN KEY (member_id) REFERENCES members(id)
);

INSERT INTO books (id, title, author, price, daily_fine) VALUES
  (210, 'ĐẮC NHÂN TÂM', 'Dale Carnegie', 99999, 2500),
  (355, 'Dế Mèn Phiêu Lưu Ký', 'Tô Hoài', 40000, 6000);

INSERT INTO members (id, full_name, points) VALUES
  (1200, 'Ngô An', 3),
  (1201, 'Đỗ Bình', 90),
  (1202, 'Lý Chi', 15);

INSERT INTO loans (id, book_id, member_id, borrow_date, due_date, status) VALUES
  (920, 210, 1200, '2027-02-14', '2027-02-28', 'BORROWED'),
  (921, 210, 1200, '2027-02-11', '2027-02-25', 'BORROWED'),
  (922, 355, 1201, '2027-02-09', '2027-02-23', 'BORROWED'),
  (923, 210, 1201, '2027-02-15', '2027-03-01', 'BORROWED');

-- Loans 924 and 925 were returned on the first and last day of February, 926 one day before.
INSERT INTO loans (id, book_id, member_id, borrow_date, due_date, status, renewal_count, renewed_days, renewal_fine,
                   late_fine, damage_fee, points_change, return_condition, returned_date) VALUES
  (924, 210, 1202, '2027-01-18', '2027-02-05', 'RETURNED', 1, 3, 2500, 0, 0, 10, 'GOOD', '2027-02-01'),
  (925, 210, 1202, '2027-02-04', '2027-02-23', 'RETURNED', 1, 4, 2500, 17500, 19999, -10, 'MINOR_DAMAGE', '2027-02-28'),
  (926, 355, 1202, '2027-01-10', '2027-01-24', 'RETURNED', 0, 0, 0, 40000, 0, -10, 'GOOD', '2027-01-31');
