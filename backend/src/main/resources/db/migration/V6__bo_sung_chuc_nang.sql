-- Bổ sung dữ liệu cho các chức năng còn thiếu so với báo cáo. Chỉ thêm cột, không thêm bảng.

-- FR-02.1: đăng ký làm đồ án/khóa luận, rà soát điều kiện, BCN Khoa duyệt danh sách.
ALTER TABLE nguoi_dung
    ADD COLUMN dk_ma_dot VARCHAR(20) REFERENCES dot_do_an(ma_dot),
    ADD COLUMN dk_loai_hoc_phan VARCHAR(10) CHECK (dk_loai_hoc_phan IN ('DATN','KLTN')),
    ADD COLUMN dk_trang_thai VARCHAR(20) CHECK (dk_trang_thai IN ('CHO_RA_SOAT','DU_DK','KHONG_DU_DK','DA_DUYET')),
    ADD COLUMN dk_ghi_chu TEXT;

-- FR-04.4: sổ theo dõi đề tài. QT-12: vòng góp ý, chỉnh sửa trước khi GVPB ghi đề nghị.
ALTER TABLE de_tai
    ADD COLUMN so_ngay_cap DATE,
    ADD COLUMN giay_moi_ngay DATE,
    ADD COLUMN tien_do_bo_sung TEXT,
    ADD COLUMN ket_qua_bo_mon TEXT,
    ADD COLUMN pb_yeu_cau_sua TEXT,
    ADD COLUMN pb_phan_hoi TEXT,
    ADD COLUMN pb_tep_sua_url TEXT;

-- FR-08.2: BCN Khoa ký bảng điểm trước khi khóa sổ. QT-14: kết quả bảo vệ từng sinh viên.
ALTER TABLE diem_hoc_phan_sv
    ADD COLUMN bcn_ky_duyet BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN ket_qua_bao_ve VARCHAR(10) CHECK (ket_qua_bao_ve IN ('DAT','KHONG_DAT'));

-- Sinh viên mẫu coi như đã qua rà soát của đợt hiện tại.
UPDATE nguoi_dung SET dk_ma_dot = 'DOT-2026-1', dk_loai_hoc_phan = 'DATN', dk_trang_thai = 'DA_DUYET'
 WHERE ma_nd IN (SELECT ma_nd FROM nguoi_dung_vai_tro WHERE ma_vai_tro = 'SV')
   AND EXISTS (SELECT 1 FROM dot_do_an WHERE ma_dot = 'DOT-2026-1');
