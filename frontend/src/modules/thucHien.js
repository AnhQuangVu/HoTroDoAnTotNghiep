import { closedOn } from '../rows.js'
import { topic, F, Opt, Sel, fixed, pickTopic, approve, without, topicTable } from './chung.js'

const myTopics = (s) => (s.de_tai || [])
  .filter((t) => s.activeRole !== 'GV' || s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_gvhd === s.currentUserId)
  .map((t) => [String(t.ma_de_tai), t.ten_de_tai])
const pickMyTopic = Sel('id', 'Đề tài', myTopics)

const REPORTS = [['BC1', 'Báo cáo giữa kỳ (BC1)'], ['BC2', 'Báo cáo chuyên môn (BC2)']]
// báo cáo nhóm đã được giảng viên cho dự; openReport chỉ trả về khi còn hạn nộp
const dueReport = (s, id) => ({ DU_DK_BC1: 'BC1', DU_DK_BC2: 'BC2' })[topic(s, id)?.trang_thai_de_tai]
// mốc báo cáo tiếp theo giảng viên hướng dẫn cần xét
const nextReport = (s, id) => (topic(s, id)?.trang_thai_de_tai === 'DA_CHAM_BC1' ? 'BC2' : 'BC1')
// Giáo vụ đã nhận báo cáo thì chỉ còn nộp nhật ký tuần
const received = (s, id, moc) => topic(s, id)?.[moc === 'BC2' ? 'ky_nhan_bc2' : 'ky_nhan_bc1']
const openReport = (s, id) => { const moc = dueReport(s, id); return moc && !received(s, id, moc) && !closedOn(s, moc, topic(s, id)) ? moc : undefined }

export const thucHien = {
  name: 'Thực hiện đề tài',
  tables: [
    topicTable,
    { title: 'Sổ theo dõi đề tài', roles: ['GVU', 'BCN', 'TBM', 'GV', 'SV'], rows: (s) => s.de_tai?.filter((t) => t.so_ngay_cap || t.giay_moi_ngay || t.tien_do_bo_sung || t.ket_qua_bo_mon), cols: [['Đề tài', 'ten_de_tai'], ['Ngày cấp sổ', 'so_ngay_cap'], ['Ngày gửi giấy mời', 'giay_moi_ngay'], ['Tiến độ bổ sung', 'tien_do_bo_sung'], ['Bộ môn kiểm tra', 'ket_qua_bo_mon']] },
    { title: 'Yêu cầu theo mốc', rows: (s) => s.yeu_cau_moc, cols: [['Đề tài', 'ma_de_tai'], ['Mốc', (r) => ({ DE_CUONG: 'Đề cương', TIEN_DO_1: 'Tiến độ 1', TIEN_DO_2: 'Tiến độ 2', BAO_CAO: 'Báo cáo hoàn chỉnh' })[r.moc]], ['Yêu cầu', 'noi_dung']] },
    { title: 'Sản phẩm đã nộp', kind: 'progress', rows: (s) => s.nop_san_pham_dot, cols: [['Đề tài', 'ma_de_tai'], ['Mốc', 'moc_tien_do'], ['Tuần', 'tuan_thu'], ['Báo cáo', 'tep_bao_cao_url'], ['Nhận xét', 'nhan_xet_gvhd'], ['Đánh giá', (r) => ({ DAT: 'Đạt', SUA_LAI: 'Sửa lại', KHONG_DAT: 'Không đạt' })[r.danh_gia] || '—'], ['Xác nhận', 'gvhd_xac_nhan_gate']] },
    { title: 'Yêu cầu đổi tên đề tài', kind: 'rename', rows: (s) => s.yeu_cau_doi_de_tai, cols: [['Tên cũ', 'ten_cu'], ['Tên mới', 'ten_moi'], ['Lý do', 'ly_do'], ['Trạng thái', 'trang_thai'], ['Lý do từ chối', 'ly_do_tu_choi']] },
  ],
  actions: [
    {
      title: 'Nộp nhật ký tiến độ và báo cáo BC1, BC2', submitLabel: 'Nộp bài',
      roles: ['SV'],
      path: (v) => `/topics/${v.id}/progress`,
      initial: (s, v) => ({ moc_tien_do: openReport(s, v.id) || 'TUAN_BM04' }),
      warn: (s, v) => {
        const moc = dueReport(s, v.id)
        const closed = moc && closedOn(s, moc, topic(s, v.id))
        const more = topic(s, v.id)?.yeu_cau_bo_sung_bc
        if (more) return `Giáo vụ Khoa yêu cầu bổ sung ${moc}: ${more}`
        return closed && !received(s, v.id, moc) ? `Đã hết hạn nộp ${moc} từ ${closed}. Muốn nộp ${moc}, hãy liên hệ Giáo vụ Khoa; ở đây chỉ còn nộp được tiến độ tuần.` : ''
      },
      fields: (s, v) => {
        const moc = openReport(s, v.id)
        return [pickTopic, Sel('moc_tien_do', 'Mốc', fixed([['TUAN_BM04', 'Nhật ký tiến độ tuần'], ...REPORTS.filter(([k]) => k === moc)])),
          F('tuan_thu', 'Tuần thứ (1–15)', { type: 'number', min: 1, max: 15 }), F('tep_bao_cao_url', 'Báo cáo'), Opt('tep_source_url', 'Mã nguồn')]
      },
      body: ({ id, ...v }, s) => ({ moc_tien_do: openReport(s, id) || 'TUAN_BM04', ...v }), // mốc chọn sẵn thì chưa có trong v
    },
    { title: 'Ghi yêu cầu theo mốc', when: (s) => myTopics(s).length > 0, submitLabel: 'Gửi yêu cầu', roles: ['GV'], path: (v) => `/topics/${v.id}/requirements`, fields: [pickMyTopic, Sel('moc', 'Mốc', fixed([['DE_CUONG', 'Đề cương'], ['TIEN_DO_1', 'Tiến độ 1'], ['TIEN_DO_2', 'Tiến độ 2'], ['BAO_CAO', 'Báo cáo hoàn chỉnh']])), F('noi_dung', 'Yêu cầu', { type: 'textarea' })], body: without('id') },
    { title: 'Xác nhận nhật ký tiến độ', submitLabel: 'Lưu đánh giá', roles: ['GV'], path: (v) => `/topics/${v.id}/gate`, fields: [pickMyTopic, Sel('danh_gia', 'Đánh giá', fixed([['DAT', 'Đạt'], ['SUA_LAI', 'Sửa lại'], ['KHONG_DAT', 'Không đạt']])), Opt('nhan_xet', 'Nhận xét', { type: 'textarea' })], body: without('id') },
    {
      title: 'Xét điều kiện dự báo cáo BC1, BC2', submitLabel: 'Gửi quyết định',
      roles: ['GV'],
      path: (v) => `/topics/${v.id}/gate`,
      fields: (s, v) => [pickMyTopic, approve(`Cho nhóm dự ${nextReport(s, v.id)}`, { yes: 'Đồng ý', no: 'Không đồng ý' }),
        ...(v.approve === '0' ? [Sel('khong_cho_du', 'Nhóm có được bổ sung rồi xét lại không', fixed([['false', 'Được bổ sung, xét lại sau'], ['true', `Không, điểm ${nextReport(s, v.id)} là 0`]]))] : []),
        Opt('nhan_xet', 'Nhận xét', { type: 'textarea' })],
      body: ({ id, khong_cho_du, ...v }, s) => ({ ...v, moc: nextReport(s, id), ...(v.approve === false && khong_cho_du === 'true' ? { khong_cho_du } : {}) }),
    },
    { title: 'Ghi sổ theo dõi đề tài', submitLabel: 'Lưu sổ', roles: ['GVU'], path: (v) => `/topics/${v.id}/logbook`, fields: [pickTopic, Opt('so_ngay_cap', 'Ngày cấp sổ theo dõi', { type: 'date' }), Opt('giay_moi_ngay', 'Ngày gửi giấy mời giảng viên', { type: 'date' }), Opt('tien_do_bo_sung', 'Tiến độ bổ sung (tuần 9)', { type: 'textarea' }), Opt('ket_qua_bo_mon', 'Kết quả bộ môn kiểm tra', { type: 'textarea' })], body: without('id') },
    { title: 'Tiếp nhận đăng ký báo cáo', submitLabel: 'Gửi kết quả', roles: ['GVU'], path: (v) => `/topics/${v.id}/gvu-bc`, fields: (_s, v) => [pickTopic, Sel('bc', 'Đợt báo cáo', fixed([['1', 'BC1'], ['2', 'BC2']])), approve('Kết quả kiểm tra', { yes: 'Đủ, tiếp nhận', no: 'Yêu cầu bổ sung' }), ...(v.approve === '0' ? [F('ly_do', 'Nội dung cần bổ sung', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Đề nghị đổi tên đề tài', submitLabel: 'Gửi đề nghị', roles: ['SV'], path: (v) => `/topics/${v.id}/rename`, fields: [pickTopic, F('ten_moi', 'Tên mới'), F('ly_do', 'Lý do', { type: 'textarea' })], body: without('id') },
    { title: 'Duyệt đổi tên đề tài', submitLabel: 'Gửi quyết định', roles: ['GV', 'BCN'], path: (v) => `/renames/${v.id}/decide`, fields: (_s, v) => [Sel('id', 'Yêu cầu', (s) => (s.yeu_cau_doi_de_tai || []).map((y) => [String(y.ma_yc), `${y.ten_moi} (${y.trang_thai})`])), approve(), ...(v.approve === '0' ? [F('ly_do', 'Lý do từ chối', { type: 'textarea' })] : [])], body: without('id') },
  ],
}
