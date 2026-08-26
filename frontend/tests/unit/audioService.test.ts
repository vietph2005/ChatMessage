import { describe, it, expect, beforeEach } from 'vitest';
import { audioService } from '../../src/audio/audioService';

describe('AudioService', () => {
  beforeEach(() => {
    localStorage.clear();
    audioService.setEnabled(true);
  });

  it('toggles sound preferences and persists to localStorage', () => {
    expect(audioService.isEnabled()).toBe(true);

    const nextState = audioService.toggleSound();
    expect(nextState).toBe(false);
    expect(audioService.isEnabled()).toBe(false);
    expect(localStorage.getItem('chat_sound_enabled')).toBe('false');

    audioService.toggleSound();
    expect(audioService.isEnabled()).toBe(true);
    expect(localStorage.getItem('chat_sound_enabled')).toBe('true');
  });

  it('safely handles playSendSound and playReceiveSound without throwing', () => {
    expect(() => {
      audioService.playSendSound();
      audioService.playReceiveSound();
    }).not.toThrow();
  });
});
