-- Mỗi nhóm khai một giảng viên mong muốn trên form đăng ký, nên chỉ có một nguyện vọng.
ALTER TABLE nguyen_vong_gvhd ADD CONSTRAINT uq_nguyen_vong_mot_nhom UNIQUE (ma_nhom);

-- Một người chỉ làm trưởng một bộ môn (bộ môn chưa có trưởng thì để trống).
ALTER TABLE bo_mon ADD CONSTRAINT uq_bo_mon_truong_bm UNIQUE (ma_truong_bm);
