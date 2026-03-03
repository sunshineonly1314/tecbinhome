# -*- coding: utf-8 -*-
"""
导入 ClawdHub Skills 到数据库
解析 SKILL.md 文件并插入 MySQL
"""
import mysql.connector
import os
import sys
import re
import json
import yaml
from pathlib import Path

# 数据库配置
from server_config import DB_CONFIG as _BASE_DB_CONFIG
DB_CONFIG = dict(_BASE_DB_CONFIG)
DB_CONFIG['connect_timeout'] = 60
DB_CONFIG['autocommit'] = True

# Skills 仓库路径
SKILLS_DIR = r'd:\codeknowledge\clawdbot-main\clawdbot-main\clawdhub-skills-mirror\cn\skills'

def parse_skill_md(file_path):
    """解析 SKILL.md 文件，提取 frontmatter 和内容"""
    try:
        with open(file_path, 'r', encoding='utf-8') as f:
            content = f.read()
    except Exception as e:
        return None
    
    # 解析 frontmatter (YAML 格式)
    frontmatter = {}
    body = content
    
    if content.startswith('---'):
        parts = content.split('---', 2)
        if len(parts) >= 3:
            try:
                frontmatter = yaml.safe_load(parts[1]) or {}
            except:
                pass
            body = parts[2].strip()
    
    return {
        'frontmatter': frontmatter,
        'body': body
    }

def extract_skill_data(skill_dir, parsed):
    """从解析结果提取技能数据"""
    if not parsed:
        return None
    
    fm = parsed['frontmatter']
    body = parsed['body']
    
    # 基本信息
    name = fm.get('name', os.path.basename(skill_dir))
    if not isinstance(name, str):
        name = str(name) if name else os.path.basename(skill_dir)
    description = fm.get('description', '')
    if not isinstance(description, str):
        description = str(description) if description else ''
    homepage = fm.get('homepage', '')
    if not isinstance(homepage, str):
        homepage = str(homepage) if homepage else ''
    
    # 从 metadata 提取 emoji
    metadata = fm.get('metadata', {})
    if isinstance(metadata, str):
        try:
            metadata = json.loads(metadata)
        except:
            metadata = {}
    
    clawdbot_meta = metadata.get('clawdbot', {}) if isinstance(metadata, dict) else {}
    emoji = clawdbot_meta.get('emoji', '📦')
    
    # 推断类型
    skill_type = 'TOOL-KIT'  # 默认类型
    name_lower = name.lower()
    desc_lower = description.lower()
    
    if any(kw in name_lower or kw in desc_lower for kw in ['agent', 'assistant', 'bot']):
        skill_type = 'AI-AGENT'
    elif any(kw in name_lower or kw in desc_lower for kw in ['prompt', 'gpt', 'llm', 'ai']):
        skill_type = 'AI-PROMPT'
    elif any(kw in name_lower or kw in desc_lower for kw in ['workflow', 'automation', 'pipeline']):
        skill_type = 'WORKFLOW'
    elif any(kw in name_lower or kw in desc_lower for kw in ['enterprise', 'business', 'corporate']):
        skill_type = 'ENTERPRISE'
    
    # 提取标签
    tags = []
    requires = clawdbot_meta.get('requires', {})
    if isinstance(requires, dict):
        bins = requires.get('bins', [])
        if isinstance(bins, list):
            tags.extend(bins[:5])
    
    # 从名称提取标签
    name_parts = re.split(r'[-_]', name)
    tags.extend([p for p in name_parts if len(p) > 2][:3])
    
    # 去重
    tags = list(set(tags))[:5]
    
    return {
        'skill_id': name,
        'name': name.replace('-', ' ').replace('_', ' ').title(),
        'name_en': name,
        'icon': emoji,
        'type': skill_type,
        'difficulty': 'MEDIUM',
        'rating': 4.5,
        'summary': description[:500] if description else '',
        'description': body[:5000] if body else '',
        'tags': json.dumps(tags),
        'download_url': homepage,
        'enabled': 1
    }

def main():
    sys.stdout = open(sys.stdout.fileno(), mode='w', encoding='utf-8', buffering=1)
    
    print("Connecting to MySQL...")
    
    try:
        conn = mysql.connector.connect(**DB_CONFIG)
        cursor = conn.cursor()
        print("Connected!")
    except Exception as e:
        print(f"Connection failed: {e}")
        return
    
    # 获取所有 skill 目录
    skills_path = Path(SKILLS_DIR)
    if not skills_path.exists():
        print(f"Skills directory not found: {SKILLS_DIR}")
        return
    
    skill_dirs = [d for d in skills_path.iterdir() if d.is_dir()]
    print(f"Found {len(skill_dirs)} skill directories")
    
    # 清空现有数据
    cursor.execute("DELETE FROM skills")
    print("Cleared existing skills")
    
    # 导入技能
    success_count = 0
    error_count = 0
    
    for skill_dir in skill_dirs:
        skill_md = skill_dir / 'SKILL.md'
        if not skill_md.exists():
            skill_md = skill_dir / 'skill.md'
        
        if not skill_md.exists():
            continue
        
        parsed = parse_skill_md(skill_md)
        skill_data = extract_skill_data(str(skill_dir), parsed)
        
        if not skill_data:
            error_count += 1
            continue
        
        try:
            sql = """
                INSERT INTO skills (skill_id, name, name_en, icon, type, difficulty, rating, 
                                    summary, description, tags, download_url, enabled, sort_order)
                VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (
                skill_data['skill_id'],
                skill_data['name'],
                skill_data['name_en'],
                skill_data['icon'],
                skill_data['type'],
                skill_data['difficulty'],
                skill_data['rating'],
                skill_data['summary'],
                skill_data['description'],
                skill_data['tags'],
                skill_data['download_url'],
                skill_data['enabled'],
                success_count
            ))
            success_count += 1
            
            if success_count % 100 == 0:
                print(f"Imported {success_count} skills...")
                
        except Exception as e:
            error_count += 1
            if error_count <= 5:
                print(f"Error importing {skill_data['skill_id']}: {e}")
    
    cursor.close()
    conn.close()
    
    print(f"\nImport completed!")
    print(f"  Success: {success_count}")
    print(f"  Errors: {error_count}")

if __name__ == "__main__":
    main()
