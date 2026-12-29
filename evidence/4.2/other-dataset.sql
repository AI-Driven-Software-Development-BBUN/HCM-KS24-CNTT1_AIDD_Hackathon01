-- Second dataset for section 4.2: loans 4 and 5 days overdue, which init.sql does not have.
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
  (210, 'ĐẮC NHÂN TÂM', 'Dale Carnegie', 99000, 2500),
  (355, 'Dế Mèn Phiêu Lưu Ký', 'Tô Hoài', 40000, 6000);

INSERT INTO members (id, full_name, points) VALUES
  (1200, 'Ngô An', 3),
  (1201, 'Đỗ Bình', 90);

INSERT INTO loans (id, book_id, member_id, borrow_date, due_date, status, renewal_count, renewed_days, return_condition, returned_date) VALUES
  (910, 210, 1200, '2027-02-11', '2027-02-25', 'BORROWED', 0, 0, NULL, NULL),
  (911, 210, 1200, '2027-02-10', '2027-02-24', 'BORROWED', 0, 0, NULL, NULL),
  (912, 355, 1201, '2027-02-10', '2027-02-24', 'BORROWED', 0, 0, NULL, NULL),
  (913, 210, 1200, '2027-02-09', '2027-02-23', 'BORROWED', 0, 0, NULL, NULL),
  (914, 355, 1201, '2027-01-25', '2027-02-15', 'RETURNED', 1, 7, 'GOOD', '2027-02-14'),
  (915, 210, 1201, '2027-02-20', '2027-03-06', 'BORROWED', 0, 0, NULL, NULL);
