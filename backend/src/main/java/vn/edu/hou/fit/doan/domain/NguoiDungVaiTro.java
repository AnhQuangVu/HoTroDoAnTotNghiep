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
@Table(name = "nguoi_dung_vai_tro")
@IdClass(NguoiDungVaiTro.Khoa.class)
public class NguoiDungVaiTro {
    @Id @Column(name = "ma_nd") @JsonProperty("ma_nd")
    public String maNd;
    @Id @Column(name = "ma_vai_tro") @JsonProperty("ma_vai_tro")
    public String maVaiTro;
    @Column(name = "ngay_cap") @JsonProperty("ngay_cap")
    public LocalDateTime ngayCap = LocalDateTime.now();
    @Column(name = "nguoi_cap") @JsonProperty("nguoi_cap")
    public String nguoiCap;

    public static class Khoa implements Serializable {
        public String maNd;
        public String maVaiTro;
        public Khoa() {}
        public Khoa(String maNd, String maVaiTro) { this.maNd = maNd; this.maVaiTro = maVaiTro; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maNd, k.maNd) && Objects.equals(maVaiTro, k.maVaiTro); }
        @Override public int hashCode() { return Objects.hash(maNd, maVaiTro); }
    }
}
