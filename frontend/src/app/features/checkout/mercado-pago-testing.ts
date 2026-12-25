import {
  CardPaymentMethod,
  MercadoPago,
  SecureField,
  SecureFieldName,
  SecureFieldOptions,
} from './mercado-pago';

/** Not a real card token: Mercado Pago's have 32 letters and digits. */
export const CARD_TOKEN = 'a'.repeat(32);

export const VISA: CardPaymentMethod = {
  id: 'visa',
  payment_type_id: 'credit_card',
  settings: [{ card_number: { length: 16 }, security_code: { length: 3 } }],
};

export class FakeField implements SecureField {
  mountedIn: string | undefined;
  focused = false;
  readonly updates: object[] = [];
  private readonly callbacks = new Map<string, (change: { bin: string | null }) => void>();

  constructor(readonly options: SecureFieldOptions) {}

  mount(container: string): void {
    this.mountedIn = container;
    this.emit('ready');
  }

  unmount(): void {
    this.mountedIn = undefined;
  }

  focus(): void {
    this.focused = true;
  }

  update(changes: object): void {
    this.updates.push(changes);
  }

  on(event: string, callback: (change: { bin: string | null }) => void): void {
    this.callbacks.set(event, callback);
  }

  emit(event: string, bin: string | null = null): void {
    this.callbacks.get(event)?.({ bin });
  }
}

/** Mercado Pago's script, without its frames: a test says what is typed in them, and what it answers. */
export class FakeMercadoPago implements MercadoPago {
  readonly current = new Map<SecureFieldName, FakeField>();
  readonly holders: object[] = [];
  readonly searches: string[] = [];
  created = 0;

  /** What the next answers are, or the error they reject with. */
  methods: () => Promise<{ results: readonly CardPaymentMethod[] }> = async () => ({
    results: [VISA],
  });
  token: () => Promise<{ id: string } | undefined> = async () => ({ id: CARD_TOKEN });

  readonly fields = {
    create: (name: SecureFieldName, options: SecureFieldOptions): SecureField => {
      const field = new FakeField(options);
      this.current.set(name, field);
      this.created++;
      return field;
    },
    createCardToken: (holder: object) => {
      this.holders.push(holder);
      return this.token();
    },
  };

  getPaymentMethods({ bin }: { readonly bin: string }) {
    this.searches.push(bin);
    return this.methods();
  }

  field(name: SecureFieldName): FakeField {
    return this.current.get(name)!;
  }

  /** Someone types a card's number, whose first digits are `bin`. */
  typeNumber(bin = '45099535'): void {
    this.field('cardNumber').emit('change');
    this.field('cardNumber').emit('binChange', bin);
  }
}
