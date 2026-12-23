package vn.edu.hou.fit.doan.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DonHoanBaoVeRepo extends JpaRepository<DonHoanBaoVe, Long> {
    List<DonHoanBaoVe> findByMaDeTai(Long maDeTai);
    List<DonHoanBaoVe> findByMaHdAndMaDeTai(Long maHd, Long maDeTai);
}
