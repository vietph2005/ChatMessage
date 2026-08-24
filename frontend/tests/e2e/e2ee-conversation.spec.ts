import { test, expect } from '@playwright/test';

test.describe('E2EE 1-on-1 Conversation Flow', () => {
  test('Alice confirms Safety Number with Bob and sends encrypted message', async ({ page }) => {
    // 1. Open app
    await page.goto('http://localhost:5173');

    // 2. Select Bob from contacts
    await page.getByText('Bob Smith').click();

    // 3. Verify safety number lock is active
    const verifyButton = page.getByRole('button', { name: /Verify Number/i });
    await expect(verifyButton).toBeVisible();

    // 4. Click to open modal
    await verifyButton.click();

    // 5. Confirm safety number
    const confirmButton = page.getByRole('button', { name: /I've Verified This Number/i });
    await expect(confirmButton).toBeVisible();
    await confirmButton.click();

    // 6. Type and send message
    const input = page.getByPlaceholder('Type an end-to-end encrypted message...');
    await expect(input).toBeEnabled();
    await input.fill('Hello Bob, this is private!');
    await page.keyboard.press('Enter');

    // 7. Verify sent message appears in chat
    await expect(page.getByText('Hello Bob, this is private!')).toBeVisible();
  });
});
