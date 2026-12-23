package vn.edu.hou.fit.doan.domain;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface NguoiDungRepo extends JpaRepository<NguoiDung, String> {
    @Query("select u from NguoiDung u where lower(u.maNd) = lower(?1) or lower(u.email) = lower(?1)") Optional<NguoiDung> timTheoDinhDanh(String s);
    @Query("select count(u) from NguoiDung u where lower(u.maNd) = lower(?1) or lower(u.email) = lower(?2)") long demTrung(String ma, String email);
    @Query("select count(u) from NguoiDung u where u.maNd <> ?1 and (lower(u.email) = lower(?2) or lower(u.maNd) = lower(?2))") long demEmailNguoiKhac(String ma, String email);
    List<NguoiDung> findAllByOrderByMaNdAsc();
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select u from NguoiDung u where u.maNd = ?1") Optional<NguoiDung> khoaDong(String ma);
    List<NguoiDung> findByDkMaDotAndDkTrangThai(String maDot, String trangThai);
    List<NguoiDung> findByDkMaDotAndMatKhauHash(String maDot, String hash);
    List<NguoiDung> findByDkMaDotOrderByMaNdAsc(String maDot);
}
