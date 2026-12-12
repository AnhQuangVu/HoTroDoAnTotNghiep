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
@Table(name = "vai_tro")
public class VaiTro {
    @Id @Column(name = "ma_vai_tro") @JsonProperty("ma_vai_tro")
    public String maVaiTro;
    @Column(name = "ten_vai_tro") @JsonProperty("ten_vai_tro")
    public String tenVaiTro;
}
