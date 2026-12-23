package vn.edu.hou.fit.doan.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KetQuaBuoiRepo extends JpaRepository<KetQuaBuoi, Long> {
    List<KetQuaBuoi> findByMaHdAndMaDeTai(Long maHd, Long maDeTai);
    Optional<KetQuaBuoi> findByMaHdAndMaDeTaiAndMaSv(Long maHd, Long maDeTai, String maSv);
}
