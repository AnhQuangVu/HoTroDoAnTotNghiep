package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NhomSvRepo extends JpaRepository<NhomSv, Long> {
    List<NhomSv> findByMaDotOrderByMaNhomDesc(String maDot);
    long countByMaDotAndMaGvhd(String maDot, String gv);
    long countByMaDotAndMaGvhdAndMaNhomNot(String maDot, String gv, Long maNhom);
}
