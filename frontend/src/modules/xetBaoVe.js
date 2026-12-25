import { person, topic, students, label, lecturers, F, Opt, Sel, fixed, pickTopic, approve, without, empty, collect, perStudent, topicTable, candidateTable, reviewRounds } from './chung.js'

const withRole = (role) => (s) => (s.nguoi_dung || []).filter((u) => u.roles.includes(role)).map(label)
const yesNo = { yes: 'Đạt yêu cầu', no: 'Không đạt yêu cầu' }

// người hướng dẫn không phản biện đề tài của nhóm mình
const reviewers = (s, v) => {
  const gvhd = s.nhom_sv?.find((g) => g.ma_nhom === topic(s, v?.id)?.ma_nhom)?.ma_gvhd
  return lecturers(s).filter(([id]) => id !== gvhd)
}

// người đang đăng nhập là phản biện hay hướng dẫn của đề tài
const reviewKind = (s, id) => (topic(s, id)?.ma_gvpb === s.currentUserId ? 'BM08_GVPB' : 'BM07_GVHD')
const savedReview = (s, id) => {
  const n = s.nhan_xet_bm07_bm08?.find((x) => String(x.ma_de_tai) === String(id) && x.loai_phieu === reviewKind(s, id))
  if (!n) return {}
  const out = { noi_dung_nhan_xet: n.noi_dung_nhan_xet, cau_hoi: (n.cau_hoi_phan_bien || []).join('\n'), approve: n.ket_luan_cho_bao_ve ? '1' : '0' }
  for (const d of s.diem_hoc_phan_sv || []) {
    if (n.loai_phieu !== 'BM07_GVHD' || String(d.ma_de_tai) !== String(id)) continue
    if (d.a11_5 != null) out['a11:' + d.ma_sv] = d.a11_5
    if (d.a12_10 != null) out['a12:' + d.ma_sv] = d.a12_10
  }
  for (const d of s.diem_phan_bien_sv || []) if (d.ma_nx === n.ma_nx) out['pb:' + d.ma_sv] = d.diem_phan_bien
  return out
}

export const xetBaoVe = {
  name: 'Xét bảo vệ',
  tables: [
    { ...topicTable, roles: ['SV', 'GV', 'GVU'] },
    { ...topicTable, roles: ['TBM', 'BCN'], cols: [['Tên đề tài', 'ten_de_tai'], ['Trạng thái', 'trang_thai_de_tai'], ['Nhóm', 'ten_nhom'], ['GVHD', (r) => r.gvhd], ['Phản biện đã duyệt', 'ma_gvpb'], ['Phản biện đề xuất', 'ma_gvpb_de_xuat']] },
    { ...candidateTable, title: 'Điều kiện bảo vệ của sinh viên', roles: ['GVU'] },
    { title: 'Hồ sơ đăng ký bảo vệ', rows: (s) => s.ho_so_bao_ve_bm09, cols: [['Đề tài', 'ma_de_tai'], ['Báo cáo', 'bao_cao_url'], ['Mã nguồn', 'source_code_url'], ['Đủ điều kiện', 'du_dieu_kien_ho_so'], ['Cần bổ sung', 'yeu_cau_bo_sung']] },
    { title: 'Góp ý của giảng viên phản biện', rows: (s) => reviewRounds(s), cols: [['Đề tài', 'ma_de_tai'], ['Lần', 'phien_ban'], ['Cần sửa', 'gop_y'], ['Sinh viên trả lời', 'tra_loi'], ['Bản sửa', 'tep_url']] },
    { title: 'Phiếu nhận xét hướng dẫn & phản biện', rows: (s) => s.nhan_xet_bm07_bm08, cols: [['Đề tài', 'ma_de_tai'], ['Loại phiếu', 'loai_phieu'], ['Nội dung', 'noi_dung_nhan_xet'], ['Cho bảo vệ', 'ket_luan_cho_bao_ve']] },
  ],
  actions: [
    { title: 'Ghi nhận sức khỏe, kỷ luật, học phí', submitLabel: 'Lưu điều kiện', roles: ['GVU'], path: (v) => `/students/${v.id}/conditions`, fields: [Sel('id', 'Sinh viên', withRole('SV')), F('hoc_phi_ok', 'Học phí', { type: 'bool', ...yesNo }), F('ky_luat_ok', 'Kỷ luật', { type: 'bool', ...yesNo }), F('suc_khoe_ok', 'Sức khỏe', { type: 'bool', ...yesNo }), Opt('mon_bat_buoc_ok', 'Môn bắt buộc (để trống: giữ nguyên)', { type: 'select', options: fixed([['true', 'Đã học xong'], ['false', 'Còn thiếu']]) }), Opt('so_tc_tich_luy', 'Số tín chỉ tích lũy (để trống: giữ nguyên)', { type: 'number' })], body: (v) => Object.fromEntries(Object.entries(v).filter(([k, x]) => k !== 'id' && x !== '')) },
    { title: 'Đăng ký bảo vệ', submitLabel: 'Gửi đăng ký', roles: ['SV'], path: (v) => `/topics/${v.id}/register-defense`, fields: [pickTopic], body: empty },
    { title: 'Duyệt đơn đăng ký bảo vệ', submitLabel: 'Gửi quyết định', roles: ['GV'], path: (v) => `/topics/${v.id}/defense-permit`, fields: (_s, v) => [pickTopic, approve(), ...(v.approve === '0' ? [F('ly_do', 'Cần hoàn thiện những gì', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Nộp hồ sơ đăng ký bảo vệ', submitLabel: 'Nộp hồ sơ', roles: ['SV'], warn: (s, v) => { const x = s.ho_so_bao_ve_bm09?.find((h) => String(h.ma_de_tai) === String(v.id))?.yeu_cau_bo_sung; return x ? `Giáo vụ Khoa yêu cầu bổ sung: ${x}` : '' }, path: (v) => `/topics/${v.id}/bm09`, fields: [pickTopic, F('bm02_url', 'Phiếu thông tin đề tài'), F('bao_cao_url', 'Báo cáo'), F('tom_tat_url', 'Bản tóm tắt'), F('slide_url', 'Slide'), F('source_code_url', 'Mã nguồn')], body: without('id') },
    { title: 'Kiểm tra hồ sơ bảo vệ', submitLabel: 'Gửi kết quả', roles: ['GVU'], path: (v) => `/topics/${v.id}/bm09/verify`, fields: (_s, v) => [pickTopic, approve('Kết quả kiểm tra', { yes: 'Đủ hồ sơ', no: 'Yêu cầu bổ sung' }), ...(v.approve === '0' ? [F('ly_do', 'Nội dung cần bổ sung', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Kết luận không đủ điều kiện bảo vệ', submitLabel: 'Gửi kết luận', roles: ['GVU'], path: (v) => `/topics/${v.id}/ineligible`, confirm: 'Cả nhóm không được bảo vệ trong đợt này. Kết luận không rút lại được.', fields: [pickTopic, F('ly_do', 'Lý do', { type: 'textarea' })], body: without('id') },
    { title: 'Phân công phản biện', submitLabel: 'Gửi đề xuất', roles: ['TBM'], path: (v) => `/topics/${v.id}/gvpb`, fields: [pickTopic, Sel('ma_gv', 'Giảng viên phản biện', reviewers)], body: without('id') },
    { title: 'Duyệt phân công phản biện', submitLabel: 'Gửi quyết định', roles: ['BCN'], path: (v) => `/topics/${v.id}/gvpb`, warn: (s, v) => { const gv = topic(s, v.id)?.ma_gvpb_de_xuat; return gv ? `Bộ môn đề xuất: ${person(s, gv)}.` : '' }, fields: (s, v) => [pickTopic, approve('Quyết định', { yes: 'Duyệt', no: 'Trả lại' }), ...(v.approve === '0' ? [F('ly_do', 'Lý do trả lại', { type: 'textarea' })] : [])], body: without('id') },
    { title: 'Yêu cầu chỉnh sửa trước bảo vệ', submitLabel: 'Gửi yêu cầu', roles: ['GV'], path: (v) => `/topics/${v.id}/pb-feedback`, fields: [pickTopic, F('noi_dung', 'Nội dung cần sửa', { type: 'textarea' })], body: without('id') },
    { title: 'Nộp bản sửa theo góp ý phản biện', submitLabel: 'Nộp bản sửa', roles: ['SV'], path: (v) => `/topics/${v.id}/pb-response`, fields: [pickTopic, F('noi_dung', 'Trả lời góp ý', { type: 'textarea' }), F('tep_url', 'Bản đã sửa')], body: without('id') },
    {
      title: 'Lập phiếu nhận xét và chấm điểm', submitLabel: 'Lưu phiếu và điểm',
      roles: ['GV'],
      path: (v) => `/topics/${v.id}/reviews`,
      initial: (s, v) => savedReview(s, v.id),
      warn: (s, v) => {
        const text = `Bạn đang ghi phiếu của giảng viên ${reviewKind(s, v.id) === 'BM07_GVHD' ? 'hướng dẫn' : 'phản biện'}.`
        return (v.approve ?? savedReview(s, v.id).approve) === '0' ? `${text} Nếu kết luận không cho bảo vệ, cả nhóm nhận điểm bảo vệ 0 và không được bảo vệ.` : text
      },
      fields: (s, v) => {
        const guide = reviewKind(s, v.id) === 'BM07_GVHD'
        return [pickTopic, F('noi_dung_nhan_xet', 'Nhận xét', { type: 'textarea' }),
          Opt('cau_hoi', guide ? 'Câu hỏi (mỗi dòng một câu)' : 'Câu hỏi phản biện (mỗi dòng một câu, ít nhất 2 câu khi cho bảo vệ)', { type: 'textarea' }),
          approve('Kết luận', { yes: 'Cho bảo vệ', no: 'Không cho bảo vệ' }),
          ...(guide ? [...perStudent(s, v.id, 'a11:', 'Điểm quá trình (A11)'), ...perStudent(s, v.id, 'a12:', 'Điểm người hướng dẫn cho trước bảo vệ (A12)')] : perStudent(s, v.id, 'pb:', 'Điểm phản biện'))]
      },
      body: (given, s) => {
        const saved = savedReview(s, given.id) // phiếu đã lưu được điền sẵn, chỉ ô vừa sửa mới có trong given
        const v = { ...saved, ...given }
        return {
          loai_phieu: reviewKind(s, v.id), noi_dung_nhan_xet: v.noi_dung_nhan_xet, ket_luan_cho_bao_ve: given.approve ?? saved.approve === '1',
          cau_hoi_phan_bien: (v.cau_hoi || '').split('\n').filter(Boolean),
          diem_hd: Object.fromEntries(students(s, v.id).map((sv) => [sv, { a11: v['a11:' + sv], a12: v['a12:' + sv] }])), diem_pb: collect(v, 'pb:'),
        }
      },
    },
  ],
}
