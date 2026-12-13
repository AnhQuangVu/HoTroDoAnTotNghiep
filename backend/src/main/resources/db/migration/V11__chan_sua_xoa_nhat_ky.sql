-- NFR-05: nhật ký kiểm toán chỉ được thêm, không sửa, không xóa.
CREATE FUNCTION chan_sua_nhat_ky() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Nhật ký kiểm toán không được sửa hoặc xóa';
END $$ LANGUAGE plpgsql;

CREATE TRIGGER trg_nhat_ky_bat_bien BEFORE UPDATE OR DELETE ON nhat_ky_he_thong
    FOR EACH ROW EXECUTE FUNCTION chan_sua_nhat_ky();
CREATE TRIGGER trg_nhat_ky_khong_truncate BEFORE TRUNCATE ON nhat_ky_he_thong
    FOR EACH STATEMENT EXECUTE FUNCTION chan_sua_nhat_ky();
