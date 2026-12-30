package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface ThanhVienNhomRepo extends JpaRepository<ThanhVienNhom, ThanhVienNhom.Khoa> {
    List<ThanhVienNhom> findByMaDot(String maDot);
    List<ThanhVienNhom> findByMaDotNot(String maDot);
    List<ThanhVienNhom> findByMaNhom(Long maNhom);
    List<ThanhVienNhom> findByMaNhomIn(Collection<Long> maNhom);
    List<ThanhVienNhom> findByMaSv(String maSv);
    Optional<ThanhVienNhom> findByMaDotAndMaSv(String maDot, String maSv);
    Optional<ThanhVienNhom> findByMaNhomAndMaSv(Long maNhom, String maSv);
}
