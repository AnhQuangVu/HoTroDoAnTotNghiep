package vn.edu.hou.fit.doan.bieumau;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "9. Biểu mẫu Word")
@RestController
@RequestMapping("/api")
public class FormController {
    private final FormService s;

    public FormController(FormService s) { this.s = s; }

    private static ResponseEntity<byte[]> file(String name, byte[] data) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name + ".docx").build().toString())
                .body(data);
    }

    @Operation(summary = "Biểu mẫu xuất được của một đề tài")
    @GetMapping("/topics/{id}/forms")
    public Res list(@PathVariable long id) { return Res.data(s.list(id)); }

    @Operation(summary = "Xuất biểu mẫu ra Word")
    @GetMapping("/topics/{id}/forms/{code}")
    public ResponseEntity<byte[]> export(@PathVariable long id, @PathVariable String code) { return file(code, s.export(id, code)); }

    @Operation(summary = "Xuất đơn BM-01 ra Word")
    @GetMapping("/petitions/{id}/form")
    public ResponseEntity<byte[]> petition(@PathVariable long id) { return file("BM-01", s.petition(id)); }
}
