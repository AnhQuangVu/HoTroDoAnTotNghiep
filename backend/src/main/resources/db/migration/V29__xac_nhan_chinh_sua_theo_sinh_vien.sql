-- Bản chỉnh sửa sau bảo vệ xét theo từng sinh viên: bạn đã được xác nhận xong không phải làm lại khi bạn cùng nhóm bảo vệ buổi sau.
-- DANG_XET: nằm trong bản đang chờ xác nhận; XONG: Giáo vụ đã nhận lưu chiểu; NULL: chưa nộp.
ALTER TABLE diem_hoc_phan_sv ADD COLUMN xac_nhan_chinh_sua VARCHAR(10) CHECK (xac_nhan_chinh_sua IN ('DANG_XET','XONG'));
UPDATE diem_hoc_phan_sv d SET xac_nhan_chinh_sua = CASE WHEN x.giao_vu_nhan_luu_chieu THEN 'XONG' ELSE 'DANG_XET' END
FROM xac_nhan_chinh_sua_bm11 x WHERE x.ma_de_tai = d.ma_de_tai AND d.ket_qua_bao_ve = 'DAT';
UPDATE diem_hoc_phan_sv SET xac_nhan_chinh_sua = 'XONG' WHERE ket_qua_bao_ve = 'DAT' AND da_khoa_so_hoc_phan;
