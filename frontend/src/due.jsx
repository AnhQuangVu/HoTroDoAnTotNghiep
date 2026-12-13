// Đếm ngược hạn: dùng ở Việc cần làm và cạnh trạng thái đề tài.
const DAY = 86400000
const NEXT = {
  MOI_DANG_KY: 'han_nop_de_cuong', CHO_SUA_DE_CUONG: 'han_nop_de_cuong', DANG_THUC_HIEN: 'han_nop_bc1', DU_DK_BC1: 'han_nop_bc1',
  DA_CHAM_BC1: 'han_nop_bc2', DU_DK_BC2: 'han_nop_bc2', DA_CHAM_BC2: 'han_nop_ho_so_bv', DU_DK_BAO_VE: 'han_bao_ve',
  DA_BAO_VE_CHO_SUA: 'han_chinh_sua_bm11',
}

export const daysUntil = (due) => (due ? Math.round((Date.parse(due) - Date.parse(new Date().toLocaleDateString('sv-SE'))) / DAY) : null)
export const nextDays = (state, status) => daysUntil(state.dot_do_an?.[NEXT[status]])

export default function Due({ days }) {
  if (days == null) return null
  if (days < 0) return <span className="badge red">Quá hạn {-days} ngày</span>
  if (days === 0) return <span className="badge red">Hết hạn hôm nay</span>
  return <span className={'badge ' + (days <= 7 ? 'amber' : 'slate')}>Còn {days} ngày</span>
}
