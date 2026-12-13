import { useCallback, useEffect, useState } from 'react'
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
  if (!user) return <Login onLogin={setUser} />
  return <Workspace user={user} onLogout={() => setUser(null)} />
}

function Workspace({ user, onLogout }) {
  const [role, setRole] = useState(user.activeRole)
  const [current, setCurrent] = useState(HOME)
  const [state, setState] = useState({})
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

  const page = MODULES.find((m) => m.name === current)
  const allowed = (x) => !x.roles || x.roles.includes(role)
  const mine = page?.actions.filter(allowed) || []
  const actions = mine.filter((a) => !ROW_ACTIONS[a.title]) // thao tác không gắn với dòng nào
  const titled = (a) => ({ ...a, title: TITLES[role]?.[a.title] || a.title })
  // ẩn phân hệ mà vai trò này không có bảng hay thao tác nào
  const menu = [HOME, ...MODULES.filter((m) => m.tables.some(allowed) || m.actions.some(allowed)).map((m) => m.name)]

  const todo = tasks(state.mustChangePassword ? {} : state, (title) => MODULES.some((m) => m.actions.some((a) => a.title === title && allowed(a))))

  // Nút của từng dòng: chỉ gồm việc làm được ngay với dòng đó.
  const rowActions = (kind) => {
    const list = kind ? mine.filter((a) => ROW_ACTIONS[a.title]?.on === kind) : [] // bảng chỉ xem thì không có nút
    // trợ lý phản biện (FR-09.2): chỉ giảng viên phản biện của đề tài đó
    const reviewing = (row) => kind === 'topic' && current === 'Xét bảo vệ' && role === 'GV' && row.ma_gvpb === state.currentUserId
    if (!list.length && kind !== 'topic' && kind !== 'bm01') return undefined
    return (row) => {
      const buttons = list.filter((a) => ROW_ACTIONS[a.title].when(row, state))
        .map((a) => <Action key={role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast}
          preset={ROW_ACTIONS[a.title].preset(row)} label={TITLES[role]?.[a.title] || ROW_ACTIONS[a.title].label} />)
      if (reviewing(row)) buttons.push(<Assistant key="assistant" topic={row} notify={setToast}
        reportUrl={state.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === row.ma_de_tai)?.bao_cao_url} />)
      if (kind === 'topic') buttons.push(<Forms key="forms" topic={row} />)
      if (kind === 'bm01') {
        buttons.push(<button key="pdf" className="btn small" onClick={() => download(`/api/petitions/${row.ma_bm01}/form?format=pdf`, 'BM-01.pdf').catch((e) => setToast(e.message))}>Tải PDF</button>)
        buttons.push(<button key="word" className="btn small" onClick={() => download(`/api/petitions/${row.ma_bm01}/form`, 'BM-01.docx').catch((e) => setToast(e.message))}>Tải Word</button>)
      }
      return buttons.length ? buttons : <span className="muted">—</span>
    }
  }
  const initials = user.hoTen.split(' ').slice(-2).map((w) => w[0]).join('')

  // thêm tên người vào dữ liệu để bảng không hiện mã
  const name = (id) => state.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id
  const seat = { CHU_TICH: 'Chủ tịch', THU_KY: 'Thư ký', UY_VIEN: 'Ủy viên' }
  const view = {
    ...state,
    de_tai: state.de_tai?.map((t) => ({ ...t, gvhd: name(state.nhom_sv?.find((g) => g.ma_nhom === t.ma_nhom)?.ma_gvhd) })),
    hoi_dong: state.hoi_dong?.map((h) => ({ ...h, members: h.thanh_vien.map((m) => `${name(m.ma_gv)} (${seat[m.vai_tro_hd]})`).join(', ') })),
  }

  return (
    <div className="layout">
      <aside>
        <div className="brand"><b>FITHOU</b><span>Đồ án và Khóa luận tốt nghiệp</span></div>
        <nav>
          {menu.map((name, i) => (
            <button key={name} aria-current={name === current} onClick={() => setCurrent(name)}><i>{i}</i>{name}</button>
          ))}
        </nav>
      </aside>
      <div className="content">
        <header>
          <span className="avatar">{initials}</span>
          <span className="who"><b>{user.hoTen}</b><small>{ROLE_NAMES[role]}</small></span>
          {user.roles.length > 1 && (
            <select aria-label="Vai trò" value={role} onChange={(e) => switchRole(e.target.value)}>
              {user.roles.map((r) => <option key={r} value={r}>{ROLE_NAMES[r]}</option>)}
            </select>
          )}
          <button className="btn ghost" onClick={reload}>Tải lại</button>
          <Action action={PASSWORD} state={state} reload={reload} notify={setToast} />
          <button className="btn" onClick={logout}>Đăng xuất</button>
        </header>
        <main>
          <h1>{current}</h1>
          {error && <p role="alert" className="alert">{error}</p>}
          {state.mustChangePassword && <p className="warning">Bạn đang dùng mật khẩu được cấp. Hãy bấm “Đổi mật khẩu” ở góc trên.</p>}
          {current === HOME && !state.mustChangePassword && <Overview state={state} todo={todo} open={setCurrent} />}
          {!state.mustChangePassword && actions.length > 0 && (
            <div className="actions">
              {actions.map((a) => <Action key={current + role + a.title} action={titled(a)} state={state} reload={reload} notify={setToast} />)}
            </div>
          )}
          {!state.mustChangePassword && page?.tables.filter(allowed).map((t) => <Table key={current + t.title} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} />)}
        </main>
      </div>
      {toast && <div className="toast" role="status">{toast}</div>}
    </div>
  )
}
