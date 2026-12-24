import { Pipe, PipeTransform } from '@angular/core';

/** Money as the API sends it: minor units (cents) of an ISO 4217 currency, as in the orchestrator. */
export interface Money {
  readonly amount: number;
  readonly currency: string;
}

/** The store sells in Argentina: amounts are written the Argentine way, such as "$ 1.250.000,50". */
export const STORE_LOCALE = 'es-AR';

/** Formats money in the store's locale. The currency says how many minor units make one unit. */
export function formatMoney(money: Money, locale = STORE_LOCALE): string {
  const format = new Intl.NumberFormat(locale, { style: 'currency', currency: money.currency });
  return format.format(toMajorUnits(money));
}

/** How many decimals a currency has: 2 for ARS, whose minor unit is the cent. */
function decimals(currency: string): number {
  const format = new Intl.NumberFormat(STORE_LOCALE, { style: 'currency', currency });
  return format.resolvedOptions().maximumFractionDigits ?? 2;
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

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(money: Money): string {
    return formatMoney(money);
  }
}
