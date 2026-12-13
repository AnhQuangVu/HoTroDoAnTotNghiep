-- FR-02.1: môn bắt buộc (NULL là chưa có dữ liệu). FR-03.2: mục tiêu, phạm vi, công nghệ của đề tài.
ALTER TABLE nguoi_dung ADD COLUMN mon_bat_buoc_ok BOOLEAN;
ALTER TABLE de_tai ADD COLUMN muc_tieu TEXT, ADD COLUMN pham_vi TEXT, ADD COLUMN cong_nghe TEXT;
