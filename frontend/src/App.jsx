import { useCallback, useEffect, useState } from 'react'
import fithouLogo from './assets/fithou-logo.png'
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
import { MODULES } from './modules.js'
import { ROW_ACTIONS } from './rows.js'
import { ROLE_NAMES } from './labels.js'
import { tasks } from './tasks.js'
import { api, download } from './api.js'

const HOME = 'Tổng quan'
const NAV_ICONS = {
  [HOME]: '⌂', 'Đăng ký đề tài': '▤', 'Thực hiện đề tài': '✓', 'Xét bảo vệ': '◇',
  'Hội đồng': '▦', 'Điểm': '≡', 'Hỗ trợ tra cứu': '⌕', 'Quản trị hệ thống': '⚙',
}
const TASK_LABELS = {
  'Đăng ký làm đồ án, khóa luận': 'Đăng ký',
  'Lập nhóm và đăng ký nguyện vọng': 'Lập nhóm',
  'Đăng ký đề tài và nộp đề cương': 'Nộp đề cương',
}

const PASSWORD = {
  title: 'Đổi mật khẩu',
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

// Cùng một API nhưng Trưởng bộ môn chỉ đề xuất, Ban Chủ nhiệm mới duyệt.
const TITLES = {
  TBM: { 'Phân công phản biện': 'Đề xuất phản biện', 'Định mức hướng dẫn của bộ môn': 'Đề xuất định mức hướng dẫn' },
  BCN: { 'Phân công phản biện': 'Duyệt phản biện', 'Định mức hướng dẫn của bộ môn': 'Duyệt định mức hướng dẫn' },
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
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const hash = useHash()
  const setCurrent = (name) => { location.hash = slug(name) }
  const [state, setState] = useState({})
  const [adminTab, setAdminTab] = useState('dot')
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

  async function switchRole(next) {
    try {
      const { data } = await api('/auth/switch-role', { role: next })
      sessionStorage.setItem('token', data.token)
      sessionStorage.setItem('role', data.activeRole)
      setRole(data.activeRole)
      setCurrent(HOME)
      reload()
    } catch (err) {
      setError(err.message)
    }
  }

  function logout() {
    api('/auth/logout', {}).catch(() => {})
    sessionStorage.clear()
    onLogout()
  }

  const allowed = (x) => !x.roles || x.roles.includes(role)
  const availableActions = MODULES.flatMap((m) => m.actions).filter(allowed)
  // ẩn phân hệ mà vai trò này không có bảng hay thao tác nào
  const menu = [HOME, ...MODULES.filter((m) => m.tables.some(allowed) || m.actions.some(allowed)).map((m) => m.name)]
  const current = menu.find((m) => slug(m) === hash) || HOME
  const page = MODULES.find((m) => m.name === current)
  const mine = page?.actions.filter(allowed) || []
  const actions = mine.filter((a) => !ROW_ACTIONS[a.title] && (!a.when || a.when(state))) // thao tác khả dụng ở giai đoạn hiện tại
  const titled = (a) => ({ ...a, title: TITLES[role]?.[a.title] || a.title })

  const todo = state.activeRole === role && !state.mustChangePassword
    ? tasks(state, (title) => availableActions.some((a) => a.title === title)) : []

  const taskAction = (task, primary) => {
    const action = availableActions.find((a) => a.title === task.action)
    if (!action || (action.when && !action.when(state))) {
      return <button type="button" className="btn small" onClick={() => setCurrent(task.module)}>Xem {task.module.toLowerCase()}</button>
    }
    const roleTitle = TITLES[role]?.[task.action]
    const title = roleTitle || task.title
    const label = primary ? title : roleTitle || TASK_LABELS[task.action] || ROW_ACTIONS[task.action]?.label || title
    return <Action key={task.key} action={{ ...action, title }} state={state} reload={reload} notify={setToast}
      preset={task.preset} label={label} />
  }

  // Nút của từng dòng: chỉ gồm việc làm được ngay với dòng đó.
  const rowActions = (kind) => {
    const list = kind ? mine.filter((a) => ROW_ACTIONS[a.title]?.on === kind) : [] // bảng chỉ xem thì không có nút
    // trợ lý phản biện (FR-09.2): chỉ giảng viên phản biện của đề tài đó
    const reviewing = (row) => kind === 'topic' && current === 'Xét bảo vệ' && role === 'GV' && row.ma_gvpb === state.currentUserId
    if (!list.length && !['topic', 'bm01', 'council'].includes(kind)) return undefined
    return (row) => {
      const buttons = list.filter((a) => ROW_ACTIONS[a.title].when(row, state))
        .map((a) => <Action key={role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast}
          preset={ROW_ACTIONS[a.title].preset(row)} label={TITLES[role]?.[a.title] || ROW_ACTIONS[a.title].label} />)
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
        buttons.push(<BusyButton key="pdf" run={() => download(`/api/petitions/${row.ma_bm01}/form?format=pdf`, 'BM-01.pdf').catch((e) => setToast(e.message))}>Tải PDF</BusyButton>)
        buttons.push(<BusyButton key="word" run={() => download(`/api/petitions/${row.ma_bm01}/form`, 'BM-01.docx').catch((e) => setToast(e.message))}>Tải Word</BusyButton>)
      }
      return buttons.length ? buttons : <span className="muted">—</span>
    }
  }
  // bảng trống: nói người dùng làm gì tiếp, kèm nút làm ngay nếu có
  const emptyHint = (title) => {
    if (role !== 'SV') return undefined
    const hasGroup = !!state.nhom_sv?.length
    const [text, name] = title === 'Nhóm sinh viên' ? ['Bạn chưa có nhóm.', 'Lập nhóm và đăng ký nguyện vọng']
      : title === 'Đề tài' ? (hasGroup ? ['Nhóm bạn chưa đăng ký đề tài.', 'Đăng ký đề tài và nộp đề cương'] : ['Bạn cần lập nhóm trước khi đăng ký đề tài.', 'Lập nhóm và đăng ký nguyện vọng'])
        : title === 'Hồ sơ đăng ký bảo vệ' ? ['Nộp hồ sơ bằng nút “Nộp hồ sơ” ở dòng đề tài, khi giảng viên đã cho phép bảo vệ.'] : []
    if (!text) return undefined
    const action = MODULES.flatMap((m) => m.actions).find((a) => a.title === name && allowed(a))
    return <>{text}{action && <Action key={title} action={action} state={state} reload={reload} notify={setToast} />}</>
  }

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
    de_tai: state.de_tai?.map((t) => ({ ...t, gvhd: name(state.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_gvhd) })),
    hoi_dong: state.hoi_dong?.map((h) => ({ ...h, members: h.thanh_vien.map((m) => `${name(m.ma_gv)} (${seat[m.vai_tro_hd]})`).join(', ') })),
  }

  return (
    <div className={sidebarOpen ? 'layout' : 'layout sidebar-closed'}>
      <aside id="workspace-sidebar" className="workspace-sidebar" hidden={!sidebarOpen}>
        <a className="brand" href={'#' + slug(HOME)}>
          <img className="brand-logo" src={fithouLogo} alt="" width="54" height="44" />
          <span><b>FITHOU</b><small>Đồ án và khóa luận</small></span>
        </a>
        <nav aria-label="Các phân hệ">
          {menu.map((name) => (
            <a key={name} aria-current={name === current ? 'page' : undefined} href={'#' + slug(name)}>
              <span className="nav-icon" aria-hidden="true">{NAV_ICONS[name]}</span>{name}
            </a>
          ))}
        </nav>
        <div className="sidebar-note"><b>Khoa Công nghệ thông tin</b><small>Trường Đại học Mở Hà Nội</small></div>
      </aside>
      <div className="content">
        <header className="workspace-header">
          <div className="workspace-heading">
            <button type="button" className="btn sidebar-toggle" aria-expanded={sidebarOpen} aria-controls="workspace-sidebar"
              onClick={() => setSidebarOpen((open) => !open)}>
              <span aria-hidden="true">☰</span> {sidebarOpen ? 'Ẩn menu' : 'Mở menu'}
            </button>
            <span className="workspace-location">{current}</span>
          </div>
          <span className="who"><b>{user.hoTen}</b><small>{ROLE_NAMES[role]}</small></span>
          <div className="workspace-account-actions">
            {user.roles.length > 1 && (
              <select aria-label="Vai trò" value={role} onChange={(e) => switchRole(e.target.value)}>
                {user.roles.map((r) => <option key={r} value={r}>{ROLE_NAMES[r]}</option>)}
              </select>
            )}
            {state.currentUserId && !state.mustChangePassword && <Notices state={state} />}
            <button className="btn ghost" onClick={reload}>Tải lại</button>
            <Action action={PASSWORD} state={state} reload={reload} notify={setToast} autoOpen={state.mustChangePassword} />
            <button className="btn" onClick={logout}>Đăng xuất</button>
          </div>
        </header>
        <main>
          <h1>{current === HOME ? 'Tổng quan đồ án' : current}</h1>
          {error && <p role="alert" className="alert">{error}</p>}
          {state.mustChangePassword && <p className="warning">Bạn đang dùng mật khẩu được cấp. Hãy bấm “Đổi mật khẩu” ở góc trên.</p>}
          {current === HOME && state.activeRole === role && !state.mustChangePassword && <Overview state={view} todo={todo}
            taskAction={taskAction} destinations={menu} open={setCurrent} editDeadlines={availableActions
            .filter((a) => a.title === 'Đặt mốc hạn của đợt hiện tại')
            .map((a) => <Action key={role} action={a} label="Sửa mốc hạn" state={state} reload={reload} notify={setToast} />)} />}
          {current === HOME && ['BCN', 'TBM', 'GVU'].includes(role) && !state.mustChangePassword && state.de_tai && <Insights state={state} />}
          {!state.mustChangePassword && current === 'Quản trị hệ thống' && (() => {
            const tabs = [
              { id: 'dot', label: 'Đợt đồ án', show: true },
              { id: 'nhac', label: 'Nhắc hạn & Cảnh báo chậm', show: ['ADMIN', 'GVU'].includes(role) },
              { id: 'taikhoan', label: 'Tài khoản & Nhật ký', show: role === 'ADMIN' },
            ].filter((t) => t.show)
            const active = tabs.some((t) => t.id === adminTab) ? adminTab : tabs[0]?.id
            const dotTitles = new Set(['Mở đợt đồ án mới', 'Đặt mốc hạn của đợt hiện tại', 'Cấu hình quy định đợt', 'Cấu hình trọng số điểm'])
            const shownActions = active === 'dot' ? actions.filter((a) => dotTitles.has(a.title))
              : active === 'taikhoan' ? actions.filter((a) => !dotTitles.has(a.title) && a.custom !== 'reminders') : []
            const shownTables = active === 'dot' ? page.tables.filter((t) => t.title === 'Đợt đồ án' && allowed(t))
              : active === 'taikhoan' ? page.tables.filter((t) => t.title !== 'Đợt đồ án' && allowed(t)) : []
            return (
              <>
                <div className="tabs" role="tablist">
                  {tabs.map((t) => (
                    <button key={t.id} role="tab" aria-selected={active === t.id} className={'btn' + (active === t.id ? ' primary' : '')} onClick={() => setAdminTab(t.id)}>{t.label}</button>
                  ))}
                </div>
                {shownActions.length > 0 && (
                  <div className="actions">
                    {shownActions.map((a) => <Action key={current + role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast} />)}
                  </div>
                )}
                {active === 'nhac' && <Reminders notify={setToast} />}
                {shownTables.map((t) => <Table key={current + t.title} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
              </>
            )
          })()}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && actions.length > 0 && (
            <div className="actions">
              {actions.map((a, i) => {
                const t = titled(a)
                const lbl = current === 'Đăng ký đề tài' && role === 'SV' ? `${i + 1}. ${t.title}` : undefined
                return <Action key={current + role + a.title} action={t} label={lbl} state={state} reload={reload} notify={setToast} />
              })}
            </div>
          )}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && page?.tables.filter(allowed).map((t) => <Table key={current + t.title} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
        </main>
      </div>
      {toast && <div className="toast" role="status">{toast}</div>}
    </div>
  )
}
