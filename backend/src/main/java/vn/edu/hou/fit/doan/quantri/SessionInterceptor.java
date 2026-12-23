package vn.edu.hou.fit.doan.quantri;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;
import java.util.Set;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import vn.edu.hou.fit.doan.common.ApiException;
import vn.edu.hou.fit.doan.common.Me;
import vn.edu.hou.fit.doan.domain.*;

/** Sau khi JWT hợp lệ: kiểm tra phiên chưa bị thu hồi, tài khoản chưa khóa, vai trò vẫn còn được cấp. */
@Component
public class SessionInterceptor implements HandlerInterceptor {
    private static final Set<String> KHI_CHUA_DOI_MK =
            Set.of("/api/auth/change-password", "/api/auth/logout", "/api/auth/me", "/api/state");

    private final PhienDangNhapRepo sessions;
    private final NguoiDungRepo users;
    private final NguoiDungVaiTroRepo userRoles;
    private final Me me;

    public SessionInterceptor(PhienDangNhapRepo sessions, NguoiDungRepo users, NguoiDungVaiTroRepo userRoles, Me me) {
        this.sessions = sessions;
        this.users = users;
        this.userRoles = userRoles;
        this.me = me;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt token)) return true; // đường dẫn công khai
        Long sid = token.getClaim("sid");
        String id = token.getSubject();
        String role = token.getClaimAsString("role");
        sessions.findById(sid)
                .filter(p -> p.maNd.equals(id) && !p.daThuHoi && p.hetHan.isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ApiException(401, "Phiên đăng nhập đã bị thu hồi hoặc hết hạn."));
        NguoiDung u = users.findById(id).orElseThrow(() -> new ApiException(401, "Tài khoản không còn tồn tại."));
        if (u.trangThaiKhoa) throw ApiException.cam("Tài khoản đã bị khóa.");
        if (u.phaiDoiMatKhau && !KHI_CHUA_DOI_MK.contains(request.getRequestURI())) {
            throw new ApiException(403, "Bạn cần đổi mật khẩu mặc định trước khi tiếp tục.", "PW_CHANGE");
        }
        if (!userRoles.existsByMaNdAndMaVaiTro(id, role)) throw ApiException.cam("Vai trò đang sử dụng không hợp lệ.");
        me.set(id, role, sid);
        return true;
    }
}
