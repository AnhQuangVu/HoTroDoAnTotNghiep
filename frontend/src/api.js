// Gửi yêu cầu kèm token. Access token hết hạn (30 phút) thì đổi bằng refresh token rồi gửi lại một lần.
async function request(url, init = {}) {
  const send = () => fetch(url, {
    ...init,
    headers: {
      ...init.headers,
      ...(sessionStorage.getItem('token') && { Authorization: 'Bearer ' + sessionStorage.getItem('token') }),
    },
  })
  let res = await send()
  if (res.status === 401 && sessionStorage.getItem('refreshToken') && !['/api/auth/login', '/api/auth/refresh'].includes(url)) {
    const r = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: sessionStorage.getItem('refreshToken'), role: sessionStorage.getItem('role') }),
    })
    if (r.ok) {
      sessionStorage.setItem('token', (await r.json()).data.token)
      res = await send()
    } else if (r.status === 401 || r.status === 403) {
      // refresh token hết hạn hoặc bị thu hồi: xóa phiên, App đưa về màn đăng nhập
      sessionStorage.clear()
      window.dispatchEvent(new Event('session-expired'))
    }
  }
  return res
}

// Mọi phản hồi của máy chủ có dạng { ok, message, data }.
async function unwrap(res) {
  const json = await res.json().catch(() => ({ ok: false, message: 'Lỗi máy chủ: ' + res.status }))
  if (!json.ok) throw new Error(json.message)
  return json
}

export async function api(path, body) {
  return unwrap(await request('/api' + path, body
    ? { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
    : {}))
}

export async function upload(file) {
  const form = new FormData()
  form.append('file', file)
  return (await unwrap(await request('/api/upload', { method: 'POST', body: form }))).data
}

// Tệp trên máy chủ cần token nên không mở bằng thẻ <a> được: tải về rồi lưu.
export async function download(url, name) {
  const res = await request(url)
  if (!res.ok) return unwrap(res)
  const link = document.createElement('a')
  link.href = URL.createObjectURL(await res.blob())
  link.download = name || url.split('/').pop()
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
