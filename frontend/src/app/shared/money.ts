import { inject, Pipe, PipeTransform } from '@angular/core';
import { Language } from './language/language';

/** Money as the API sends it: minor units (cents) of an ISO 4217 currency, as in the orchestrator. */
export interface Money {
  readonly amount: number;
  readonly currency: string;
}

const formats = new Map<string, Intl.NumberFormat>();

/** Making a format is slow next to using it, and a page writes many amounts each time it is checked. */
function format(locale: string, currency: string): Intl.NumberFormat {
  const key = `${locale} ${currency}`;
  let found = formats.get(key);
  if (!found) {
    found = new Intl.NumberFormat(locale, { style: 'currency', currency });
    formats.set(key, found);
  }
  return found;
}

/** "$ 1.250.000,50" in Argentina, "ARS 1,250,000.50" in English: there "$" alone would be read as dollars. */
export function formatMoney(money: Money, locale: string): string {
  return format(locale, money.currency).format(toMajorUnits(money));
}

/** How many decimals a currency has: 2 for ARS, whose minor unit is the cent. */
function decimals(currency: string): number {
  return format('en', currency).resolvedOptions().maximumFractionDigits ?? 2;
}

/** 150050 cents are 1500.5 pesos: for a field where someone types an amount. */
export function toMajorUnits(money: Money): number {
  return money.amount / 10 ** decimals(money.currency);
}

/** The minor units of a typed amount, or undefined when it has more decimals than the currency. */
export function toMinorUnits(amount: number, currency: string): number | undefined {
  // Through text: 1.15 * 100 is 114.99999999999999.
  const digits = decimals(currency);
  const minor = Number(`${amount}e${digits}`);
  return Number.isSafeInteger(minor) ? minor : undefined;
}

/** Money as the current language writes it. Not pure: the same money is written again when the language changes. */
@Pipe({ name: 'money', pure: false })
export class MoneyPipe implements PipeTransform {
  private readonly language = inject(Language);

  transform(money: Money): string {
    return formatMoney(money, this.language.locale());
  }
}
