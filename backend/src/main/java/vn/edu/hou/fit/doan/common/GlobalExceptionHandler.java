package vn.edu.hou.fit.doan.common;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static ResponseEntity<Map<String, Object>> err(int status, String message, String code) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", false);
        body.put("message", message);
        if (code != null) body.put("code", code);
        return ResponseEntity.status(status).body(body);
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> api(ApiException e) { return err(e.status, e.getMessage(), e.code); }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, Object>> format(Exception e) {
        return err(422, "Dữ liệu gửi lên không đúng định dạng. Vui lòng kiểm tra lại các trường nhập.", null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, Object>> db(DataIntegrityViolationException e) {
        log.warn("Vi phạm ràng buộc dữ liệu: {}", e.getMostSpecificCause().getMessage());
        if (e.getMostSpecificCause() instanceof SQLException x && "22001".equals(x.getSQLState())) { // vượt độ dài cột
            Matcher m = Pattern.compile("\\((\\d+)\\)").matcher(String.valueOf(x.getMessage()));
            return err(422, "Nội dung nhập quá dài" + (m.find() ? ", tối đa " + m.group(1) + " ký tự" : "") + ". Vui lòng rút gọn.", null);
        }
        return err(409, "Dữ liệu bị trùng hoặc không hợp lệ. Vui lòng kiểm tra lại.", null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Map<String, Object>> method(Exception e) { return err(405, "Địa chỉ này không hỗ trợ thao tác vừa gọi.", null); }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, Object>> size(Exception e) { return err(422, "Kích thước tệp vượt quá giới hạn cho phép.", null); }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(Exception e) { return err(404, "Không tìm thấy địa chỉ yêu cầu.", null); }

    @ExceptionHandler(UnsupportedOperationException.class)
    ResponseEntity<Map<String, Object>> chuaCaiDat(UnsupportedOperationException e) { return err(501, "Chức năng chưa được cài đặt.", null); }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> other(Exception e) {
        log.error("Lỗi xử lý yêu cầu", e);
        return err(500, "Hệ thống gặp lỗi khi xử lý yêu cầu. Vui lòng thử lại sau.", null);
    }
}
