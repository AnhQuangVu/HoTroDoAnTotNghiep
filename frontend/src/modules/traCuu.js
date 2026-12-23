import { F, Opt, empty, documentKind } from './chung.js'

export const traCuu = {
  name: 'Hỗ trợ tra cứu',
  tables: [
    { title: 'Kho đề tài đã hoàn thành', search: true, rows: (s) => s.archive, cols: [['Tên đề tài', 'ten_de_tai'], ['Năm học', 'nam_hoc'], ['Loại', 'loai_hoc_phan'], ['Giảng viên hướng dẫn', 'gvhd']] },
    { title: 'Người dùng', search: true, rows: (s) => s.nguoi_dung, cols: [['Mã', 'ma_nd'], ['Họ tên', 'ho_ten'], ['Học vị', 'hoc_vi'], ['Lớp', 'lop_hanh_chinh']] },
    { title: 'Lịch sử tài liệu', rows: (s) => s.lich_su_tai_lieu, cols: [['Đề tài', 'ma_de_tai'], ['Loại', documentKind], ['Phiên bản', 'phien_ban'], ['Tệp', 'tep_url']] },
  ],
  actions: [
    { title: 'Kiểm tra trùng đề tài', check: true, roles: ['SV', 'GV', 'BCN'], path: () => '/topics/check-similarity', fields: [F('ten_de_tai', 'Tên đề tài'), Opt('muc_tieu', 'Mục tiêu (để so kỹ hơn)', { type: 'textarea' })] },
    { title: 'Gửi email nhắc hạn và cảnh báo chậm', custom: 'reminders', roles: ['ADMIN', 'GVU'], path: () => '/admin/reminders', fields: [], body: empty },
  ],
}
