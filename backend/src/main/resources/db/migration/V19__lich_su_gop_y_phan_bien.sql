-- Giữ lại từng lần góp ý của giảng viên phản biện: góp ý, câu trả lời và bản sửa của sinh viên.
ALTER TABLE lich_su_tai_lieu DROP CONSTRAINT lich_su_tai_lieu_loai_tai_lieu_check;
ALTER TABLE lich_su_tai_lieu ADD CONSTRAINT lich_su_tai_lieu_loai_tai_lieu_check
    CHECK (loai_tai_lieu IN ('DE_CUONG_BM03', 'BAO_CAO_BM11', 'SUA_PHAN_BIEN'));
ALTER TABLE lich_su_tai_lieu
    ADD COLUMN gop_y TEXT,
    ADD COLUMN tra_loi TEXT;
-- Bản sửa đang có của mỗi đề tài là lần 1.
INSERT INTO lich_su_tai_lieu (ma_de_tai, loai_tai_lieu, tep_url, phien_ban, gop_y, tra_loi)
SELECT ma_de_tai, 'SUA_PHAN_BIEN', pb_tep_sua_url, 1, pb_yeu_cau_sua, pb_phan_hoi FROM de_tai WHERE pb_tep_sua_url IS NOT NULL;
