-- Đổi tên đề tài thì vector ngữ nghĩa cũ không còn đúng: xóa để được tính lại.
CREATE FUNCTION xoa_vector_de_tai() RETURNS trigger AS $$
BEGIN
    IF NEW.ten_de_tai IS DISTINCT FROM OLD.ten_de_tai THEN
        NEW.embedding := NULL;
    END IF;
    RETURN NEW;
END $$ LANGUAGE plpgsql;

CREATE TRIGGER trg_de_tai_doi_ten BEFORE UPDATE ON de_tai FOR EACH ROW EXECUTE FUNCTION xoa_vector_de_tai();
