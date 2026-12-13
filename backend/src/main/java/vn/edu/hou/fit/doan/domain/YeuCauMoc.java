package vn.edu.hou.fit.doan.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

@Entity
@Table(name = "yeu_cau_moc")
public class YeuCauMoc {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "ma_yeu_cau") @JsonProperty("ma_yeu_cau")
    public Long maYeuCau;
    @Column(name = "ma_de_tai") @JsonProperty("ma_de_tai")
    public Long maDeTai;
    public String moc;
    @Column(name = "noi_dung") @JsonProperty("noi_dung")
    public String noiDung;
}
