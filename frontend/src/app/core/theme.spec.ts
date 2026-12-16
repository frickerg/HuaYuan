import { TestBed } from '@angular/core/testing';
import { Theme } from './theme';

function mockSystemDark(dark: boolean) {
  window.matchMedia = ((query: string) => ({
    matches: dark, media: query, onchange: null,
    addEventListener: () => {}, removeEventListener: () => {},
    addListener: () => {}, removeListener: () => {}, dispatchEvent: () => false,
  })) as unknown as typeof window.matchMedia;
}

describe('Theme', () => {
  beforeEach(() => {
    localStorage.clear();
    delete document.documentElement.dataset['theme'];
  });

  it('follows the system when nothing is saved', () => {
    mockSystemDark(true);
    const theme = TestBed.inject(Theme);
    expect(theme.choice()).toBe('system');
    expect(document.documentElement.dataset['theme']).toBe('dark');
  });

  it('cycles system → light → dark → system and remembers the choice', () => {
    mockSystemDark(false);
    const theme = TestBed.inject(Theme);
    theme.cycle();
    expect(theme.choice()).toBe('light');
    expect(localStorage.getItem('huayuan.theme')).toBe('light');
    theme.cycle();
    expect(document.documentElement.dataset['theme']).toBe('dark');
    theme.cycle();
    expect(theme.choice()).toBe('system');
    expect(localStorage.getItem('huayuan.theme')).toBeNull();
    expect(document.documentElement.dataset['theme']).toBe('light');
  });

  it('restores a saved choice', () => {
    mockSystemDark(false);
    localStorage.setItem('huayuan.theme', 'dark');
    TestBed.inject(Theme);
    expect(document.documentElement.dataset['theme']).toBe('dark');
  });
});
