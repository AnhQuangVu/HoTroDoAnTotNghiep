import { date } from '../labels.js'

const DEADLINES = [
  ['han_nop_don_bm01', 'Nộp đơn BM-01'], ['han_dang_ky_nhom', 'Đăng ký nhóm'], ['han_nop_de_cuong', 'Nộp đề cương'],
  ['han_doi_de_tai', 'Đổi đề tài'], ['han_nop_bc1', 'Báo cáo giữa kỳ (BC1)'], ['han_nop_bc2', 'Báo cáo chuyên môn (BC2)'],
  ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ'], ['han_bao_ve', 'Bảo vệ'], ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ'],
]

function Due({ days }) {
  if (days == null) return null
  if (days < 0) return <span className="badge red">Quá hạn {-days} ngày</span>
  if (days === 0) return <span className="badge red">Hết hạn hôm nay</span>
  return <span className={'badge ' + (days <= 7 ? 'amber' : 'slate')}>Còn {days} ngày</span>
}

export default function Overview({ state, todo, open }) {
  const dot = state.dot_do_an
  if (!dot) return null
  const today = new Date().toLocaleDateString('sv-SE') // dạng năm-tháng-ngày theo giờ máy
  const next = DEADLINES.find(([k]) => dot[k] && dot[k] >= today)?.[0]
  const stats = [
    ['Nhóm sinh viên', state.nhom_sv?.length],
    ['Đề tài', state.de_tai?.length],
    ['Hội đồng', state.hoi_dong?.length],
    ['Đơn BM-01', state.don_bm01?.length],
  ]
  return (
    <>
      <div className="stats">
        {stats.map(([label, n]) => <div className="stat" key={label}><b>{n ?? 0}</b><span>{label}</span></div>)}
      </div>
      <section className="card">
        <div className="card-head"><h2>Việc cần làm <span className="count">{todo.length}</span></h2></div>
        {todo.length === 0 ? <p className="blank">Không có việc nào đang chờ bạn.</p> : (
          <ul className="todo">
            {todo.map((x, i) => (
              <li key={i}>
                <span><b>{x.title}</b>{x.about && <small>{x.about}</small>}</span>
                <Due days={x.days} />
                <button className="btn small" onClick={() => open(x.module)}>Mở</button>
              </li>
            ))}
          </ul>
        )}
      </section>
      <section className="card">
        <div className="card-head">
          <h2>Đợt {dot.ma_dot}, năm học {dot.nam_hoc}</h2>
          <span className="muted">{date(dot.ngay_bat_dau)} đến {date(dot.ngay_ket_thuc)}</span>
        </div>
        <ol className="timeline">
          {DEADLINES.map(([key, label]) => (
            <li key={key} className={key === next ? 'next' : dot[key] && dot[key] < today ? 'past' : ''}>
              <span>{label}</span>
              <time>{dot[key] ? date(dot[key]) : 'Chưa đặt'}</time>
            </li>
          ))}
        </ol>
      </section>
    </>
  )
}
