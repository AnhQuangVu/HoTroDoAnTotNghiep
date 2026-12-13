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
@org.hibernate.annotations.Immutable // chỉ thêm, không để Hibernate tự ghi đè (NFR-05)
@Table(name = "nhat_ky_he_thong")
public class NhatKy {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_log") @JsonProperty("ma_log")
    public Long maLog;
    @Column(name = "ma_nd") @JsonProperty("ma_nd")
    public String maNd;
    @Column(name = "hanh_dong") @JsonProperty("hanh_dong")
    public String hanhDong;
    @Column(name = "bang_tac_dong") @JsonProperty("bang_tac_dong")
    public String bangTacDong;
    @Column(name = "ma_ban_ghi") @JsonProperty("ma_ban_ghi")
    public String maBanGhi;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "du_lieu_cu_json") @JsonProperty("du_lieu_cu_json")
    public Map<String, Object> duLieuCuJson;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "du_lieu_moi_json") @JsonProperty("du_lieu_moi_json")
    public Map<String, Object> duLieuMoiJson;
    @Column(name = "dia_chi_ip") @JsonProperty("dia_chi_ip")
    public String diaChiIp;
    @Column(name = "thoi_gian") @JsonProperty("thoi_gian")
    public LocalDateTime thoiGian = LocalDateTime.now();
}
