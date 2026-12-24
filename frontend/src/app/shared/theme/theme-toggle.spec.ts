import { TestBed } from '@angular/core/testing';
import { ThemeToggle } from './theme-toggle';

describe('ThemeToggle', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('light', 'dark');
  });

  it('names the current theme and changes it on click', async () => {
    const fixture = TestBed.createComponent(ThemeToggle);
    await fixture.whenStable();
    const button = (fixture.nativeElement as HTMLElement).querySelector('button')!;

    expect(button.getAttribute('aria-label')).toBe('Theme: system. Change theme');

    button.click();
    await fixture.whenStable();

    expect(button.getAttribute('aria-label')).toBe('Theme: light. Change theme');
    expect(document.documentElement.classList.contains('light')).toBe(true);
  });
});
