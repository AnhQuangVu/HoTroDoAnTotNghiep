-- Dữ liệu mẫu để đăng nhập thử. Mật khẩu mọi tài khoản mẫu: 123456

INSERT INTO vai_tro (ma_vai_tro, ten_vai_tro) VALUES
('ADMIN', 'Quản trị hệ thống'),
('BCN',   'Ban Chủ nhiệm Khoa'),
('GVU',   'Giáo vụ Khoa'),
('TBM',   'Trưởng bộ môn'),
('GV',    'Giảng viên'),
('SV',    'Sinh viên');

INSERT INTO bo_mon (ma_bo_mon, ten_bo_mon, ma_truong_bm, dinh_muc_de_xuat, dinh_muc_duyet) VALUES
('CNPM', 'Công nghệ Phần mềm', NULL, 3, 3),
('HTTT', 'Hệ thống Thông tin', NULL, 3, 3),
('MMT',  'Mạng & An toàn thông tin', NULL, 2, 2);

INSERT INTO nguoi_dung (ma_nd, ho_ten, email, mat_khau_hash, ma_bo_mon, hoc_vi, he_dao_tao, lop_hanh_chinh, so_tc_tich_luy, hoc_phi_ok, ky_luat_ok, suc_khoe_ok, consent_nd13, trang_thai_khoa) VALUES
('ADMIN01', 'Nguyễn Quản Trị', 'admin@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', NULL, 'Kỹ sư', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GVU01', 'Nguyễn Thị Lan', 'giaovu@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', NULL, 'Cử nhân', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('BCN01', 'PGS.TS. Lê Văn Hùng', 'bcn.khoa@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', 'PGS.TS.', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GV_TBM', 'TS. Phạm Minh Tuấn (TBM)', 'tbm.cnpm@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('TBM_HTTT', 'TS. Nguyễn Thu Hà (TBM)', 'tbm.httt@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'HTTT', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('TBM_MMT', 'TS. Phan Hải Nam (TBM)', 'tbm.mmt@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'MMT', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GV_DUNG', 'ThS. Trần Tiến Dũng', 'dung.tt@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', 'Thạc sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GV_TUAN', 'TS. Phạm Minh Tuấn', 'tuan.pm@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GV_HA', 'TS. Nguyễn Thu Hà', 'ha.nt@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'HTTT', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('GV_NAM', 'TS. Phan Hải Nam', 'nam.ph@fit.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'MMT', 'Tiến sĩ', NULL, NULL, NULL, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600101', 'Nguyễn Minh Khôi', 'khoi.nm@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', NULL, 'KY_SU_DATN', 'KTPM01-K65', 148, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600102', 'Trần Thảo Vy', 'vy.tt@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', NULL, 'KY_SU_DATN', 'KTPM01-K65', 146, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600205', 'Lê Hoàng Phúc', 'phuc.lh@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'HTTT', NULL, 'CU_NHAN_KLTN', 'HTTT02-K65', 124, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600310', 'Phạm Gia Bảo', 'bao.pg@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', NULL, 'KY_SU_DATN', 'KTPM02-K65', 145, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600418', 'Vũ Ngọc Ánh', 'anh.vn@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'MMT', NULL, 'KY_SU_DATN', 'MMT01-K65', 136, TRUE, TRUE, TRUE, TRUE, FALSE),
('2021600509', 'Đỗ Tuấn Kiệt', 'kiet.dt@sv.edu.vn', '$2y$10$HqW7vwnUq7DnZdXQ600QE.Ewh41RqG2DLWGK65laT7J52DfmNhqxW', 'CNPM', NULL, 'CU_NHAN_KLTN', 'KTPM03-K65', 125, TRUE, TRUE, TRUE, TRUE, FALSE);

INSERT INTO nguoi_dung_vai_tro (ma_nd, ma_vai_tro, nguoi_cap) VALUES
('ADMIN01',    'ADMIN', 'ADMIN01'),
('GVU01',      'GVU',   'ADMIN01'),
('BCN01',      'BCN',   'ADMIN01'),
('GV_TBM',     'TBM',   'ADMIN01'),
('TBM_HTTT',   'TBM',   'ADMIN01'),
('TBM_MMT',    'TBM',   'ADMIN01'),
('GV_DUNG',    'GV',    'ADMIN01'),
('GV_TUAN',    'GV',    'ADMIN01'),
('GV_HA',      'GV',    'ADMIN01'),
('GV_NAM',     'GV',    'ADMIN01'),
('2021600101', 'SV',    'ADMIN01'),
('2021600102', 'SV',    'ADMIN01'),
('2021600205', 'SV',    'ADMIN01'),
('2021600310', 'SV',    'ADMIN01'),
('2021600418', 'SV',    'ADMIN01'),
('2021600509', 'SV',    'ADMIN01');

UPDATE bo_mon SET ma_truong_bm = 'GV_TBM' WHERE ma_bo_mon = 'CNPM';

UPDATE bo_mon SET ma_truong_bm = 'TBM_HTTT' WHERE ma_bo_mon = 'HTTT';

UPDATE bo_mon SET ma_truong_bm = 'TBM_MMT' WHERE ma_bo_mon = 'MMT';
