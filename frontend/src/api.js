// Gửi yêu cầu kèm token. Access token hết hạn (30 phút) thì đổi bằng refresh token rồi gửi lại một lần.
async function request(url, init = {}) {
  const send = async () => {
    try {
      return await fetch(url, {
        ...init,
        headers: {
          ...init.headers,
          ...(sessionStorage.getItem('token') && { Authorization: 'Bearer ' + sessionStorage.getItem('token') }),
        },
      })
    } catch {
      throw new Error('Không kết nối được với máy chủ. Vui lòng kiểm tra kết nối mạng hoặc thử lại sau.')
    }
  }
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

export async function writeXlsx(rows, title) {
  const res = await request('/api/xlsx', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ rows, title }) })
  if (!res.ok) await unwrap(res)
  return res.blob()
}

export async function readXlsx(file) {
  const form = new FormData()
  form.append('file', file)
  return (await unwrap(await request('/api/xlsx/read', { method: 'POST', body: form }))).data
}

// fetch không báo được tiến trình gửi nên dùng XMLHttpRequest.
export async function upload(file, onProgress) {
  await api('/auth/me') // làm mới token trước, vì yêu cầu dưới đây không tự làm mới
  const form = new FormData()
  form.append('file', file)
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', '/api/upload')
    xhr.setRequestHeader('Authorization', 'Bearer ' + sessionStorage.getItem('token'))
    xhr.upload.onprogress = (e) => e.lengthComputable && onProgress?.(Math.round((e.loaded / e.total) * 100))
    xhr.onerror = () => reject(new Error('Mất kết nối khi đang tải lên.'))
    xhr.onload = () => {
      let json
      try { json = JSON.parse(xhr.responseText) } catch { json = { ok: false, message: 'Lỗi máy chủ: ' + xhr.status } }
      if (json.ok) resolve(json.data)
      else reject(new Error(json.message))
    }
    xhr.send(form)
  })
}

// Địa chỉ tạm trong trình duyệt để xem PDF mà không lưu về máy. Máy chủ trả mọi tệp là octet-stream
// nên phải gán kiểu PDF thì trình duyệt mới hiển thị.
export async function fileBlob(url) {
  const res = await request(url)
  if (!res.ok) await unwrap(res)
  return res.blob()
}

export async function blobUrl(url) {
  return URL.createObjectURL(new Blob([await fileBlob(url)], { type: 'application/pdf' }))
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
