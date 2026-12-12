-- ============================================================================
-- DDL PostgreSQL 16+ Chuẩn 3NF (25 bảng cốt lõi + pgvector + Partial Unique Index)
-- Đã cập nhật đồng bộ theo báo cáo (chuẩn hóa 16 quy trình & mô hình dữ liệu):
--   1. dot_do_an: Bỏ loai_ky; bổ sung đầy đủ các mốc hạn thực hiện của đợt (FR-02.3)
--   2. don_bm01: Bỏ loai_don (chỉ còn đơn diện xét riêng)
--   3. Tách riêng bảng nhom_sv (nhóm tối đa 5 SV lập ở QT-02 trước khi đăng ký đề tài)
--      và bảng nguyen_vong_gvhd (đăng ký nguyện vọng GVHD ở QT-02)
--   4. thanh_vien_nhom gắn vào nhom_sv (ma_nhom, ma_sv); de_tai gắn 1-1 với nhom_sv
--   5. Sửa ten_de_tai (1 cột), ten_cu/ten_moi (yeu_cau_doi_de_tai), bm02_url (BM-09)
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- 1. Bộ môn
CREATE TABLE bo_mon (
    ma_bo_mon VARCHAR(20) PRIMARY KEY,
    ten_bo_mon VARCHAR(120) NOT NULL,
    dinh_muc_de_xuat INT NOT NULL DEFAULT 3,
    dinh_muc_duyet INT NOT NULL DEFAULT 3,
    ma_truong_bm VARCHAR(20)
);

-- 2. Người dùng
CREATE TABLE nguoi_dung (
    ma_nd VARCHAR(20) PRIMARY KEY,
    ho_ten VARCHAR(100) NOT NULL,
    email VARCHAR(120) UNIQUE NOT NULL,
    mat_khau_hash VARCHAR(255) NOT NULL,
    ma_bo_mon VARCHAR(20) REFERENCES bo_mon(ma_bo_mon),
    hoc_vi VARCHAR(30),
    he_dao_tao VARCHAR(20) CHECK (he_dao_tao IN ('KY_SU_DATN','CU_NHAN_KLTN') OR he_dao_tao IS NULL),
    lop_hanh_chinh VARCHAR(30),
    so_tc_tich_luy INT CHECK (so_tc_tich_luy >= 0),
    consent_nd13 BOOLEAN NOT NULL DEFAULT FALSE, -- phục vụ giai đoạn sau (xác nhận đồng ý NĐ 13/2023)
    ngay_xac_nhan_nd13 TIMESTAMP,
    phai_doi_mat_khau BOOLEAN NOT NULL DEFAULT FALSE,
    hoc_phi_ok BOOLEAN NOT NULL DEFAULT TRUE,
    ky_luat_ok BOOLEAN NOT NULL DEFAULT TRUE,
    suc_khoe_ok BOOLEAN NOT NULL DEFAULT TRUE,
    trang_thai_khoa BOOLEAN NOT NULL DEFAULT FALSE
);

-- 3. Vai trò hệ thống
CREATE TABLE vai_tro (
    ma_vai_tro VARCHAR(20) PRIMARY KEY CHECK (ma_vai_tro IN ('ADMIN','BCN','GVU','TBM','GV','SV')),
    ten_vai_tro VARCHAR(80) NOT NULL
);

-- 4. Gán nhiều vai trò cho người dùng (N:M)
CREATE TABLE nguoi_dung_vai_tro (
    ma_nd VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    ma_vai_tro VARCHAR(20) NOT NULL REFERENCES vai_tro(ma_vai_tro),
    ngay_cap TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    nguoi_cap VARCHAR(20) REFERENCES nguoi_dung(ma_nd),
    PRIMARY KEY (ma_nd, ma_vai_tro)
);

-- 5. Phiên đăng nhập (Refresh Token Hash)
CREATE TABLE phien_dang_nhap (
    ma_phien BIGSERIAL PRIMARY KEY,
    ma_nd VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    refresh_token_hash VARCHAR(255) NOT NULL,
    dia_chi_ip VARCHAR(45),
    thiet_bi VARCHAR(255),
    ngay_tao TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    het_han TIMESTAMP NOT NULL,
    da_thu_hoi BOOLEAN NOT NULL DEFAULT FALSE
);

-- 6. Nhật ký kiểm toán bất biến
CREATE TABLE nhat_ky_he_thong (
    ma_log BIGSERIAL PRIMARY KEY,
    ma_nd VARCHAR(20) REFERENCES nguoi_dung(ma_nd),
    hanh_dong VARCHAR(80) NOT NULL,
    bang_tac_dong VARCHAR(60) NOT NULL,
    ma_ban_ghi VARCHAR(60),
    du_lieu_cu_json JSONB,
    du_lieu_moi_json JSONB,
    dia_chi_ip VARCHAR(45),
    thoi_gian TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 7. Đợt đồ án / khóa luận & đầy đủ các mốc hạn (FR-02.3)
CREATE TABLE dot_do_an (
    ma_dot VARCHAR(20) PRIMARY KEY,
    nam_hoc VARCHAR(9) NOT NULL CHECK (nam_hoc ~ '^[0-9]{4}-[0-9]{4}$'),
    ngay_bat_dau DATE NOT NULL,
    ngay_ket_thuc DATE NOT NULL,
    han_nop_don_bm01 DATE,
    han_dang_ky_nhom DATE,
    han_nop_de_cuong DATE,
    han_doi_de_tai DATE,
    han_nop_bc1 DATE,
    han_nop_bc2 DATE,
    han_nop_ho_so_bv DATE,
    han_bao_ve DATE,
    han_chinh_sua_bm11 DATE,
    cau_hinh_trong_so_json JSONB NOT NULL,
    CHECK (ngay_ket_thuc >= ngay_bat_dau)
);

-- 8. Đơn xin làm ĐA/KLTN diện xét riêng (BM-01)
CREATE TABLE don_bm01 (
    ma_bm01 BIGSERIAL PRIMARY KEY,
    ma_dot VARCHAR(20) NOT NULL REFERENCES dot_do_an(ma_dot),
    ma_sv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    ma_gvhd_du_kien VARCHAR(20) REFERENCES nguoi_dung(ma_nd),
    ly_do TEXT,
    trang_thai VARCHAR(20) NOT NULL DEFAULT 'CHO_DUYET',
    UNIQUE (ma_dot, ma_sv)
);

-- 9. Nhóm sinh viên (lập ở QT-02 trước khi phân công GVHD & trước khi có đề tài)
CREATE TABLE nhom_sv (
    ma_nhom BIGSERIAL PRIMARY KEY,
    ma_dot VARCHAR(20) NOT NULL REFERENCES dot_do_an(ma_dot),
    ma_bo_mon VARCHAR(20) REFERENCES bo_mon(ma_bo_mon),
    ten_nhom VARCHAR(80),
    ma_gvhd VARCHAR(20) REFERENCES nguoi_dung(ma_nd), -- gán sau khi BCN duyệt phân công GVHD (QT-02)
    trang_thai_nhom VARCHAR(30) NOT NULL DEFAULT 'MOI_LAP'
        CHECK (trang_thai_nhom IN ('MOI_LAP','CHO_PHAN_CONG','DA_PHAN_GVHD')),
    ngay_tao TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (ma_nhom, ma_dot)
);

-- 10. Thành viên nhóm (tối đa 5 sinh viên/nhóm, kiểm tra ở tầng ứng dụng)
CREATE TABLE thanh_vien_nhom (
    ma_nhom BIGINT NOT NULL,
    ma_dot VARCHAR(20) NOT NULL REFERENCES dot_do_an(ma_dot),
    ma_sv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    la_truong_nhom BOOLEAN NOT NULL DEFAULT FALSE,
    trang_thai_sv VARCHAR(30) NOT NULL DEFAULT 'DANG_THUC_HIEN',
    ngay_tham_gia TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (ma_nhom, ma_sv),
    FOREIGN KEY (ma_nhom, ma_dot) REFERENCES nhom_sv(ma_nhom, ma_dot) ON DELETE CASCADE,
    UNIQUE (ma_dot, ma_sv) -- một sinh viên chỉ thuộc một nhóm trong mỗi đợt
);

-- 11. Nguyện vọng giảng viên hướng dẫn của nhóm (QT-02)
CREATE TABLE nguyen_vong_gvhd (
    ma_nv BIGSERIAL PRIMARY KEY,
    ma_nhom BIGINT NOT NULL REFERENCES nhom_sv(ma_nhom) ON DELETE CASCADE,
    ma_gv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    thu_tu_uu_tien INT NOT NULL DEFAULT 1 CHECK (thu_tu_uu_tien >= 1),
    trang_thai VARCHAR(25) NOT NULL DEFAULT 'CHO_XET'
        CHECK (trang_thai IN ('CHO_XET','GV_CHON','DUOC_CHON','TU_CHOI')),
    ghi_chu TEXT,
    ngay_dang_ky TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (ma_nhom, ma_gv),
    UNIQUE (ma_nhom, thu_tu_uu_tien)
);

-- 12. Đề tài ĐA/KLTN (1 nhóm thực hiện 1 đề tài sau khi đã biết GVHD ở QT-03)
CREATE TABLE de_tai (
    ma_de_tai BIGSERIAL PRIMARY KEY,
    ma_nhom BIGINT UNIQUE NOT NULL REFERENCES nhom_sv(ma_nhom),
    loai_hoc_phan VARCHAR(10) NOT NULL CHECK (loai_hoc_phan IN ('DATN','KLTN')),
    ten_de_tai TEXT NOT NULL,
    de_cuong_bm03_url TEXT,
    ma_gvpb VARCHAR(20) REFERENCES nguoi_dung(ma_nd),
    ma_gvpb_de_xuat VARCHAR(20) REFERENCES nguoi_dung(ma_nd),
    de_cuong_duyet BOOLEAN NOT NULL DEFAULT FALSE,
    ky_nhan_bc1 BOOLEAN NOT NULL DEFAULT FALSE,
    ky_nhan_bc2 BOOLEAN NOT NULL DEFAULT FALSE,
    dk_bao_ve_qt10 SMALLINT NOT NULL DEFAULT 0 CHECK (dk_bao_ve_qt10 IN (0,1,2)),
    ty_le_trung_ai NUMERIC(5,2) NOT NULL DEFAULT 0,
    embedding VECTOR(1536),
    trang_thai_de_tai VARCHAR(30) NOT NULL DEFAULT 'MOI_DANG_KY'
    -- Đợt, bộ môn và GVHD lấy qua nhom_sv (ma_nhom) để không lưu trùng.
    -- Ràng buộc GVHD khác GVPB (nhom_sv.ma_gvhd <> de_tai.ma_gvpb) kiểm tra bằng trigger.
);

-- 13. Lịch sử phiên bản tài liệu (BM-03 & BM-11)
CREATE TABLE lich_su_tai_lieu (
    ma_ls BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    loai_tai_lieu VARCHAR(20) NOT NULL CHECK (loai_tai_lieu IN ('DE_CUONG_BM03','BAO_CAO_BM11')),
    tep_url TEXT NOT NULL,
    phien_ban INT NOT NULL,
    ngay_tao TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (ma_de_tai, loai_tai_lieu, phien_ban)
);

-- 14. Nộp sản phẩm theo đợt & Sổ tiến độ tuần (BM-04)
CREATE TABLE nop_san_pham_dot (
    ma_nop BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    moc_tien_do VARCHAR(20) NOT NULL CHECK (moc_tien_do IN ('TUAN_BM04','BC1','BC2','BAO_VE')),
    tuan_thu INT,
    tep_bao_cao_url TEXT,
    tep_source_url TEXT,
    nhan_xet_gvhd TEXT,
    gvhd_xac_nhan_gate BOOLEAN DEFAULT FALSE,
    ngay_nop TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 15. Yêu cầu đổi tên đề tài (duyệt tuần tự 3 bước: GVHD -> Trưởng bộ môn -> Khoa)
CREATE TABLE yeu_cau_doi_de_tai (
    ma_yc BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    ten_cu TEXT NOT NULL,
    ten_moi TEXT NOT NULL,
    ly_do TEXT NOT NULL,
    duyet_gvhd BOOLEAN DEFAULT FALSE,
    
    duyet_khoa BOOLEAN DEFAULT FALSE,
    trang_thai VARCHAR(20) NOT NULL DEFAULT 'CHO_GVHD'
);

-- 16. Bộ hồ sơ đăng ký bảo vệ (BM-09)
CREATE TABLE ho_so_bao_ve_bm09 (
    ma_hs BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai), UNIQUE (ma_de_tai),
    bm02_url TEXT,
    bao_cao_url TEXT,
    tom_tat_url TEXT,
    slide_url TEXT,
    source_code_url TEXT,
    du_dieu_kien_ho_so BOOLEAN NOT NULL DEFAULT FALSE
);

-- 17. Phiếu nhận xét hướng dẫn (BM-07) & phản biện (BM-08)
CREATE TABLE nhan_xet_bm07_bm08 (
    ma_nx BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    ma_gv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    loai_phieu VARCHAR(15) NOT NULL CHECK (loai_phieu IN ('BM07_GVHD','BM08_GVPB')),
    noi_dung_nhan_xet TEXT NOT NULL,
    cau_hoi_phan_bien JSONB, -- Tối thiểu 02 câu hỏi đối với BM08_GVPB
    ket_luan_cho_bao_ve BOOLEAN NOT NULL,
    UNIQUE (ma_de_tai, loai_phieu),
    UNIQUE (ma_nx, loai_phieu)
);

-- 18. Điểm phản biện cá nhân từng sinh viên (BM-08)
CREATE TABLE diem_phan_bien_sv (
    ma_nx BIGINT NOT NULL,
    loai_phieu VARCHAR(15) NOT NULL DEFAULT 'BM08_GVPB' CHECK (loai_phieu = 'BM08_GVPB'),
    ma_sv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    diem_phan_bien NUMERIC(4,2) NOT NULL CHECK (diem_phan_bien BETWEEN 0 AND 10),
    PRIMARY KEY (ma_nx, ma_sv),
    FOREIGN KEY (ma_nx, loai_phieu) REFERENCES nhan_xet_bm07_bm08(ma_nx, loai_phieu) ON DELETE CASCADE
);

-- 19. Hội đồng đánh giá (BC1, BC2, Bảo vệ)
CREATE TABLE hoi_dong (
    ma_hd BIGSERIAL PRIMARY KEY,
    ma_dot VARCHAR(20) NOT NULL REFERENCES dot_do_an(ma_dot),
    ma_bo_mon VARCHAR(20) NOT NULL REFERENCES bo_mon(ma_bo_mon),
    ten_hd VARCHAR(120),
    loai_hd VARCHAR(15) NOT NULL CHECK (loai_hd IN ('BC1','BC2','BAO_VE')),
    ca_hop TIMESTAMP NOT NULL,
    phong_hoc VARCHAR(50),
    trang_thai VARCHAR(30) NOT NULL DEFAULT 'DANG_LAP'
);

-- 20. Thành viên hội đồng (số thành viên lẻ >= 3 kiểm tra ở tầng ứng dụng)
CREATE TABLE thanh_vien_hoi_dong (
    ma_hd BIGINT NOT NULL REFERENCES hoi_dong(ma_hd) ON DELETE CASCADE,
    ma_gv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    vai_tro_hd VARCHAR(15) NOT NULL CHECK (vai_tro_hd IN ('CHU_TICH','UY_VIEN','THU_KY')),
    PRIMARY KEY (ma_hd, ma_gv)
);
CREATE UNIQUE INDEX idx_uq_hd_chutich ON thanh_vien_hoi_dong(ma_hd) WHERE vai_tro_hd = 'CHU_TICH';
CREATE UNIQUE INDEX idx_uq_hd_thuky   ON thanh_vien_hoi_dong(ma_hd) WHERE vai_tro_hd = 'THU_KY';

-- 21. Phân bổ đề tài vào hội đồng
CREATE TABLE phan_bo_de_tai_hoi_dong (
    ma_hd BIGINT NOT NULL REFERENCES hoi_dong(ma_hd),
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    thu_tu_bao_cao INT NOT NULL,
    ket_luan_hd VARCHAR(30),
    PRIMARY KEY (ma_hd, ma_de_tai)
);

-- 22. Phiếu chấm cá nhân của từng thành viên hội đồng theo sinh viên
CREATE TABLE phieu_cham_hoi_dong (
    ma_phieu BIGSERIAL PRIMARY KEY,
    ma_hd BIGINT NOT NULL,
    ma_gv VARCHAR(20) NOT NULL,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    ma_sv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    diem_ca_nhan NUMERIC(4,2) NOT NULL CHECK (diem_ca_nhan BETWEEN 0 AND 10),
    nhan_xet_rieng TEXT,
    FOREIGN KEY (ma_hd, ma_gv) REFERENCES thanh_vien_hoi_dong(ma_hd, ma_gv),
    FOREIGN KEY (ma_hd, ma_de_tai) REFERENCES phan_bo_de_tai_hoi_dong(ma_hd, ma_de_tai),
    UNIQUE (ma_hd, ma_gv, ma_de_tai, ma_sv)
);

-- 23. Biên bản họp hội đồng (BM-05, BM-06, BM-10)
CREATE TABLE bien_ban_hoi_dong (
    ma_bb BIGSERIAL PRIMARY KEY,
    ma_hd BIGINT NOT NULL,
    ma_de_tai BIGINT NOT NULL,
    noi_dung_hoi_dap TEXT,
    yeu_cau_chinh_sua TEXT,
    ky_thu_ky BOOLEAN NOT NULL DEFAULT FALSE,
    ky_chu_tich BOOLEAN NOT NULL DEFAULT FALSE,
    giao_vu_doi_chieu_ban_cung BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (ma_hd, ma_de_tai) REFERENCES phan_bo_de_tai_hoi_dong(ma_hd, ma_de_tai),
    UNIQUE (ma_hd, ma_de_tai)
);

-- 24. Giấy xác nhận chỉnh sửa sau bảo vệ (BM-11)
CREATE TABLE xac_nhan_chinh_sua_bm11 (
    ma_bm11 BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai), UNIQUE (ma_de_tai),
    noi_dung_da_sua TEXT NOT NULL,
    tep_bao_cao_luu_chieu_url TEXT,
    xac_nhan_gvhd BOOLEAN NOT NULL DEFAULT FALSE,
    xac_nhan_thu_ky_hd BOOLEAN NOT NULL DEFAULT FALSE,
    giao_vu_nhan_luu_chieu BOOLEAN NOT NULL DEFAULT FALSE
);

-- 25. Bảng điểm tổng hợp học phần từng sinh viên (A11..A22 & khóa sổ)
CREATE TABLE diem_hoc_phan_sv (
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai),
    ma_sv VARCHAR(20) NOT NULL REFERENCES nguoi_dung(ma_nd),
    a11_5 NUMERIC(4,2) CHECK (a11_5 BETWEEN 0 AND 10),
    a12_10 NUMERIC(4,2) CHECK (a12_10 BETWEEN 0 AND 10),
    a13_15 NUMERIC(4,2) CHECK (a13_15 BETWEEN 0 AND 10),
    a14_15 NUMERIC(4,2) CHECK (a14_15 BETWEEN 0 AND 10),
    a22_gvhd NUMERIC(4,2) CHECK (a22_gvhd BETWEEN 0 AND 10), -- điểm A22 GVHD ghi trên BM-07
    diem_tbc_hd NUMERIC(4,2) CHECK (diem_tbc_hd BETWEEN 0 AND 10), -- TBC điểm cá nhân các thành viên HĐ (BM-10)
    a22_55 NUMERIC(4,2) CHECK (a22_55 BETWEEN 0 AND 10), -- = (diem_phan_bien + diem_tbc_hd) / 2,
    vang_bao_ve BOOLEAN NOT NULL DEFAULT FALSE,
    diem_tong_ket NUMERIC(4,2),
    da_khoa_so_hoc_phan BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (ma_de_tai, ma_sv));


-- Khóa ngoại Trưởng bộ môn
ALTER TABLE bo_mon ADD CONSTRAINT fk_truong_bm
    FOREIGN KEY (ma_truong_bm) REFERENCES nguoi_dung(ma_nd);
