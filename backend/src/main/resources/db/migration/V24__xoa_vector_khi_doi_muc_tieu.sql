-- Vector so nghĩa tính từ tên và mục tiêu, nên đổi mục tiêu cũng phải xóa để tính lại.
CREATE OR REPLACE FUNCTION xoa_vector_de_tai() RETURNS trigger AS $$
BEGIN
    IF NEW.ten_de_tai IS DISTINCT FROM OLD.ten_de_tai OR NEW.muc_tieu IS DISTINCT FROM OLD.muc_tieu THEN
        NEW.embedding := NULL;
    END IF;
    RETURN NEW;
END $$ LANGUAGE plpgsql;
