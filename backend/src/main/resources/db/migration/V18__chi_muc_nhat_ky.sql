-- Thông báo và lý do trả lại đều tra nhật ký theo bản ghi; thiếu chỉ mục thì càng nhiều nhật ký càng chậm.
CREATE INDEX idx_nhat_ky_ban_ghi ON nhat_ky_he_thong (ma_ban_ghi, hanh_dong, ma_log DESC);
-- ma_ban_ghi có thể là "hội đồng-đề tài": thông báo so theo phần số cuối.
CREATE INDEX idx_nhat_ky_so_cuoi ON nhat_ky_he_thong (substring(ma_ban_ghi from '[0-9]+$'));
