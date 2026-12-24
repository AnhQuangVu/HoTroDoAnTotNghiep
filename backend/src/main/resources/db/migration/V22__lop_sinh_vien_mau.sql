-- Lớp của 6 sinh viên mẫu theo cách ghi của Khoa: kỹ sư có đuôi KS, cử nhân không có; loại học phần khớp với hệ.
-- Chỉ sửa sinh viên mẫu còn giữ lớp cũ và chưa vào nhóm nào.
UPDATE nguoi_dung u
SET lop_hanh_chinh = m.lop_moi,
    so_tc_tich_luy = m.so_tc,
    dk_loai_hoc_phan = CASE WHEN u.dk_loai_hoc_phan IS NULL THEN NULL ELSE m.loai END
FROM (VALUES
    ('khoi.nm@sv.edu.vn', 'KTPM01-K65', '2210A01KS', 148, 'DATN'),
    ('vy.tt@sv.edu.vn', 'KTPM01-K65', '2210A01KS', 146, 'DATN'),
    ('phuc.lh@sv.edu.vn', 'HTTT02-K65', '2210A04', 124, 'KLTN'),
    ('bao.pg@sv.edu.vn', 'KTPM02-K65', '2210A02KS', 145, 'DATN'),
    ('anh.vn@sv.edu.vn', 'MMT01-K65', '2210A03KS', 146, 'DATN'),
    ('kiet.dt@sv.edu.vn', 'KTPM03-K65', '2210A05', 125, 'KLTN')
) AS m(email, lop_cu, lop_moi, so_tc, loai)
WHERE u.email = m.email AND u.lop_hanh_chinh = m.lop_cu
  AND NOT EXISTS (SELECT 1 FROM thanh_vien_nhom t WHERE t.ma_sv = u.ma_nd);
