// Trợ lý cho giảng viên phản biện (FR-09.2). POST /api/topics/{id}/assistant →
//   { bo_cuc: [{ muc, dat, ghi_chu }], tom_tat: "…", cau_hoi: ["…"], da_an: số thông tin cá nhân đã ẩn, ai: có dùng AI không }
import { useRef, useState } from 'react'
import { api } from './api.js'
import { FileLink } from './files.jsx'
import Icon from './icon.jsx'
import { Panel, usePanel } from './panel.jsx'

// Chỉ để xem bố cục màn hình khi máy chủ chưa có. Luôn hiện kèm cảnh báo "dữ liệu minh họa".
const SAMPLE = {
  da_an: 4,
  bo_cuc: [
    { muc: 'Mở đầu', dat: true, ghi_chu: 'Có lý do chọn đề tài và mục tiêu.' },
    { muc: 'Cơ sở lý thuyết', dat: true, ghi_chu: '' },
    { muc: 'Phân tích và thiết kế', dat: true, ghi_chu: '' },
    { muc: 'Kiểm thử', dat: false, ghi_chu: 'Không tìm thấy mục kết quả kiểm thử.' },
    { muc: 'Tài liệu tham khảo', dat: true, ghi_chu: '' },
  ],
  tom_tat: 'Đoạn tóm tắt nội dung báo cáo sẽ hiện ở đây: bài toán, cách giải quyết, kết quả đạt được và phần còn hạn chế.',
  cau_hoi: [
    'Hệ thống phân quyền giữa các vai trò được kiểm tra ở đâu?',
    'Kết quả kiểm thử được đo bằng những tiêu chí nào?',
    'Nếu dữ liệu tăng gấp mười lần thì phần nào cần thay đổi?',
  ],
}

export default function Assistant({ topic, reportUrl, notify }) {
  const button = useRef(null)
  const [result, setResult] = useState(null)
  const [sample, setSample] = useState(false)
  const [picked, setPicked] = useState([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const panel = usePanel()

  function show(data, isSample) {
    setResult(data)
    setSample(isSample)
    setPicked([])
    setError('')
  }

  async function analyze() {
    setBusy(true)
    show(null, false)
    try {
      const { data } = await api(`/topics/${topic.ma_de_tai}/assistant`, {})
      show(data, false)
    } catch (e) {
      setError(e.message)
    }
    setBusy(false)
  }

  const toggle = (q, on) => setPicked((old) => (on ? [...old, q] : old.filter((x) => x !== q)))

  async function copy() {
    try {
      await navigator.clipboard.writeText(picked.join('\n'))
    } catch {
      return setError('Trình duyệt không cho sao chép. Hãy bôi đen câu hỏi để chép tay.')
    }
    panel.close()
    notify(`Đã sao chép ${picked.length} câu hỏi. Dán vào ô câu hỏi của phiếu nhận xét phản biện.`)
  }

  return (
    <>
      <button ref={button} type="button" className="btn small" aria-expanded={!!panel.host} onClick={() => { if (panel.open(button.current)) show(null, false) }}><Icon name="troly" />Trợ lý phản biện</button>
      <Panel p={panel} title="Trợ lý phản biện" about={topic.ten_de_tai}>
        <div className="panel-body">
          <p>Báo cáo: {reportUrl ? <FileLink url={reportUrl} /> : 'chưa nộp'}</p>
          <p className="muted">Họ tên, mã sinh viên và email được ẩn trước khi phân tích. Kết quả chỉ để tham khảo, giảng viên phản biện tự đánh giá và quyết định.</p>
          <div className="actions">
            <button className="btn primary" disabled={busy || !reportUrl} onClick={analyze}>{busy ? 'Đang phân tích…' : 'Phân tích báo cáo'}</button>
            <button className="btn" onClick={() => show(SAMPLE, true)}>Xem bố cục mẫu</button>
          </div>
          {busy && <p role="status" className="muted">AI đang đọc báo cáo, có thể mất một đến hai phút. Bạn cứ để khung này mở.</p>}
          {error && <p role="alert" className="alert">{error}</p>}
          {result && (
            <div>
              {sample && <p className="warning">DỮ LIỆU MINH HỌA, không phải kết quả phân tích báo cáo này.</p>}
              <p>Đã ẩn {result.da_an} thông tin cá nhân.</p>
              <h4>Rà bố cục (không dùng AI)</h4>
              <table className="grid">
                <thead><tr><th>Mục</th><th>Kết quả</th><th>Ghi chú</th></tr></thead>
                <tbody>
                  {result.bo_cuc.map((r) => (
                    <tr key={r.muc}><td>{r.muc}</td><td><span className={'badge ' + (r.dat ? 'green' : 'amber')}>{r.dat ? 'Có' : 'Thiếu'}</span></td><td>{r.ghi_chu || '—'}</td></tr>
                  ))}
                </tbody>
              </table>
              {!sample && !result.ai && result.sai_dinh_dang && <p className="warning">AI trả lời không đúng định dạng. Bấm Phân tích báo cáo để thử lại.</p>}
              {!sample && !result.ai && !result.sai_dinh_dang && <p className="warning">Chưa có dịch vụ AI (chưa cấu hình hoặc đang lỗi): chỉ rà bố cục, không có tóm tắt và câu hỏi gợi ý.</p>}
              {result.ai && result.da_cat && <p className="warning">Báo cáo dài nên AI chỉ đọc phần đầu và phần cuối.</p>}
              <h4>Tóm tắt (AI viết)</h4>
              <p>{result.tom_tat}</p>
              <h4>Câu hỏi AI gợi ý</h4>
              {result.cau_hoi.map((q) => (
                <label key={q} className="check">
                  <input type="checkbox" checked={picked.includes(q)} onChange={(e) => toggle(q, e.target.checked)} />{q}
                </label>
              ))}
            </div>
          )}
          <div className="dialog-foot">
            <button className="btn primary" disabled={!picked.length || sample} onClick={copy}><Icon name="chep" />Sao chép câu đã chọn</button>
          </div>
        </div>
      </Panel>
    </>
  )
}
