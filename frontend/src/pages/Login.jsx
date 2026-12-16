import { useState } from 'react'
import fithouLogo from '../assets/fithou-logo.png'
import { api } from '../api.js'

const STEPS = [
  ['Đăng ký đề tài', 'Lập nhóm, chọn giảng viên, nộp đề cương'],
  ['Thực hiện', 'Nộp tiến độ tuần, báo cáo BC1 và BC2'],
  ['Bảo vệ', 'Hồ sơ, phản biện, hội đồng chấm'],
  ['Hoàn thành', 'Chỉnh sửa, lưu chiểu, khóa sổ điểm'],
]

export default function Login({ onLogin, notice }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    try {
      const { data } = await api('/auth/login', Object.fromEntries(new FormData(e.target)))
      sessionStorage.setItem('token', data.token)
      sessionStorage.setItem('refreshToken', data.refreshToken)
      sessionStorage.setItem('role', data.activeRole)
      onLogin(data)
    } catch (err) {
      setError(err.message)
      setBusy(false)
    }
  }

  return (
    <div className="login-wrap">
      <div className="login-card">
        <div className="login-info">
          <small>KHOA CÔNG NGHỆ THÔNG TIN, ĐẠI HỌC MỞ HÀ NỘI</small>
          <h1>Hệ thống hỗ trợ đồ án tốt nghiệp</h1>
          <ol>
            {STEPS.map(([title, note]) => <li key={title}><b>{title}</b><span>{note}</span></li>)}
          </ol>
        </div>
        <form className="login" onSubmit={submit}>
          <div className="login-heading">
            <img className="brand-logo" src={fithouLogo} alt="FITHOU" width="54" height="44" />
            <h2>Đăng nhập</h2>
          </div>
          {notice && !error && <p role="status" className="warning">{notice}</p>}
          <label>Mã người dùng hoặc email<input name="identity" autoComplete="username" required autoFocus /></label>
          <label>Mật khẩu<input name="password" type="password" autoComplete="current-password" required /></label>
          {error && <p role="alert" className="alert">{error}</p>}
          <button className="btn primary" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
          <p className="muted">Quên mật khẩu? Liên hệ Quản trị viên để được cấp lại.</p>
        </form>
      </div>
    </div>
  )
}
