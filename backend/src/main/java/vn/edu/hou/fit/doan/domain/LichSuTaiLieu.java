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
@Table(name = "lich_su_tai_lieu")
public class LichSuTaiLieu {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_ls") @JsonProperty("ma_ls")
    public Long maLs;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "loai_tai_lieu") @JsonProperty("loai_tai_lieu")
    public String loaiTaiLieu;
    @Column(name = "tep_url") @JsonProperty("tep_url")
    public String tepUrl;
    @Column(name = "phien_ban") @JsonProperty("phien_ban")
    public Integer phienBan;
    /** Chỉ có ở bản sửa theo góp ý phản biện: góp ý của giảng viên và câu trả lời của sinh viên. */
    @Column(name = "gop_y") @JsonProperty("gop_y")
    public String gopY;
    @Column(name = "tra_loi") @JsonProperty("tra_loi")
    public String traLoi;
    @Column(name = "ngay_tao") @JsonProperty("ngay_tao")
    public LocalDateTime ngayTao = LocalDateTime.now();
}
