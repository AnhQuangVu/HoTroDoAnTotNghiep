package vn.edu.hou.fit.doan.common.bieumau;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.ApiException;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "8. Biểu mẫu (dùng chung)")
@RestController
@RequestMapping("/api")
public class FormController {
    private final FormService s;
    private final String font, boldFont;

    public FormController(FormService s, @Value("${app.pdf.font:}") String font, @Value("${app.pdf.bold-font:}") String boldFont) {
        this.s = s;
        this.font = font;
        this.boldFont = boldFont;
    }

    private ResponseEntity<byte[]> file(String name, Docx doc, String format) {
        boolean pdf = "pdf".equals(format);
        byte[] data = pdf ? Pdf.render(doc.blocks(), font, boldFont)
                .orElseThrow(() -> ApiException.xungDot("Máy chủ chưa có phông chữ tiếng Việt để tạo PDF.")) : doc.build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(pdf ? "application/pdf" : "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name + (pdf ? ".pdf" : ".docx")).build().toString())
                .body(data);
    }

    @Operation(summary = "Biểu mẫu xuất được của một đề tài")
    @GetMapping("/topics/{id}/forms")
    public Res list(@PathVariable long id) { return Res.data(s.list(id)); }

    @Operation(summary = "Xuất biểu mẫu ra Word hoặc PDF (format=pdf)")
    @GetMapping("/topics/{id}/forms/{code}")
    public ResponseEntity<byte[]> export(@PathVariable long id, @PathVariable String code, @RequestParam(defaultValue = "docx") String format) {
        return file(code, s.document(id, code), format);
    }

    @Operation(summary = "Tải trọn bộ biểu mẫu của một hội đồng (.zip)")
    @GetMapping("/councils/{id}/forms.zip")
    public ResponseEntity<byte[]> council(@PathVariable long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("hoi-dong-" + id + ".zip").build().toString())
                .body(s.councilBundle(id));
    }

    @Operation(summary = "Xuất đơn BM-01 ra Word hoặc PDF (format=pdf)")
    @GetMapping("/petitions/{id}/form")
    public ResponseEntity<byte[]> petition(@PathVariable long id, @RequestParam(defaultValue = "docx") String format) {
        return file("BM-01", s.petition(id), format);
    }
}
