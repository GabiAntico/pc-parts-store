import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { DateTimePipe } from './date-time';
import { Language } from './language/language';
import { formatMoney, MoneyPipe, toMajorUnits, toMinorUnits } from './money';

/** Intl separates the symbol with a no-break space; the tests read it as a plain one. */
const plain = (text: string) => text.replace(/\s/g, ' ');

describe('formatMoney', () => {
  it.each([
    [125000050, '$ 1.250.000,50', 'ARS 1,250,000.50'],
    [89999900, '$ 899.999,00', 'ARS 899,999.00'],
    [5, '$ 0,05', 'ARS 0.05'],
  ])('writes %i cents of a peso as each language does', (amount, spanish, english) => {
    expect(plain(formatMoney({ amount, currency: 'ARS' }, 'es-AR'))).toBe(spanish);
    expect(plain(formatMoney({ amount, currency: 'ARS' }, 'en-GB'))).toBe(english);
  });

  it('knows how many minor units each currency has', () => {
    expect(plain(formatMoney({ amount: 1500, currency: 'JPY' }, 'en-US'))).toBe('¥1,500');
    expect(plain(formatMoney({ amount: 1050, currency: 'USD' }, 'en-US'))).toBe('$10.50');
  });
});

describe('typed amounts', () => {
  it('go to minor units and back, exactly', () => {
    expect(toMinorUnits(1.15, 'ARS')).toBe(115);
    expect(toMinorUnits(1500.5, 'ARS')).toBe(150050);
    expect(toMinorUnits(1500, 'JPY')).toBe(1500);
    expect(toMajorUnits({ amount: 150050, currency: 'ARS' })).toBe(1500.5);
  });

  it('are not rounded when they have more decimals than the currency', () => {
    expect(toMinorUnits(10.005, 'ARS')).toBeUndefined();
    expect(toMinorUnits(1.5, 'JPY')).toBeUndefined();
  });
});

describe('amounts and dates on a page', () => {
  @Component({
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [DateTimePipe, MoneyPipe],
    template: `{{ price() | money }}, {{ moment | dateTime }}`,
  })
  class Page {
    readonly price = signal({ amount: 89999900, currency: 'ARS' });
    // In the time zone of whoever runs the tests.
    readonly moment = new Date(2026, 11, 24, 21, 5).toISOString();
  }

  it('are written again when the language changes', async () => {
    const fixture = TestBed.createComponent(Page);
    const page = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    expect(plain(page.textContent)).toBe('ARS 899,999.00, 24 Dec 2026, 21:05');

    TestBed.inject(Language).current.set('es');
    await fixture.whenStable();

    expect(plain(page.textContent)).toBe('$ 899.999,00, 24 de dic de 2026, 21:05');
  });
});
