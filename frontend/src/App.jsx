import { useState } from 'react'
import Login from './pages/Login.jsx'
import { api } from './api.js'

// 7 phân hệ theo sơ đồ phân rã chức năng. Mỗi phân hệ thêm một trang trong src/pages.
const MODULES = ['Quản trị hệ thống', 'Đăng ký đề tài', 'Thực hiện đề tài', 'Xét bảo vệ', 'Hội đồng', 'Điểm', 'Hỗ trợ tra cứu']

export default function App() {
  const [user, setUser] = useState(null)
  const [current, setCurrent] = useState(MODULES[0])
  if (!user) return <Login onLogin={setUser} />

  function logout() {
    api('/auth/logout', {}).catch(() => {})
    sessionStorage.clear()
    setUser(null)
  }

  return (
    <div className="layout">
      <nav>
        {MODULES.map((m) => <button key={m} aria-current={m === current} onClick={() => setCurrent(m)}>{m}</button>)}
        <button onClick={logout}>Đăng xuất</button>
      </nav>
      <main>
        <p>{user.hoTen} ({user.roles.join(', ')})</p>
        <h1>{current}</h1>
        <p>Chưa cài đặt.</p>
      </main>
    </div>
  )
}
