import { useState } from 'react'
import { api } from '../api.js'

export default function Login({ onLogin }) {
  const [error, setError] = useState('')

  async function submit(e) {
    e.preventDefault()
    try {
      const { data } = await api('/auth/login', Object.fromEntries(new FormData(e.target)))
      sessionStorage.setItem('token', data.token)
      sessionStorage.setItem('refreshToken', data.refreshToken)
      sessionStorage.setItem('role', data.activeRole)
      onLogin(data)
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <form className="login" onSubmit={submit}>
      <h1>Đăng nhập</h1>
      <label>Mã người dùng hoặc email<input name="identity" required /></label>
      <label>Mật khẩu<input name="password" type="password" required /></label>
      {error && <p role="alert">{error}</p>}
      <button>Đăng nhập</button>
    </form>
  )
}
