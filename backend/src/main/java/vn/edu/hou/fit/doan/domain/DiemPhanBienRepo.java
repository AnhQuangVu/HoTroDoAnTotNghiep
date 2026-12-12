package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface DiemPhanBienRepo extends JpaRepository<DiemPhanBien, DiemPhanBien.Khoa> {
    Optional<DiemPhanBien> findByMaNxAndMaSv(Long maNx, String maSv);
}
