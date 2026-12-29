-- Giáo vụ ghi nhận sinh viên thôi làm đồ án giữa chừng.
ALTER TABLE nguoi_dung DROP CONSTRAINT IF EXISTS nguoi_dung_dk_trang_thai_check;
ALTER TABLE nguoi_dung ADD CONSTRAINT nguoi_dung_dk_trang_thai_check
    CHECK (dk_trang_thai IN ('CHO_RA_SOAT','DU_DK','KHONG_DU_DK','DA_DUYET','THOI_LAM'));
-- Buổi họp bị hoãn khi sinh viên đang có đơn chờ duyệt: khép đơn lại mà không tính là một lần hoãn của sinh viên.
ALTER TABLE don_hoan_bao_ve DROP CONSTRAINT IF EXISTS don_hoan_bao_ve_trang_thai_check;
ALTER TABLE don_hoan_bao_ve ADD CONSTRAINT don_hoan_bao_ve_trang_thai_check
    CHECK (trang_thai IN ('CHO_DUYET','DA_DUYET','TU_CHOI','HOI_DONG_HOAN'));
