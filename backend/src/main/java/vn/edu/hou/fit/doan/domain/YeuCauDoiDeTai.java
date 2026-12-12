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
@Table(name = "yeu_cau_doi_de_tai")
public class YeuCauDoiDeTai {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_yc") @JsonProperty("ma_yc")
    public Long maYc;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ten_cu") @JsonProperty("ten_cu")
    public String tenCu;
    @Column(name = "ten_moi") @JsonProperty("ten_moi")
    public String tenMoi;
    @Column(name = "ly_do") @JsonProperty("ly_do")
    public String lyDo;
    @Column(name = "duyet_gvhd") @JsonProperty("duyet_gvhd")
    public Boolean duyetGvhd = false;
    @Column(name = "duyet_khoa") @JsonProperty("duyet_khoa")
    public Boolean duyetKhoa = false;
    @Column(name = "trang_thai") @JsonProperty("trang_thai")
    public String trangThai = "CHO_GVHD";
}
