import { TestBed } from '@angular/core/testing';
import { Cart, MAX_LINES, MAX_SLUG_LENGTH } from './cart';

describe('Cart', () => {
  beforeEach(() => localStorage.clear());

  function cart(): Cart {
    return TestBed.inject(Cart);
  }

  /** A new visit: a cart read back from localStorage. */
  function reopened(): Cart {
    TestBed.tick();
    TestBed.resetTestingModule();
    return TestBed.inject(Cart);
  }

  it('starts empty', () => {
    expect(cart().lines()).toEqual([]);
    expect(cart().count()).toBe(0);
  });

  it('adds a product, and more units of it on the same line', () => {
    const subject = cart();
    subject.add('cpu');
    subject.add('ram', 2);
    subject.add('cpu');

    expect(subject.lines()).toEqual([
      { product: 'cpu', quantity: 2 },
      { product: 'ram', quantity: 2 },
    ]);
    expect(subject.count()).toBe(4);
    expect(subject.quantity('cpu')).toBe(2);
    expect(subject.quantity('gpu')).toBe(0);
  });

  it('holds 1 to 10 units of a product', () => {
    const subject = cart();
    subject.add('cpu', 8);
    subject.add('cpu', 5);
    expect(subject.quantity('cpu')).toBe(10);

    subject.setQuantity('cpu', 0);
    expect(subject.quantity('cpu')).toBe(1);
    subject.setQuantity('cpu', 3.7);
    expect(subject.quantity('cpu')).toBe(3);
  });

  it('removes a product and clears the cart', () => {
    const subject = cart();
    subject.add('cpu');
    subject.add('ram');

    subject.remove('cpu');
    expect(subject.lines()).toEqual([{ product: 'ram', quantity: 1 }]);
    subject.clear();
    expect(subject.lines()).toEqual([]);
  });

  it('keeps the cart for the next visit', () => {
    const subject = cart();
    subject.add('cpu', 2);

    expect(reopened().lines()).toEqual([{ product: 'cpu', quantity: 2 }]);
  });

  it('forgets an emptied cart', () => {
    const subject = cart();
    subject.add('cpu');
    TestBed.tick();
    subject.clear();
    TestBed.tick();

    expect(localStorage.getItem('cart')).toBeNull();
  });

  it('drops whatever in storage is not a cart line', () => {
    localStorage.setItem(
      'cart',
      JSON.stringify([
        { product: 'cpu', quantity: 2 },
        { product: 'cpu', quantity: 5 },
        { product: 'ram', quantity: 11 },
        { product: '', quantity: 1 },
        { product: 'x'.repeat(MAX_SLUG_LENGTH + 1), quantity: 1 },
        { product: 'gpu', quantity: '1' },
        null,
        'ssd',
      ]),
    );

    expect(cart().lines()).toEqual([{ product: 'cpu', quantity: 2 }]);
  });

  it('starts empty when storage holds no cart', () => {
    localStorage.setItem('cart', '{not json');
    expect(cart().lines()).toEqual([]);
  });

  it('holds at most 50 products', () => {
    const subject = cart();
    for (let index = 0; index <= MAX_LINES; index++) {
      subject.add(`product-${index}`);
    }

    expect(subject.lines()).toHaveLength(MAX_LINES);
  });

  it('follows a change made in another tab', () => {
    const subject = cart();
    localStorage.setItem('cart', JSON.stringify([{ product: 'gpu', quantity: 3 }]));
    window.dispatchEvent(new StorageEvent('storage', { key: 'cart' }));

    expect(subject.lines()).toEqual([{ product: 'gpu', quantity: 3 }]);
  });
});
