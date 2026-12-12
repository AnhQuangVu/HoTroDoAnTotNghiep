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
@Table(name = "diem_phan_bien_sv")
@IdClass(DiemPhanBien.Khoa.class)
public class DiemPhanBien {
    @Id @Column(name = "ma_nx") @JsonProperty("ma_nx")
    public Long maNx;
    @Column(name = "loai_phieu") @JsonProperty("loai_phieu")
    public String loaiPhieu = "BM08_GVPB";
    @Id @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "diem_phan_bien") @JsonProperty("diem_phan_bien")
    public BigDecimal diemPhanBien;

    public static class Khoa implements Serializable {
        public Long maNx;
        public String maSv;
        public Khoa() {}
        public Khoa(Long maNx, String maSv) { this.maNx = maNx; this.maSv = maSv; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maNx, k.maNx) && Objects.equals(maSv, k.maSv); }
        @Override public int hashCode() { return Objects.hash(maNx, maSv); }
    }
}
