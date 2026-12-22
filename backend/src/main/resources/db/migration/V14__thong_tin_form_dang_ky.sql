-- Thông tin sinh viên khai trên form đăng ký (form nằm ngoài hệ thống, Giáo vụ Khoa nhập từ tệp Excel).
ALTER TABLE nguoi_dung
    ADD COLUMN ngay_sinh DATE,
    ADD COLUMN so_dien_thoai VARCHAR(15),
    ADD COLUMN chuyen_nganh VARCHAR(60),
    ADD COLUMN dk_mon_chua_hoc TEXT,
    ADD COLUMN dk_mon_dang_ky TEXT,
    ADD COLUMN dk_so_truong TEXT,
    ADD COLUMN dk_ma_nhom VARCHAR(20),
    ADD COLUMN dk_gvhd_nguyen_vong VARCHAR(100),
    ADD COLUMN dk_ten_de_tai TEXT;

-- Form của Khoa quy định nhóm 3–5 sinh viên. Đợt đã đặt giới hạn riêng thì giữ nguyên.
UPDATE dot_do_an SET cau_hinh_trong_so_json = '{"min_group_members":3,"max_group_members":5}'::jsonb || cau_hinh_trong_so_json;
