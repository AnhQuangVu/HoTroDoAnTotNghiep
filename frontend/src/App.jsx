import { useCallback, useEffect, useState } from 'react'
import fithouLogo from './assets/fithou-logo.png'
import BusyButton from './busy.jsx'
import Notices from './notices.jsx'
import Reminders from './reminders.jsx'
import Insights from './pages/Insights.jsx'
import { saveIcs } from './exports.js'
import Login from './pages/Login.jsx'
import Overview, { beforeGroup, stoppedNote } from './pages/Overview.jsx'
import { Action, Table } from './ui.jsx'
import Calendar from './calendar.jsx'
import Icon, { IconButton } from './icon.jsx'
import { leavePanel, panelOpen, PanelSlot } from './panel.jsx'
import Assistant from './assistant.jsx'
import Forms from './forms.jsx'
import { MODULES } from './modules/index.js'
import { ineligible } from './modules/chung.js'
import { about, closedOn, iconOf, labelOf, ownTopic, ROW_ACTIONS, shortNote } from './rows.js'
import { badge, date, fold, ROLE_NAMES } from './labels.js'
import { tasks } from './tasks.js'
import { api, download } from './api.js'

const HOME = 'Tổng quan'
const NAV_ICONS = {
  [HOME]: 'nha', 'Đăng ký đề tài': 'danhsach', 'Thực hiện đề tài': 'tiendo', 'Xét bảo vệ': 'khien',
  'Hội đồng': 'hoidong', 'Điểm': 'diem', 'Hỗ trợ tra cứu': 'tim', 'Quản trị hệ thống': 'caidat',
}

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

// buổi họp trên lịch: màu theo loại hội đồng, bấm vào hiện phòng, đề tài và thành viên
const TONE = { BC1: 'blue', BC2: 'purple', BAO_VE: 'green' }
const LEGEND = [['blue', 'BC1'], ['purple', 'BC2'], ['green', 'Bảo vệ'], ['amber', 'Mốc hạn']]
export const councilEvents = (list) => (list || []).filter((h) => h.ca_hop && !['YEU_CAU_SUA', 'HET_DE_TAI'].includes(h.trang_thai)).map((h) => ({
  key: 'hd' + h.ma_hd, day: h.ca_hop.slice(0, 10), time: h.ca_hop.slice(11, 16), title: h.ten_hd, tone: TONE[h.loai_hd],
  detail: (
    <table className="grid facts"><tbody>
      <tr><th scope="row">{h.ten_hd}</th><td>{date(h.ca_hop)}{h.phong_hoc ? ` · phòng ${h.phong_hoc}` : ' · chưa xếp phòng'} · {badge(h.trang_thai)?.[0]}</td></tr>
      <tr><th scope="row">Đề tài</th><td>{h.topics_list?.join('; ') || '—'}</td></tr>
      <tr><th scope="row">Thành viên</th><td>{h.members_list?.join(' · ')}</td></tr>
    </tbody></table>
  ),
}))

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
const slug = (name) => fold(name).replace(/[^a-z0-9]+/g, '-')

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
  const role = user.activeRole
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const hash = useHash()
  const [focus, setFocus] = useState(null) // dòng cần làm, chọn từ “Việc cần làm”
  const setCurrent = (name, target = null) => { if (!leavePanel()) return; setFocus(target); setCandidateTab(''); location.hash = slug(name); window.scrollTo(0, 0) }
  const [state, setState] = useState({})
  const [adminTab, setAdminTab] = useState('dot')
  const [candidateTab, setCandidateTab] = useState('')
  const [error, setError] = useState('')
  const [toast, showToast] = useState('')
  const setToast = useCallback((text) => showToast(text && { text }), []) // vật mới mỗi lần, để hai thông báo giống nhau vẫn đủ 5 giây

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
  // Người khác vừa duyệt ở thẻ hoặc cửa sổ khác: quay lại thì lấy số liệu mới. Đang mở khung nhập thì đợi đóng, để không mất nội dung đang nhập.
  useEffect(() => {
    let last = Date.now(), waiting = false
    const refresh = () => {
      if (document.hidden) return
      if (panelOpen() || document.querySelector('dialog[open]')) { waiting = true; return }
      if (Date.now() - last < 1000) return // focus và visibilitychange thường đến cùng lúc
      last = Date.now()
      waiting = false
      reload()
    }
    const closed = () => { if (waiting) setTimeout(refresh) }
    window.addEventListener('focus', refresh)
    document.addEventListener('visibilitychange', refresh)
    document.addEventListener('close', closed, true)
    document.addEventListener('panel-closed', closed)
    return () => {
      window.removeEventListener('focus', refresh)
      document.removeEventListener('visibilitychange', refresh)
      document.removeEventListener('close', closed, true)
      document.removeEventListener('panel-closed', closed)
    }
  }, [reload])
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
    const item = nav?.querySelector('[aria-current="page"]')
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
    .map((x) => { const title = TITLES[role]?.[x.title] || x.title; return { ...x, title, focus: { ...x.focus, title } } })

  // Làm ngay từ Tổng quan; việc gộp nhiều dòng thì phải mở danh sách để chọn.
  const taskAction = (x) => {
    const action = MODULES.flatMap((m) => m.actions).find((a) => a.title === x.focus?.action && allowed(a))
    if (x.closed || !action || x.focus.status || (action.when && !action.when(state))) return null
    const preset = x.focus.preset && JSON.parse(x.focus.preset)
    const moc = x.focus.moc // việc đã nói rõ mốc thì khỏi chọn lại
    return <Action key={role + x.title + x.focus.preset} action={moc ? { ...action, title: x.title } : { ...titled(action), start: x.focus.start }} state={state} reload={reload} notify={setToast} about={x.about}
      preset={moc ? { ...preset, moc_tien_do: moc } : preset} label={x.title} icon={iconOf(x.focus.action).icon} />
  }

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
        .map((a) => {
          const hit = focus?.action === a.title && focusOn(kind)?.match(row)
          // mở từ việc đã nói rõ mốc thì giữ đúng mốc đó, tới khi làm xong việc
          const moc = hit && focus.moc && todo.some((x) => x.focus.moc === focus.moc && x.focus.preset === focus.preset) && focus.moc
          return closedOn(state, a.title, row) ? <span key={role + a.title} className="muted">{labelOf(a.title, row)}: đã hết hạn {closedOn(state, a.title, row)}</span>
          : <Action key={role + a.title + (moc || '')} action={moc ? { ...a, title: focus.title } : titled(a)} state={state} reload={reload} notify={setToast} about={about(kind, row, state)}
            primary={hit} preset={{ ...ROW_ACTIONS[a.title].preset(row), ...(moc && { moc_tien_do: moc }) }} label={moc ? focus.title : TITLES[role]?.[a.title] || labelOf(a.title, row)} {...iconOf(a.title)} />
        })
      if (kind === 'slot' && role === 'GV' && !buttons.length && ownTopic(state, row.ma_de_tai)) return <span className="muted">Bạn hướng dẫn đề tài này nên không chấm</span>
      if (reviewing(row)) buttons.push(<Assistant key="assistant" topic={row} notify={setToast}
        reportUrl={state.ho_so_bao_ve_bm09?.find((h) => h.ma_de_tai === row.ma_de_tai)?.bao_cao_url} />)
      if (kind === 'topic') buttons.push(<Forms key="forms" topic={row} />)
      if (kind === 'council' && ['DA_CONG_BO', 'DA_NHAP_BIEN_BAN'].includes(row.trang_thai)) {
        buttons.push(<IconButton key="ics" name="lich" label="Thêm vào lịch của tôi" onClick={() => saveIcs(row)} />)
      }
      if (kind === 'council' && ['ADMIN', 'BCN', 'GVU', 'TBM'].includes(role)) {
        buttons.push(<BusyButton key="zip" icon="goi" label="Tải bộ biểu mẫu (.zip)" run={() => download(`/api/councils/${row.ma_hd}/forms.zip`, `hoi-dong-${row.ma_hd}.zip`).catch((e) => setToast(e.message))} />)
      }
      if (kind === 'bm01') {
        buttons.push(<BusyButton key="pdf" icon="pdf" label="Tải đơn PDF" run={() => download(`/api/petitions/${row.ma_bm01}/form?format=pdf`, 'Đơn xét riêng.pdf').catch((e) => setToast(e.message))} />)
        buttons.push(<BusyButton key="word" icon="word" label="Tải đơn Word" run={() => download(`/api/petitions/${row.ma_bm01}/form`, 'Đơn xét riêng.docx').catch((e) => setToast(e.message))} />)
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
    const [text, name] = title === 'Nhóm sinh viên' ? [stoppedNote(state) || `Bạn chưa có nhóm. Đang chờ ${beforeGroup(state)}.`]
      : title === 'Đề tài' ? (hasGroup ? !hasGvhd ? ['Nhóm bạn chưa có giảng viên hướng dẫn. Khoa phân công xong thì bạn đăng ký đề tài ở đây.'] : shortNote(state, group) ? [`Đang chờ ${shortNote(state, group)}.`] : (closedOn(state, 'Đăng ký đề tài và nộp đề cương')
        ? [`Đã hết hạn nộp đề cương từ ${closedOn(state, 'Đăng ký đề tài và nộp đề cương')}. Hãy liên hệ Giáo vụ Khoa.`]
        : ['Nhóm bạn chưa đăng ký đề tài.', 'Đăng ký đề tài và nộp đề cương']) : ['Bạn cần có nhóm trước khi đăng ký đề tài.'])
        : title === 'Hồ sơ đăng ký bảo vệ' ? ['Nộp hồ sơ bằng nút “Nộp hồ sơ” ở dòng đề tài, khi giảng viên hướng dẫn đã duyệt đơn đăng ký bảo vệ.'] : []
    if (!text) return undefined
    const action = MODULES.flatMap((m) => m.actions).find((a) => a.title === name && allowed(a))
    return <>{text}{action && <Action key={title} action={action} state={state} reload={reload} notify={setToast} />}</>
  }

  // thêm tên người vào dữ liệu để bảng không hiện mã
  const name = (id) => state.nguoi_dung?.find((u) => u.ma_nd === id)?.ho_ten || id
  const seat = { CHU_TICH: 'Chủ tịch', THU_KY: 'Thư ký', UY_VIEN: 'Ủy viên' }
  const team = (g) => g?.thanh_vien.map((m) => `${name(m.ma_sv)} · ${m.ma_sv}`) || []
  const view = {
    ...state,
    nhom_sv: state.nhom_sv?.map((g) => ({
      ...g,
      members_list: team(g),
      gvhd_text: [g.ma_gvhd && name(g.ma_gvhd), g.ma_gvhd_de_xuat && g.ma_gvhd_de_xuat !== g.ma_gvhd && name(g.ma_gvhd_de_xuat) + ' (chờ Khoa duyệt)'].filter(Boolean).join('; ') || 'Chưa phân công',
      topic_text: state.de_tai?.filter((t) => t.ma_nhom === g.ma_nhom).map((t) => t.ten_de_tai).join('; ') || 'Chưa đăng ký',
      wishes_text: g.nguyen_vong.map((n) => name(n.ma_gv)).join(', '),
    })),
    de_tai: state.de_tai?.map((t) => { const g = state.nhom_sv?.find((x) => x.ma_nhom === t.ma_nhom); return { ...t, gvhd: name(g?.ma_gvhd), ten_nhom: g?.ten_nhom, members_list: team(g) } }),
    hoi_dong: state.hoi_dong?.map((h) => ({ ...h, members_list: h.thanh_vien.map((m) => `${seat[m.vai_tro_hd]}: ${name(m.ma_gv)}`),
      topics_list: state.phan_bo_de_tai_hoi_dong?.filter((p) => p.ma_hd === h.ma_hd).map((p) => state.de_tai?.find((t) => t.ma_de_tai === p.ma_de_tai)?.ten_de_tai).filter(Boolean) })),
    phan_bo_de_tai_hoi_dong: state.phan_bo_de_tai_hoi_dong?.map((p) => ({ ...p, members_list: team(state.nhom_sv?.find((g) => g.ma_nhom === state.de_tai?.find((t) => t.ma_de_tai === p.ma_de_tai)?.ma_nhom)) })),
    ho_so_bao_ve_bm09: state.ho_so_bao_ve_bm09?.map((h) => ({ ...h, phieu_gvhd: state.nhan_xet_bm07_bm08?.some((n) => n.ma_de_tai === h.ma_de_tai && n.loai_phieu === 'BM07_GVHD')
      ? `/api/topics/${h.ma_de_tai}/forms/BM-07?format=pdf` : 'Chưa có' })),
    nhan_xet_bm07_bm08: state.nhan_xet_bm07_bm08?.map((n) => ({ ...n, nguoi_ghi: name(n.ma_gv) })),
  }

  return (
    <div className={sidebarOpen ? 'layout' : 'layout sidebar-closed'}>
      <aside id="workspace-sidebar" className="workspace-sidebar" hidden={!sidebarOpen}>
        <a className="brand" href={'#' + slug(HOME)} onClick={(e) => { if (!leavePanel()) e.preventDefault() }}>
          <img className="brand-logo" src={fithouLogo} alt="" width="54" height="44" />
          <span><b>FITHOU</b><small>Đồ án và khóa luận</small></span>
        </a>
        <nav aria-label="Các phân hệ">
          {menu.map((name) => (
            <a key={name} aria-current={name === current ? 'page' : undefined} href={'#' + slug(name)} onClick={(e) => { if (!leavePanel()) return e.preventDefault(); setCurrent(name) }}>
              <span className="nav-icon" aria-hidden="true"><Icon name={NAV_ICONS[name]} size={19} /></span>{name}
            </a>
          ))}
        </nav>
        <div className="sidebar-note"><b>Khoa Công nghệ thông tin</b><small>Trường Đại học Mở Hà Nội</small></div>
      </aside>
      <div className="content">
        <header className="workspace-header">
          <div className="workspace-heading">
            <button type="button" className="btn icon-btn sidebar-toggle" title={sidebarOpen ? 'Ẩn menu' : 'Mở menu'} aria-label={sidebarOpen ? 'Ẩn menu' : 'Mở menu'} aria-expanded={sidebarOpen} aria-controls="workspace-sidebar"
              onClick={() => setSidebarOpen((open) => !open)}>
              <Icon name="menu" />
            </button>
            <span className="workspace-location">{current}</span>
          </div>
          <span className="who"><b>{user.hoTen}</b><small>{ROLE_NAMES[role]}</small></span>
          <div className="workspace-account-actions">
            {state.currentUserId && !state.mustChangePassword && <Notices state={state} />}
            <IconButton name="tailai" label="Tải lại dữ liệu" onClick={() => { if (leavePanel()) reload() }} />
            <Action action={PASSWORD} state={state} reload={reload} notify={setToast} autoOpen={state.mustChangePassword} icon="matkhau" iconOnly={!state.mustChangePassword} />
            <IconButton name="thoat" label="Đăng xuất" onClick={() => { if (leavePanel()) logout() }} />
          </div>
        </header>
        <PanelSlot />
        <main>
          <h1>{current === HOME ? 'Tổng quan đồ án' : current}</h1>
          {error && <p role="alert" className="alert">{error}</p>}
          {state.mustChangePassword && <p className="warning">Bạn đang dùng mật khẩu được cấp. Hãy bấm “Đổi mật khẩu” ở góc trên.</p>}
          {current === HOME && !state.mustChangePassword && <Overview state={view} todo={todo} open={setCurrent} destinations={menu} taskAction={taskAction} councilEvents={councilEvents(view.hoi_dong)} legend={LEGEND} editDeadlines={MODULES.flatMap((m) => m.actions)
            .filter((a) => a.title === 'Thiết lập mốc hạn' && allowed(a))
            .map((a) => <Action key={role} action={a} label="Sửa mốc hạn" icon="lich" iconOnly state={state} reload={reload} notify={setToast} />)} />}
          {current === HOME && ['BCN', 'TBM', 'GVU'].includes(role) && !state.mustChangePassword && state.de_tai && <Insights state={state} />}
          {!state.mustChangePassword && current === 'Quản trị hệ thống' && (() => {
            const tabs = [
              { id: 'dot', label: 'Đợt đồ án' },
              { id: 'taikhoan', label: 'Tài khoản' },
            ]
            const dotTitles = new Set(['Đợt đồ án', 'Cấu hình quy định đợt', 'Cấu hình trọng số điểm'])
            const inTab = (x) => dotTitles.has(x.title) === (adminTab === 'dot')
            const shownActions = actions.filter(inTab)
            const shownTables = page.tables.filter((t) => allowed(t) && inTab(t))
            return (
              <>
                <div className="tabs" role="tablist">
                  {tabs.map((t) => (
                    <button key={t.id} role="tab" aria-selected={adminTab === t.id} className={'btn' + (adminTab === t.id ? ' primary' : '')} onClick={() => { if (leavePanel()) setAdminTab(t.id) }}>{t.label}</button>
                  ))}
                </div>
                {shownActions.length > 0 && (
                  <div className="actions">
                    {shownActions.map((a) => <Action key={current + role + a.title} action={titled(a)} icon={iconOf(a.title).icon} state={state} reload={reload} notify={setToast} />)}
                  </div>
                )}
                <PanelSlot />
                {shownTables.map((t) => <Table key={current + t.title} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
              </>
            )
          })()}
          {!state.mustChangePassword && splitTabs && (
            <div className="tabs" role="tablist">
              {[['', 'Đăng ký và lập nhóm'], ['thieu', `Chưa đủ điều kiện (${ineligible(state).length})`]].map(([id, text]) => (
                <button key={id} role="tab" aria-selected={candidateTab === id} className={'btn' + (candidateTab === id ? ' primary' : '')} onClick={() => { if (leavePanel()) setCandidateTab(id) }}>{text}</button>
              ))}
            </div>
          )}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && buttons.length > 0 && (
            <div className="actions">
              {buttons.map((a, i) => {
                const start = focus?.action === a.title ? focus.start : undefined
                const t = { ...titled(a), start }
                const lbl = current === 'Đăng ký đề tài' && role === 'SV' && buttons.length > 1 ? `${i + 1}. ${t.title}` : undefined
                return <Action key={current + role + a.title + (start?.loai_hd || '')} action={t} label={lbl} icon={iconOf(a.title).icon} primary={todo.some((x) => x.focus?.action === a.title) && focus?.action === a.title} state={state} reload={reload} notify={setToast} />
              })}
            </div>
          )}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && <PanelSlot />}
          {!state.mustChangePassword && current === 'Hội đồng' && view.hoi_dong?.length > 0 && (
            <section className="card"><div className="card-head"><h2>Lịch hội đồng</h2></div>
              <Calendar label="Lịch họp hội đồng" legend={LEGEND.slice(0, 3)} events={councilEvents(view.hoi_dong)} />
            </section>
          )}
          {!state.mustChangePassword && actions.some((a) => a.custom === 'reminders') && <Reminders notify={setToast} />}
          {!state.mustChangePassword && current !== 'Quản trị hệ thống' && page?.tables.filter((t) => allowed(t) && inCandidateTab(t)).map((t) => <Table key={current + t.title} focus={focusOn(t.kind)} title={t.title} rows={t.rows(view)} cols={t.cols} state={state} rowActions={rowActions(t.kind)} search={t.search} empty={emptyHint(t.title)} />)}
        </main>
      </div>
      {toast && <div className="toast" role="status">{toast.text}</div>}
    </div>
  )
}
