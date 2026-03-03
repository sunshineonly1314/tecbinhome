"""
Tecbinai 网站自动化测试脚本
使用 Playwright 进行页面功能验证
"""

from playwright.sync_api import sync_playwright
import time
import os
import sys

# 设置 UTF-8 输出
sys.stdout.reconfigure(encoding='utf-8')

# 测试配置
BASE_URL = "http://localhost:5173"
BACKEND_URL = "http://localhost:8080/api"
SCREENSHOTS_DIR = "d:/codeknowledge/tecbinaihome/test_screenshots"

# 确保截图目录存在
os.makedirs(SCREENSHOTS_DIR, exist_ok=True)

def test_homepage(page):
    """测试首页"""
    print("\n=== 测试首页 ===")
    page.goto(BASE_URL)
    page.wait_for_load_state('networkidle')
    
    # 检查页面标题
    title = page.title()
    print(f"页面标题: {title}")
    assert "Tecbinai" in title, f"首页标题不正确: {title}"
    
    # 检查主要元素
    # 导航栏
    navbar = page.locator('nav').first
    assert navbar.is_visible(), "导航栏不可见"
    print("✓ 导航栏显示正常")
    
    # 截图
    page.screenshot(path=f"{SCREENSHOTS_DIR}/01_homepage.png", full_page=True)
    print(f"✓ 首页截图已保存")
    
    return True

def test_navigation(page):
    """测试导航功能"""
    print("\n=== 测试导航功能 ===")
    
    # 测试技能仓库链接
    skills_link = page.locator('a[href="/skills"]').first
    if skills_link.is_visible():
        skills_link.click()
        page.wait_for_load_state('networkidle')
        assert "/skills" in page.url, "技能仓库页面跳转失败"
        print("✓ 技能仓库导航正常")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/02_skills_page.png", full_page=True)
    
    # 测试教程链接
    page.goto(BASE_URL)
    page.wait_for_load_state('networkidle')
    tutorial_link = page.locator('a[href="/tutorial"]').first
    if tutorial_link.is_visible():
        tutorial_link.click()
        page.wait_for_load_state('networkidle')
        assert "/tutorial" in page.url, "教程页面跳转失败"
        print("✓ 教程页面导航正常")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/03_tutorial_page.png", full_page=True)
    
    return True

def test_skills_page(page):
    """测试技能仓库页面"""
    print("\n=== 测试技能仓库页面 ===")
    page.goto(f"{BASE_URL}/skills")
    page.wait_for_load_state('networkidle')
    
    # 等待内容加载
    time.sleep(2)
    
    # 检查页面标题
    title = page.title()
    print(f"页面标题: {title}")
    
    # 截图
    page.screenshot(path=f"{SCREENSHOTS_DIR}/04_skills_detail.png", full_page=True)
    print("✓ 技能仓库页面截图已保存")
    
    return True

def test_login_page(page):
    """测试登录页面"""
    print("\n=== 测试登录页面 ===")
    page.goto(f"{BASE_URL}/login")
    page.wait_for_load_state('networkidle')
    
    # 检查登录表单元素
    username_input = page.locator('input[type="text"], input[name="username"], input[placeholder*="用户名"]').first
    password_input = page.locator('input[type="password"]').first
    
    # 截图
    page.screenshot(path=f"{SCREENSHOTS_DIR}/05_login_page.png", full_page=True)
    print("✓ 登录页面截图已保存")
    
    # 检查是否有登录表单
    if username_input.count() > 0 or password_input.count() > 0:
        print("✓ 登录表单元素存在")
    else:
        print("⚠ 未找到标准登录表单元素")
    
    return True

def test_404_page(page):
    """测试 404 页面"""
    print("\n=== 测试 404 页面 ===")
    page.goto(f"{BASE_URL}/nonexistent-page-12345")
    page.wait_for_load_state('networkidle')
    
    # 截图
    page.screenshot(path=f"{SCREENSHOTS_DIR}/06_404_page.png", full_page=True)
    print("✓ 404 页面截图已保存")
    
    return True

def test_backend_api(page):
    """测试后端 API"""
    print("\n=== 测试后端 API ===")
    
    # 测试技能列表 API
    response = page.request.get(f"{BACKEND_URL}/skills")
    print(f"技能列表 API 状态码: {response.status}")
    
    if response.status == 200:
        print("✓ 技能列表 API 正常")
    else:
        print(f"⚠ 技能列表 API 返回: {response.status}")
    
    # 测试站点配置 API
    response = page.request.get(f"{BACKEND_URL}/config/site")
    print(f"站点配置 API 状态码: {response.status}")
    
    if response.status == 200:
        print("✓ 站点配置 API 正常")
    
    return True

def test_responsive_design(page, browser):
    """测试响应式设计"""
    print("\n=== 测试响应式设计 ===")
    
    # 移动端视口
    mobile_page = browser.new_page(viewport={'width': 375, 'height': 667})
    mobile_page.goto(BASE_URL)
    mobile_page.wait_for_load_state('networkidle')
    mobile_page.screenshot(path=f"{SCREENSHOTS_DIR}/07_mobile_view.png", full_page=True)
    print("✓ 移动端视图截图已保存")
    mobile_page.close()
    
    # 平板视口
    tablet_page = browser.new_page(viewport={'width': 768, 'height': 1024})
    tablet_page.goto(BASE_URL)
    tablet_page.wait_for_load_state('networkidle')
    tablet_page.screenshot(path=f"{SCREENSHOTS_DIR}/08_tablet_view.png", full_page=True)
    print("✓ 平板端视图截图已保存")
    tablet_page.close()
    
    return True

def test_theme_toggle(page):
    """测试主题切换"""
    print("\n=== 测试主题切换 ===")
    page.goto(BASE_URL)
    page.wait_for_load_state('networkidle')
    
    # 查找主题切换按钮
    theme_button = page.locator('[class*="theme"], button:has-text("主题"), [aria-label*="theme"]').first
    
    # 截图当前主题
    page.screenshot(path=f"{SCREENSHOTS_DIR}/09_theme_default.png")
    print("✓ 默认主题截图已保存")
    
    # 尝试切换主题
    if theme_button.count() > 0 and theme_button.is_visible():
        theme_button.click()
        time.sleep(0.5)
        page.screenshot(path=f"{SCREENSHOTS_DIR}/10_theme_toggled.png")
        print("✓ 切换主题后截图已保存")
    else:
        print("⚠ 未找到主题切换按钮")
    
    return True

def main():
    """运行所有测试"""
    print("=" * 50)
    print("Tecbinai 网站自动化测试")
    print("=" * 50)
    print(f"前端地址: {BASE_URL}")
    print(f"后端地址: {BACKEND_URL}")
    print(f"截图目录: {SCREENSHOTS_DIR}")
    
    results = []
    
    with sync_playwright() as p:
        # 启动浏览器
        browser = p.chromium.launch(headless=True)
        page = browser.new_page(viewport={'width': 1920, 'height': 1080})
        
        # 运行测试
        tests = [
            ("首页测试", lambda: test_homepage(page)),
            ("导航功能测试", lambda: test_navigation(page)),
            ("技能仓库页面测试", lambda: test_skills_page(page)),
            ("登录页面测试", lambda: test_login_page(page)),
            ("404 页面测试", lambda: test_404_page(page)),
            ("后端 API 测试", lambda: test_backend_api(page)),
            ("响应式设计测试", lambda: test_responsive_design(page, browser)),
            ("主题切换测试", lambda: test_theme_toggle(page)),
        ]
        
        for test_name, test_func in tests:
            try:
                result = test_func()
                results.append((test_name, "PASS" if result else "FAIL"))
            except Exception as e:
                print(f"✗ {test_name} 失败: {str(e)}")
                results.append((test_name, f"ERROR: {str(e)[:50]}"))
        
        browser.close()
    
    # 打印测试结果汇总
    print("\n" + "=" * 50)
    print("测试结果汇总")
    print("=" * 50)
    
    passed = 0
    failed = 0
    for test_name, result in results:
        status = "✓" if result == "PASS" else "✗"
        print(f"{status} {test_name}: {result}")
        if result == "PASS":
            passed += 1
        else:
            failed += 1
    
    print("-" * 50)
    print(f"通过: {passed}/{len(results)}")
    print(f"失败: {failed}/{len(results)}")
    print("=" * 50)
    
    print(f"\n截图保存在: {SCREENSHOTS_DIR}")
    
    return failed == 0

if __name__ == "__main__":
    success = main()
    exit(0 if success else 1)
