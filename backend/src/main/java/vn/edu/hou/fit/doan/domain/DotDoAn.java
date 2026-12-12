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
@Table(name = "dot_do_an")
public class DotDoAn {
    @Id @Column(name = "ma_dot") @JsonProperty("ma_dot")
    public String maDot;
    @Column(name = "nam_hoc") @JsonProperty("nam_hoc")
    public String namHoc;
    @Column(name = "ngay_bat_dau") @JsonProperty("ngay_bat_dau")
    public LocalDate ngayBatDau;
    @Column(name = "ngay_ket_thuc") @JsonProperty("ngay_ket_thuc")
    public LocalDate ngayKetThuc;
    @Column(name = "han_nop_don_bm01") @JsonProperty("han_nop_don_bm01")
    public LocalDate hanNopDonBm01;
    @Column(name = "han_dang_ky_nhom") @JsonProperty("han_dang_ky_nhom")
    public LocalDate hanDangKyNhom;
    @Column(name = "han_nop_de_cuong") @JsonProperty("han_nop_de_cuong")
    public LocalDate hanNopDeCuong;
    @Column(name = "han_doi_de_tai") @JsonProperty("han_doi_de_tai")
    public LocalDate hanDoiDeTai;
    @Column(name = "han_nop_bc1") @JsonProperty("han_nop_bc1")
    public LocalDate hanNopBc1;
    @Column(name = "han_nop_bc2") @JsonProperty("han_nop_bc2")
    public LocalDate hanNopBc2;
    @Column(name = "han_nop_ho_so_bv") @JsonProperty("han_nop_ho_so_bv")
    public LocalDate hanNopHoSoBv;
    @Column(name = "han_bao_ve") @JsonProperty("han_bao_ve")
    public LocalDate hanBaoVe;
    @Column(name = "han_chinh_sua_bm11") @JsonProperty("han_chinh_sua_bm11")
    public LocalDate hanChinhSuaBm11;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "cau_hinh_trong_so_json") @JsonProperty("cau_hinh_trong_so_json")
    public Map<String, Object> cauHinhTrongSoJson;
}
