-- A12 là điểm người hướng dẫn cho trên phiếu nhận xét hướng dẫn, không phải điểm đề cương.
-- Đề tài chưa có điểm tổng kết: lấy điểm người hướng dẫn đã ghi trên phiếu (trước đây lưu ở a22_gvhd) làm A12;
-- chưa có phiếu thì để trống, người hướng dẫn sẽ nhập khi lập phiếu. Đề tài đã có điểm tổng kết giữ nguyên.
UPDATE diem_hoc_phan_sv SET a12_10 = a22_gvhd WHERE diem_tong_ket IS NULL;
COMMENT ON COLUMN diem_hoc_phan_sv.a12_10 IS 'Điểm của người hướng dẫn trên phiếu nhận xét hướng dẫn (10%)';
COMMENT ON COLUMN diem_hoc_phan_sv.a22_gvhd IS 'Không còn dùng từ V26, giữ lại số liệu cũ';
