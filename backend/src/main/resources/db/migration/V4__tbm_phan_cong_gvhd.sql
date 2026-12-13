-- Trưởng bộ môn phân công GVHD, Ban Chủ nhiệm Khoa duyệt: giữ người được phân công trong lúc chờ duyệt.
ALTER TABLE nhom_sv ADD COLUMN ma_gvhd_de_xuat VARCHAR(20) REFERENCES nguoi_dung(ma_nd);
