#!/usr/bin/env python3
"""
GitHub Release 二进制文件同步脚本
同步 13 个命令行工具的最新版本到本地存储

功能：
- 从 GitHub Release 下载最新版本
- 按版本分层存储
- 生成 SHA256 校验和
- 支持增量更新
- 错误重试机制
- 清理旧版本

使用：
    python3 sync.py                    # 同步所有工具
    python3 sync.py --tool ordercli    # 只同步指定工具
    python3 sync.py --dry-run          # 干运行，不实际下载
    python3 sync.py --force            # 强制重新下载
"""

import os
import sys
import json
import time
import hashlib
import logging
import argparse
import tarfile
import zipfile
import tempfile
import shutil
from pathlib import Path
from datetime import datetime
from typing import Optional, Dict, List, Any
from urllib.request import urlopen, Request
from urllib.error import URLError, HTTPError

# ============================================================
# 配置
# ============================================================

SCRIPT_DIR = Path(__file__).parent
CONFIG_FILE = SCRIPT_DIR / "tools_config.json"
LOG_FILE = SCRIPT_DIR / "sync.log"

GITHUB_API_BASE = "https://api.github.com"
GITHUB_TOKEN = os.environ.get("GITHUB_TOKEN", "")  # 可选，用于提高 API 限制

# 下载重试配置
MAX_RETRIES = 3
RETRY_DELAY = 5  # 秒

# ============================================================
# 日志配置
# ============================================================

def setup_logging(verbose: bool = False):
    """配置日志"""
    level = logging.DEBUG if verbose else logging.INFO
    
    # 创建 logger
    logger = logging.getLogger("sync")
    logger.setLevel(level)
    
    # 清除现有 handlers
    logger.handlers.clear()
    
    # 控制台输出
    console = logging.StreamHandler()
    console.setLevel(level)
    console_format = logging.Formatter(
        "%(asctime)s [%(levelname)s] %(message)s",
        datefmt="%Y-%m-%d %H:%M:%S"
    )
    console.setFormatter(console_format)
    logger.addHandler(console)
    
    # 文件输出
    file_handler = logging.FileHandler(LOG_FILE, encoding="utf-8")
    file_handler.setLevel(logging.DEBUG)
    file_format = logging.Formatter(
        "%(asctime)s [%(levelname)s] %(name)s - %(message)s",
        datefmt="%Y-%m-%d %H:%M:%S"
    )
    file_handler.setFormatter(file_format)
    logger.addHandler(file_handler)
    
    return logger

log = setup_logging()

# ============================================================
# GitHub API 工具
# ============================================================

def github_request(url: str) -> Dict[str, Any]:
    """发送 GitHub API 请求"""
    headers = {
        "Accept": "application/vnd.github.v3+json",
        "User-Agent": "BinariesSync/1.0"
    }
    
    if GITHUB_TOKEN:
        headers["Authorization"] = f"token {GITHUB_TOKEN}"
    
    request = Request(url, headers=headers)
    
    for attempt in range(MAX_RETRIES):
        try:
            with urlopen(request, timeout=30) as response:
                return json.loads(response.read().decode("utf-8"))
        except (URLError, HTTPError) as e:
            log.warning(f"GitHub API 请求失败 (尝试 {attempt + 1}/{MAX_RETRIES}): {e}")
            if attempt < MAX_RETRIES - 1:
                time.sleep(RETRY_DELAY)
            else:
                raise

def get_latest_release(repo: str) -> Optional[Dict[str, Any]]:
    """获取仓库的最新 Release"""
    url = f"{GITHUB_API_BASE}/repos/{repo}/releases/latest"
    try:
        return github_request(url)
    except Exception as e:
        log.error(f"获取 {repo} 最新 Release 失败: {e}")
        return None

def get_all_releases(repo: str, per_page: int = 10) -> List[Dict[str, Any]]:
    """获取仓库的所有 Release（用于版本历史）"""
    url = f"{GITHUB_API_BASE}/repos/{repo}/releases?per_page={per_page}"
    try:
        return github_request(url)
    except Exception as e:
        log.error(f"获取 {repo} Release 列表失败: {e}")
        return []

# ============================================================
# 文件下载工具
# ============================================================

def download_file(url: str, dest_path: Path, show_progress: bool = True) -> bool:
    """下载文件到指定路径"""
    headers = {"User-Agent": "BinariesSync/1.0"}
    
    if GITHUB_TOKEN:
        headers["Authorization"] = f"token {GITHUB_TOKEN}"
    
    request = Request(url, headers=headers)
    
    for attempt in range(MAX_RETRIES):
        try:
            with urlopen(request, timeout=120) as response:
                total_size = int(response.headers.get("content-length", 0))
                downloaded = 0
                chunk_size = 8192
                
                # 确保目录存在
                dest_path.parent.mkdir(parents=True, exist_ok=True)
                
                with open(dest_path, "wb") as f:
                    while True:
                        chunk = response.read(chunk_size)
                        if not chunk:
                            break
                        f.write(chunk)
                        downloaded += len(chunk)
                        
                        if show_progress and total_size > 0:
                            percent = (downloaded / total_size) * 100
                            bar_len = 30
                            filled = int(bar_len * downloaded / total_size)
                            bar = "█" * filled + "░" * (bar_len - filled)
                            size_mb = downloaded / (1024 * 1024)
                            total_mb = total_size / (1024 * 1024)
                            print(f"\r  [{bar}] {percent:.1f}% ({size_mb:.1f}/{total_mb:.1f} MB)", end="")
                
                if show_progress:
                    print()  # 换行
                
                log.debug(f"下载完成: {dest_path}")
                return True
                
        except Exception as e:
            log.warning(f"下载失败 (尝试 {attempt + 1}/{MAX_RETRIES}): {e}")
            if dest_path.exists():
                dest_path.unlink()
            if attempt < MAX_RETRIES - 1:
                time.sleep(RETRY_DELAY)
    
    return False

def calculate_sha256(file_path: Path) -> str:
    """计算文件的 SHA256 校验和"""
    sha256 = hashlib.sha256()
    with open(file_path, "rb") as f:
        for chunk in iter(lambda: f.read(8192), b""):
            sha256.update(chunk)
    return sha256.hexdigest()

def save_sha256(file_path: Path, sha256_hash: str):
    """保存 SHA256 校验和到文件"""
    sha256_path = Path(str(file_path) + ".sha256")
    sha256_path.write_text(f"{sha256_hash}  {file_path.name}\n")
    log.debug(f"SHA256 已保存: {sha256_path}")

# ============================================================
# 解压工具
# ============================================================

def extract_archive(archive_path: Path, extract_dir: Path) -> List[Path]:
    """解压压缩包，返回解压出的文件列表"""
    extracted_files = []
    
    try:
        if archive_path.suffix == ".gz" and ".tar" in archive_path.name:
            # tar.gz 文件
            with tarfile.open(archive_path, "r:gz") as tar:
                tar.extractall(extract_dir)
                extracted_files = [extract_dir / m.name for m in tar.getmembers() if m.isfile()]
        
        elif archive_path.suffix == ".zip":
            # zip 文件
            with zipfile.ZipFile(archive_path, "r") as zf:
                zf.extractall(extract_dir)
                extracted_files = [extract_dir / name for name in zf.namelist() if not name.endswith("/")]
        
        elif archive_path.suffix == ".xz" and ".tar" in archive_path.name:
            # tar.xz 文件
            with tarfile.open(archive_path, "r:xz") as tar:
                tar.extractall(extract_dir)
                extracted_files = [extract_dir / m.name for m in tar.getmembers() if m.isfile()]
        
        else:
            # 不是压缩包，直接复制
            dest = extract_dir / archive_path.name
            shutil.copy2(archive_path, dest)
            extracted_files = [dest]
        
        log.debug(f"解压完成: {len(extracted_files)} 个文件")
        return extracted_files
        
    except Exception as e:
        log.error(f"解压失败: {e}")
        return []

def find_binary(extracted_files: List[Path], binary_name: str) -> Optional[Path]:
    """在解压的文件中查找二进制文件"""
    for f in extracted_files:
        if f.name == binary_name:
            return f
        # 有些工具的二进制文件在子目录中
        if f.is_file() and f.name == binary_name:
            return f
    
    # 递归搜索
    for f in extracted_files:
        if f.is_dir():
            for sub_f in f.rglob(binary_name):
                if sub_f.is_file():
                    return sub_f
    
    return None

# ============================================================
# 版本管理
# ============================================================

def get_current_version(tool_dir: Path) -> Optional[str]:
    """获取工具的当前版本"""
    version_file = tool_dir / "version.txt"
    if version_file.exists():
        return version_file.read_text().strip()
    return None

def save_version(tool_dir: Path, version: str):
    """保存版本号"""
    tool_dir.mkdir(parents=True, exist_ok=True)
    version_file = tool_dir / "version.txt"
    version_file.write_text(version)
    log.debug(f"版本已更新: {version}")

def save_metadata(tool_dir: Path, metadata: Dict[str, Any]):
    """保存工具元数据"""
    tool_dir.mkdir(parents=True, exist_ok=True)
    metadata_file = tool_dir / "metadata.json"
    with open(metadata_file, "w", encoding="utf-8") as f:
        json.dump(metadata, f, indent=2, ensure_ascii=False)
    log.debug(f"元数据已保存: {metadata_file}")

def cleanup_old_versions(tool_dir: Path, max_versions: int):
    """清理旧版本，只保留最新的 N 个版本"""
    version_dirs = []
    
    for d in tool_dir.iterdir():
        if d.is_dir() and d.name not in [".", ".."]:
            # 尝试解析为版本号
            try:
                # 获取目录修改时间作为排序依据
                version_dirs.append((d, d.stat().st_mtime))
            except:
                pass
    
    # 按修改时间排序（最新的在前）
    version_dirs.sort(key=lambda x: x[1], reverse=True)
    
    # 删除旧版本
    for d, _ in version_dirs[max_versions:]:
        log.info(f"清理旧版本: {d.name}")
        shutil.rmtree(d)

# ============================================================
# 同步逻辑
# ============================================================

def sync_tool(
    tool_config: Dict[str, Any],
    storage_path: Path,
    max_versions: int,
    dry_run: bool = False,
    force: bool = False
) -> bool:
    """同步单个工具"""
    
    tool_name = tool_config["name"]
    repo = tool_config["repo"]
    platforms = tool_config["platforms"]
    
    log.info(f"{'='*50}")
    log.info(f"同步工具: {tool_name} ({repo})")
    log.info(f"{'='*50}")
    
    # 获取最新 Release
    release = get_latest_release(repo)
    if not release:
        log.error(f"无法获取 {tool_name} 的 Release 信息")
        return False
    
    version = release["tag_name"].lstrip("v")
    assets = release.get("assets", [])
    published_at = release.get("published_at", "")
    
    log.info(f"最新版本: {version} (发布于 {published_at})")
    
    # 工具目录
    tool_dir = storage_path / tool_name
    current_version = get_current_version(tool_dir)
    
    if current_version == version and not force:
        log.info(f"已是最新版本，跳过")
        return True
    
    if current_version:
        log.info(f"当前版本: {current_version} -> 更新到: {version}")
    else:
        log.info(f"首次下载版本: {version}")
    
    if dry_run:
        log.info("[DRY-RUN] 跳过实际下载")
        return True
    
    # 版本目录
    version_dir = tool_dir / version
    version_dir.mkdir(parents=True, exist_ok=True)
    
    success_count = 0
    
    # 下载每个平台的二进制文件
    for platform in platforms:
        os_name = platform["os"]
        arch = platform["arch"]
        asset_pattern = platform["asset_pattern"]
        binary_name = platform["binary_name"]
        
        platform_key = f"{os_name}-{arch}"
        log.info(f"  处理平台: {platform_key}")
        
        # 查找匹配的 asset
        matching_asset = None
        for asset in assets:
            asset_name = asset["name"].lower()
            if asset_pattern.lower() in asset_name:
                matching_asset = asset
                break
        
        if not matching_asset:
            log.warning(f"    未找到匹配的 asset: {asset_pattern}")
            continue
        
        download_url = matching_asset["browser_download_url"]
        asset_name = matching_asset["name"]
        
        log.info(f"    下载: {asset_name}")
        
        # 下载到临时目录
        with tempfile.TemporaryDirectory() as tmp_dir:
            tmp_path = Path(tmp_dir)
            download_path = tmp_path / asset_name
            
            if not download_file(download_url, download_path):
                log.error(f"    下载失败")
                continue
            
            # 解压
            extract_dir = tmp_path / "extracted"
            extract_dir.mkdir()
            extracted_files = extract_archive(download_path, extract_dir)
            
            if not extracted_files:
                # 可能不是压缩包，直接使用下载的文件
                extracted_files = [download_path]
            
            # 查找二进制文件
            binary_path = find_binary(extracted_files, binary_name)
            
            if not binary_path:
                # 尝试在解压目录中递归搜索
                for f in extract_dir.rglob("*"):
                    if f.is_file() and f.name == binary_name:
                        binary_path = f
                        break
            
            if not binary_path:
                # 如果还是找不到，可能文件名不完全匹配
                # 尝试找可执行文件
                for f in extract_dir.rglob("*"):
                    if f.is_file() and not f.suffix and f.stat().st_mode & 0o111:
                        binary_path = f
                        break
            
            if not binary_path and download_path.exists():
                # 最后尝试：直接使用下载的文件（可能就是二进制文件）
                binary_path = download_path
            
            if not binary_path:
                log.error(f"    未找到二进制文件: {binary_name}")
                continue
            
            # 复制到目标目录
            dest_path = version_dir / platform_key
            shutil.copy2(binary_path, dest_path)
            
            # 设置可执行权限（非 Windows）
            if os_name != "windows":
                dest_path.chmod(0o755)
            
            # 计算并保存 SHA256
            sha256 = calculate_sha256(dest_path)
            save_sha256(dest_path, sha256)
            
            log.info(f"    ✓ 完成: {dest_path.name} (SHA256: {sha256[:16]}...)")
            success_count += 1
    
    if success_count > 0:
        # 更新版本文件
        save_version(tool_dir, version)
        
        # 保存元数据
        metadata = {
            "name": tool_name,
            "repo": repo,
            "version": version,
            "published_at": published_at,
            "synced_at": datetime.now().isoformat(),
            "platforms": [f"{p['os']}-{p['arch']}" for p in platforms]
        }
        save_metadata(tool_dir, metadata)
        
        # 清理旧版本
        cleanup_old_versions(tool_dir, max_versions)
        
        log.info(f"✓ {tool_name} 同步完成 ({success_count}/{len(platforms)} 平台)")
        return True
    else:
        log.error(f"✗ {tool_name} 同步失败")
        return False

def save_global_metadata(storage_path: Path, tools_status: Dict[str, Any]):
    """保存全局元数据"""
    metadata = {
        "last_sync": datetime.now().isoformat(),
        "tools": tools_status
    }
    
    metadata_file = storage_path / "global_metadata.json"
    with open(metadata_file, "w", encoding="utf-8") as f:
        json.dump(metadata, f, indent=2, ensure_ascii=False)
    
    log.info(f"全局元数据已保存: {metadata_file}")

# ============================================================
# 主函数
# ============================================================

def main():
    parser = argparse.ArgumentParser(
        description="GitHub Release 二进制文件同步脚本",
        formatter_class=argparse.RawDescriptionHelpFormatter
    )
    
    parser.add_argument(
        "--tool", "-t",
        help="只同步指定的工具（可多次使用）",
        action="append"
    )
    
    parser.add_argument(
        "--dry-run", "-n",
        help="干运行，不实际下载",
        action="store_true"
    )
    
    parser.add_argument(
        "--force", "-f",
        help="强制重新下载，即使版本相同",
        action="store_true"
    )
    
    parser.add_argument(
        "--verbose", "-v",
        help="详细输出",
        action="store_true"
    )
    
    parser.add_argument(
        "--config", "-c",
        help="配置文件路径",
        default=str(CONFIG_FILE)
    )
    
    args = parser.parse_args()
    
    # 重新配置日志
    global log
    log = setup_logging(args.verbose)
    
    log.info("="*60)
    log.info("GitHub Release 二进制文件同步")
    log.info(f"时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
    log.info("="*60)
    
    # 加载配置
    config_path = Path(args.config)
    if not config_path.exists():
        log.error(f"配置文件不存在: {config_path}")
        sys.exit(1)
    
    with open(config_path, "r", encoding="utf-8") as f:
        config = json.load(f)
    
    storage_path = Path(config.get("storage_path", "/data/binaries"))
    max_versions = config.get("max_versions_to_keep", 3)
    tools = config.get("tools", [])
    
    log.info(f"存储路径: {storage_path}")
    log.info(f"保留版本数: {max_versions}")
    log.info(f"工具总数: {len(tools)}")
    
    # 确保存储目录存在
    if not args.dry_run:
        storage_path.mkdir(parents=True, exist_ok=True)
    
    # 过滤要同步的工具
    if args.tool:
        tools = [t for t in tools if t["name"] in args.tool]
        if not tools:
            log.error(f"未找到指定的工具: {args.tool}")
            sys.exit(1)
    
    # 开始同步
    success_count = 0
    failed_tools = []
    tools_status = {}
    
    for tool in tools:
        try:
            success = sync_tool(
                tool,
                storage_path,
                max_versions,
                dry_run=args.dry_run,
                force=args.force
            )
            
            if success:
                success_count += 1
                tools_status[tool["name"]] = {
                    "status": "success",
                    "version": get_current_version(storage_path / tool["name"])
                }
            else:
                failed_tools.append(tool["name"])
                tools_status[tool["name"]] = {"status": "failed"}
                
        except Exception as e:
            log.error(f"同步 {tool['name']} 时发生异常: {e}")
            failed_tools.append(tool["name"])
            tools_status[tool["name"]] = {"status": "error", "error": str(e)}
    
    # 保存全局元数据
    if not args.dry_run:
        save_global_metadata(storage_path, tools_status)
    
    # 打印总结
    log.info("")
    log.info("="*60)
    log.info("同步完成")
    log.info("="*60)
    log.info(f"成功: {success_count}/{len(tools)}")
    
    if failed_tools:
        log.warning(f"失败: {', '.join(failed_tools)}")
        sys.exit(1)
    else:
        log.info("所有工具同步成功！")

if __name__ == "__main__":
    main()
