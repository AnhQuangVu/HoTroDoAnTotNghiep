package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DiemHocPhanRepo extends JpaRepository<DiemHocPhan, DiemHocPhan.Khoa> {
    List<DiemHocPhan> findByMaDeTai(Long maDeTai);
    Optional<DiemHocPhan> findByMaDeTaiAndMaSv(Long maDeTai, String maSv);
}
