package vn.edu.hou.fit.doan.common;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/** Người đang gọi API: tài khoản, vai trò đang dùng và phiên đăng nhập. */
@Component
@RequestScope
public class Me {
    private final HttpServletRequest request;
    private String id;
    private String role = "";
    private Long sid;

    public Me(HttpServletRequest request) { this.request = request; }

    public void set(String id, String role, Long sid) {
        this.id = id;
        this.role = role;
        this.sid = sid;
    }

    public String id() { return id; }
    public String role() { return role; }
    public Long sid() { return sid; }
    public String ip() { return request.getRemoteAddr(); }
    public String device() {
        String ua = String.valueOf(request.getHeader("User-Agent"));
        return ua.length() > 250 ? ua.substring(0, 250) : ua;
    }

    public boolean is(String... roles) { return Arrays.asList(roles).contains(role); }

    public void require(String... roles) {
        if (!is(roles)) throw ApiException.cam("Vai trò hiện tại không có thẩm quyền thực hiện thao tác này.");
    }
}
