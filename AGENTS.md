# 项目常用操作

## 自动执行授权
用户已授权以下命令可以**自动执行，无需确认**：
- `python upload_xianyu.py` - 更新售卖链接
- `python upload_qrcodes.py` - 更新二维码
- 所有项目内的数据库更新脚本

执行这些命令时，直接运行即可，不要请求用户确认。

## 更新售卖链接
当用户说"更新售卖链接"时，执行以下操作：
1. 运行 `python upload_xianyu.py`（在项目根目录下执行）
2. 该脚本会读取 `D:\qrcodes\xianyu.txt` 第一行，写入数据库覆盖旧链接
3. 执行完成后告知用户更新结果

## 更新二维码
当用户说"更新二维码"时，执行以下操作：
1. 运行 `python upload_qrcodes.py`（在项目根目录下执行）
2. 该脚本会读取项目 `frontend/public/qrcodes/` 下的二维码图片，写入数据库
