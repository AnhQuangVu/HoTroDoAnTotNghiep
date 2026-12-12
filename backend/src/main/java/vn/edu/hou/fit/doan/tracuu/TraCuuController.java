package vn.edu.hou.fit.doan.tracuu;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hou.fit.doan.common.Res;

@Tag(name = "8. Tra cứu và tệp")
@RestController
@RequestMapping("/api")
public class TraCuuController {
    private final StateService state;
    private final FileService files;

    public TraCuuController(StateService state, FileService files) {
        this.state = state;
        this.files = files;
    }

    @Operation(summary = "Dữ liệu theo vai trò")
    @GetMapping("/state")
    public Res state() { return Res.data(state.state()); }

    @Operation(summary = "Kho đề tài đã hoàn thành")
    @GetMapping("/archive")
    public Res archive() { return Res.data(state.archive()); }

    @Operation(summary = "Danh sách đợt đồ án")
    @GetMapping("/cohorts")
    public Res cohorts() { return Res.data(state.cohortList()); }

    @Operation(summary = "Tải tệp lên")
    @PostMapping("/upload")
    public Res upload(@RequestParam("file") MultipartFile file) { return Res.ok(files.save(file), "Tải tệp lên thành công"); }

    @Operation(summary = "Tải tệp xuống")
    @GetMapping("/files/{name}")
    public ResponseEntity<Resource> download(@PathVariable String name) { return files.load(name); }
}
