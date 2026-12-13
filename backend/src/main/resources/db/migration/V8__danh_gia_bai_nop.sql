-- Đánh giá từng bài nộp tiến độ (FR-04.1).
ALTER TABLE nop_san_pham_dot ADD COLUMN danh_gia VARCHAR(10) CHECK (danh_gia IN ('DAT','SUA_LAI','KHONG_DAT'));
