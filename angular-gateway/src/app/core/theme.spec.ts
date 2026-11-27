import { TestBed } from '@angular/core/testing';
import { STORAGE_KEYS } from './constants';
import { ThemeService } from './theme';

describe('ThemeService', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  it('starts in the light theme when nothing is saved', () => {
    const theme = TestBed.inject(ThemeService);

    expect(theme.theme()).toBe('light');
  });

  it('uses the saved theme', () => {
    localStorage.setItem(STORAGE_KEYS.theme, 'dark');

    const theme = TestBed.inject(ThemeService);

    expect(theme.theme()).toBe('dark');
  });

  it('switches the dark class and saves the choice when toggled', async () => {
    const theme = TestBed.inject(ThemeService);

    theme.toggle();
    TestBed.tick();

    expect(theme.theme()).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem(STORAGE_KEYS.theme)).toBe('dark');

    theme.toggle();
    TestBed.tick();

    expect(document.documentElement.classList.contains('dark')).toBe(false);
    expect(localStorage.getItem(STORAGE_KEYS.theme)).toBe('light');
  });
});
