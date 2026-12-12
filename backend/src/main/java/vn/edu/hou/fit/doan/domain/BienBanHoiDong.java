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
@Table(name = "bien_ban_hoi_dong")
public class BienBanHoiDong {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_bb") @JsonProperty("ma_bb")
    public Long maBb;
    @Column(name = "ma_hd") @JsonProperty("ma_hd")
    public Long maHd;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "noi_dung_hoi_dap") @JsonProperty("noi_dung_hoi_dap")
    public String noiDungHoiDap;
    @Column(name = "yeu_cau_chinh_sua") @JsonProperty("yeu_cau_chinh_sua")
    public String yeuCauChinhSua;
    @Column(name = "ky_thu_ky") @JsonProperty("ky_thu_ky")
    public Boolean kyThuKy = false;
    @Column(name = "ky_chu_tich") @JsonProperty("ky_chu_tich")
    public Boolean kyChuTich = false;
    @Column(name = "giao_vu_doi_chieu_ban_cung") @JsonProperty("giao_vu_doi_chieu_ban_cung")
    public Boolean giaoVuDoiChieuBanCung = false;
}
