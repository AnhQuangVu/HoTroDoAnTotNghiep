package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DeTaiRepo extends JpaRepository<DeTai, Long> {
    Optional<DeTai> findByMaNhom(Long maNhom);
    List<DeTai> findByMaNhomIn(Collection<Long> maNhom);
    List<DeTai> findByMaGvpb(String maGvpb);
    /** Đề tài của các đợt khác còn việc phải làm: chưa lưu chiểu và còn sinh viên chưa khóa sổ. */
    @Query("select t from DeTai t, NhomSv g where g.maNhom = t.maNhom and g.maDot <> ?1 and t.trangThaiDeTai not in ('HOAN_THANH_LUU_CHIEU','THOI_LAM') "
            + "and (not exists (select 1 from DiemHocPhan d where d.maDeTai = t.maDeTai) "
            + "or exists (select 1 from DiemHocPhan d where d.maDeTai = t.maDeTai and coalesce(d.daKhoaSoHocPhan, false) = false))")
    List<DeTai> chuaXongNgoaiDot(String maDot);
}
