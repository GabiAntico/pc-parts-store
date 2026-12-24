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
  const digits = format.resolvedOptions().maximumFractionDigits ?? 2;
  return format.format(money.amount / 10 ** digits);
}

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(money: Money): string {
    return formatMoney(money);
  }
}
