-- Nhóm nộp lại hồ sơ bảo vệ thì giữ các tệp của lần nộp trước để xem lại.
ALTER TABLE lich_su_tai_lieu DROP CONSTRAINT lich_su_tai_lieu_loai_tai_lieu_check;
ALTER TABLE lich_su_tai_lieu ADD CONSTRAINT lich_su_tai_lieu_loai_tai_lieu_check
    CHECK (loai_tai_lieu IN ('DE_CUONG_BM03', 'BAO_CAO_BM11', 'SUA_PHAN_BIEN',
                             'HSBV_PHIEU_TT', 'HSBV_BAO_CAO', 'HSBV_TOM_TAT', 'HSBV_SLIDE', 'HSBV_MA_NGUON'));
