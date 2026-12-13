package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity @Table(name = "trao_doi")
public class TraoDoi {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_td") @JsonProperty("ma_td")
    public Long maTd;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    @Column(name = "ma_nd") @JsonProperty("ma_nd")
    public String maNd;
    @Column(name = "noi_dung") @JsonProperty("noi_dung")
    public String noiDung;
    @Column(name = "thoi_gian") @JsonProperty("thoi_gian")
    public LocalDateTime thoiGian = LocalDateTime.now();
}
