import TopicDetail from '../detail.jsx'
import Due from '../due.jsx'
import { badge, date } from '../labels.js'
import { rank } from '../rows.js'

const REGISTRATION = 'Đăng ký đề tài'
const PROGRESS = 'Thực hiện đề tài'
const REVIEW = 'Xét bảo vệ'
const COUNCIL = 'Hội đồng'

const DEADLINES = [
  ['han_nop_don_bm01', 'Nộp đơn điều chỉnh', REGISTRATION],
  ['han_dang_ky_nhom', 'Đăng ký nhóm', REGISTRATION],
  ['han_nop_de_cuong', 'Nộp đề cương', REGISTRATION],
  ['han_doi_de_tai', 'Đổi đề tài', REGISTRATION],
  ['han_nop_bc1', 'Báo cáo giữa kỳ (BC1)', PROGRESS],
  ['han_nop_bc2', 'Báo cáo chuyên môn (BC2)', PROGRESS],
  ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ', REVIEW],
  ['han_bao_ve', 'Bảo vệ', COUNCIL],
  ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ', 'Điểm'],
]

const STAGES = ['Đăng ký', 'Thực hiện', 'Xét bảo vệ', 'Bảo vệ']

function StudentProgress({ topic }) {
  const status = topic?.trang_thai_de_tai
  const level = rank(topic)
  const complete = status === 'HOAN_THANH_LUU_CHIEU'
  const current = level < 2 ? 0 : level < 4 ? 1 : level === 4 || status === 'KHONG_DU_DK' ? 2 : 3
  const stopped = status === 'KHONG_DU_DK' || status === 'KHONG_DAT'

  return (
    <section className="card dashboard-card">
      <div className="card-head">
        <h2>Tiến độ đồ án</h2>
        <span className="muted">{complete ? 'Đã hoàn thành' : `Giai đoạn ${current + 1} / ${STAGES.length}`}</span>
      </div>
      <ol className="dashboard-stages">
        {STAGES.map((stage, i) => {
          const done = complete || i < current
          const active = !done && i === current
          const statusText = done ? 'Hoàn thành' : active ? (stopped ? badge(status)[0] : 'Đang ở giai đoạn này') : 'Sắp tới'
          return (
            <li key={stage} className={done ? 'done' : active ? 'current' : undefined} aria-current={active ? 'step' : undefined}>
              <span aria-hidden="true" className="stage-marker">{done ? '✓' : i + 1}</span>
              <b>{stage}</b><small>{statusText}</small>
            </li>
          )
        })}
      </ol>
    </section>
  )
}

function DeadlineCard({ cohort, destinations, open, editDeadlines }) {
  const today = new Date().toLocaleDateString('sv-SE')
  const deadlines = DEADLINES.map(([key, title, module]) => ({ key, title, module, due: cohort[key] }))
  const upcoming = deadlines.filter(({ due }) => due && due >= today)
    .sort((a, b) => a.due.localeCompare(b.due)).slice(0, 3)
  const remaining = deadlines.filter((deadline) => !upcoming.includes(deadline))

  const list = (items) => (
    <ul className="dashboard-dates">
      {items.map(({ key, title, module, due }) => (
        <li key={key}>
          {due ? (
            <time dateTime={due} aria-label={date(due)}><b>{due.slice(8, 10)}</b><small>Thg {due.slice(5, 7)}</small></time>
          ) : <span className="date-none">—</span>}
          <div>
            {destinations.includes(module) ? <button type="button" className="link" onClick={() => open(module)}>{title}</button> : <b>{title}</b>}
            <small>{due ? date(due) : 'Chưa đặt'}</small>
          </div>
        </li>
      ))}
    </ul>
  )

  return (
    <section className="card dashboard-card">
      <div className="card-head"><h2>Mốc sắp tới</h2>{editDeadlines}</div>
      {upcoming.length ? list(upcoming) : <p className="blank">Chưa có mốc sắp tới.</p>}
      <details className="dashboard-more">
        <summary>{upcoming.length ? 'Xem các mốc còn lại' : 'Xem tất cả mốc hạn'}</summary>
        {list(remaining)}
      </details>
    </section>
  )
}

function StudentTopic({ topic, state }) {
  const status = badge(topic?.trang_thai_de_tai)
  return (
    <section className="card dashboard-card">
      <div className="card-head">
        <h2>Đề tài của tôi</h2>
        {status && <span className={'badge ' + status[1]}>{status[0]}</span>}
      </div>
      {topic ? (
        <div className="dashboard-topic">
          <TopicDetail topic={topic} state={state} />
          <small>Giảng viên hướng dẫn · {topic.gvhd || 'Chưa phân công'}</small>
        </div>
      ) : <p className="blank">Bạn chưa có đề tài trong đợt này.</p>}
    </section>
  )
}

export default function Overview({ state, todo, taskAction, destinations, open, editDeadlines }) {
  const cohort = state.dot_do_an
  if (!cohort) return <p className="card blank">Chưa có đợt đồ án đang mở.</p>

  const student = state.activeRole === 'SV'
  const topic = state.de_tai?.[0]
  const next = todo[0]
  const stats = [
    ['Nhóm sinh viên', state.nhom_sv?.length],
    ['Đề tài', state.de_tai?.length],
    ['Hội đồng', state.hoi_dong?.length],
    ['Đơn điều chỉnh', state.don_bm01?.length],
  ]

  return (
    <div className="dashboard">
      <div className="dashboard-cohort">
        <b>Đợt {cohort.ma_dot} · Năm học {cohort.nam_hoc}</b>
        <span>{date(cohort.ngay_bat_dau)} – {date(cohort.ngay_ket_thuc)}</span>
      </div>
      {next && (
        <section className="dashboard-hero">
          <div>
            <p className="hero-kicker">Việc cần làm tiếp theo</p>
            <h2>{next.title}</h2>
            {next.about && <p className="hero-context">{next.about}</p>}
            <div className="task-action">{taskAction(next, true)}</div>
          </div>
          {next.due && (
            <div className="hero-deadline">
              <Due days={next.days} />
              <time dateTime={next.due}>{date(next.due)}</time>
              <small>Hạn thực hiện</small>
            </div>
          )}
        </section>
      )}
      {!student && (
        <div className="stats">
          {stats.map(([label, n]) => <div className="stat" key={label}><b>{n ?? 0}</b><span>{label}</span></div>)}
        </div>
      )}
      <div className="dashboard-grid">
        <div className="dashboard-column">
          {student && <StudentProgress topic={topic} />}
          <section className="card dashboard-card">
            <div className="card-head"><h2>Việc cần làm <span className="count">{todo.length}</span></h2></div>
            {todo.length ? (
              <ul className="todo">
                {todo.map((task) => (
                  <li key={task.key}>
                    <span><b>{task.title}</b><small>{[task.about, task.due && date(task.due)].filter(Boolean).join(' · ')}</small></span>
                    <Due days={task.days} />
                    {taskAction(task, false)}
                  </li>
                ))}
              </ul>
            ) : <p className="blank">Không có việc nào đang chờ bạn.</p>}
          </section>
        </div>
        <div className="dashboard-column">
          <DeadlineCard cohort={cohort} destinations={destinations} open={open} editDeadlines={editDeadlines} />
          {student && <StudentTopic topic={topic} state={state} />}
        </div>
      </div>
    </div>
  )
}
