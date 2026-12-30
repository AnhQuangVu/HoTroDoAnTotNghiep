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
@Table(name = "diem_hoc_phan_sv")
@IdClass(DiemHocPhan.Khoa.class)
public class DiemHocPhan {
    @Id @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Id @Column(name = "ma_sv") @JsonProperty("ma_sv")
    public String maSv;
    @Column(name = "a11_5") @JsonProperty("a11_5")
    public BigDecimal a11_5;
    @Column(name = "a12_10") @JsonProperty("a12_10")
    public BigDecimal a12_10;
    @Column(name = "a13_15") @JsonProperty("a13_15")
    public BigDecimal a13_15;
    @Column(name = "a14_15") @JsonProperty("a14_15")
    public BigDecimal a14_15;
    @Column(name = "diem_tbc_hd") @JsonProperty("diem_tbc_hd")
    public BigDecimal diemTbcHd;
    @Column(name = "a22_55") @JsonProperty("a22_55")
    public BigDecimal a22_55;
    @Column(name = "vang_bao_ve") @JsonProperty("vang_bao_ve")
    public Boolean vangBaoVe = false;
    @Column(name = "diem_tong_ket") @JsonProperty("diem_tong_ket")
    public BigDecimal diemTongKet;
    @Column(name = "bcn_ky_duyet") @JsonProperty("bcn_ky_duyet")
    public Boolean bcnKyDuyet = false;
    @Column(name = "ket_qua_bao_ve") @JsonProperty("ket_qua_bao_ve")
    public String ketQuaBaoVe;
    /** Bản chỉnh sửa sau bảo vệ của riêng sinh viên này: null chưa nộp, DANG_XET đang chờ xác nhận, XONG đã nhận lưu chiểu. */
    @Column(name = "xac_nhan_chinh_sua") @JsonProperty("xac_nhan_chinh_sua")
    public String xacNhanChinhSua;
    @Column(name = "da_khoa_so_hoc_phan") @JsonProperty("da_khoa_so_hoc_phan")
    public Boolean daKhoaSoHocPhan = false;

    public static class Khoa implements Serializable {
        public Long maDeTai;
        public String maSv;
        public Khoa() {}
        public Khoa(Long maDeTai, String maSv) { this.maDeTai = maDeTai; this.maSv = maSv; }
        @Override public boolean equals(Object o) { return o instanceof Khoa k && Objects.equals(maDeTai, k.maDeTai) && Objects.equals(maSv, k.maSv); }
        @Override public int hashCode() { return Objects.hash(maDeTai, maSv); }
    }
}
