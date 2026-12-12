package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NguoiDungVaiTroRepo extends JpaRepository<NguoiDungVaiTro, NguoiDungVaiTro.Khoa> {
    List<NguoiDungVaiTro> findByMaNd(String maNd);
    List<NguoiDungVaiTro> findByMaVaiTro(String r);
    boolean existsByMaNdAndMaVaiTro(String maNd, String r);
    long countByMaVaiTro(String r);
}
