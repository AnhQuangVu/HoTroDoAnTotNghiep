import { date } from '../labels.js'
import Due from '../due.jsx'
import { waitingFor } from '../rows.js'

const DEADLINES = [
  ['han_nop_don_bm01', 'Nộp đơn xét riêng'], ['han_dang_ky_nhom', 'Đăng ký nhóm'], ['han_nop_de_cuong', 'Nộp đề cương'],
  ['han_nop_bc1', 'Báo cáo giữa kỳ (BC1)'], ['han_doi_de_tai', 'Đổi đề tài'], ['han_nop_bc2', 'Báo cáo chuyên môn (BC2)'],
  ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'], ['han_bao_ve', 'Bảo vệ'], ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ'],
]

// mốc nào làm ở phân hệ nào
const MODULE = {
  han_nop_don_bm01: 'Đăng ký đề tài', han_dang_ky_nhom: 'Đăng ký đề tài', han_nop_de_cuong: 'Đăng ký đề tài', han_doi_de_tai: 'Thực hiện đề tài',
  han_nop_bc1: 'Thực hiện đề tài', han_nop_bc2: 'Thực hiện đề tài', han_nop_ho_so_bv: 'Xét bảo vệ', han_bao_ve: 'Hội đồng', han_chinh_sua_bm11: 'Điểm',
}

export default function Overview({ state, todo, open, editDeadlines }) {
  const dot = state.dot_do_an
  if (!dot) return null
  const today = new Date().toLocaleDateString('sv-SE') // dạng năm-tháng-ngày theo giờ máy
  const next = DEADLINES.find(([k]) => dot[k] && dot[k] >= today)?.[0]
  // sinh viên không có việc thì cần biết đang chờ ai
  // đề tài đợt trước đã xong chỉ để xem lại, không tính là việc đang làm
  const running = state.de_tai?.filter((t) => !t.da_xong)
  const done = new Set(state.de_tai?.filter((t) => t.da_xong).map((t) => t.ma_nhom))
  const [group, topic] = [state.nhom_sv?.find((g) => !done.has(g.ma_nhom)), running?.[0]]
  const waiting = state.activeRole !== 'SV' ? '' : topic ? waitingFor(state, topic)
    : !group ? 'Giáo vụ Khoa lập nhóm' : !group.ma_gvhd ? 'Khoa phân công giảng viên hướng dẫn' : ''
  const carried = (state.nhom_sv || []).filter((g) => !done.has(g.ma_nhom) && state.dot_cu?.some((d) => d.ma_dot === g.ma_dot)).length
  const stats = [
    ['Nhóm sinh viên', state.nhom_sv?.length],
    ['Đề tài', state.de_tai?.length],
    ['Hội đồng', state.hoi_dong?.length],
    ['Đơn xét riêng', state.don_bm01?.length],
  ]
  return (
    <>
      <div className="stats">
        {stats.map(([label, n]) => <div className="stat" key={label}><b>{n ?? 0}</b><span>{label}</span></div>)}
      </div>
      <section className="card">
        <div className="card-head"><h2>Việc cần làm <span className="count">{todo.length}</span></h2></div>
        {todo.length === 0 ? <p className="blank">Không có việc nào đang chờ bạn.{waiting && <><br /><b>Đang chờ {waiting}.</b></>}</p> : (
          <ul className="todo">
            {todo.map((x, i) => (
              <li key={i}>
                <span><b>{x.title}</b>{x.about && <small>{x.about}</small>}
                  {x.closed && <small>Đã hết hạn từ {x.closed}, hệ thống không nhận nữa. Hãy liên hệ Giáo vụ Khoa.</small>}</span>
                <Due days={x.days} />
                {!x.closed && <button className="btn small" onClick={() => open(x.module, x.focus)}>Mở</button>}
              </li>
            ))}
          </ul>
        )}
      </section>
      <section className="card">
        <div className="card-head">
          <h2>Đợt {dot.ma_dot}, năm học {dot.nam_hoc}</h2>
          <span className="muted">{date(dot.ngay_bat_dau)} đến {date(dot.ngay_ket_thuc)}</span>
          {editDeadlines}
        </div>
        {carried > 0 && <p className="muted note">Còn {carried} đề tài của đợt trước ({state.dot_cu.map((d) => d.ma_dot).join(', ')}) chưa xong, vẫn hiện để làm tiếp. Hạn của các đề tài này tính theo đợt của chúng.</p>}
        <ol className="timeline">
          {DEADLINES.map(([key, label]) => (
            <li key={key} className={key === next ? 'next' : dot[key] && dot[key] < today ? 'past' : ''}>
              <button type="button" onClick={() => open(MODULE[key])}>{label}</button>
              <time>{dot[key] ? date(dot[key]) : 'Chưa đặt'}</time>
            </li>
          ))}
        </ol>
      </section>
    </>
  )
}
