# Sao lưu hằng ngày (NFR-06): cơ sở dữ liệu và thư mục tệp đã nộp. Chạy từ thư mục gốc của dự án.
# Đặt lịch 2 giờ sáng trên Windows:
#   schtasks /Create /SC DAILY /ST 02:00 /TN SaoLuuDoAn /TR "powershell -ExecutionPolicy Bypass -File D:\duong\dan\scripts\sao-luu.ps1"
# Khôi phục: docker cp <tệp.dump> <container>:/tmp/r.dump
#   docker exec <container> pg_restore -U <user> -d fit_dakltn --clean --if-exists /tmp/r.dump
param([string]$Dich = "sao-luu", [string]$Uploads = "backend\uploads", [int]$GiuNgay = 30)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force $Dich | Out-Null
$ten = Get-Date -Format "yyyyMMdd_HHmmss"

$container = docker compose ps -q postgres
if (-not $container) { throw "PostgreSQL chưa chạy (docker compose up -d)." }
# Ghi trong container rồi chép ra: chuyển hướng của PowerShell làm hỏng dữ liệu nhị phân.
docker exec $container sh -c 'pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB" -f /tmp/sao-luu.dump'
if ($LASTEXITCODE -ne 0) { throw "pg_dump lỗi." }
docker cp "${container}:/tmp/sao-luu.dump" "$Dich\csdl_$ten.dump"
if ($LASTEXITCODE -ne 0) { throw "Không chép được tệp sao lưu." }
if (Test-Path "$Uploads\*") { Compress-Archive -Path "$Uploads\*" -DestinationPath "$Dich\tep_$ten.zip" }

Get-ChildItem $Dich -File | Where-Object { ($_.Name -like "csdl_*.dump" -or $_.Name -like "tep_*.zip") -and $_.LastWriteTime -lt (Get-Date).AddDays(-$GiuNgay) } | Remove-Item
Write-Host "Đã sao lưu vào $Dich ($ten)."
