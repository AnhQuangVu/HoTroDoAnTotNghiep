-- Thứ tự mới (QT-07): Trưởng bộ môn lập, Giáo vụ xếp phòng, Ban Chủ nhiệm duyệt, Giáo vụ công bố.
UPDATE hoi_dong SET trang_thai = 'CHO_XEP_PHONG' WHERE trang_thai IN ('CHO_PHE_DUYET', 'DA_DUYET_CHO_PHONG');
