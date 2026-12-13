-- FR-04.1: danh mục yêu cầu theo từng mốc do giảng viên hướng dẫn ghi.
CREATE TABLE yeu_cau_moc (
    ma_yeu_cau BIGSERIAL PRIMARY KEY,
    ma_de_tai BIGINT NOT NULL REFERENCES de_tai(ma_de_tai) ON DELETE CASCADE,
    moc VARCHAR(20) NOT NULL CHECK (moc IN ('DE_CUONG','TIEN_DO_1','TIEN_DO_2','BAO_CAO')),
    noi_dung TEXT NOT NULL,
    UNIQUE (ma_de_tai, moc)
);
