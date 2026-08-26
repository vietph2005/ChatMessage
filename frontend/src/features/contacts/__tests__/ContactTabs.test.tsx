import { describe, it, expect, vi } from 'vitest';
import { render } from '@testing-library/react';
import { fireEvent, screen } from '@testing-library/dom';
import { ContactTabNavigation } from '../components/ContactTabNavigation';
import { RecentContactsList } from '../components/RecentContactsList';

describe('ContactTabNavigation', () => {
  it('renders both tabs and handles tab switching', () => {
    const handleTabChange = vi.fn();
    render(
      <ContactTabNavigation
        activeTab="recent"
        onTabChange={handleTabChange}
        recentCount={3}
      />
    );

    expect(screen.getByText('Gần đây')).toBeDefined();
    expect(screen.getByText('Danh bạ')).toBeDefined();
    expect(screen.getByText('3')).toBeDefined();

    fireEvent.click(screen.getByText('Danh bạ'));
    expect(handleTabChange).toHaveBeenCalledWith('directory');
  });
});

describe('RecentContactsList', () => {
  it('renders empty state when no recent contacts exist', () => {
    const onGoToDirectory = vi.fn();
    render(
      <RecentContactsList
        contacts={[]}
        onSelectContact={vi.fn()}
        onRemoveContact={vi.fn()}
        isUserOnline={() => false}
        onGoToDirectory={onGoToDirectory}
      />
    );

    expect(screen.getByText('Chưa có cuộc trò chuyện nào')).toBeDefined();
    const btn = screen.getByText('Mở danh bạ người dùng');
    fireEvent.click(btn);
    expect(onGoToDirectory).toHaveBeenCalled();
  });

  it('renders contact items with presence indicator and allows selection', () => {
    const onSelect = vi.fn();
    const onRemove = vi.fn();
    const contacts = [
      {
        id: 'u-1',
        name: 'Alice Wonderland',
        email: 'alice@example.com',
      },
    ];

    render(
      <RecentContactsList
        contacts={contacts}
        onSelectContact={onSelect}
        onRemoveContact={onRemove}
        isUserOnline={(id) => id === 'u-1'}
        onGoToDirectory={vi.fn()}
      />
    );

    expect(screen.getByText('Alice Wonderland')).toBeDefined();
    expect(screen.getByText('alice@example.com')).toBeDefined();

    fireEvent.click(screen.getByText('Alice Wonderland'));
    expect(onSelect).toHaveBeenCalledWith(contacts[0]);
  });
});
