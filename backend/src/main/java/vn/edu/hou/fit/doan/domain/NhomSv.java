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
@Table(name = "nhom_sv")
public class NhomSv {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_nhom") @JsonProperty("ma_nhom")
    public Long maNhom;
    @Column(name = "ma_dot") @JsonProperty("ma_dot")
    public String maDot;
    @Column(name = "ma_bo_mon") @JsonProperty("ma_bo_mon")
    public String maBoMon;
    @Column(name = "ten_nhom") @JsonProperty("ten_nhom")
    public String tenNhom;
    @Column(name = "ma_gvhd") @JsonProperty("ma_gvhd")
    public String maGvhd;
    @Column(name = "ma_gvhd_de_xuat") @JsonProperty("ma_gvhd_de_xuat")
    public String maGvhdDeXuat;
    @Column(name = "trang_thai_nhom") @JsonProperty("trang_thai_nhom")
    public String trangThaiNhom = "MOI_LAP";
    @Column(name = "ngay_tao") @JsonProperty("ngay_tao")
    public LocalDateTime ngayTao = LocalDateTime.now();
}
