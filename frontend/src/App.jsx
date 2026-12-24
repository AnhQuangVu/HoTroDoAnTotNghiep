import { useCallback, useEffect, useState } from 'react'
import BusyButton from './busy.jsx'
import Notices from './notices.jsx'
import Reminders from './reminders.jsx'
import Insights from './pages/Insights.jsx'
import { saveIcs } from './exports.js'
import Login from './pages/Login.jsx'
import Overview from './pages/Overview.jsx'
import { Action, Table } from './ui.jsx'
import Assistant from './assistant.jsx'
import Forms from './forms.jsx'
import { MODULES } from './modules/index.js'
import { ineligible } from './modules/chung.js'
import { about, closedOn, labelOf, ownTopic, ROW_ACTIONS } from './rows.js'
import { ROLE_NAMES } from './labels.js'
import { tasks } from './tasks.js'
import { api, download } from './api.js'

const HOME = 'Tổng quan'

const PASSWORD = {
  title: 'Đổi mật khẩu', submitLabel: 'Đổi mật khẩu',
  path: () => '/auth/change-password',
  fields: [
    { name: 'old_password', label: 'Mật khẩu hiện tại', type: 'password', required: true },
    { name: 'new_password', label: 'Mật khẩu mới (ít nhất 8 ký tự)', type: 'password', required: true },
    { name: 'confirm', label: 'Nhập lại mật khẩu mới', type: 'password', required: true },
  ],
  body: (v) => {
    if (v.new_password !== v.confirm) throw new Error('Hai lần nhập mật khẩu mới không giống nhau.')
    return { old_password: v.old_password, new_password: v.new_password }
  },
}

// Cùng một thao tác nhưng tên khác theo vai trò.
const TITLES = {
  TBM: { 'Phân công phản biện': 'Đề xuất phản biện' },
  SV: { 'Rời nhóm hoặc gỡ thành viên': 'Rời nhóm' }, // sinh viên chỉ tự rời, không gỡ được người khác
}

export default function App() {
  const [user, setUser] = useState(null)
  const [restoring, setRestoring] = useState(() => !!sessionStorage.getItem('token'))
  const [notice, setNotice] = useState('')

  // Tải lại trang (F5): lấy lại người dùng từ phiên còn lưu trong tab này.
  useEffect(() => {
    if (!restoring) return
    api('/auth/me')
      .then(({ data }) => setUser({ hoTen: data.user.ho_ten, roles: data.roles, activeRole: data.activeRole }))
      .catch(() => {})
      .finally(() => setRestoring(false))
  }, [restoring])
  useEffect(() => {
    const expired = () => {
      setUser(null)
      setNotice('Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.')
    }
    window.addEventListener('session-expired', expired)
    return () => window.removeEventListener('session-expired', expired)
  }, [])

  if (restoring) return null
  if (!user) return <Login notice={notice} onLogin={(u) => { setNotice(''); setUser(u) }} />
  return <Workspace user={user} onLogout={() => { history.replaceState(null, '', location.pathname); setUser(null) }} />
}

// Mỗi màn hình có địa chỉ riêng (#dang-ky-de-tai) để dùng được Back, Forward và chép liên kết.
const slug = (name) => name.normalize('NFD').replace(/\p{M}/gu, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase().replace(/[^a-z0-9]+/g, '-')

function useHash() {
  const [hash, setHash] = useState(location.hash)
  useEffect(() => {
    const changed = () => setHash(location.hash)
    window.addEventListener('hashchange', changed)
    return () => window.removeEventListener('hashchange', changed)
  }, [])
  return hash.slice(1)
}

function Workspace({ user, onLogout }) {
  const [role, setRole] = useState(user.activeRole)
  const hash = useHash()
  const [focus, setFocus] = useState(null) // dòng cần làm, chọn từ “Việc cần làm”
  const setCurrent = (name, target = null) => { setFocus(target); setCandidateTab(''); location.hash = slug(name); window.scrollTo(0, 0) }
  const [state, setState] = useState({})
  const [adminTab, setAdminTab] = useState('dot')
  const [candidateTab, setCandidateTab] = useState('')
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')

  const reload = useCallback(async () => {
    setError('')
    try {
      const { data } = await api('/state')
      // đang dùng mật khẩu được cấp: máy chủ chặn mọi thứ khác cho tới khi đổi xong
      if (data.mustChangePassword) return setState(data)
      // danh sách đợt chỉ dành cho cán bộ quản lý
      const dot = ['ADMIN', 'BCN', 'GVU', 'TBM'].includes(data.activeRole) ? (await api('/cohorts')).data : []
      const archive = (await api('/archive')).data
      setState({ ...data, dot, archive })
    } catch (err) {
      setError(err.message)
    }
  }, [])
  useEffect(() => { reload() }, [reload])
  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(''), 5000)
    return () => clearTimeout(timer)
  }, [toast])

  function logout() {
    api('/auth/logout', {}).catch(() => {})
    sessionStorage.clear()
    onLogout()
  }

  const allowed = (x) => !x.roles || x.roles.includes(role)
  // ẩn phân hệ mà vai trò này không có bảng hay thao tác nào
  const menu = [HOME, ...MODULES.filter((m) => m.tables.some(allowed) || m.actions.some(allowed)).map((m) => m.name)]
  const current = menu.find((m) => slug(m) === hash) || HOME
  const page = MODULES.find((m) => m.name === current)
  useEffect(() => {
    document.title = current + ' | FITHOU'
    // menu trên điện thoại cuộn ngang: đưa mục đang mở vào tầm nhìn
    const nav = document.querySelector('nav')
    const item = nav?.querySelector('[aria-current="true"]')
    if (item) nav.scrollLeft = item.offsetLeft - (nav.clientWidth - item.offsetWidth) / 2
  }, [current])
  const mine = page?.actions.filter(allowed) || []
  const actions = mine.filter((a) => !ROW_ACTIONS[a.title] && (!a.when || a.when(state))) // thao tác khả dụng ở giai đoạn hiện tại
  // Giáo vụ xem sinh viên chưa đủ điều kiện ở thẻ riêng
  const splitTabs = current === 'Đăng ký đề tài' && role === 'GVU'
  const inCandidateTab = (x) => !splitTabs || (x.tab || '') === candidateTab
  const buttons = actions.filter((a) => !a.custom && inCandidateTab(a))
  const titled = (a) => ({ ...a, title: TITLES[role]?.[a.title] || a.title })

  const todo = tasks(state.mustChangePassword ? {} : state, (title) => MODULES.some((m) => m.actions.some((a) => a.title === title && allowed(a))))
    .map((x) => ({ ...x, title: TITLES[role]?.[x.title] || x.title }))

  // dòng đang được chỉ tới; làm xong thì hết nổi bật
  const focusOn = (kind) => {
    const rule = ROW_ACTIONS[focus?.action]
    if (!rule || rule.on !== kind) return undefined
    return { status: focus.status, match: (row) => JSON.stringify(rule.preset(row)) === focus.preset && rule.when(row, state) }
  }

  // Nút của từng dòng: chỉ gồm việc làm được ngay với dòng đó.
  const rowActions = (kind) => {
    const list = kind ? mine.filter((a) => ROW_ACTIONS[a.title]?.on === kind) : [] // bảng chỉ xem thì không có nút
    // trợ lý phản biện (FR-09.2): chỉ giảng viên phản biện của đề tài đó
    const reviewing = (row) => kind === 'topic' && current === 'Xét bảo vệ' && role === 'GV' && row.ma_gvpb === state.currentUserId
    if (!list.length && !['topic', 'bm01', 'council'].includes(kind)) return undefined
    return (row) => {
      const buttons = list.filter((a) => ROW_ACTIONS[a.title].when(row, state))
        .map((a) => closedOn(state, a.title, row) ? <span key={role + a.title} className="muted">{labelOf(a.title, row)}: đã hết hạn {closedOn(state, a.title, row)}</span>
          : <Action key={role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast} about={about(kind, row, state)}
          primary={focus?.action === a.title && focusOn(kind)?.match(row)} preset={ROW_ACTIONS[a.title].preset(row)} label={TITLES[role]?.[a.title] || labelOf(a.title, row)} />)
      if (kind === 'slot' && role === 'GV' && !buttons.length && ownTopic(state, row.ma_de_tai)) return <span className="muted">Bạn hướng dẫn đề tài này nên không chấm</span>
      if (reviewing(row)) buttons.push(<Assistant key="assistant" topic={row} notify={setToast}
        reportUrl={state.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === row.ma_de_tai)?.bao_cao_url} />)
      if (kind === 'topic') buttons.push(<Forms key="forms" topic={row} />)
      if (kind === 'council' && ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(row.trang_thai)) {
        buttons.push(<button key="ics" className="btn small" onClick={() => saveIcs(row)}>Thêm vào lịch</button>)
      }
      if (kind === 'council' && ['ADMIN', 'BCN', 'GVU', 'TBM'].includes(role)) {
        buttons.push(<BusyButton key="zip" run={() => download(`/api/councils/${row.ma_hd}/forms.zip`, `hoi-dong-${row.ma_hd}.zip`).catch((e) => setToast(e.message))}>Biểu mẫu (.zip)</BusyButton>)
      }
      if (kind === 'bm01') {
        buttons.push(<BusyButton key="pdf" run={() => download(`/api/petitions/${row.ma_bm01}/form?format=pdf`, 'Đơn xét riêng.pdf').catch((e) => setToast(e.message))}>Tải PDF</BusyButton>)
        buttons.push(<BusyButton key="word" run={() => download(`/api/petitions/${row.ma_bm01}/form`, 'Đơn xét riêng.docx').catch((e) => setToast(e.message))}>Tải Word</BusyButton>)
      }
      return buttons.length ? buttons : null
    }
  }
  // bảng trống: nói người dùng làm gì tiếp, kèm nút làm ngay nếu có
  const emptyHint = (title) => {
    if (role !== 'SV') return undefined
    const group = state.nhom_sv?.find((g) => g.ma_dot === state.dot_do_an?.ma_dot)
    const hasGroup = !!group
    const hasGvhd = !!group?.ma_gvhd
    const [text, name] = title === 'Nhóm sinh viên' ? ['Bạn chưa có nhóm. Giáo vụ Khoa lập nhóm theo mã nhóm bạn khai trên form đăng ký.']
      : title === 'Đề tài' ? (hasGroup ? !hasGvhd ? ['Nhóm bạn chưa có giảng viên hướng dẫn. Khoa phân công xong thì bạn đăng ký đề tài ở đây.'] : (closedOn(state, 'Đăng ký đề tài và nộp đề cương')
        ? [`Đã hết hạn nộp đề cương từ ${closedOn(state, 'Đăng ký đề tài và nộp đề cương')}. Hãy liên hệ Giáo vụ Khoa.`]
        : ['Nhóm bạn chưa đăng ký đề tài.', 'Đăng ký đề tài và nộp đề cương']) : ['Bạn cần có nhóm trước khi đăng ký đề tài.'])
        : title === 'Hồ sơ đăng ký bảo vệ' ? ['Nộp hồ sơ bằng nút “Nộp hồ sơ” ở dòng đề tài, khi giảng viên hướng dẫn đã duyệt đơn đăng ký bảo vệ.'] : []
    if (!text) return undefined
    const action = MODULES.flatMap((m) => m.actions).find((a) => a.title === name && allowed(a))
    return <>{text}{action && <Action key={title} action={action} state={state} reload={reload} notify={setToast} />}</>
  }

  // máy chủ gửi 120 dòng nhật ký mới nhất; bấm để tải tiếp các dòng cũ hơn
  async function olderLogs() {
    try {
      const { data } = await api('/admin/logs?truoc=' + state.nhat_ky_he_thong.at(-1).ma_log)
      if (!data.length) return setToast('Đã tải hết nhật ký.')
      setState((s) => ({ ...s, nhat_ky_he_thong: [...s.nhat_ky_he_thong, ...data] }))
    } catch (e) {
      setToast(e.message)
    }
  }

  const initials = user.hoTen.split(' ').slice(-2).map((w) => w[0]).join('')

  // thêm tên người vào dữ liệu để bảng không hiện mã
  const name = (id) => state.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id
  const seat = { CHU_TICH: 'Chủ tịch', THU_KY: 'Thư ký', UY_VIEN: 'Ủy viên' }
  const view = {
    ...state,
    nhom_sv: state.nhom_sv?.map((g) => ({
      ...g,
      members_text: g.thanh_vien.map((m) => name(m.ma_sv)).join(', '),
      wishes_text: g.nguyen_vong.map((n) => name(n.ma_gv)).join(', '),
    })),
    de_tai: state.de_tai?.map((t) => { const g = state.nhom_sv?.find((x) => x.ma_nhom === t.ma_nhom); return { ...t, gvhd: name(g?.ma_gvhd), ten_nhom: g?.ten_nhom } }),
    hoi_dong: state.hoi_dong?.map((h) => ({ ...h, members: h.thanh_vien.map((m) => `${name(m.ma_gv)} (${seat[m.vai_tro_hd]})`).join(', ') })),
  }

  return (
    <div className="layout">
      <aside>
        <div className="brand"><b>FITHOU</b><span>Đồ án và Khóa luận tốt nghiệp</span></div>
        <nav>
          {menu.map((name) => (
            <button key={name} aria-current={name === current} onClick={() => setCurrent(name)}><i>{MODULES.findIndex((m) => m.name === name) + 1}</i>{name}</button>
          ))}
        </nav>
      </aside>
      <div className="content">
        <header>
          <span className="avatar">{initials}</span>
          <span className="who"><b>{user.hoTen}</b><small>{ROLE_NAMES[role]}</small></span>
          {state.currentUserId && !state.mustChangePassword && <Notices state={state} />}
          <button className="btn ghost" onClick={reload}>Tải lại</button>
          <Action action={PASSWORD} state={state} reload={reload} notify={setToast} autoOpen={state.mustChangePassword} />
          <button className="btn" onClick={logout}>Đăng xuất</button>
        </header>
        <main>
          <h1>{current}</h1>
          {error && <p role="alert" className="alert">{error}</p>}
          {state.mustChangePassword && <p className="warning">Bạn đang dùng mật khẩu được cấp. Hãy bấm “Đổi mật khẩu” ở góc trên.</p>}
          {current === HOME && !state.mustChangePassword && <Overview state={state} todo={todo} open={setCurrent} editDeadlines={MODULES.flatMap((m) => m.actions)
            .filter((a) => a.title === 'Thiết lập mốc hạn' && allowed(a))
            .map((a) => <Action key={role} action={a} label="Sửa mốc hạn" state={state} reload={reload} notify={setToast} />)} />}
          {current === HOME && ['BCN', 'TBM', 'GVU'].includes(role) && !state.mustChangePassword && state.de_tai && <Insights state={state} />}
          {!state.mustChangePassword && current === 'Quản trị hệ thống' && (() => {
            const tabs = [
              { id: 'dot', label: 'Đợt đồ án' },
              { id: 'taikhoan', label: 'Tài khoản & Nhật ký' },
            ]
            const dotTitles = new Set(['Đợt đồ án', 'Cấu hình quy định đợt', 'Cấu hình trọng số điểm'])
            const inTab = (x) => dotTitles.has(x.title) === (adminTab === 'dot')
            const shownActions = actions.filter(inTab)
            const shownTables = page.tables.filter((t) => allowed(t) && inTab(t))
            return (
              <>
                <div className="tabs" role="tablist">
                  {tabs.map((t) => (
                    <button key={t.id} role="tab" aria-selected={adminTab === t.id} className={'btn' + (adminTab === t.id ? ' primary' : '')} onClick={() => setAdminTab(t.id)}>{t.label}</button>
                  ))}
                </div>
                {shownActions.length > 0 && (
                  <div className="actions">
                    {shownActions.map((a) => <Action key={current + role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast} />)}
                  </div>
                )}
                {shownTables.map((t) => <Table key={current + t.title} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
                {adminTab === 'taikhoan' && state.nhat_ky_he_thong?.length > 0 && <p><BusyButton run={olderLogs}>Tải thêm nhật ký cũ hơn</BusyButton></p>}
              </>
            )
          })()}
          {!state.mustChangePassword && splitTabs && (
            <div className="tabs" role="tablist">
              {[['', 'Đăng ký và lập nhóm'], ['thieu', `Chưa đủ điều kiện (${ineligible(state).length})`]].map(([id, text]) => (
                <button key={id} role="tab" aria-selected={candidateTab === id} className={'btn' + (candidateTab === id ? ' primary' : '')} onClick={() => setCandidateTab(id)}>{text}</button>
              ))}
            </div>
          )}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && buttons.length > 0 && (
            <div className="actions">
              {buttons.map((a, i) => {
                const t = titled(a)
                const lbl = current === 'Đăng ký đề tài' && role === 'SV' && buttons.length > 1 ? `${i + 1}. ${t.title}` : undefined
                return <Action key={current + role + a.title} action={t} label={lbl} primary={todo.some((x) => x.focus?.action === a.title) && focus?.action === a.title} state={state} reload={reload} notify={setToast} />
              })}
            </div>
          )}
          {!state.mustChangePassword && actions.some((a) => a.custom === 'reminders') && <Reminders notify={setToast} />}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && page?.tables.filter((t) => allowed(t) && inCandidateTab(t)).map((t) => <Table key={current + t.title} focus={focusOn(t.kind)} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
        </main>
      </div>
      {toast && <div className="toast" role="status">{toast}</div>}
    </div>
  )
}
