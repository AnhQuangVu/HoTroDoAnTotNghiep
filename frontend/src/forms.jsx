// Xuất biểu mẫu ra Word hoặc PDF cho một đề tài: máy chủ chỉ liệt kê mẫu đã có dữ liệu.
import { useRef, useState } from 'react'
import { api, download } from './api.js'
import BusyButton from './busy.jsx'
import { IconButton } from './icon.jsx'
import { Panel, usePanel } from './panel.jsx'

export default function Forms({ topic }) {
  const button = useRef(null)
  const panel = usePanel()
  const [list, setList] = useState(null)
  const [error, setError] = useState('')

  async function open() {
    if (!panel.open(button.current)) return
    setList(null)
    setError('')
    try {
      setList((await api(`/topics/${topic.ma_de_tai}/forms`)).data)
    } catch (e) {
      setError(e.message)
    }
  }
  const save = (f, kind) => download(`/api/topics/${topic.ma_de_tai}/forms/${f.ma}?format=${kind}`, `${f.ten}.${kind}`).catch((e) => setError(e.message))

  return (
    <>
      <span ref={button} className="btn-holder"><IconButton name="bieumau" label="Biểu mẫu" aria-expanded={!!panel.host} onClick={open} /></span>
      <Panel p={panel} title="Biểu mẫu của đề tài" about={topic.ten_de_tai}>
        <div className="panel-body">
          {error && <p role="alert" className="alert">{error}</p>}
          {!list && !error && <p className="muted">Đang tải…</p>}
          {list && (
            <table className="grid">
              <thead><tr><th>Biểu mẫu</th><th>Word</th><th>PDF</th></tr></thead>
              <tbody>{list.map((f) => (
                <tr key={f.ma}><td>{f.ten}</td>
                  <td><BusyButton icon="word" label={'Tải Word: ' + f.ten} run={() => save(f, 'docx')} /></td>
                  <td><BusyButton icon="pdf" label={'Tải PDF: ' + f.ten} run={() => save(f, 'pdf')} /></td></tr>
              ))}</tbody>
            </table>
          )}
        </div>
      </Panel>
    </>
  )
}
