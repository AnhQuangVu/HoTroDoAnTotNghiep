package vn.edu.hou.fit.doan.common;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record Res(boolean ok, String message, Object data) {
    public static Res ok(Object data, String message) { return new Res(true, message, data); }
    public static Res ok(String message) { return new Res(true, message, null); }
    public static Res data(Object data) { return new Res(true, "Thành công", data); }
}
