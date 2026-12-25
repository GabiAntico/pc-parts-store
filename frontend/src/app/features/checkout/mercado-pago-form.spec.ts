import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Language } from '../../shared/language/language';
import { Theme } from '../../shared/theme/theme';
import { MercadoPagoLoader } from './mercado-pago';
import { MercadoPagoForm } from './mercado-pago-form';
import { CARD_TOKEN, FakeMercadoPago, VISA } from './mercado-pago-testing';

describe('MercadoPagoForm', () => {
  let mercadoPago: FakeMercadoPago;
  let create: ReturnType<typeof vi.fn>;
  let fixture: ComponentFixture<MercadoPagoForm>;

  beforeEach(() => {
    localStorage.clear();
    mercadoPago = new FakeMercadoPago();
    create = vi.fn(async () => mercadoPago);
    TestBed.configureTestingModule({
      providers: [{ provide: MercadoPagoLoader, useValue: { create } }],
    });
  });

  async function open() {
    fixture = TestBed.createComponent(MercadoPagoForm);
    fixture.componentRef.setInput('publicKey', 'test-key');
    await fixture.whenStable();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const text = () => (page().textContent ?? '').replace(/\s+/g, ' ').trim();
  const alert = () => page().querySelector('[role="alert"]')?.textContent?.trim();

  function type(id: string, value: string) {
    const input = page().querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  function fill() {
    mercadoPago.typeNumber();
    type('card-holder', ' APRO ');
    type('card-dni', '12345678');
  }

  async function card() {
    const result = await fixture.componentInstance.card();
    await fixture.whenStable();
    return result;
  }

  it('puts Mercado Pago’s frames in the form, labelled for screen readers', async () => {
    await open();

    expect(create).toHaveBeenCalledExactlyOnceWith('test-key', 'en');
    for (const [name, label] of [
      ['cardNumber', 'Card number'],
      ['expirationDate', 'Expiry date'],
      ['securityCode', 'Security code'],
    ] as const) {
      const field = mercadoPago.field(name);
      expect(page().querySelector(`#${field.mountedIn}`)).not.toBeNull();
      expect(field.options.srLabel).toBe(label);
    }
    expect(text()).toContain('Never enter a real card');
  });

  it('changes the card for a token, with its brand and its holder', async () => {
    await open();
    fill();

    expect(await card()).toEqual({ brand: 'visa', token: CARD_TOKEN });
    expect(mercadoPago.searches).toEqual(['45099535']);
    expect(mercadoPago.holders).toEqual([
      { cardholderName: 'APRO', identificationType: 'DNI', identificationNumber: '12345678' },
    ]);
    // How long this brand's number and code are.
    expect(mercadoPago.field('securityCode').updates).toContainEqual({ settings: { length: 3 } });
  });

  it('gives the same token until something changes, so an order sent again has the same card', async () => {
    await open();
    fill();
    await card();
    await card();
    expect(mercadoPago.holders).toHaveLength(1);

    mercadoPago.field('securityCode').emit('change');
    await card();
    expect(mercadoPago.holders).toHaveLength(2);

    type('card-dni', '87654321');
    await card();
    expect(mercadoPago.holders).toHaveLength(3);
  });

  it('asks for the holder first, and sends nothing without it', async () => {
    await open();
    mercadoPago.typeNumber();
    type('card-dni', '12.345.678');

    expect(await card()).toBeUndefined();

    expect(text()).toContain('Enter the name on the card.');
    expect(text()).toContain('Enter the 7 or 8 digits, with no dots.');
    expect(mercadoPago.holders).toHaveLength(0);
  });

  it('says which of the frames are wrong, and goes to the first one', async () => {
    await open();
    type('card-holder', 'APRO');
    type('card-dni', '12345678');
    mercadoPago.token = () =>
      Promise.reject([{ field: 'securityCode' }, { field: 'expirationMonth' }]);

    expect(await card()).toBeUndefined();

    expect(text()).toContain('Enter the month and year on the card.');
    expect(text()).toContain('Enter the code on the card.');
    expect(text()).not.toContain('Enter a valid card number.');
    expect(mercadoPago.field('expirationDate').focused).toBe(true);
    expect(mercadoPago.field('expirationDate').updates).toContainEqual({ invalid: true });
    expect(alert()).toBeUndefined();

    mercadoPago.field('expirationDate').emit('change');
    await fixture.whenStable();
    expect(text()).not.toContain('Enter the month and year on the card.');
    expect(text()).toContain('Enter the code on the card.');
  });

  it('takes no debit card, nor one Mercado Pago does not know', async () => {
    await open();
    for (const results of [[{ ...VISA, id: 'debvisa', payment_type_id: 'debit_card' }], []]) {
      mercadoPago.methods = async () => ({ results });
      fill();

      expect(await card()).toBeUndefined();

      expect(alert()).toContain('This is not a credit card Mercado Pago takes.');
    }
    expect(mercadoPago.holders).toHaveLength(0);
  });

  it('says when Mercado Pago cannot be reached, and works once it can', async () => {
    await open();
    mercadoPago.methods = () => Promise.reject('Failed to fetch');
    fill();
    expect(await card()).toBeUndefined();
    expect(alert()).toContain('Nothing was charged: try again.');

    mercadoPago.methods = async () => ({ results: [VISA] });
    mercadoPago.token = () => Promise.reject('Failed to fetch');
    expect(await card()).toBeUndefined();
    expect(alert()).toContain('Nothing was charged: try again.');

    mercadoPago.token = async () => ({ id: CARD_TOKEN });
    expect(await card()).toEqual({ brand: 'visa', token: CARD_TOKEN });
    expect(alert()).toBeUndefined();
  });

  it('offers to load the form again when it could not be', async () => {
    create.mockRejectedValueOnce(new Error('offline'));
    await open();
    expect(alert()).toContain('Mercado Pago’s form could not be loaded.'.replace('’', "'"));
    expect(await card()).toBeUndefined();

    page().querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    await fixture.whenStable();

    expect(alert()).toBeUndefined();
    expect(mercadoPago.field('cardNumber').mountedIn).toBeDefined();
  });

  it('makes the frames again in another language or theme, and keeps the holder', async () => {
    await open();
    fill();
    const english = mercadoPago.field('cardNumber');

    TestBed.inject(Language).current.set('es');
    await fixture.whenStable();
    const spanish = mercadoPago.field('cardNumber');
    TestBed.inject(Theme).choice.set('dark');
    await fixture.whenStable();
    const dark = mercadoPago.field('cardNumber');

    expect(english.mountedIn).toBeUndefined();
    expect(spanish.options.srLabel).toBe('Número de tarjeta');
    expect(spanish.mountedIn).toBeUndefined();
    expect(dark.mountedIn).toBeDefined();
    expect(dark.options.style['color']).not.toBe(spanish.options.style['color']);
    expect(page().querySelector<HTMLInputElement>('#card-dni')!.value).toBe('12345678');
  });

  it('keeps the card already changed for its token when the frames are made again', async () => {
    await open();
    fill();
    const entered = await card();
    expect(text()).not.toContain('still the one to pay with');

    TestBed.inject(Theme).choice.set('dark');
    await fixture.whenStable();

    expect(text()).toContain('The card you entered is still the one to pay with.');
    expect(await card()).toBe(entered);
    expect(mercadoPago.holders).toHaveLength(1);

    mercadoPago.typeNumber();
    await fixture.whenStable();
    expect(text()).not.toContain('still the one to pay with');
    await card();
    expect(mercadoPago.holders).toHaveLength(2);
  });

  it('takes its frames away when it closes', async () => {
    await open();
    fixture.destroy();

    expect(mercadoPago.field('cardNumber').mountedIn).toBeUndefined();
  });
});
