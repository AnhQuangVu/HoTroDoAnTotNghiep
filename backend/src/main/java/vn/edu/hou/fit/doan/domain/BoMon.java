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
@Table(name = "bo_mon")
public class BoMon {
    @Id @Column(name = "ma_bo_mon") @JsonProperty("ma_bo_mon")
    public String maBoMon;
    @Column(name = "ten_bo_mon") @JsonProperty("ten_bo_mon")
    public String tenBoMon;
    @Column(name = "dinh_muc_de_xuat") @JsonProperty("dinh_muc_de_xuat")
    public Integer dinhMucDeXuat = 3;
    @Column(name = "dinh_muc_duyet") @JsonProperty("dinh_muc_duyet")
    public Integer dinhMucDuyet = 3;
    @Column(name = "ma_truong_bm") @JsonProperty("ma_truong_bm")
    public String maTruongBm;
}
