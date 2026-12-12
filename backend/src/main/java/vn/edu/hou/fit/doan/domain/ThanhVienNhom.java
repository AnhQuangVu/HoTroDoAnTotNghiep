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
@Table(name = "thanh_vien_nhom")
@IdClass(ThanhVienNhom.Khoa.class)
public class ThanhVienNhom {
    @Id @Column(name = "ma_nhom") @JsonProperty("ma_nhom")
    public Long maNhom;
    @Column(name = "ma_dot") @JsonProperty("ma_dot")
    public String maDot;
    @Id @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "la_truong_nhom") @JsonProperty("la_truong_nhom")
    public Boolean laTruongNhom = false;
    @Column(name = "trang_thai_sv") @JsonProperty("trang_thai_sv")
    public String trangThaiSv = "DANG_THUC_HIEN";
    @Column(name = "ngay_tham_gia") @JsonProperty("ngay_tham_gia")
    public LocalDateTime ngayThamGia = LocalDateTime.now();

    public static class Khoa implements Serializable {
        public Long maNhom;
        public String maSv;
        public Khoa() {}
        public Khoa(Long maNhom, String maSv) { this.maNhom = maNhom; this.maSv = maSv; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maNhom, k.maNhom) && Objects.equals(maSv, k.maSv); }
        @Override public int hashCode() { return Objects.hash(maNhom, maSv); }
    }
}
