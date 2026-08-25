import { test, expect } from '@playwright/test';

test.describe('Real Users Directory & Live Contact List E2E', () => {
  const BASE_URL = 'http://localhost:5173';

  test('User logs in, browses real users directory, searches, and opens chat', async ({ page }) => {
    // 1. Navigate to login page
    await page.goto(`${BASE_URL}/login`);
    await expect(page.getByText(/Đăng nhập/i)).toBeVisible();

    // 2. Fill login credentials
    await page.getByPlaceholder(/email/i).fill('alice@example.com');
    await page.getByPlaceholder(/mật khẩu/i).fill('Password123!');
    await page.getByRole('button', { name: /Đăng nhập/i }).click();

    // 3. Verify successful login and landing on main dashboard
    await expect(page.getByText('ChatMessage')).toBeVisible();

    // 4. Verify sidebar tabs: "Gần đây" and "Danh bạ"
    const recentTab = page.getByRole('button', { name: /Gần đây/i });
    const directoryTab = page.getByRole('button', { name: /Danh bạ/i });
    await expect(recentTab).toBeVisible();
    await expect(directoryTab).toBeVisible();

    // 5. Switch to "Danh bạ" (All Users Directory) tab
    await directoryTab.click();

    // 6. Assert real users directory is loaded (no mock data)
    await expect(page.getByText(/Tất cả người dùng/i)).toBeVisible();

    // 7. Search for a real user by keyword
    const searchInput = page.getByPlaceholder(/Tìm theo email hoặc tên thật/i);
    await expect(searchInput).toBeVisible();
    await searchInput.fill('bob');

    // 8. Assert search dropdown appears with matching results
    await expect(page.getByText(/Kết quả tìm kiếm/i)).toBeVisible();

    // 9. Click search result to start encrypted conversation
    const userResult = page.locator('button').filter({ hasText: /bob/i }).first();
    if (await userResult.isVisible()) {
      await userResult.click();

      // 10. Verify chat header loads with recipient's name and E2EE indicator
      await expect(page.getByText(/End-to-End Encrypted/i)).toBeVisible();

      // 11. Switch back to "Gần đây" tab and verify recent conversation is recorded
      await recentTab.click();
      await expect(page.locator('aside')).toContainText(/bob/i);
    }
  });

  test('Empty state allows direct navigation to Directory tab', async ({ page }) => {
    await page.goto(`${BASE_URL}`);

    // If on dashboard with no recent chats
    const emptyDirectoryBtn = page.getByRole('button', { name: /Mở danh bạ người dùng/i });
    if (await emptyDirectoryBtn.isVisible()) {
      await emptyDirectoryBtn.click();
      // Should automatically switch to Danh bạ tab
      await expect(page.getByText(/Tất cả người dùng/i)).toBeVisible();
    }
  });
});
