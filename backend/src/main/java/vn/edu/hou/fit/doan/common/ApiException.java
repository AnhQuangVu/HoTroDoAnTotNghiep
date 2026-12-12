package vn.edu.hou.fit.doan.common;

/** Lỗi nghiệp vụ trả về cho người dùng kèm mã HTTP. */
public class ApiException extends RuntimeException {
    public final int status;
    public final String code;

    public ApiException(int status, String message) { this(status, message, null); }

    public ApiException(int status, String message, String code) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ApiException sai(String m) { return new ApiException(422, m); }
    public static ApiException cam(String m) { return new ApiException(403, m); }
    public static ApiException khongThay(String m) { return new ApiException(404, m); }
    public static ApiException xungDot(String m) { return new ApiException(409, m); }
}
