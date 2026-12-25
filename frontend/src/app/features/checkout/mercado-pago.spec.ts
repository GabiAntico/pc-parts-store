import { TestBed } from '@angular/core/testing';
import { MercadoPagoLoader, SDK_URL } from './mercado-pago';

describe('MercadoPagoLoader', () => {
  const scripts = () =>
    document.head.querySelectorAll<HTMLScriptElement>(`script[src="${SDK_URL}"]`);
  const made: unknown[][] = [];

  beforeEach(() => {
    made.length = 0;
    (window as unknown as Record<string, unknown>)['MercadoPago'] = class {
      constructor(...given: unknown[]) {
        made.push(given);
      }
    };
  });

  afterEach(() => {
    scripts().forEach((script) => script.remove());
    delete (window as unknown as Record<string, unknown>)['MercadoPago'];
  });

  it('loads the script only when it is asked for, and once', async () => {
    const loader = TestBed.inject(MercadoPagoLoader);
    expect(scripts()).toHaveLength(0);

    const first = loader.create('test-key', 'es');
    const second = loader.create('test-key', 'en');
    expect(scripts()).toHaveLength(1);
    scripts()[0].dispatchEvent(new Event('load'));
    await Promise.all([first, second]);

    // Neither the fraud prevention, which profiles the browser, nor the metrics.
    const quiet = { advancedFraudPrevention: false, trackingDisabled: true };
    expect(made).toEqual([
      ['test-key', { locale: 'es-AR', ...quiet }],
      ['test-key', { locale: 'en-US', ...quiet }],
    ]);
  });

  it('tries again after the script could not be loaded', async () => {
    const loader = TestBed.inject(MercadoPagoLoader);
    const failed = loader.create('test-key', 'es');
    scripts()[0].dispatchEvent(new Event('error'));
    await expect(failed).rejects.toThrow();
    expect(scripts()).toHaveLength(0);

    const again = loader.create('test-key', 'es');
    scripts()[0].dispatchEvent(new Event('load'));

    await expect(again).resolves.toBeDefined();
  });
});
