-- Khoa không có bộ môn Hệ thống thông tin: dữ liệu mẫu đổi sang bộ môn Công nghệ đa phương tiện, tài khoản TBM_HTTT thành TBM_DPT.
-- Chỉ đổi khi bộ môn HTTT vẫn đúng là bản mẫu ban đầu.
DO $$
DECLARE
    r record;
    truong text;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM bo_mon WHERE ma_bo_mon = 'HTTT' AND ten_bo_mon = 'Hệ thống Thông tin')
        OR EXISTS (SELECT 1 FROM bo_mon WHERE ma_bo_mon = 'DPT') THEN
        RETURN;
    END IF;

    SELECT ma_truong_bm INTO truong FROM bo_mon WHERE ma_bo_mon = 'HTTT';
    INSERT INTO bo_mon SELECT (jsonb_populate_record(b, '{"ma_bo_mon": "DPT", "ten_bo_mon": "Công nghệ Đa phương tiện", "ma_truong_bm": null}')).*
    FROM bo_mon b WHERE b.ma_bo_mon = 'HTTT';
    FOR r IN SELECT c.conrelid::regclass AS bang, a.attname AS cot
             FROM pg_constraint c JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
             WHERE c.contype = 'f' AND c.confrelid = 'bo_mon'::regclass LOOP
        EXECUTE format('UPDATE %s SET %I = ''DPT'' WHERE %I = ''HTTT''', r.bang, r.cot, r.cot);
    END LOOP;
    DELETE FROM bo_mon WHERE ma_bo_mon = 'HTTT';
    UPDATE bo_mon SET ma_truong_bm = truong WHERE ma_bo_mon = 'DPT'; -- mỗi người chỉ đứng một bộ môn nên gán sau khi xóa

    -- Nhật ký không sửa được, nên tài khoản đã có nhật ký thì giữ nguyên mã.
    IF EXISTS (SELECT 1 FROM nguoi_dung WHERE ma_nd = 'TBM_HTTT' AND email = 'tbm.httt@fit.edu.vn')
        AND NOT EXISTS (SELECT 1 FROM nguoi_dung WHERE ma_nd = 'TBM_DPT' OR email = 'tbm.dpt@fit.edu.vn')
        AND NOT EXISTS (SELECT 1 FROM nhat_ky_he_thong WHERE ma_nd = 'TBM_HTTT') THEN
        INSERT INTO nguoi_dung SELECT (jsonb_populate_record(u, '{"ma_nd": "TBM_DPT", "email": "tbm.dpt@fit.edu.vn"}')).*
        FROM nguoi_dung u WHERE u.ma_nd = 'TBM_HTTT';
        FOR r IN SELECT c.conrelid::regclass AS bang, a.attname AS cot
                 FROM pg_constraint c JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
                 WHERE c.contype = 'f' AND c.confrelid = 'nguoi_dung'::regclass AND c.conrelid <> 'nhat_ky_he_thong'::regclass LOOP
            EXECUTE format('UPDATE %s SET %I = ''TBM_DPT'' WHERE %I = ''TBM_HTTT''', r.bang, r.cot, r.cot);
        END LOOP;
        DELETE FROM nguoi_dung WHERE ma_nd = 'TBM_HTTT';
    END IF;

    -- Chuyên ngành của sinh viên trong tệp đăng ký mẫu.
    UPDATE nguoi_dung SET chuyen_nganh = 'Công nghệ đa phương tiện'
    WHERE chuyen_nganh = 'Hệ thống thông tin' AND email LIKE '%@example.test';
END $$;
