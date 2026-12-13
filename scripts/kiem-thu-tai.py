"""Đo thời gian phản hồi khi nhiều người dùng cùng tra cứu (NFR-04: 95% dưới 2 giây, 150 người).

Chỉ chạy với máy chủ và dữ liệu thử của chính mình:
    python scripts/kiem-thu-tai.py http://127.0.0.1:8081 --mat-khau 123456
"""
import argparse
import json
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

p = argparse.ArgumentParser()
p.add_argument('url')
p.add_argument('--tai-khoan', default='GVU01')
p.add_argument('--vai-tro', default='GVU')
p.add_argument('--mat-khau', required=True)
p.add_argument('--nguoi', type=int, default=150)
p.add_argument('--luot', type=int, default=5)
a = p.parse_args()

body = json.dumps({'identity': a.tai_khoan, 'password': a.mat_khau, 'role': a.vai_tro}).encode()
login = urllib.request.Request(a.url + '/api/auth/login', body, {'Content-Type': 'application/json'})
token = json.load(urllib.request.urlopen(login))['data']['token']


def one(_):
    start = time.perf_counter()
    try:
        request = urllib.request.Request(a.url + '/api/state', headers={'Authorization': 'Bearer ' + token})
        urllib.request.urlopen(request, timeout=30).read()
        return time.perf_counter() - start, True
    except OSError:
        return time.perf_counter() - start, False


with ThreadPoolExecutor(a.nguoi) as pool:
    results = list(pool.map(one, range(a.nguoi * a.luot)))
times = sorted(t for t, _ in results)
p95 = times[int(len(times) * 0.95) - 1]
errors = sum(not ok for _, ok in results)
print(f'{len(results)} yêu cầu, {a.nguoi} cùng lúc: p95 = {p95:.2f} s, chậm nhất = {times[-1]:.2f} s, lỗi = {errors}')
print('ĐẠT' if p95 <= 2 and errors == 0 else 'CHƯA ĐẠT')
