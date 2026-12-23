// 7 phân hệ: bảng dữ liệu (lấy từ /api/state) và thao tác (mỗi thao tác gọi một API).
// roles: vai trò được thấy thao tác; máy chủ vẫn là nơi kiểm tra quyền.

import { quanTri } from './quanTri.js'
import { dangKy } from './dangKy.js'
import { thucHien } from './thucHien.js'
import { xetBaoVe } from './xetBaoVe.js'
import { hoiDong } from './hoiDong.js'
import { diem } from './diem.js'
import { traCuu } from './traCuu.js'

export const MODULES = [quanTri, dangKy, thucHien, xetBaoVe, hoiDong, diem, traCuu]
