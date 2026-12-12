package vn.edu.hou.fit.doan.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hou.fit.doan.common.*;
import vn.edu.hou.fit.doan.domain.*;

@Service
@Transactional
public class AuthService {
    private record Fails(int count, Instant until) {}

    private final Map<String, Fails> fails = new ConcurrentHashMap<>();
    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final PhienDangNhapRepo sessions;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final AuditService audit;
    private final Me me;

    public AuthService(NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, PhienDangNhapRepo sessions,
                       PasswordEncoder passwords, JwtEncoder jwt, AuditService audit, Me me) {
        this.users = users;
        this.userRoles = userRoles;
        this.sessions = sessions;
        this.passwords = passwords;
        this.jwt = jwt;
        this.audit = audit;
        this.me = me;
    }

    private List<String> roles(String id) { return userRoles.findByMaNd(id).stream().map(r -> r.maVaiTro).toList(); }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String accessToken(String userId, String role, Long sid) {
        var claims = JwtClaimsSet.builder().subject(userId)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plus(Duration.ofMinutes(30)))
                .claim("role", role).claim("sid", sid).build();
        return jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public Res login(Body in) {
        String identity = in.strOr("identity", in.str("email"));
        String password = in.str("password");
        if (identity.isEmpty() || password.isEmpty()) throw ApiException.sai("Vui lòng nhập tài khoản và mật khẩu.");

        String key = identity.toLowerCase() + "|" + me.ip();
        Fails f = fails.get(key);
        if (f != null && f.until().isBefore(Instant.now())) f = null;
        if (f != null && f.count() >= 5) throw new ApiException(429, "Bạn nhập sai quá nhiều lần. Vui lòng thử lại sau 15 phút.");

        NguoiDung u = users.timTheoDinhDanh(identity).orElse(null);
        if (u == null || !passwords.matches(password, u.matKhauHash)) {
            fails.put(key, new Fails(f == null ? 1 : f.count() + 1, Instant.now().plus(Duration.ofMinutes(15))));
            throw new ApiException(401, "Tài khoản hoặc mật khẩu không chính xác.");
        }
        fails.remove(key);
        if (Boolean.TRUE.equals(u.trangThaiKhoa)) throw ApiException.cam("Tài khoản của bạn hiện đang bị khóa.");
        List<String> roles = roles(u.maNd);
        if (roles.isEmpty()) throw ApiException.cam("Tài khoản chưa được gán vai trò.");
        String role = roles.contains(in.str("role")) ? in.str("role") : roles.get(0);

        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        String refresh = HexFormat.of().formatHex(random);
        PhienDangNhap p = new PhienDangNhap();
        p.maNd = u.maNd;
        p.refreshTokenHash = sha256(refresh);
        p.diaChiIp = me.ip();
        p.thietBi = me.device();
        p.hetHan = LocalDateTime.now().plusDays(7);
        sessions.save(p);
        audit.logAs(u.maNd, "DANG_NHAP", "phien_dang_nhap", p.maPhien, null, Map.of("vai_tro", role));

        return Res.ok(Map.of("token", accessToken(u.maNd, role, p.maPhien), "refreshToken", refresh,
                "activeRole", role, "roles", roles, "hoTen", u.hoTen), "Đăng nhập thành công");
    }

    /** Cấp lại access token từ refresh token còn hiệu lực. */
    public Res refresh(Body in) {
        PhienDangNhap p = sessions.findByRefreshTokenHash(sha256(in.str("refreshToken")))
                .filter(x -> !x.daThuHoi && x.hetHan.isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ApiException(401, "Phiên đăng nhập đã bị thu hồi hoặc hết hạn."));
        NguoiDung u = users.findById(p.maNd).orElseThrow();
        if (u.trangThaiKhoa) throw ApiException.cam("Tài khoản đã bị khóa.");
        List<String> roles = roles(u.maNd);
        if (roles.isEmpty()) throw ApiException.cam("Tài khoản chưa được gán vai trò.");
        String role = roles.contains(in.str("role")) ? in.str("role") : roles.get(0);
        return Res.data(Map.of("token", accessToken(u.maNd, role, p.maPhien), "activeRole", role));
    }

    public Res switchRole(Body in) {
        String role = in.str("role");
        if (!roles(me.id()).contains(role)) throw ApiException.cam("Tài khoản này không sở hữu vai trò được yêu cầu.");
        audit.log("CHUYEN_VAI_TRO", "nguoi_dung_vai_tro", me.id(), Map.of("role", me.role()), Map.of("role", role));
        return Res.ok(Map.of("token", accessToken(me.id(), role, me.sid()), "activeRole", role), "Đã chuyển vai trò làm việc");
    }

    public Res logout() {
        sessions.findById(me.sid()).ifPresent(p -> p.daThuHoi = true);
        audit.log("DANG_XUAT", "phien_dang_nhap", me.sid(), Map.of("da_thu_hoi", false), Map.of("da_thu_hoi", true));
        return Res.ok("Đã đăng xuất");
    }

    public Res info() {
        NguoiDung u = users.findById(me.id()).orElseThrow();
        return Res.data(Map.of("user", u, "roles", roles(u.maNd), "activeRole", me.role()));
    }

    public Res changePassword(Body in) {
        String old = in.str("old_password");
        String neu = in.str("new_password");
        if (neu.length() < 8) throw ApiException.sai("Mật khẩu mới phải có ít nhất 8 ký tự.");
        NguoiDung u = users.findById(me.id()).orElseThrow();
        if (!passwords.matches(old, u.matKhauHash)) throw ApiException.sai("Mật khẩu hiện tại không đúng.");
        if (old.equals(neu)) throw ApiException.sai("Mật khẩu mới phải khác mật khẩu hiện tại.");
        u.matKhauHash = passwords.encode(neu);
        u.phaiDoiMatKhau = false;
        audit.log("DOI_MAT_KHAU", "nguoi_dung", me.id(), null, null);
        return Res.ok("Đã đổi mật khẩu.");
    }
}
