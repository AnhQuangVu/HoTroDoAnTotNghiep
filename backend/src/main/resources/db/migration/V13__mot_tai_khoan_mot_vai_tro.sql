-- Quy tắc nghiệp vụ: Mỗi tài khoản chỉ gắn với duy nhất 1 vai trò (không gộp nhiều vai trò trên 1 tài khoản).
-- Nếu dữ liệu cũ còn tài khoản mang nhiều vai trò, giữ lại vai trò chính theo thứ tự ưu tiên rồi đặt ràng buộc UNIQUE(ma_nd).

DELETE FROM nguoi_dung_vai_tro a
WHERE EXISTS (
    SELECT 1
    FROM nguoi_dung_vai_tro b
    WHERE b.ma_nd = a.ma_nd
      AND b.ma_vai_tro <> a.ma_vai_tro
      AND (CASE b.ma_vai_tro
               WHEN 'ADMIN' THEN 1
               WHEN 'BCN'   THEN 2
               WHEN 'GVU'   THEN 3
               WHEN 'TBM'   THEN 4
               WHEN 'GV'    THEN 5
               ELSE 6
           END)
        < (CASE a.ma_vai_tro
               WHEN 'ADMIN' THEN 1
               WHEN 'BCN'   THEN 2
               WHEN 'GVU'   THEN 3
               WHEN 'TBM'   THEN 4
               WHEN 'GV'    THEN 5
               ELSE 6
           END)
);

ALTER TABLE nguoi_dung_vai_tro
    ADD CONSTRAINT uq_nguoi_dung_mot_vai_tro UNIQUE (ma_nd);
