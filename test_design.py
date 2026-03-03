from playwright.sync_api import sync_playwright

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    page = browser.new_page(viewport={"width": 1440, "height": 900})

    page.goto('file:///d:/codeknowledge/tecbinaihome/design-drafts.html')
    page.wait_for_load_state('networkidle')
    page.wait_for_timeout(2000)

    # Screenshot 1: Cover section (top of page)
    page.screenshot(path='/tmp/design-cover.png', full_page=False)

    # Screenshot 2: Full page overview
    page.screenshot(path='/tmp/design-full.png', full_page=True)

    # Screenshot 3: Scroll to Draft 1 - Hero
    page.locator('#draft1').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft1.png', full_page=False)

    # Screenshot 4: Scroll to Draft 2 - Toast
    page.locator('#draft2').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft2.png', full_page=False)

    # Screenshot 5: Scroll to Draft 3 - Buttons
    page.locator('#draft3').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft3.png', full_page=False)

    # Screenshot 6: Scroll to Draft 4 - Nav
    page.locator('#draft4').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft4.png', full_page=False)

    # Screenshot 7: Scroll to Draft 5 - Skill Cards
    page.locator('#draft5').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft5.png', full_page=False)

    # Screenshot 8: Scroll to Draft 6 - Scroll Reveal
    page.locator('#draft6').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft6.png', full_page=False)

    # Screenshot 9: Scroll to Draft 7 - Mobile Nav
    page.locator('#draft7').scroll_into_view_if_needed()
    page.wait_for_timeout(1000)
    page.screenshot(path='/tmp/design-draft7.png', full_page=False)

    print("All screenshots captured successfully!")
    browser.close()
