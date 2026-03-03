# -*- coding: utf-8 -*-
"""简化的自动化测试脚本"""

from playwright.sync_api import sync_playwright
import os

BASE_URL = "http://localhost:5173"
BACKEND_URL = "http://localhost:8080/api"
SCREENSHOTS_DIR = "d:/codeknowledge/tecbinaihome/test_screenshots"

os.makedirs(SCREENSHOTS_DIR, exist_ok=True)

def run_tests():
    print("=" * 50)
    print("Tecbinai Website Automated Testing")
    print("=" * 50)
    
    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True)
        page = browser.new_page(viewport={'width': 1920, 'height': 1080})
        
        # Test 1: Homepage
        print("\n[TEST 1] Homepage...")
        page.goto(BASE_URL, timeout=30000)
        page.wait_for_timeout(3000)  # Wait 3 seconds
        title = page.title()
        print(f"  Title: {title}")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/01_homepage.png", full_page=True)
        print("  [OK] Homepage screenshot saved")
        
        # Test 2: Skills Page
        print("\n[TEST 2] Skills Page...")
        page.goto(f"{BASE_URL}/skills", timeout=30000)
        page.wait_for_timeout(3000)
        title = page.title()
        print(f"  Title: {title}")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/02_skills.png", full_page=True)
        print("  [OK] Skills page screenshot saved")
        
        # Test 3: Tutorial Page
        print("\n[TEST 3] Tutorial Page...")
        page.goto(f"{BASE_URL}/tutorial", timeout=30000)
        page.wait_for_timeout(3000)
        title = page.title()
        print(f"  Title: {title}")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/03_tutorial.png", full_page=True)
        print("  [OK] Tutorial page screenshot saved")
        
        # Test 4: Login Page
        print("\n[TEST 4] Login Page...")
        page.goto(f"{BASE_URL}/login", timeout=30000)
        page.wait_for_timeout(3000)
        title = page.title()
        print(f"  Title: {title}")
        page.screenshot(path=f"{SCREENSHOTS_DIR}/04_login.png", full_page=True)
        print("  [OK] Login page screenshot saved")
        
        # Test 5: 404 Page
        print("\n[TEST 5] 404 Page...")
        page.goto(f"{BASE_URL}/nonexistent-12345", timeout=30000)
        page.wait_for_timeout(2000)
        page.screenshot(path=f"{SCREENSHOTS_DIR}/05_404.png", full_page=True)
        print("  [OK] 404 page screenshot saved")
        
        # Test 6: Mobile View
        print("\n[TEST 6] Mobile View...")
        mobile = browser.new_page(viewport={'width': 375, 'height': 667})
        mobile.goto(BASE_URL, timeout=30000)
        mobile.wait_for_timeout(3000)
        mobile.screenshot(path=f"{SCREENSHOTS_DIR}/06_mobile.png", full_page=True)
        print("  [OK] Mobile view screenshot saved")
        mobile.close()
        
        # Test 7: API Test
        print("\n[TEST 7] Backend API...")
        try:
            response = page.request.get(f"{BACKEND_URL}/skills", timeout=10000)
            print(f"  Skills API: {response.status}")
            response2 = page.request.get(f"{BACKEND_URL}/config/site", timeout=10000)
            print(f"  Config API: {response2.status}")
            print("  [OK] Backend API responding")
        except Exception as e:
            print(f"  [WARN] API Error: {e}")
        
        browser.close()
    
    print("\n" + "=" * 50)
    print("Testing Complete!")
    print(f"Screenshots saved in: {SCREENSHOTS_DIR}")
    print("=" * 50)

if __name__ == "__main__":
    run_tests()
