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
@Table(name = "de_tai")
public class DeTai {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_nhom") @JsonProperty("ma_nhom")
    public Long maNhom;
    @Column(name = "loai_hoc_phan") @JsonProperty("loai_hoc_phan")
    public String loaiHocPhan;
    @Column(name = "ten_de_tai") @JsonProperty("ten_de_tai")
    public String tenDeTai;
    @Column(name = "de_cuong_bm03_url") @JsonProperty("de_cuong_bm03_url")
    public String deCuongBm03Url;
    @Column(name = "ma_gvpb") @JsonProperty("ma_gvpb")
    public String maGvpb;
    @Column(name = "ma_gvpb_de_xuat") @JsonProperty("ma_gvpb_de_xuat")
    public String maGvpbDeXuat;
    @Column(name = "de_cuong_duyet") @JsonProperty("de_cuong_duyet")
    public Boolean deCuongDuyet = false;
    @Column(name = "ky_nhan_bc1") @JsonProperty("ky_nhan_bc1")
    public Boolean kyNhanBc1 = false;
    @Column(name = "ky_nhan_bc2") @JsonProperty("ky_nhan_bc2")
    public Boolean kyNhanBc2 = false;
    @JdbcTypeCode(SqlTypes.SMALLINT) @Column(name = "dk_bao_ve_qt10") @JsonProperty("dk_bao_ve_qt10")
    public Integer dkBaoVeQt10 = 0;
    @Column(name = "ty_le_trung_ai") @JsonProperty("ty_le_trung_ai")
    public BigDecimal tyLeTrungAi = BigDecimal.ZERO;
    @Column(name = "trang_thai_de_tai") @JsonProperty("trang_thai_de_tai")
    public String trangThaiDeTai = "MOI_DANG_KY";
}
