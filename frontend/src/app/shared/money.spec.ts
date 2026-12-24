import { formatMoney } from './money';

/** Intl separates the symbol with a no-break space; the tests read it as a plain one. */
const plain = (text: string) => text.replace(/\s/g, ' ');

describe('formatMoney', () => {
  it('writes pesos the Argentine way, from minor units', () => {
    expect(plain(formatMoney({ amount: 125000050, currency: 'ARS' }))).toBe('$ 1.250.000,50');
    expect(plain(formatMoney({ amount: 89999900, currency: 'ARS' }))).toBe('$ 899.999,00');
    expect(plain(formatMoney({ amount: 5, currency: 'ARS' }))).toBe('$ 0,05');
  });

  it('knows how many minor units each currency has', () => {
    expect(plain(formatMoney({ amount: 1500, currency: 'JPY' }, 'en-US'))).toBe('¥1,500');
    expect(plain(formatMoney({ amount: 1050, currency: 'USD' }, 'en-US'))).toBe('$10.50');
  });
});
