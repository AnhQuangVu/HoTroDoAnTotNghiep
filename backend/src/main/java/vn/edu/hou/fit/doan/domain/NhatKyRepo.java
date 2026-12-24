package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NhatKyRepo extends JpaRepository<NhatKy, Long> {
    List<NhatKy> findTop120ByOrderByMaLogDesc();
    List<NhatKy> findTop120ByMaLogLessThanOrderByMaLogDesc(long truoc);
    /** Nhật ký về đúng các bản ghi đã cho, mới nhất trước, từ mốc truoc trở về trước. ma_ban_ghi có thể là "hội đồng-đề tài" nên so phần số cuối. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM nhat_ky_he_thong
            WHERE hanh_dong IN (:viec) AND ma_log < :truoc AND ma_nd IS DISTINCT FROM :toi AND (
                (bang_tac_dong = 'bo_mon' AND ma_ban_ghi IN (:boMon))
                OR (bang_tac_dong = 'nhom_sv' AND substring(ma_ban_ghi from '[0-9]+$') IN (:nhom))
                OR (bang_tac_dong = 'hoi_dong' AND substring(ma_ban_ghi from '[0-9]+$') IN (:hoiDong))
                OR (bang_tac_dong = 'nop_san_pham_dot' AND substring(ma_ban_ghi from '[0-9]+$') IN (:baiNop))
                OR (bang_tac_dong = 'yeu_cau_doi_de_tai' AND substring(ma_ban_ghi from '[0-9]+$') IN (:doiTen))
                OR (bang_tac_dong NOT IN ('bo_mon', 'nhom_sv', 'hoi_dong', 'nop_san_pham_dot', 'yeu_cau_doi_de_tai')
                    AND substring(ma_ban_ghi from '[0-9]+$') IN (:deTai)))
            ORDER BY ma_log DESC LIMIT 200""")
    List<NhatKy> lienQuan(Collection<String> viec, long truoc, String toi, Collection<String> boMon, Collection<String> nhom,
                          Collection<String> hoiDong, Collection<String> baiNop, Collection<String> doiTen, Collection<String> deTai);
    List<NhatKy> findTop400ByHanhDongOrderByMaLogDesc(String hanhDong);
    Optional<NhatKy> findFirstByHanhDongAndMaBanGhiOrderByMaLogDesc(String hd, String id);
    boolean existsByHanhDongAndMaBanGhiEndingWith(String hanhDong, String duoi);
    List<NhatKy> findByThoiGianGreaterThanEqualOrderByMaLogDesc(java.time.LocalDateTime tu);
}
