package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "thanh_vien_hoi_dong")
@IdClass(ThanhVienHoiDong.Khoa.class)
public class ThanhVienHoiDong {
    @Id @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Id @Column(name = "ma_gv") @JsonProperty("ma_gv")
    public String maGv;
    @Column(name = "vai_tro_hd") @JsonProperty("vai_tro_hd")
    public String vaiTroHd;

    public static class Khoa implements Serializable {
        public Long maHd;
        public String maGv;
        public Khoa() {}
        public Khoa(Long maHd, String maGv) { this.maHd = maHd; this.maGv = maGv; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maHd, k.maHd) && Objects.equals(maGv, k.maGv); }
        @Override public int hashCode() { return Objects.hash(maHd, maGv); }
    }
}
