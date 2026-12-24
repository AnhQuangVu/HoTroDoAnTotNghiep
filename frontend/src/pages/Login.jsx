import { useState } from 'react'
import fithouLogo from '../assets/fithou-logo.png'
import { api } from '../api.js'

const STEPS = [
  ['Đăng ký đề tài', 'Lập nhóm, phân công giảng viên, nộp đề cương'],
  ['Thực hiện', 'Nộp tiến độ tuần, báo cáo BC1 và BC2'],
  ['Bảo vệ', 'Hồ sơ, phản biện, hội đồng chấm'],
  ['Hoàn thành', 'Chỉnh sửa, lưu chiểu, khóa sổ điểm'],
]

export default function Login({ onLogin, notice }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [showPw, setShowPw] = useState(false)

  const onInvalid = (msg) => (e) => e.target.setCustomValidity(e.target.validity.valueMissing ? msg : '')
  const clearValidity = (e) => e.target.setCustomValidity('')

  async function submit(e) {
    e.preventDefault()
    setError('')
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
          <small className="req-note">Các trường có dấu <em>*</em> là bắt buộc.</small>
          {notice && !error && <p role="status" className="warning">{notice}</p>}
          <label>
            <span>Mã người dùng hoặc email <em>*</em></span>
            <input name="identity" autoComplete="username" required autoFocus
              onInvalid={onInvalid('Vui lòng nhập mã người dùng hoặc email.')} onInput={clearValidity} />
          </label>
          <label>
            <span>Mật khẩu <em>*</em></span>
            <div className="pw-field">
              <input name="password" type={showPw ? 'text' : 'password'} autoComplete="current-password" required
                onInvalid={onInvalid('Vui lòng nhập mật khẩu.')} onInput={clearValidity} />
              <button type="button" className="btn small" onClick={() => setShowPw((s) => !s)}>{showPw ? 'Ẩn' : 'Hiện'}</button>
            </div>
          </label>
          {error && <p role="alert" className="alert">{error}</p>}
          <button className="btn primary" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
          <p className="muted">Quên mật khẩu? Liên hệ Quản trị viên để được cấp lại.</p>
        </form>
      </div>
    </div>
  )
}
