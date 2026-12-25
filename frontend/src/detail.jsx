// Gom mọi thứ của một đề tài vào một chỗ. Chỉ hiển thị những gì /state đã cho phép người này xem.
import { useEffect, useRef, useState } from 'react'
import { badge, date } from './labels.js'
import { FileLink } from './files.jsx'
import Comments from './comments.jsx'
import { documentKind, reviewRounds } from './modules/chung.js'

const STEPS = ['Lập nhóm', 'Đề cương', 'BC1', 'BC2', 'Phản biện', 'Bảo vệ', 'Lưu chiểu']
const AT = {
  CHO_SUA_DE_CUONG: 1, MOI_DANG_KY: 1, CHO_KHOA_DUYET: 1, DANG_THUC_HIEN: 2, DU_DK_BC1: 2, DA_CHAM_BC1: 3, DU_DK_BC2: 3,
  DA_CHAM_BC2: 4, DU_DK_BAO_VE: 5, KHONG_DU_DK: 4, CHO_BAO_VE_LAI: 5, KHONG_DAT: 5, DA_BAO_VE_CHO_SUA: 6, HOAN_THANH_LUU_CHIEU: 7,
}
const MOC = { DE_CUONG: 'Đề cương', TIEN_DO_1: 'Tiến độ 1', TIEN_DO_2: 'Tiến độ 2', BAO_CAO: 'Báo cáo', TUAN_BM04: 'Tuần' }

const weekly = (n) => (n.moc_tien_do === 'TUAN_BM04' ? `Tuần ${n.tuan_thu ?? ''}`.trim()
  : (MOC[n.moc_tien_do] || n.moc_tien_do) + (n.tuan_thu ? ` (tuần ${n.tuan_thu})` : ''))

function Stepper({ status }) {
  const at = AT[status] ?? 0
  const failed = status === 'KHONG_DAT' || status === 'KHONG_DU_DK'
  return (
    <ol className="stepper">
      {STEPS.map((s, i) => <li key={s} className={i < at ? 'done' : i === at ? (failed ? 'failed' : 'now') : ''}>{s}</li>)}
    </ol>
  )
}

function Block({ title, rows, list }) {
  return (
    <section>
      <h4>{title}</h4>
      {rows.length === 0 ? <p className="muted">Chưa có.</p> : <ul className={list}>{rows}</ul>}
    </section>
  )
}

const file = (key, label, url) => (url ? <li key={key}><span>{label}</span><span className="buttons"><FileLink url={url} /></span></li> : null)

export default function TopicDetail({ topic, state }) {
  const dialog = useRef(null)
  const [open, setOpen] = useState(false)
  const id = topic.ma_de_tai
  const of = (list) => (state[list] || []).filter((x) => x.ma_de_tai === id)
  const person = (ma) => state.nguoi_dung?.find((u) => u.ma_nd === ma)?.ho_ten || ma || '—'
  const group = state.nhom_sv?.find((g) => g.ma_nhom === topic.ma_nhom)
  const council = (ma) => state.hoi_dong?.find((h) => h.ma_hd === ma)
  const dossier = of('ho_so_bao_ve_bm09')[0]

  // Mở thì thêm một mục vào lịch sử, để Back chỉ đóng hộp thoại.
  useEffect(() => {
    if (!open) return
    // đóng cả khung xem PDF đang mở bên trong, nếu không nó vẫn chặn trang dù không còn nhìn thấy
    const back = () => {
      dialog.current?.querySelectorAll('dialog[open]').forEach((d) => d.close())
      dialog.current?.close()
    }
    window.addEventListener('popstate', back)
    return () => window.removeEventListener('popstate', back)
  }, [open])

  // hội đồng theo thứ tự thời gian; mỗi lần bảo vệ giữ biên bản và điểm riêng của hội đồng đó
  const slots = of('phan_bo_de_tai_hoi_dong').sort((a, b) => String(council(a.ma_hd)?.ca_hop).localeCompare(String(council(b.ma_hd)?.ca_hop)))
  const defenses = slots.filter((p) => council(p.ma_hd)?.loai_hd === 'BAO_VE')
  const progress = slots.filter((p) => council(p.ma_hd)?.loai_hd !== 'BAO_VE')
  const attempt = (p, name) => {
    const h = council(p.ma_hd)
    const b = of('bien_ban_hoi_dong').find((x) => x.ma_hd === p.ma_hd)
    const marks = of('diem_hoi_dong_theo_lan').filter((x) => x.ma_hd === p.ma_hd)
    return (
      <li key={p.ma_hd}>{name}{h?.ca_hop ? `, ${date(h.ca_hop)}` : ''}{h?.phong_hoc ? `, phòng ${h.phong_hoc}` : ''}
        {['DAT_CHO_SUA', 'KHONG_DAT'].includes(p.ket_luan_hd) && <><br />Kết luận: <b>{p.ket_luan_hd === 'KHONG_DAT' ? 'Không đạt' : 'Đạt, chờ chỉnh sửa'}</b></>}
        {marks.length > 0 && <><br />Điểm hội đồng: {marks.map((m) => `${person(m.ma_sv)} ${m.diem}`).join(', ')}</>}
        {b && <><br />Hỏi đáp: {b.noi_dung_hoi_dap || '—'}<br />Yêu cầu chỉnh sửa: {b.yeu_cau_chinh_sua || '—'}</>}
      </li>
    )
  }

  function closed(e) {
    if (e.target !== dialog.current) return // khung xem PDF bên trong đóng thì giữ nguyên trang chi tiết
    setOpen(false)
    if (history.state?.detail === id) history.back() // đóng bằng nút hoặc Esc: bỏ mục đã thêm
  }

  function show() {
    history.pushState({ detail: id }, '')
    setOpen(true)
    dialog.current.showModal()
    dialog.current.querySelector('h3').focus()
  }

  return (
    <>
      <button type="button" className="link" onClick={show}>{topic.ten_de_tai}</button>
      <dialog ref={dialog} className="wide" onClose={closed}>
        <div className="assistant">
          <h3 tabIndex={-1}>{topic.ten_de_tai}</h3>
          {open && (
            <>
              <Stepper status={topic.trang_thai_de_tai} />
              <p><b>Trạng thái:</b> {badge(topic.trang_thai_de_tai)?.[0] || topic.trang_thai_de_tai}<br />
                <b>Nhóm:</b> {group ? `${group.ten_nhom} (${group.thanh_vien.map((m) => person(m.ma_sv)).join(', ')})` : '—'}<br />
                <b>Giảng viên hướng dẫn:</b> {person(group?.ma_gvhd)}<br />
                <b>Giảng viên phản biện:</b> {person(topic.ma_gvpb)}</p>
              {topic.yeu_cau_sua_de_cuong && <p className="warning">Đề cương cần sửa: {topic.yeu_cau_sua_de_cuong}</p>}
              {(topic.muc_tieu || topic.pham_vi || topic.cong_nghe) && (
                <p><b>Mục tiêu:</b> {topic.muc_tieu || '—'}<br /><b>Phạm vi:</b> {topic.pham_vi || '—'}<br /><b>Công nghệ:</b> {topic.cong_nghe || '—'}</p>
              )}
              <Block title="Yêu cầu theo mốc" rows={of('yeu_cau_moc').map((y) => <li key={y.moc}>{MOC[y.moc] || y.moc}: {y.noi_dung}</li>)} />
              <Block title="Tài liệu đã nộp" list="files" rows={[
                ...of('lich_su_tai_lieu').filter((x) => x.loai_tai_lieu !== 'SUA_PHAN_BIEN').map((x) => file('ls' + x.ma_ls, `${documentKind(x)} (bản ${x.phien_ban})`, x.tep_url)),
                ...of('nop_san_pham_dot').flatMap((n) => [
                  file('n' + n.ma_nop, weekly(n), n.tep_bao_cao_url),
                  file('s' + n.ma_nop, 'Mã nguồn, ' + weekly(n), n.tep_source_url),
                ]),
                ...(dossier ? [['bm02', 'Phiếu thông tin đề tài', dossier.bm02_url], ['bc', 'Báo cáo', dossier.bao_cao_url], ['tt', 'Bản tóm tắt', dossier.tom_tat_url],
                  ['sl', 'Slide', dossier.slide_url], ['mn', 'Mã nguồn', dossier.source_code_url]].map(([k, l, u]) => file(k, l + ' (hồ sơ bảo vệ, bản đang dùng)', u)) : []),
              ].filter(Boolean)} />
              {reviewRounds(state, id).length > 0 && <Block title="Góp ý phản biện" rows={reviewRounds(state, id).map((x) => (
                <li key={x.phien_ban}><b>Lần {x.phien_ban}</b>{x.ngay_tao ? `, nộp ngày ${date(x.ngay_tao.slice(0, 10))}` : ''}<br />Cần sửa: {x.gop_y}<br />Trả lời: {x.tra_loi}
                  {x.tep_url && <> <span className="buttons"><FileLink url={x.tep_url} /></span></>}
                </li>
              ))} />}
              <Block title="Nhận xét" rows={of('nhan_xet_bm07_bm08').map((n) => (
                <li key={n.ma_nx}><b>{badge(n.loai_phieu)?.[0] || n.loai_phieu}, {person(n.ma_gv)}:</b> {n.noi_dung_nhan_xet}
                  {n.cau_hoi_phan_bien?.length > 0 && <><br />Câu hỏi phản biện:<ol>{n.cau_hoi_phan_bien.map((q, i) => <li key={i}>{q}</li>)}</ol></>}
                </li>
              ))} />
              <Block title={defenses.length > 1 ? 'Điểm học phần (kết quả mới nhất)' : 'Điểm học phần'} rows={of('diem_hoc_phan_sv').map((d) => (
                <li key={d.ma_sv}>{person(d.ma_sv)}: quá trình {d.a11_5 ?? '—'}, người hướng dẫn {d.a12_10 ?? '—'}, BC1 {d.a13_15 ?? '—'}, BC2 {d.a14_15 ?? '—'}, bảo vệ {d.a22_55 ?? '—'}, tổng kết <b>{d.diem_tong_ket ?? '—'}</b></li>
              ))} />
              {progress.length > 0 && <Block title="Hội đồng báo cáo tiến độ" rows={progress.map((p) => attempt(p, council(p.ma_hd)?.ten_hd || p.ma_hd))} />}
              {defenses.length === 0 && <Block title="Bảo vệ" rows={[]} />}
              {defenses.map((p, i) => <Block key={p.ma_hd} title={`Bảo vệ lần ${i + 1}`} rows={[attempt(p, council(p.ma_hd)?.ten_hd || p.ma_hd)]} />)}
              {topic.sv_hoan_bao_ve?.length > 0 && <Block title="Được hoãn, chờ bảo vệ buổi sau" rows={topic.sv_hoan_bao_ve.map((sv) => <li key={sv}>{person(sv)}</li>)} />}
              {of('hoan_bao_ve').length > 0 && <Block title="Hoãn bảo vệ" rows={of('hoan_bao_ve').map((h, i) => (
                <li key={i}>{h.ten_hd}, hoãn ngày {date(h.thoi_gian.slice(0, 10))}: {h.ly_do}</li>
              ))} />}
              {open && (state.activeRole === 'SV' || (state.activeRole === 'GV' && [group?.ma_gvhd, topic.ma_gvpb].includes(state.currentUserId))) && <Comments id={id} />}
            </>
          )}
          <div className="dialog-foot"><button type="button" className="btn ghost" onClick={() => dialog.current.close()}>Đóng</button></div>
        </div>
      </dialog>
    </>
  )
}
