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
@Table(name = "nhan_xet_bm07_bm08")
public class NhanXet {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_nx") @JsonProperty("ma_nx")
    public Long maNx;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_gv") @JsonProperty("ma_gv")
    public String maGv;
    @Column(name = "loai_phieu") @JsonProperty("loai_phieu")
    public String loaiPhieu;
    @Column(name = "noi_dung_nhan_xet") @JsonProperty("noi_dung_nhan_xet")
    public String noiDungNhanXet;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "cau_hoi_phan_bien") @JsonProperty("cau_hoi_phan_bien")
    public List<String> cauHoiPhanBien;
    @Column(name = "ket_luan_cho_bao_ve") @JsonProperty("ket_luan_cho_bao_ve")
    public Boolean ketLuanChoBaoVe;
}
