# Sao lưu hằng ngày (NFR-06): cơ sở dữ liệu và thư mục tệp đã nộp.
# Đặt lịch 2 giờ sáng trên Windows:
#   schtasks /Create /SC DAILY /ST 02:00 /TN SaoLuuDoAn /TR "powershell -ExecutionPolicy Bypass -File D:\duong\dan\scripts\sao-luu.ps1 -Dich E:\sao-luu"
# Nên để -Dich ở ổ khác hoặc máy khác: cùng một ổ thì hỏng ổ là mất cả hai.
# Kết quả mỗi lần ghi vào <Dich>\nhat-ky-sao-luu.txt. Mã thoát: 0 đủ, 1 không sao lưu được, 2 đã sao lưu nhưng thiếu tệp đã nộp.
# Khôi phục (tắt máy chủ trước): docker cp <tệp.dump> <container>:/tmp/r.dump
#   docker exec <container> pg_restore -U <user> -d fit_dakltn --clean --if-exists /tmp/r.dump
#   rồi giải nén tep_*.zip vào thư mục tệp đã nộp (mặc định backend\uploads).
param([string]$Dich = "sao-luu", [string]$Uploads = "", [int]$GiuNgay = 30, [string]$Container = "")
$ErrorActionPreference = "Stop"
$goc = Split-Path $PSScriptRoot -Parent
Set-Location $goc
if (-not [IO.Path]::IsPathRooted($Dich)) { $Dich = Join-Path $goc $Dich }
New-Item -ItemType Directory -Force $Dich | Out-Null
$ten = Get-Date -Format "yyyyMMdd_HHmmss"

function Write-KetQua([string]$Chu) {
    Add-Content -Path (Join-Path $Dich "nhat-ky-sao-luu.txt") -Value "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')  $Chu" -Encoding UTF8
    Write-Host $Chu
}

try {
    # Lấy đúng thư mục mà máy chủ đang dùng: UPLOAD_DIR trong .env, đường dẫn tương đối tính từ backend.
    if (-not $Uploads) {
        $Uploads = "uploads"
        if (Test-Path ".env") {
            $dong = Select-String -Path ".env" -Pattern '^\s*UPLOAD_DIR\s*=\s*(.+?)\s*$' | Select-Object -Last 1
            if ($dong) { $Uploads = $dong.Matches[0].Groups[1].Value }
        }
        if (-not [IO.Path]::IsPathRooted($Uploads)) { $Uploads = Join-Path (Join-Path $goc "backend") $Uploads }
    }
    $Uploads = [IO.Path]::GetFullPath([IO.Path]::Combine($goc, $Uploads))

    if (-not $Container) { $Container = docker compose ps -q postgres }
    if (-not $Container) { throw "PostgreSQL chưa chạy (docker compose up -d)." }
    # Ghi trong container rồi chép ra: chuyển hướng của PowerShell làm hỏng dữ liệu nhị phân.
    docker exec $Container sh -c 'pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB" -f /tmp/sao-luu.dump'
    if ($LASTEXITCODE -ne 0) { throw "pg_dump lỗi." }
    # Đọc lại toàn bộ tệp vừa ghi: vừa thử tệp có mở được không, vừa lấy tên các tệp mà dữ liệu đang nhắc tới.
    $canCo = @(docker exec $Container sh -c 'pg_restore -a -f /tmp/sao-luu.sql /tmp/sao-luu.dump && { grep -oE "/api/files/[A-Za-z0-9._-]+" /tmp/sao-luu.sql | sort -u; true; }')
    if ($LASTEXITCODE -ne 0) { throw "Tệp sao lưu cơ sở dữ liệu không đọc lại được." }
    $dump = Join-Path $Dich "csdl_$ten.dump"
    docker cp "${Container}:/tmp/sao-luu.dump" $dump
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $dump) -or (Get-Item $dump).Length -eq 0) { throw "Không chép được tệp sao lưu." }
    docker exec $Container rm -f /tmp/sao-luu.dump /tmp/sao-luu.sql

    $soTep = 0
    if (Test-Path $Uploads) {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $zip = Join-Path $Dich "tep_$ten.zip"
        [IO.Compression.ZipFile]::CreateFromDirectory($Uploads, $zip)
        $doc = [IO.Compression.ZipFile]::OpenRead($zip)
        $trongZip = @{}
        try { foreach ($e in $doc.Entries) { if ($e.Name) { $trongZip[$e.Name] = $true } } } finally { $doc.Dispose() }
        $soTep = $trongZip.Count
    } else { $trongZip = @{} }

    $thieu = @($canCo | Where-Object { $_ } | ForEach-Object { $_.Substring("/api/files/".Length) } | Where-Object { -not $trongZip[$_] })
    if ($thieu.Count) {
        Write-KetQua "THIẾU TỆP: đã sao lưu cơ sở dữ liệu và $soTep tệp, nhưng $($thieu.Count) tệp có trong dữ liệu mà không có ở $Uploads. Ví dụ: $($thieu | Select-Object -First 3). Bản cũ được giữ nguyên."
        exit 2
    }
    # Chỉ dọn bản cũ khi bản mới đã đủ.
    Get-ChildItem $Dich -File | Where-Object { ($_.Name -like "csdl_*.dump" -or $_.Name -like "tep_*.zip") -and $_.LastWriteTime -lt (Get-Date).AddDays(-$GiuNgay) } | Remove-Item
    Write-KetQua "ĐỦ: đã sao lưu cơ sở dữ liệu và $soTep tệp đã nộp ($ten)."
    exit 0
} catch {
    Write-KetQua "LỖI: chưa sao lưu được. $($_.Exception.Message)"
    exit 1
}
