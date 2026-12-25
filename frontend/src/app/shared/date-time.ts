import { computed, inject, Pipe, PipeTransform } from '@angular/core';
import { Language } from './language/language';

/**
 * A moment as the current language writes it, in the browser's time zone: "24 Dec 2026, 09:00". Not pure: the same
 * moment is written again when the language changes.
 */
@Pipe({ name: 'dateTime', pure: false })
export class DateTimePipe implements PipeTransform {
  private readonly language = inject(Language);
  private readonly format = computed(
    () =>
      new Intl.DateTimeFormat(this.language.locale(), {
        day: 'numeric',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hourCycle: 'h23',
      }),
  );

  transform(moment: string): string {
    return this.format().format(new Date(moment));
  }
}
