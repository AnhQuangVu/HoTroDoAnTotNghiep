# Chạy máy chủ khi triển khai: máy chủ (và Caddy nếu đã cài) dừng vì lỗi thì tự chạy lại sau vài giây.
# PostgreSQL do Docker tự chạy lại (restart: unless-stopped trong docker-compose.yml).
# Chuẩn bị: trong backend chạy "mvn package", trong frontend chạy "npm run build".
# Chạy thử:            powershell -ExecutionPolicy Bypass -File scripts\chay-may-chu.ps1
# Tự chạy khi đăng nhập Windows: thêm -CaiDat (mở PowerShell bằng quyền quản trị). Bỏ: -GoBo.
# Docker Desktop cũng chỉ chạy sau khi đăng nhập, nên hãy bật "Start Docker Desktop when you sign in".
# Nhật ký: logs\may-chu.log (máy chủ), logs\giam-sat.txt (các lần chạy lại).
param([switch]$CaiDat, [switch]$GoBo, [string]$Jar = "", [string[]]$ThamSo = @(), [string]$ThuMucLog = "")
$ErrorActionPreference = "Stop"
$goc = Split-Path $PSScriptRoot -Parent
$tenViec = "MayChuDoAn"

if ($GoBo) { Unregister-ScheduledTask -TaskName $tenViec -Confirm:$false; Write-Host "Đã bỏ tự chạy."; exit 0 }
if ($CaiDat) {
    $viec = New-ScheduledTaskAction -Execute "powershell.exe" -Argument "-WindowStyle Hidden -ExecutionPolicy Bypass -File `"$PSCommandPath`"" -WorkingDirectory $goc
    # Không đặt ExecutionTimeLimit thì Windows tự tắt việc này sau 3 ngày.
    $caiDat = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
    Register-ScheduledTask -TaskName $tenViec -Action $viec -Trigger (New-ScheduledTaskTrigger -AtLogOn -User $env:USERNAME) -Settings $caiDat -Force | Out-Null
    Write-Host "Đã đặt tự chạy khi đăng nhập. Chạy ngay: Start-ScheduledTask $tenViec"
    exit 0
}

if (-not $ThuMucLog) { $ThuMucLog = Join-Path $goc "logs" }
New-Item -ItemType Directory -Force $ThuMucLog | Out-Null
function Write-GiamSat([string]$Chu) {
    Add-Content -Path (Join-Path $ThuMucLog "giam-sat.txt") -Value "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')  $Chu" -Encoding UTF8
    Write-Host $Chu
}

if (-not $Jar) {
    $tep = Get-ChildItem (Join-Path $goc "backend\target\doan-*.jar") -ErrorAction SilentlyContinue | Sort-Object LastWriteTime | Select-Object -Last 1
    if (-not $tep) { Write-GiamSat "Chưa có tệp chạy. Vào backend chạy: mvn package"; exit 1 }
    $Jar = $tep.FullName
}
$log = Join-Path $ThuMucLog "may-chu.log"
$dichVu = @(@{ Ten = "Máy chủ"; Lenh = "java"; ThuMuc = (Join-Path $goc "backend"); TienTrinh = $null
        ThamSo = @("-XX:+ExitOnOutOfMemoryError", "-jar", "`"$Jar`"", "`"--logging.file.name=$log`"") + $ThamSo })
if (Get-Command caddy -ErrorAction SilentlyContinue) {
    $dichVu += @{ Ten = "Caddy"; Lenh = "caddy"; ThuMuc = $goc; TienTrinh = $null; ThamSo = @("run", "--config", "deploy/Caddyfile") }
}
try {
    while ($true) {
        foreach ($d in $dichVu) {
            if ($d.TienTrinh -and -not $d.TienTrinh.HasExited) { continue }
            if ($d.TienTrinh) { Write-GiamSat "$($d.Ten) đã dừng (mã $($d.TienTrinh.ExitCode)), chạy lại." } else { Write-GiamSat "Chạy $($d.Ten)." }
            $d.TienTrinh = Start-Process $d.Lenh -ArgumentList $d.ThamSo -WorkingDirectory $d.ThuMuc -NoNewWindow -PassThru
            $null = $d.TienTrinh.Handle # giữ handle để đọc được mã thoát
        }
        Start-Sleep -Seconds 10
    }
} finally {
    foreach ($d in $dichVu) { if ($d.TienTrinh -and -not $d.TienTrinh.HasExited) { Stop-Process -Id $d.TienTrinh.Id -Force -ErrorAction SilentlyContinue } }
}
