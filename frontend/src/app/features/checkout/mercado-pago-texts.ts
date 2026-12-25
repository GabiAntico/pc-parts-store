import { defineTexts } from '../../shared/language/language';

export const MERCADO_PAGO_TEXTS = defineTexts({
  en: {
    warning: 'Never enter a real card: this only takes the test ones.',
    testCards: "See Mercado Pago's test cards",
    loading: "Loading Mercado Pago's form…",
    loadFailed: "Mercado Pago's form could not be loaded.",
    tryAgain: 'Try again',

    cardNumber: 'Card number',
    cardNumberError: 'Enter a valid card number.',
    expirationDate: 'Expiry date',
    expirationDatePlaceholder: 'MM/YY',
    expirationDateError: 'Enter the month and year on the card.',
    securityCode: 'Security code',
    securityCodeError: 'Enter the code on the card.',
    holder: 'Name on the card',
    holderError: 'Enter the name on the card.',
    dni: "Holder's DNI",
    dniError: 'Enter the 7 or 8 digits, with no dots.',

    kept: 'The card you entered is still the one to pay with. Type another one to change it.',
    notCredit: 'This is not a credit card Mercado Pago takes. Debit cards are not accepted here.',
    unreachable: 'Mercado Pago could not take the card. Nothing was charged: try again.',
  },
  es: {
    warning: 'Nunca pongas una tarjeta real: acá solo funcionan las de prueba.',
    testCards: 'Ver las tarjetas de prueba de Mercado Pago',
    loading: 'Cargando el formulario de Mercado Pago…',
    loadFailed: 'No se pudo cargar el formulario de Mercado Pago.',
    tryAgain: 'Reintentar',

    cardNumber: 'Número de tarjeta',
    cardNumberError: 'Escribí un número de tarjeta válido.',
    expirationDate: 'Vencimiento',
    expirationDatePlaceholder: 'MM/AA',
    expirationDateError: 'Escribí el mes y el año de la tarjeta.',
    securityCode: 'Código de seguridad',
    securityCodeError: 'Escribí el código de la tarjeta.',
    holder: 'Nombre en la tarjeta',
    holderError: 'Escribí el nombre de la tarjeta.',
    dni: 'DNI del titular',
    dniError: 'Escribí los 7 u 8 dígitos, sin puntos.',

    kept: 'Se sigue usando la tarjeta que pusiste. Para cambiarla, escribí otra.',
    notCredit:
      'No es una tarjeta de crédito que acepte Mercado Pago. Las de débito no se aceptan acá.',
    unreachable: 'Mercado Pago no pudo tomar la tarjeta. No se cobró nada: volvé a intentar.',
  },
});
