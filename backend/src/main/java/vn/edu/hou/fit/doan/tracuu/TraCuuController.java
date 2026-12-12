package vn.edu.hou.fit.doan.tracuu;

import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hou.fit.doan.common.Res;

@RestController
@RequestMapping("/api")
public class TraCuuController {
    private final StateService state;
    private final FileService files;

    public TraCuuController(StateService state, FileService files) {
        this.state = state;
        this.files = files;
    }

    @GetMapping("/state")
    public Res state() { return Res.data(state.state()); }

    @GetMapping("/cohorts")
    public Res cohorts() { return Res.data(state.cohortList()); }

    @PostMapping("/upload")
    public Res upload(@RequestParam("file") MultipartFile file) { return Res.ok(files.save(file), "Tải tệp lên thành công"); }

    @GetMapping("/files/{name}")
    public ResponseEntity<Resource> download(@PathVariable String name) { return files.load(name); }
}
