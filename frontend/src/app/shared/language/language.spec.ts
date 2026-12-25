import { HttpHeaders } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { count, defineTexts, injectTexts, Language } from './language';

describe('Language', () => {
  const TEXTS = defineTexts({
    en: { title: 'Your cart', items: (units: number) => count(units, 'item', 'items') },
    es: { title: 'Tu carrito', items: (units) => count(units, 'unidad', 'unidades') },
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
