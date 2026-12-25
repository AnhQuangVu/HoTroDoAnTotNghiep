// Khung mở ngay trong trang, dưới dòng hoặc nút vừa bấm, thay cho hộp thoại: người dùng vẫn thấy bảng phía sau.
// Mỗi lúc chỉ mở một khung. Đang nhập dở thì hỏi lại trước khi đóng, chuyển trang, bấm Back hoặc tải lại.
import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { IconButton } from './icon.jsx'

let active = null
let ownBack = false // Back do chính mã này gọi để bỏ mục đã thêm

window.addEventListener('popstate', () => {
  if (ownBack) { ownBack = false; return }
  // đang xem tệp toàn màn hình: Back chỉ đóng phần xem
  const viewer = document.querySelector('dialog[open]')
  if (viewer) { viewer.close(); if (active) history.pushState({ panel: true }, ''); return }
  if (active && !active.close('leave')) history.pushState({ panel: true }, '')
})
window.addEventListener('beforeunload', (e) => { if (active?.dirty()) e.preventDefault() })

/** Chỗ để khung hiện ra: đặt ngay sau phần có nút. */
export const PanelSlot = () => <div className="panel-slot" />

/** Chỗ gần nhất phía sau phần tử: dòng phụ của bảng hoặc một PanelSlot. */
export function slotFor(el) {
  for (let x = el; x; x = x.parentElement) {
    const next = x.nextElementSibling
    if (next?.classList.contains('panel-slot')) return next
    if (next?.classList.contains('panel-row')) return next.firstElementChild
  }
  return document.querySelector('.panel-slot')
}

/** Gọi trước khi rời trang hoặc tải lại dữ liệu; false khi còn nội dung đang nhập và người dùng cần trả lời. */
export const leavePanel = () => !active || active.close('leave')
export const panelOpen = () => !!document.querySelector('.panel')

export function usePanel({ dirty = false, locked = false, onClose } = {}) {
  const box = useRef(null), trigger = useRef(null), self = useRef({}).current, live = useRef({})
  const [host, setHost] = useState(null)
  const [asking, setAsking] = useState(false)
  live.current = { ...live.current, dirty, locked, onClose }

  // how: undefined là người dùng đóng, 'leave' là rời trang, 'switch' là mở khung khác
  function finish(how) {
    if (!live.current.open) return
    live.current.open = false
    if (active === self) active = null
    setHost(null)
    setAsking(false)
    if (how === 'leave') { if (history.state?.panel) history.replaceState(null, '') } else if (!how && history.state?.panel) { ownBack = true; history.back() }
    if (!how) trigger.current?.focus?.({ preventScroll: true })
    live.current.onClose?.()
    document.dispatchEvent(new Event('panel-closed'))
  }
  self.dirty = () => live.current.dirty
  self.close = (how) => {
    if (live.current.locked || live.current.dirty) {
      if (!live.current.locked) setAsking(true)
      box.current?.scrollIntoView({ block: 'nearest' })
      return false
    }
    finish(how)
    return true
  }

  function open(el) {
    if (active === self) { self.close(); return false }
    if (active && !active.close('switch')) return false
    trigger.current = el
    if (!history.state?.panel) history.pushState({ panel: true }, '')
    active = self
    live.current.open = true
    setHost(slotFor(el))
    return true
  }

  useEffect(() => {
    if (!host || !box.current) return
    box.current.scrollIntoView({ block: 'nearest' })
    ;(box.current.querySelector('.fields input:not([type=hidden]):not([tabindex="-1"]), .fields select, .fields textarea') || box.current.querySelector('h3'))?.focus({ preventScroll: true })
  }, [host])
  useEffect(() => () => { if (active === self) { active = null; if (history.state?.panel) history.replaceState(null, '') } }, [])

  return { host, box, asking, setAsking, open, close: () => self.close(), finish: () => finish() }
}

export function Panel({ p, title, about, fixed, children }) {
  if (!p.host) return null
  return createPortal(
    <section className="panel" ref={p.box} role="region" aria-label={title}
      onKeyDown={(e) => { if (e.key === 'Escape' && !e.target.closest('dialog')) { e.stopPropagation(); p.asking ? p.setAsking(false) : p.close() } }}>
      <header className="panel-head">
        <div><h3 tabIndex={-1}>{title}</h3>{about && <p className="about">{about}</p>}</div>
        {!fixed && <IconButton name="dong" label="Đóng" className="ghost" onClick={p.close} />}
      </header>
      {p.asking && (
        <div className="ask" role="alert">
          <span>Nội dung vừa nhập chưa được gửi. Bỏ nội dung này?</span>
          <button type="button" className="btn small" onClick={p.finish}>Bỏ và đóng</button>
          <button type="button" className="btn small primary" autoFocus onClick={() => p.setAsking(false)}>Nhập tiếp</button>
        </div>
      )}
      {children}
    </section>, p.host)
}
