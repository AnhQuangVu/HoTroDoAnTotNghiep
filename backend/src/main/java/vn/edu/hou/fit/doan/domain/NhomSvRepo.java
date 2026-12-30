package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NhomSvRepo extends JpaRepository<NhomSv, Long> {
    List<NhomSv> findByMaDotOrderByMaNhomDesc(String maDot);
    List<NhomSv> findByMaGvhd(String maGvhd);
    List<NhomSv> findByMaBoMon(String maBoMon);
    long countByMaDotAndMaGvhd(String maDot, String gv);

    /** Đề tài đã dừng vì không còn ai làm thì không tính vào định mức. */
    String CON_LAM = "and not exists (select 1 from DeTai t where t.maNhom = g.maNhom and t.trangThaiDeTai = 'THOI_LAM')";

    // Đếm cả nhóm đang chờ duyệt, kể cả nhóm đang xin chuyển đi (Khoa có thể trả lại), để Trưởng bộ môn không phân công vượt định mức.
    @Query("select count(g) from NhomSv g where g.maDot = ?1 and (g.maGvhd = ?2 or g.maGvhdDeXuat = ?2) and g.maNhom <> ?3 " + CON_LAM)
    long demTrongDot(String maDot, String gv, Long truNhom);

    @Query("select count(g) from NhomSv g, DotDoAn d where g.maDot = d.maDot and d.namHoc = ?1 "
            + "and (g.maGvhd = ?2 or g.maGvhdDeXuat = ?2) and g.maNhom <> ?3 " + CON_LAM)
    long demTrongNam(String namHoc, String gv, Long truNhom);
}
