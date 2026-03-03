"""
更新微信群二维码图片

用法：将二维码图片放到项目 frontend/public/qrcodes/ 目录，文件名规则：
  - official-group-*.png  → 正式用户群
  - test-group-*.png      → 测试交流群

然后运行：python upload_qrcodes.py

自动处理：裁剪二维码区域 + 白底黑码 + 统一尺寸输出
"""
import pymysql
import os
import re
import io
from datetime import datetime
from PIL import Image, ImageOps
import numpy as np
from server_config import DB_CONFIG

QR_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'frontend', 'public', 'qrcodes')
OUTPUT_SIZE = 600  # 最终输出尺寸（正方形）
PADDING = 30       # 白色边距（像素）


def clean_qrcode(filepath):
    """自动裁剪 + 白底转换"""
    img = Image.open(filepath).convert('L')  # 灰度化
    arr = np.array(img)

    # 二值化（OTSU 自适应阈值）
    threshold = _otsu_threshold(arr)
    binary = (arr > threshold).astype(np.uint8) * 255  # 255=白, 0=黑

    # 检测是否反色（黑底白码）：看四个角的平均亮度
    h, w = binary.shape
    corner_size = max(h, w) // 10
    corners = [
        binary[:corner_size, :corner_size],           # 左上
        binary[:corner_size, -corner_size:],           # 右上
        binary[-corner_size:, :corner_size],           # 左下
        binary[-corner_size:, -corner_size:],          # 右下
    ]
    corner_mean = np.mean([c.mean() for c in corners])
    if corner_mean < 128:
        # 反色：背景是黑色，需要反转
        binary = 255 - binary
        print('    -> 检测到黑底，已反转为白底')

    # 找二维码内容边界（非白色像素的边界框）
    rows_with_content = np.any(binary < 128, axis=1)
    cols_with_content = np.any(binary < 128, axis=0)

    if not rows_with_content.any():
        # 没有检测到内容，返回原图
        print('    -> 警告：未检测到二维码内容，使用原图')
        buf = io.BytesIO()
        img.save(buf, format='PNG')
        return buf.getvalue()

    top = np.argmax(rows_with_content)
    bottom = h - np.argmax(rows_with_content[::-1])
    left = np.argmax(cols_with_content)
    right = w - np.argmax(cols_with_content[::-1])

    # 裁剪
    cropped = binary[top:bottom, left:right]

    # 转为正方形（取较长边）
    ch, cw = cropped.shape
    side = max(ch, cw)
    square = np.full((side, side), 255, dtype=np.uint8)
    y_offset = (side - ch) // 2
    x_offset = (side - cw) // 2
    square[y_offset:y_offset + ch, x_offset:x_offset + cw] = cropped

    # 加白色边距 + 缩放到统一尺寸
    padded_size = side + PADDING * 2
    padded = np.full((padded_size, padded_size), 255, dtype=np.uint8)
    padded[PADDING:PADDING + side, PADDING:PADDING + side] = square

    result = Image.fromarray(padded, mode='L').resize(
        (OUTPUT_SIZE, OUTPUT_SIZE), Image.NEAREST  # NEAREST 保持二维码锐利
    )

    # 输出为 PNG bytes
    buf = io.BytesIO()
    result.save(buf, format='PNG', optimize=True)
    return buf.getvalue()


def _otsu_threshold(arr):
    """OTSU 自适应阈值"""
    hist, _ = np.histogram(arr.flatten(), bins=256, range=(0, 256))
    total = arr.size
    sum_total = np.dot(np.arange(256), hist)
    sum_bg, weight_bg, max_var, threshold = 0.0, 0, 0.0, 0
    for t in range(256):
        weight_bg += hist[t]
        if weight_bg == 0:
            continue
        weight_fg = total - weight_bg
        if weight_fg == 0:
            break
        sum_bg += t * hist[t]
        mean_bg = sum_bg / weight_bg
        mean_fg = (sum_total - sum_bg) / weight_fg
        var = weight_bg * weight_fg * (mean_bg - mean_fg) ** 2
        if var > max_var:
            max_var = var
            threshold = t
    return threshold


# === 主流程 ===
entries = []
for f in sorted(os.listdir(QR_DIR)):
    if not f.lower().endswith(('.png', '.jpg', '.jpeg', '.webp')):
        continue
    if f.startswith('official-group'):
        num = re.search(r'(\d+)', f)
        entries.append((f, 'official', f'Clawdbot 专属技术支持群 {num.group(1) if num else "?"}'))
    elif f.startswith('test-group'):
        num = re.search(r'(\d+)', f)
        entries.append((f, 'test', f'Clawdbot 测试交流群 {num.group(1) if num else "?"}'))
    else:
        print(f'跳过未识别文件: {f}')

if not entries:
    print(f'{QR_DIR} 目录下没有找到二维码图片')
    exit(1)

print(f'找到 {len(entries)} 张二维码图片，开始处理：\n')

conn = pymysql.connect(**DB_CONFIG)
cur = conn.cursor()

types_to_update = set(e[1] for e in entries)
for gt in types_to_update:
    cur.execute("DELETE FROM support_qrcode_groups WHERE group_type=%s", (gt,))
    print(f'已删除旧的 {gt} 群记录 ({cur.rowcount} 条)')

now = datetime.now().strftime('%Y-%m-%d %H:%M:%S')
for idx, (filename, group_type, group_name) in enumerate(entries):
    filepath = os.path.join(QR_DIR, filename)
    print(f'  处理: {filename}')
    img_data = clean_qrcode(filepath)
    sort_order = idx + 1
    cur.execute(
        '''INSERT INTO support_qrcode_groups
           (group_type, group_name, qrcode_image, image_mime, is_enabled, sort_order, member_count, max_members, created_at, updated_at)
           VALUES (%s, %s, %s, %s, 1, %s, 0, 200, %s, %s)''',
        (group_type, group_name, img_data, 'image/png', sort_order, now, now)
    )
    print(f'    -> 已上传 [{group_type}] {group_name} ({len(img_data)} bytes)')

conn.commit()

cur.execute('SELECT id, group_type, group_name, LENGTH(qrcode_image) as size FROM support_qrcode_groups ORDER BY group_type, sort_order')
print('\n--- 当前数据库二维码 ---')
for r in cur.fetchall():
    print(f'  id={r[0]}  [{r[1]}]  {r[2]}  ({r[3]} bytes)')

conn.close()
print('\n完成！缓存将在 5 分钟内自动刷新。')
