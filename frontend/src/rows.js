// Thao tác gắn vào từng dòng: nút chỉ hiện khi dòng đó đúng giai đoạn và đúng người.
// Máy chủ vẫn kiểm tra lại mọi điều kiện; phần này chỉ để người dùng không phải chọn nhầm.

// Thứ hạng giai đoạn của đề tài, khớp với TopicRules ở máy chủ.
const RANK = {
  CHO_SUA_DE_CUONG: 1, MOI_DANG_KY: 1, CHO_KHOA_DUYET: 1, DA_PHAN_GVHD: 2, DANG_THUC_HIEN: 2, DU_DK_BC1: 2, DA_CHAM_BC1: 3,
  DU_DK_BC2: 3, DA_CHAM_BC2: 4, DU_DK_BAO_VE: 5, KHONG_DU_DK: 5, DA_BAO_VE_CHO_SUA: 6, CHO_BAO_VE_LAI: 6, KHONG_DAT: 7, HOAN_THANH_LUU_CHIEU: 7,
}
export const rank = (t) => RANK[t?.trang_thai_de_tai] || 0

const groupOf = (s, t) => s.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)
const supervises = (s, t) => groupOf(s, t)?.ma_gvhd === s.currentUserId
const dossier = (s, t) => s.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === t.ma_de_tai)
const council = (s, id) => s.hoi_dong?.find((h) => h.ma_hd === id)
const minutes = (s, p) => s.bien_ban_hoi_dong?.find((b) => b.ma_hd === p.ma_hd && b.ma_de_tai === p.ma_de_tai)
const bm11Of = (s, t) => s.xac_nhan_chinh_sua_bm11?.find((x) => x.ma_de_tai === t.ma_de_tai)
const secretaryOf = (s, maDeTai) => s.phan_bo_de_tai_hoi_dong?.some((p) => p.ma_de_tai === maDeTai
  && council(s, p.ma_hd)?.thanh_vien.some((m) => m.ma_gv === s.currentUserId && m.vai_tro_hd === 'THU_KY'))

// đề tài còn được chấm ở từng loại hội đồng, khớp với máy chủ
const OPEN = {
  BC1: ['DU_DK_BC1', 'DA_CHAM_BC1'], BC2: ['DU_DK_BC2', 'DA_CHAM_BC2'],
  BAO_VE: ['DU_DK_BAO_VE', 'CHO_BAO_VE_LAI', 'DA_BAO_VE_CHO_SUA', 'KHONG_DAT'],
}
const openSlot = (s, p) => {
  const h = council(s, p.ma_hd)
  const t = s.de_tai?.find((d) => d.ma_de_tai === p.ma_de_tai)
  return ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(h?.trang_thai) && OPEN[h.loai_hd].includes(t?.trang_thai_de_tai) && !minutes(s, p)?.ky_chu_tich
}
const seatOf = (s, p) => council(s, p.ma_hd)?.thanh_vien.find((m) => m.ma_gv === s.currentUserId)?.vai_tro_hd
export const FINAL = ['DA_BAO_VE_CHO_SUA', 'CHO_BAO_VE_LAI', 'KHONG_DAT', 'KHONG_DU_DK']

const topic = (label, when) => ({ on: 'topic', label, preset: (t) => ({ id: String(t.ma_de_tai) }), when })
const byId = (on, field, label, when) => ({ on, label, preset: (r) => ({ id: String(r[field]) }), when })
const slot = (label, when) => ({ on: 'slot', label, preset: (p) => ({ hd: String(p.ma_hd), topic: String(p.ma_de_tai) }), when })
const user = (label) => byId('user', 'ma_nd', label, () => true)

// Khóa là tiêu đề thao tác trong modules.js
export const ROW_ACTIONS = {
  'Cập nhật hồ sơ': user('Sửa'),
  'Phân vai trò': user('Vai trò'),
  'Khóa hoặc mở khóa tài khoản': user('Khóa/Mở'),
  'Đặt lại mật khẩu': user('Mật khẩu'),

  'Rà soát điều kiện tham gia': byId('candidate', 'ma_nd', 'Rà soát', (u) => ['CHO_RA_SOAT', 'DU_DK', 'KHONG_DU_DK'].includes(u.dk_trang_thai)),
  'Duyệt sinh viên đủ điều kiện': { on: 'candidate', label: 'Duyệt', preset: (u) => ({ ma_sv: u.ma_nd }), when: (u) => u.dk_trang_thai === 'DU_DK' },
  'Ghi nhận sức khỏe, kỷ luật, học phí': byId('candidate', 'ma_nd', 'Điều kiện bảo vệ', () => true),
  'Phê duyệt đề tài': topic('Phê duyệt', (t) => t.trang_thai_de_tai === 'CHO_KHOA_DUYET'),

  'Duyệt đơn xin điều chỉnh đăng ký': byId('bm01', 'ma_bm01', 'Duyệt', (d, s) => (s.activeRole === 'GV'
    ? d.trang_thai === 'CHO_GV' && d.ma_gvhd_du_kien === s.currentUserId
    : ['CHO_GV', 'CHO_DUYET'].includes(d.trang_thai))),
  'Rời nhóm hoặc gỡ thành viên': byId('group', 'ma_nhom', 'Gỡ thành viên', (g, s) => rank(s.de_tai?.find((t) => t.ma_nhom === g.ma_nhom)) <= 1),
  'Thêm thành viên vào nhóm': byId('group', 'ma_nhom', 'Thêm SV', (g, s) => rank(s.de_tai?.find((t) => t.ma_nhom === g.ma_nhom)) <= 1),
  'Đổi nhóm trưởng': byId('group', 'ma_nhom', 'Đổi nhóm trưởng', () => true),
  'Phân công giảng viên hướng dẫn': byId('group', 'ma_nhom', 'Phân công GVHD', () => true),
  'Duyệt phân công GVHD': byId('group', 'ma_nhom', 'Duyệt GVHD', (g) => !!g.ma_gvhd_de_xuat),
  'Duyệt đề cương': topic('Duyệt đề cương', (t, s) => t.trang_thai_de_tai === 'MOI_DANG_KY' && supervises(s, t)),
  'Nộp lại đề cương': topic('Nộp lại đề cương', (t) => t.trang_thai_de_tai === 'CHO_SUA_DE_CUONG'),
  'Xin đổi tên đề tài': topic('Đổi tên', (t) => rank(t) >= 2 && rank(t) <= 3),
  'Duyệt đổi tên đề tài': byId('rename', 'ma_yc', 'Duyệt', (y, s) => y.trang_thai === (s.activeRole === 'GV' ? 'CHO_GVHD' : 'CHO_KHOA')),

  'Nộp tiến độ, BC1, BC2': topic('Nộp bài', (t) => rank(t) >= 2 && rank(t) <= 3),
  'Đánh giá bài tiến độ mới nộp': { on: 'progress', label: 'Đánh giá', preset: (r) => ({ id: String(r.ma_de_tai) }), when: (r, s) => s.activeRole === 'GV' && supervises(s, s.de_tai?.find((t) => t.ma_de_tai === r.ma_de_tai)) },
  'Xác nhận tiến độ, xét dự BC1 và BC2': topic('Xác nhận / xét', (t, s) => supervises(s, t) && rank(t) >= 2 && rank(t) <= 3),
  'Ghi sổ theo dõi đề tài': topic('Ghi sổ', (t) => rank(t) >= 2 && rank(t) <= 5),
  'Giáo vụ ký nhận hồ sơ báo cáo': topic('Ký nhận', (t, s) => s.nop_san_pham_dot?.some((n) => n.ma_de_tai === t.ma_de_tai
    && ((n.moc_tien_do === 'BC1' && !t.ky_nhan_bc1) || (n.moc_tien_do === 'BC2' && !t.ky_nhan_bc2)))),

  'Đăng ký bảo vệ': topic('Đăng ký bảo vệ', (t) => rank(t) === 4 && !t.dk_bao_ve_qt10),
  'Giảng viên cho phép bảo vệ': topic('Cho phép bảo vệ', (t, s) => supervises(s, t) && t.dk_bao_ve_qt10 === 1),
  'Nộp hồ sơ đăng ký bảo vệ': topic('Nộp hồ sơ', (t, s) => rank(t) === 4 && t.dk_bao_ve_qt10 === 2 && !dossier(s, t)?.du_dieu_kien_ho_so),
  'Giáo vụ xác nhận hồ sơ': topic('Xác nhận hồ sơ', (t, s) => rank(t) === 4 && !!dossier(s, t) && !dossier(s, t).du_dieu_kien_ho_so),
  'Phân công phản biện': topic('Phân công phản biện', (t, s) => !!dossier(s, t)?.du_dieu_kien_ho_so && rank(t) >= 4 && rank(t) <= 5),
  'Trả lại đề xuất phản biện': topic('Trả lại', (t) => !!t.ma_gvpb_de_xuat && t.ma_gvpb_de_xuat !== t.ma_gvpb && rank(t) >= 4 && rank(t) <= 5),
  'Góp ý yêu cầu chỉnh sửa': topic('Góp ý sửa', (t, s) => t.ma_gvpb === s.currentUserId && rank(t) >= 4 && rank(t) <= 5
    && !s.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === t.ma_de_tai && n.loai_phieu === 'BM08_GVPB')),
  'Nộp bản sửa theo góp ý phản biện': topic('Nộp bản sửa', (t) => !!t.pb_yeu_cau_sua && rank(t) >= 4 && rank(t) <= 5),
  'Lập phiếu nhận xét và chấm điểm': topic('Nhận xét', (t, s) => !!dossier(s, t)?.du_dieu_kien_ho_so && rank(t) >= 4 && rank(t) <= 5
    && (supervises(s, t) || t.ma_gvpb === s.currentUserId)),

  'Thay đổi thành viên hội đồng': byId('council', 'ma_hd', 'Đổi thành viên', () => true),
  'Phê duyệt hội đồng': byId('council', 'ma_hd', 'Phê duyệt', (h) => h.trang_thai === 'CHO_PHE_DUYET'),
  'Xếp phòng': byId('council', 'ma_hd', 'Xếp phòng', (h) => ['CHO_XEP_PHONG', 'CHO_PHE_DUYET', 'DA_DUYET_CHO_CONG_BO', 'DA_CONG_BO'].includes(h.trang_thai)),
  'Công bố lịch hội đồng': byId('council', 'ma_hd', 'Công bố', (h) => h.trang_thai === 'DA_DUYET_CHO_CONG_BO'),
  'Phiếu chấm của tôi': slot('Chấm điểm', (p, s) => ['CHU_TICH', 'UY_VIEN'].includes(seatOf(s, p)) && openSlot(s, p)
    && !supervises(s, s.de_tai.find((t) => t.ma_de_tai === p.ma_de_tai))),
  'Thư ký nhập điểm và biên bản': slot('Nhập điểm', (p, s) => seatOf(s, p) === 'THU_KY' && openSlot(s, p)),
  'Ký xác nhận biên bản hội đồng': slot('Ký xác nhận', (p, s) => seatOf(s, p) === 'CHU_TICH' && !!minutes(s, p) && !minutes(s, p).ky_chu_tich),
  'Giáo vụ đối chiếu biên bản': slot('Đối chiếu', (p, s) => !!minutes(s, p)?.ky_chu_tich && !minutes(s, p).giao_vu_doi_chieu_ban_cung),
  'Hoãn bảo vệ': slot('Hoãn', (p, s) => council(s, p.ma_hd)?.loai_hd === 'BAO_VE' && !minutes(s, p)),

  'Nộp bản chỉnh sửa sau bảo vệ': topic('Nộp bản sửa', (t) => t.trang_thai_de_tai === 'DA_BAO_VE_CHO_SUA'),
  'Ký xác nhận chỉnh sửa sau bảo vệ': byId('bm11', 'ma_bm11', 'Ký xác nhận', (x, s) => {
    if (s.activeRole === 'GVU') return !x.giao_vu_nhan_luu_chieu
    const t = s.de_tai?.find((d) => d.ma_de_tai === x.ma_de_tai)
    return (!x.xac_nhan_gvhd && !!t && supervises(s, t)) || (!x.xac_nhan_thu_ky_hd && secretaryOf(s, x.ma_de_tai))
  }),
  'Khóa sổ học phần': topic('Khóa sổ', (t, s) => {
    const list = s.diem_hoc_phan_sv?.filter((d) => d.ma_de_tai === t.ma_de_tai) || []
    if (!FINAL.includes(t.trang_thai_de_tai) || !list.some((d) => !d.da_khoa_so_hoc_phan) || !list.every((d) => d.bcn_ky_duyet)) return false
    const x = bm11Of(s, t)
    return t.trang_thai_de_tai !== 'DA_BAO_VE_CHO_SUA' || !!(x?.xac_nhan_gvhd && x.xac_nhan_thu_ky_hd && x.giao_vu_nhan_luu_chieu)
  }),
}
