import { HttpHeaders } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { count, defineTexts, injectTexts, Language } from './language';
import { LanguageSwitch } from './language-switch';

describe('Language', () => {
  const TEXTS = defineTexts({
    en: { title: 'Your cart', items: (units: number) => count(units, 'item', 'items') },
    es: { title: 'Tu carrito', items: (units) => count(units, 'unidad', 'unidades') },
  });

  beforeEach(() => localStorage.clear());
  afterEach(() => vi.restoreAllMocks());

  it.each([
    [['es-AR', 'en'], 'es'],
    [['pt-BR', 'es-419', 'en-US'], 'es'],
    [['pt-BR', 'en-US', 'es'], 'en'],
    [['pt-BR'], 'en'],
    [[], 'en'],
  ])('starts in the first of the browser’s languages it speaks: %j', (languages, expected) => {
    vi.spyOn(navigator, 'languages', 'get').mockReturnValue(languages);

    expect(TestBed.inject(Language).current()).toBe(expected);
    // A guess is not kept: the browser's languages can change.
    TestBed.tick();
    expect(localStorage.getItem('language')).toBeNull();
  });

  it('starts in the one chosen before, unless what was kept is no language', () => {
    localStorage.setItem('language', 'es');
    expect(TestBed.inject(Language).current()).toBe('es');

    TestBed.resetTestingModule();
    localStorage.setItem('language', 'klingon');
    expect(TestBed.inject(Language).current()).toBe('en');
  });

  it('changes with the switch, which says which one is on', async () => {
    const fixture = TestBed.createComponent(LanguageSwitch);
    await fixture.whenStable();
    const group = (fixture.nativeElement as HTMLElement).querySelector('[role="group"]')!;
    const buttons = [...group.querySelectorAll('button')];
    const pressed = () => buttons.map((each) => each.getAttribute('aria-pressed'));
    expect(buttons.map((each) => each.getAttribute('aria-label'))).toEqual(['Español', 'English']);
    expect(pressed()).toEqual(['false', 'true']);

    buttons[0].click();
    await fixture.whenStable();

    expect(pressed()).toEqual(['true', 'false']);
    expect(group.getAttribute('aria-label')).toBe('Idioma');
    expect(document.documentElement.lang).toBe('es');
    expect(localStorage.getItem('language')).toBe('es');
  });

  it('gives the texts, the page and the API the same language', () => {
    const language = TestBed.inject(Language);
    const texts = TestBed.runInInjectionContext(() => injectTexts(TEXTS));
    TestBed.tick();
    expect(texts().title).toBe('Your cart');
    expect(document.documentElement.lang).toBe('en');

    language.current.set('es');
    TestBed.tick();

    expect(texts().title).toBe('Tu carrito');
    expect(document.documentElement.lang).toBe('es');
    expect(new HttpHeaders(language.headers()).get('Accept-Language')).toBe('es');
  });

  it('counts with the right form in each language', () => {
    expect([0, 1, 2].map(TEXTS.en.items)).toEqual(['0 items', '1 item', '2 items']);
    expect([0, 1, 2].map(TEXTS.es.items)).toEqual(['0 unidades', '1 unidad', '2 unidades']);
  });
});
