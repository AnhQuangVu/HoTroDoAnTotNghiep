// Mọi phản hồi của máy chủ có dạng { ok, message, data }.
export async function api(path, body) {
  const send = () => fetch('/api' + path, {
    method: body ? 'POST' : 'GET',
    headers: {
      ...(body && { 'Content-Type': 'application/json' }),
      ...(sessionStorage.getItem('token') && { Authorization: 'Bearer ' + sessionStorage.getItem('token') }),
    },
    body: body && JSON.stringify(body),
  })
  let res = await send()
  // access token hết hạn (30 phút): đổi bằng refresh token rồi gửi lại một lần
  if (res.status === 401 && sessionStorage.getItem('refreshToken') && !path.startsWith('/auth/')) {
    const r = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: sessionStorage.getItem('refreshToken'), role: sessionStorage.getItem('role') }),
    })
    if (r.ok) {
      sessionStorage.setItem('token', (await r.json()).data.token)
      res = await send()
    }
  }
  const json = await res.json().catch(() => ({ ok: false, message: 'Lỗi máy chủ: ' + res.status }))
  if (!json.ok) throw new Error(json.message)
  return json
}
