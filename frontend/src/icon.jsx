// Biểu tượng nét mảnh dùng chung. Nút chỉ có hình luôn kèm tên (aria-label, title) để đọc được khi rê chuột hoặc dùng trình đọc màn hình.
const PATHS = {
  xem: 'M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z',
  tai: 'M12 3v12m-5-5 5 5 5-5M4 20h16',
  nop: 'M12 21V9m-5 5 5-5 5 5M4 4h16',
  excel: 'M4 3h16v18H4zM4 9h16M4 15h16M10 3v18',
  word: 'M6 2h9l4 4v16H6zM14 2v5h5M9 12l1.5 6 1.5-4 1.5 4 1.5-6',
  pdf: 'M6 2h9l4 4v16H6zM14 2v5h5M9 13h6M9 17h6',
  mo: 'M14 4h6v6M20 4l-9 9M18 14v6H4V6h6',
  dong: 'M5 5l14 14M19 5 5 19',
  duyet: 'M4 12.5l5 5L20 6.5',
  sua: 'M4 20h4L19 9l-4-4L4 16zM13 7l4 4',
  ky: 'M3 20h18M5 16c3-9 6-13 8-12s-4 9-2 10 3-3 4-3 0 3 5 2',
  khoa: 'M5 11h14v10H5zM8 11V7a4 4 0 0 1 8 0v4',
  mokhoa: 'M5 11h14v10H5zM8 11V7a4 4 0 0 1 7.7-1.5',
  matkhau: 'M15 3a6 6 0 1 0 0 12 6 6 0 0 0 0-12zM10.5 13.5 3 21v-3M6 18l2 2M16 8h.01',
  nguoi: 'M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c0-4 3.6-6 8-6s8 2 8 6',
  themnguoi: 'M9 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM2 21c0-4 3-6 7-6 1.6 0 3 .3 4.2.9M18 14v7m-3.5-3.5h7',
  botnguoi: 'M9 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM2 21c0-4 3-6 7-6s7 2 7 6M16 11h6',
  sao: 'M12 3l2.7 5.7 6.3.8-4.6 4.3 1.2 6.2L12 17l-5.6 3 1.2-6.2L3 9.5l6.3-.8z',
  lich: 'M3 5h18v16H3zM3 10h18M8 2v5M16 2v5',
  phong: 'M12 21s7-6.5 7-12a7 7 0 0 0-14 0c0 5.5 7 12 7 12zM12 6.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z',
  gui: 'M21 3 10 14M21 3l-7 18-4-7-7-4z',
  hoan: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3.5 2',
  so: 'M5 3h14v18H5zM9 3v18M12 8h4M12 12h4',
  bieumau: 'M7 3h12v14H7zM7 7H4v14h12v-4M10 8h6M10 12h6',
  goi: 'M4 7h16v13H4zM4 7l2-4h12l2 4M10 11h4',
  tailai: 'M20 11a8 8 0 1 0-2.3 6M20 5v6h-6',
  thoat: 'M10 4H4v16h6M9 12h12m-4-4 4 4-4 4',
  menu: 'M4 6h16M4 12h16M4 18h16',
  sangtrai: 'M15 5l-7 7 7 7', sangphai: 'M9 5l7 7-7 7',
  nha: 'M3 11l9-8 9 8M6 9v12h12V9', danhsach: 'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01',
  tiendo: 'M4 20V10M10 20V4M16 20v-7M22 20H2', khien: 'M12 2l8 3v6c0 5-3.5 9-8 11-4.5-2-8-6-8-11V5zM8.5 12l2.5 2.5 4.5-5',
  hoidong: 'M8 5a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM17 6a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5zM2 20c0-4 2.5-6 6-6s6 2 6 6M16 14c3.5 0 6 1.6 6 5',
  diem: 'M4 4h16v16H4zM4 10h16M10 4v16', tim: 'M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13zM15.5 15.5 21 21',
  caidat: 'M4 7h9M19 7h1M4 17h1M11 17h9M16 4.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5zM8 14.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z',
  them: 'M12 5v14M5 12h14', chep: 'M8 8h12v12H8zM16 8V4H4v12h4', troly: 'M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM19 16v5M16.5 18.5h5',
}

export default function Icon({ name, size = 16 }) {
  return (
    <svg className="icon" width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={PATHS[name] || PATHS.mo} />
    </svg>
  )
}

export function IconButton({ name, label, className = '', ...rest }) {
  return <button type="button" className={'btn small icon-btn ' + className} title={label} aria-label={label} {...rest}><Icon name={name} /></button>
}
