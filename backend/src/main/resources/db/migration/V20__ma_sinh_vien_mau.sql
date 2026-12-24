-- Đổi mã 6 sinh viên mẫu sang dạng mã của trường (2XA1001DXXXX), ví dụ 22A1001D0101.
-- Chỉ đổi khi chưa ai dùng các tài khoản này: đã đăng nhập, vào nhóm hoặc có nhật ký thì giữ mã cũ, vì nhật ký không sửa được.
DO $$
DECLARE
    cu TEXT[] := ARRAY['2021600101','2021600102','2021600205','2021600310','2021600418','2021600509'];
BEGIN
    IF EXISTS (SELECT 1 FROM phien_dang_nhap WHERE ma_nd = ANY(cu))
        OR EXISTS (SELECT 1 FROM nhat_ky_he_thong WHERE ma_nd = ANY(cu) OR ma_ban_ghi = ANY(cu))
        OR EXISTS (SELECT 1 FROM thanh_vien_nhom WHERE ma_sv = ANY(cu))
        OR EXISTS (SELECT 1 FROM don_bm01 WHERE ma_sv = ANY(cu)) THEN
        RETURN;
    END IF;
    DELETE FROM nguoi_dung_vai_tro WHERE ma_nd = ANY(cu);
    UPDATE nguoi_dung SET ma_nd = '22A1001D' || right(ma_nd, 4) WHERE ma_nd = ANY(cu);
    INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro, nguoi_cap)
    SELECT ma_nd, 'SV', 'ADMIN01' FROM nguoi_dung WHERE ma_nd IN (SELECT '22A1001D' || right(x, 4) FROM unnest(cu) x);
END $$;
