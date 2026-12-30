import TopicDetail from '../detail.jsx'
import Calendar from '../calendar.jsx'
import Icon, { IconButton } from '../icon.jsx'
import { PanelSlot } from '../panel.jsx'
import Due from '../due.jsx'
import { badge, date } from '../labels.js'
import { canPetition } from '../modules/dangKy.js'
import { myCase, oldCohort, rank, shortNote, waitingFor } from '../rows.js'

const REGISTRATION = 'Đăng ký đề tài'
const PROGRESS = 'Thực hiện đề tài'
const REVIEW = 'Xét bảo vệ'
const COUNCIL = 'Hội đồng'

const DEADLINES = [
  ['han_nop_don_bm01', 'Nộp đơn xét riêng', REGISTRATION],
  ['han_dang_ky_nhom', 'Đăng ký nhóm', REGISTRATION],
  ['han_nop_de_cuong', 'Nộp đề cương', REGISTRATION],
  ['han_nop_bc1', 'Báo cáo giữa kỳ (BC1)', PROGRESS],
  ['han_doi_de_tai', 'Đổi đề tài', PROGRESS],
  ['han_nop_bc2', 'Báo cáo chuyên môn (BC2)', PROGRESS],
  ['han_nop_ho_so_bv', 'Nộp hồ sơ bảo vệ', REVIEW],
  ['han_bao_ve', 'Bảo vệ', COUNCIL],
  ['han_chinh_sua_bm11', 'Chỉnh sửa sau bảo vệ', 'Điểm'],
]

// Ba giai đoạn sinh viên đi qua, mỗi bước kèm trạng thái đề tài khi bước đó đang diễn ra hoặc đã xong
const STAGES = [
  ['Tiến độ và chuyên môn', PROGRESS, [['Lập nhóm', 0], ['Đề cương', 1], ['BC1 · tiến độ', 2], ['BC2 · chuyên môn', 3]]],
  ['Hồ sơ trình bày', REVIEW, [['Đăng ký bảo vệ', 4], ['Nộp hồ sơ', 5], ['Phản biện', 6]]],
  ['Bảo vệ', 'Điểm', [['Buổi bảo vệ', 7], ['Chỉnh sửa', 8], ['Lưu chiểu', 9]]],
]
// bước đang làm của nhóm, tính từ dữ liệu đang có
function stepOf(topic, state) {
  if (!topic) return 0
  const status = topic.trang_thai_de_tai, level = rank(topic)
  if (['XONG', 'CHO_KHOA_SO'].includes(myCase(state, topic))) return 10
  if (myCase(state, topic)) return 7 // chưa bảo vệ xong dù cả nhóm đã sang bước sau
  if (status === 'HOAN_THANH_LUU_CHIEU') return 10
  if (status === 'KHONG_DAT' || status === 'CHO_BAO_VE_LAI') return 7
  if (level < 2) return 1
  if (level < 4) return level
  const h = state.ho_so_bao_ve_bm09?.find((x) => x.ma_de_tai === topic.ma_de_tai)
  if (level === 4) return topic.dk_bao_ve_qt10 !== 2 ? 4 : h?.du_dieu_kien_ho_so ? 6 : 5
  if (status === 'KHONG_DU_DK') return h?.du_dieu_kien_ho_so ? 6 : 5
  if (level === 5) return 7
  return state.xac_nhan_chinh_sua_bm11?.some((x) => x.ma_de_tai === topic.ma_de_tai && x.xac_nhan_gvhd && x.xac_nhan_thu_ky_hd) ? 9 : 8
}

// kết quả riêng của sinh viên khi khác với cả nhóm
const MY_CASE = { HOAN: ['Bạn được hoãn bảo vệ', 'amber'], CHO_KY: ['Đã bảo vệ, chờ ký biên bản', 'amber'], CHO_KHOA_SO: ['Đã bảo vệ, chờ khóa sổ', 'amber'], LAN_2: ['Bạn chưa đạt, chờ bảo vệ lần 2', 'amber'], XONG: ['Bạn đã hoàn thành', 'green'], KHONG_DAT: ['Bạn không đạt', 'red'] }

// chưa có nhóm: đang chờ bước nào tùy kết quả rà soát điều kiện
export function beforeGroup(state) {
  const me = state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)
  const petition = state.don_bm01?.find((d) => d.ma_sv === state.currentUserId)?.trang_thai
  if (me?.dk_ma_dot === state.dot_do_an?.ma_dot) {
    if (me?.dk_trang_thai === 'THOI_LAM') return ''
    if (petition === 'DA_DUYET' || me?.dk_trang_thai === 'DA_DUYET') return 'Giáo vụ Khoa lập nhóm'
    if (me?.dk_trang_thai === 'DU_DK') return 'Khoa duyệt danh sách đủ điều kiện'
    if (['CHO_DUYET', 'CHO_GV'].includes(petition)) return 'Khoa duyệt đơn xét riêng của bạn'
    if (me?.dk_trang_thai === 'KHONG_DU_DK') return ''
    if (me?.dk_trang_thai === 'CHO_RA_SOAT') return 'Giáo vụ Khoa rà soát điều kiện làm đồ án'
  }
  if (petition === 'DA_DUYET') return 'Giáo vụ Khoa lập nhóm'
  return ['CHO_DUYET', 'CHO_GV'].includes(petition) ? 'Khoa duyệt đơn xét riêng của bạn' : ''
}
/** Không có trong danh sách của đợt này: đã học xong, đã thôi hoặc chưa đăng ký. */
const outside = (state) => state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)?.dk_ma_dot !== state.dot_do_an?.ma_dot && !beforeGroup(state)
export const stoppedNote = (state) => {
  const me = state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)
  if (outside(state)) return state.diem_hoc_phan_sv?.some((d) => d.ket_qua_bao_ve === 'DAT') ? 'Bạn đã bảo vệ đạt ở đợt trước nên không cần đăng ký đợt này.'
    : `Bạn chưa có trong danh sách đăng ký của đợt này. Muốn ${state.de_tai?.length || me?.dk_ma_dot ? 'làm lại' : 'làm đồ án'}, bạn điền form đăng ký của Khoa hoặc liên hệ Giáo vụ Khoa.`
  if (me?.dk_ma_dot !== state.dot_do_an?.ma_dot) return ''
  if (me.dk_trang_thai === 'THOI_LAM') return 'Giáo vụ Khoa đã ghi nhận bạn thôi làm đồ án trong đợt này. Nếu có nhầm lẫn, hãy liên hệ Giáo vụ Khoa.'
  if (me.dk_trang_thai !== 'KHONG_DU_DK' || beforeGroup(state)) return ''
  return `Bạn chưa đủ điều kiện làm đồ án${me.dk_ghi_chu ? `: ${me.dk_ghi_chu}` : ''}. ${state.don_bm01?.some((d) => d.trang_thai === 'TU_CHOI') ? 'Đơn xét riêng của bạn không được duyệt.'
    : canPetition(state) ? 'Bạn có thể nộp đơn xét riêng.' : 'Đã hết hạn nộp đơn xét riêng.'} Hãy liên hệ Giáo vụ Khoa nếu cần.`
}

function StudentProgress({ topic, state, open, waiting, stoppedText }) {
  const at = stepOf(topic, state)
  const out = !topic && !!stoppedText && outside(state)
  const quit = !!stoppedText && !out && state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)?.dk_trang_thai === 'THOI_LAM'
  const mine = topic && myCase(state, topic)
  const status = MY_CASE[mine] || badge(topic?.trang_thai_de_tai)
  const stopped = mine === 'KHONG_DAT' || ['KHONG_DU_DK', 'KHONG_DAT'].includes(topic?.trang_thai_de_tai)
  return (
    <>
      <section className="card dashboard-card">
        <div className="card-head">
          <div>{topic ? <h2><TopicDetail topic={topic} state={state} /></h2> : <h2>{out ? 'Bạn không tham gia đợt này' : quit ? 'Bạn đã thôi làm đồ án trong đợt này' : 'Bạn chưa có đề tài trong đợt này'}</h2>}
            {topic && <small className="muted">{oldCohort(state, topic) && `Đợt trước (${oldCohort(state, topic)}) · `}Hướng dẫn: {topic.gvhd || 'chưa phân công'}</small>}</div>
          {status && <span className={'badge ' + status[1]}>{status[0]}</span>}
        </div>
        {waiting && <p className="note muted">Đang chờ {waiting}.</p>}
        {(mine === 'KHONG_DAT' || topic?.trang_thai_de_tai === 'KHONG_DAT') && <p className="warning">Bạn không đạt trong đợt này. Bạn đăng ký làm lại vào đợt sau.</p>}
        {stoppedText && <p className={out ? 'note' : 'warning'}>{stoppedText}</p>}
        {!quit && !out && <ol className="stages">
          {STAGES.map(([name, module, steps], i) => {
            const done = steps.every(([, n]) => n < at), now = !done && steps.some(([, n]) => n === at)
            return (
              <li key={name} className={done ? 'done' : now ? 'current' : undefined} aria-current={now ? 'step' : undefined}>
                <div className="stage-head"><span aria-hidden="true" className="stage-marker">{done ? <Icon name="duyet" /> : i + 1}</span>
                  <button type="button" className="link" onClick={() => open(module)}>{name}</button></div>
                <ul>{steps.map(([label, n]) => (
                  <li key={label} className={n < at ? 'done' : n === at ? (stopped ? 'failed' : 'now') : undefined}>
                    <span aria-hidden="true" className="step-dot">{n < at && <Icon name="duyet" size={11} />}</span>{label}
                    <span className="sr-only">{n < at ? ', đã xong' : n === at ? ', đang làm' : ', sắp tới'}</span></li>
                ))}</ul>
              </li>
            )
          })}
        </ol>}
      </section>
      <PanelSlot />
    </>
  )
}

function DeadlineCard({ cohort, destinations, open, editDeadlines, councilEvents, legend }) {
  const events = [...DEADLINES.filter(([key]) => cohort[key]).map(([key, title, module]) => ({
    key, day: cohort[key], title, tone: 'amber',
    detail: <><b>{title}</b>: {date(cohort[key])} {destinations.includes(module) && <IconButton name="mo" label={'Mở ' + module} onClick={() => open(module)} />}</>,
  })), ...councilEvents]
  const missing = DEADLINES.filter(([key]) => !cohort[key]).map(([, title]) => title)
  return (
    <>
      <section className="card">
        <div className="card-head"><h2>Lịch</h2>{editDeadlines}</div>
        <Calendar compact label="Mốc hạn và lịch hội đồng" events={events} legend={legend} />
        {missing.length > 0 && <p className="note muted">Chưa đặt hạn: {missing.join(', ')}.</p>}
      </section>
      <PanelSlot />
    </>
  )
}

export default function Overview({ state, todo, open, destinations, taskAction, editDeadlines, councilEvents, legend }) {
  const cohort = state.dot_do_an
  if (!cohort) return <p className="card blank">Chưa có đợt đồ án đang mở.</p>

  const student = state.activeRole === 'SV'
  // đề tài đợt trước đã xong chỉ để xem lại, không tính là việc đang làm
  const topics = state.de_tai?.filter((t) => !t.da_xong) || []
  const finished = state.de_tai?.filter((t) => t.da_xong) || []
  const done = new Set(finished.map((t) => t.ma_nhom))
  const group = state.nhom_sv?.find((g) => g.ma_dot === cohort.ma_dot)
  // Sinh viên có thể vừa chờ bảo vệ lần 2 ở đợt trước vừa đăng ký đợt này: mỗi đề tài một thẻ, thêm thẻ trống khi đợt này chưa có đề tài
  const current = topics.some((t) => !oldCohort(state, t))
  const registered = !!group || state.nguoi_dung?.find((u) => u.ma_nd === state.currentUserId)?.dk_ma_dot === cohort.ma_dot
  const cards = student ? [...topics, ...(!topics.length || (!current && registered) ? [null] : [])] : []
  // sinh viên không có việc thì cần biết đang chờ ai
  const waitingOf = (topic) => topic ? waitingFor(state, topic)
    : !group ? beforeGroup(state) : !group.ma_gvhd ? 'Khoa phân công giảng viên hướng dẫn' : shortNote(state, group)
  const carried = (state.nhom_sv || []).filter((g) => !done.has(g.ma_nhom) && state.dot_cu?.some((d) => d.ma_dot === g.ma_dot)).length
  const next = todo.find((x) => !x.closed)
  const stats = [
    ['Nhóm sinh viên', state.nhom_sv?.length],
    ['Đề tài', state.de_tai?.length],
    ['Hội đồng', state.hoi_dong?.length],
    ['Đơn xét riêng', state.don_bm01?.length],
  ]

  return (
    <div className="dashboard">
      <div className="dashboard-cohort">
        <b>Đợt {cohort.ma_dot} · Năm học {cohort.nam_hoc}</b>
        <span>{date(cohort.ngay_bat_dau)} – {date(cohort.ngay_ket_thuc)}</span>
      </div>
      {carried > 0 && <p className="muted note">Còn {carried} đề tài của đợt trước ({state.dot_cu.map((d) => d.ma_dot).join(', ')}) chưa xong, vẫn hiện để làm tiếp. Hạn của các đề tài này tính theo đợt của chúng.</p>}
      {next && (
        <section className="dashboard-hero">
          <div>
            <p className="hero-kicker">Việc cần làm tiếp theo</p>
            <h2>{next.title}</h2>
            {next.about && <p className="hero-context">{next.about}</p>}
            <div className="task-action">
              {taskAction(next)}
              <button type="button" className="btn" onClick={() => open(next.module, next.focus)}><Icon name="danhsach" />Mở trong danh sách</button>
            </div>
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
      <PanelSlot />
      {cards.map((t) => <StudentProgress key={t?.ma_de_tai ?? 'moi'} topic={t} state={state} open={open} waiting={waitingOf(t)} stoppedText={t || group ? '' : stoppedNote(state)} />)}
      {!student && (
        <div className="stats">
          {stats.map(([label, n]) => <div className="stat" key={label}><b>{n ?? 0}</b><span>{label}</span></div>)}
        </div>
      )}
      <div className="dashboard-grid">
        <div className="dashboard-column">
          {student && finished.length > 0 && (
            <><section className="card dashboard-card"><div className="card-head"><h2>Đề tài đợt trước</h2></div>
              {finished.map((t) => <p key={t.ma_de_tai}><TopicDetail topic={t} state={state} /></p>)}</section><PanelSlot /></>
          )}
          <section className="card dashboard-card">
            <div className="card-head"><h2>Việc cần làm <span className="count">{todo.length}</span></h2></div>
            {todo.length ? (
              <ul className="todo">
                {todo.map((task, i) => (
                  <li key={i}>
                    <span><b>{task.title}</b><small>{[task.about, task.due && date(task.due)].filter(Boolean).join(' · ')}</small>
                      {task.closed && <small>Đã hết hạn từ {task.closed}, hệ thống không nhận nữa. Hãy liên hệ Giáo vụ Khoa.</small>}</span>
                    <Due days={task.days} />
                    {!task.closed && <IconButton name="mo" label={'Mở: ' + task.title} onClick={() => open(task.module, task.focus)} />}
                  </li>
                ))}
              </ul>
            ) : <p className="blank">Không có việc nào đang chờ bạn.</p>}
          </section>
        </div>
        <div className="dashboard-column">
          <DeadlineCard cohort={cohort} destinations={destinations} open={open} editDeadlines={editDeadlines} councilEvents={councilEvents} legend={legend} />
        </div>
      </div>
    </div>
  )
}
