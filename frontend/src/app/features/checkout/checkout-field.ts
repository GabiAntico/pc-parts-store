import { AbstractControl, ValidationErrors } from '@angular/forms';

/** How every field of the checkout looks, Mercado Pago's frames included. */
const box =
  'mt-1 block w-full rounded-md border border-zinc-300 bg-white px-3 dark:border-zinc-700 dark:bg-zinc-900';

export const FIELD = `${box} py-2 aria-invalid:border-red-600 dark:aria-invalid:border-red-500`;

/**
 * The box around a field that is a frame of Mercado Pago's, which only holds the text being typed. The frame's page is a
 * light one: unless the frame says so too (over the `normal` its script writes on it), a browser in dark mode paints it
 * white, with the light text on top.
 */
export const FRAME = `${box} h-10.5 *:scheme-light! data-focused:outline-2 data-focused:outline-offset-2 data-focused:outline-brand-500 data-invalid:border-red-600 dark:data-invalid:border-red-500`;

export const FIELD_ERROR = 'mt-1 text-sm text-red-700 dark:text-red-400';

/** Spaces alone are no name. */
export function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() === '' && control.value !== '' ? { blank: true } : null;
}
