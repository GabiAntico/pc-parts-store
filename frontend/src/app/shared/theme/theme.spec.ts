import { TestBed } from '@angular/core/testing';
import { Theme } from './theme';

describe('Theme', () => {
  const root = document.documentElement;

  beforeEach(() => {
    localStorage.clear();
    root.classList.remove('light', 'dark');
  });

  function create(): Theme {
    const theme = TestBed.inject(Theme);
    TestBed.tick();
    return theme;
  }

  it('follows the system by default, with no class on the page', () => {
    const theme = create();

    expect(theme.choice()).toBe('system');
    expect(root.classList.contains('light')).toBe(false);
    expect(root.classList.contains('dark')).toBe(false);
  });

  it('moves through system, light and dark, and keeps the choice', () => {
    const theme = create();

    theme.next();
    TestBed.tick();
    expect(theme.choice()).toBe('light');
    expect(root.classList.contains('light')).toBe(true);
    expect(localStorage.getItem('theme')).toBe('light');

    theme.next();
    TestBed.tick();
    expect(theme.choice()).toBe('dark');
    expect(root.classList.contains('dark')).toBe(true);
    expect(root.classList.contains('light')).toBe(false);
    expect(localStorage.getItem('theme')).toBe('dark');

    theme.next();
    TestBed.tick();
    expect(theme.choice()).toBe('system');
    expect(root.classList.contains('dark')).toBe(false);
    expect(localStorage.getItem('theme')).toBeNull();
  });

  it('starts from the stored choice', () => {
    localStorage.setItem('theme', 'dark');

    const theme = create();

    expect(theme.choice()).toBe('dark');
    expect(root.classList.contains('dark')).toBe(true);
  });

  it('ignores a stored value that is not a theme', () => {
    localStorage.setItem('theme', 'purple');

    expect(create().choice()).toBe('system');
  });
});
