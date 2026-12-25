import { count, defineTexts } from '../../shared/language/language';
import { OrderStatus } from '../checkout/order-api';
import { OrderAction, OrderProblem } from './admin-api';

/** How an action is offered, confirmed and reported. Each one moves money, so none is done in one click. */
interface ActionTexts {
  readonly offer: string;
  readonly question: string;
  readonly consequence: string;
  readonly confirm: string;
  readonly done: string;
}

/** A code of the orchestrator as words: insufficient_funds is "Insufficient funds". */
function words(code: string): string {
  const text = code.replaceAll('_', ' ');
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** The payment's statuses and reasons. A code that is not here, such as a new one, is shown as its words. */
const CODES_IN_SPANISH: Readonly<Record<string, string>> = {
  pending: 'Pendiente',
  authorized: 'Autorizado',
  declined: 'Rechazado',
  failed: 'Fallido',
  unknown: 'Sin confirmar',
  captured: 'Cobrado',
  voided: 'Anulado',
  expired: 'Vencido',
  partially_refunded: 'Reembolsado en parte',
  refunded: 'Reembolsado',
  refused: 'No aceptado por el servicio de pagos',
  insufficient_funds: 'Fondos insuficientes',
  card_blocked: 'Tarjeta bloqueada',
  no_processor_available: 'Ningún procesador disponible',
  processor_error: 'Error del procesador',
  processor_timeout: 'El procesador no contestó a tiempo',
  processing_interrupted: 'El proceso se interrumpió',
  not_processed: 'El procesador no lo procesó',
};

export const ADMIN_TEXTS = defineTexts({
  en: {
    backOffice: 'Back office',
    orders: 'Orders',
    signedInAs: (username: string) => `Signed in as ${username}`,
    signOut: 'Sign out',
    signOutFailed:
      'You are still signed in: the store could not be reached. Try again in a moment.',

    signInNote: "For the store's administrator. Customers need no account.",
    username: 'Username',
    password: 'Password',
    signIn: 'Sign in',
    signingIn: 'Signing in…',
    missingCredentials: 'Enter the username and the password.',
    wrongCredentials: 'Wrong username or password.',
    tooManyAttempts: (minutes: number) =>
      `Too many failed attempts. Try again in ${count(minutes, 'minute', 'minutes')}.`,
    notConfigured: 'The back office is off: the store has no admin password set.',
    signInUnreachable: 'The store could not be reached. Try again in a moment.',

    statuses: {
      awaiting_payment: 'Awaiting payment',
      payment_pending: 'Payment pending',
      paid: 'Paid',
      payment_failed: 'Payment failed',
      shipped: 'Shipped',
      cancelled: 'Cancelled',
      partially_refunded: 'Partially refunded',
      refunded: 'Refunded',
    } as Readonly<Record<OrderStatus, string>>,
    /** The filter, and the mark, of the orders whose payment may hold money they do not account for. */
    conflict: 'Money to release',
    orderCount: (total: number) => count(total, 'order', 'orders'),
    show: 'Show',
    allOrders: 'All orders',
    listFailed: 'The orders could not be loaded.',
    tryAgain: 'Try again',
    noOrders: 'There are no orders here.',
    order: 'Order',
    status: 'Status',
    total: 'Total',
    customer: 'Customer',
    units: 'Units',
    placed: 'Placed',
    amountRefunded: (amount: string) => `${amount} refunded`,
    pages: 'Pages',
    previous: 'Previous',
    next: 'Next',
    pageOf: (page: number, pages: number) => `Page ${page} of ${pages}`,
    loadingList: 'Loading the orders',

    /** The tab's title; the order's number, once it is known. */
    orderTitle: (order: string) => `${order}, back office`,
    dates: (placed: string, changed: string) => `Placed ${placed} · last change ${changed}`,
    conflictTitle: "This order's payment may hold money it should not",
    conflictNote:
      'The order ended without a sale, but the payment service says its payment went through. Check it, then give the money back.',
    actionsHeading: 'Actions',
    actions: {
      ship: {
        offer: 'Ship',
        question: 'Ship this order?',
        consequence: 'The money held on the card is taken.',
        confirm: 'Ship and take the payment',
        done: 'The order shipped, and its payment was taken.',
      },
      cancel: {
        offer: 'Cancel order',
        question: 'Cancel this order?',
        consequence:
          'The money held on the card is released, and the products go back to the stock.',
        confirm: 'Cancel the order',
        done: 'The order was cancelled, and its money released.',
      },
      refund: {
        offer: 'Refund',
        question: 'Refund this order',
        consequence: 'The money goes back to the card. A refund cannot be undone.',
        confirm: 'Refund',
        done: 'The refund was made.',
      },
      release: {
        offer: 'Release the money',
        question: 'Give this money back?',
        consequence:
          'The payment is voided, or refunded if it was taken. The order stays as it is.',
        confirm: 'Give the money back',
        done: 'The money was given back.',
      },
    } as Readonly<Record<OrderAction, ActionTexts>>,
    amount: (currency: string) => `Amount (${currency})`,
    upTo: (most: string) => `Up to ${most}.`,
    amountError: (least: string, most: string) =>
      `Enter an amount from ${least} to ${most}, to the cent.`,
    working: 'Working…',
    notNow: 'Not now',
    problems: {
      'order.cannot_ship': 'Only a paid order can be shipped.',
      'order.cannot_cancel': 'Only a paid order can be cancelled.',
      'order.cannot_refund': 'Only a shipped order can be refunded.',
      'order.payment_rejected': 'The payment service does not allow it.',
      'order.nothing_to_release': 'No payment holds money that this order does not account for.',
      'order.refund_too_large': "The refund is more than what is left of the order's payment.",
      'order.refund_exists':
        'This refund was already made, with another amount. Check what is left before making a new one.',
      'order.payment_unavailable':
        'The payment service did not confirm it. Try again: it is never done twice.',
    } as Readonly<Record<OrderProblem, string>>,
    /** For a code this page does not know: the store did answer. */
    otherProblem: 'The store could not do it. Check how the order is now before trying again.',
    unreachable: 'The store could not be reached. Try again: it is never done twice.',
    products: 'Products',
    refunded: 'Refunded',
    leftToRefund: 'Left to refund',
    shipsTo: 'Ships to',
    payment: 'Payment',
    paymentCode: words,
    noAnswer: 'No answer yet',
    notFound: 'Order not found',
    orderFailed: 'The order could not be loaded.',
    loadingOrder: 'Loading the order',
  },
  es: {
    backOffice: 'Administración',
    orders: 'Pedidos',
    signedInAs: (username) => `Sesión de ${username}`,
    signOut: 'Cerrar sesión',
    signOutFailed:
      'Tu sesión sigue abierta: no se pudo conectar con la tienda. Probá de nuevo en un momento.',

    signInNote: 'Para quien administra la tienda. Para comprar no hace falta una cuenta.',
    username: 'Usuario',
    password: 'Contraseña',
    signIn: 'Ingresar',
    signingIn: 'Ingresando…',
    missingCredentials: 'Escribí el usuario y la contraseña.',
    wrongCredentials: 'El usuario o la contraseña no son correctos.',
    tooManyAttempts: (minutes) =>
      `Demasiados intentos fallidos. Probá de nuevo en ${count(minutes, 'minuto', 'minutos')}.`,
    notConfigured: 'La administración está apagada: la tienda no tiene una contraseña configurada.',
    signInUnreachable: 'No se pudo conectar con la tienda. Probá de nuevo en un momento.',

    statuses: {
      awaiting_payment: 'Falta el pago',
      payment_pending: 'Pago sin confirmar',
      paid: 'Pagado',
      payment_failed: 'Pago fallido',
      shipped: 'Despachado',
      cancelled: 'Cancelado',
      partially_refunded: 'Reembolsado en parte',
      refunded: 'Reembolsado',
    },
    conflict: 'Dinero para liberar',
    orderCount: (total) => count(total, 'pedido', 'pedidos'),
    show: 'Mostrar',
    allOrders: 'Todos los pedidos',
    listFailed: 'No se pudieron cargar los pedidos.',
    tryAgain: 'Reintentar',
    noOrders: 'No hay pedidos para mostrar.',
    order: 'Pedido',
    status: 'Estado',
    total: 'Total',
    customer: 'Cliente',
    units: 'Unidades',
    placed: 'Fecha',
    amountRefunded: (amount) => `${amount} reembolsados`,
    pages: 'Páginas',
    previous: 'Anterior',
    next: 'Siguiente',
    pageOf: (page, pages) => `Página ${page} de ${pages}`,
    loadingList: 'Cargando los pedidos',

    orderTitle: (order) => `${order}, administración`,
    dates: (placed, changed) => `Hecho el ${placed} · último cambio el ${changed}`,
    conflictTitle: 'El pago de este pedido puede tener dinero que no corresponde',
    conflictNote:
      'El pedido terminó sin venta, pero el servicio de pagos dice que el pago se hizo. Revisalo y después devolvé el dinero.',
    actionsHeading: 'Acciones',
    actions: {
      ship: {
        offer: 'Despachar',
        question: '¿Despachar este pedido?',
        consequence: 'Se cobra el dinero reservado en la tarjeta.',
        confirm: 'Despachar y cobrar',
        done: 'El pedido se despachó y se cobró el pago.',
      },
      cancel: {
        offer: 'Cancelar pedido',
        question: '¿Cancelar este pedido?',
        consequence:
          'Se libera el dinero reservado en la tarjeta, y los productos vuelven al stock.',
        confirm: 'Cancelar el pedido',
        done: 'El pedido se canceló y se liberó su dinero.',
      },
      refund: {
        offer: 'Reembolsar',
        question: 'Reembolsar este pedido',
        consequence: 'El dinero vuelve a la tarjeta. Un reembolso no se puede deshacer.',
        confirm: 'Reembolsar',
        done: 'El reembolso se hizo.',
      },
      release: {
        offer: 'Liberar el dinero',
        question: '¿Devolver este dinero?',
        consequence: 'El pago se anula, o se reembolsa si ya se cobró. El pedido queda como está.',
        confirm: 'Devolver el dinero',
        done: 'El dinero se devolvió.',
      },
    },
    amount: (currency) => `Monto (${currency})`,
    upTo: (most) => `Hasta ${most}.`,
    amountError: (least, most) =>
      `Escribí un monto entre ${least} y ${most}, con dos decimales como máximo.`,
    working: 'Procesando…',
    notNow: 'Ahora no',
    problems: {
      'order.cannot_ship': 'Solo se puede despachar un pedido pagado.',
      'order.cannot_cancel': 'Solo se puede cancelar un pedido pagado.',
      'order.cannot_refund': 'Solo se puede reembolsar un pedido despachado.',
      'order.payment_rejected': 'El servicio de pagos no lo permite.',
      'order.nothing_to_release': 'Ningún pago tiene dinero que no corresponda a este pedido.',
      'order.refund_too_large': 'El reembolso es mayor que lo que queda del pago del pedido.',
      'order.refund_exists':
        'Este reembolso ya se hizo, con otro monto. Revisá cuánto queda antes de hacer uno nuevo.',
      'order.payment_unavailable':
        'El servicio de pagos no lo confirmó. Volvé a intentar: nunca se hace dos veces.',
    },
    otherProblem:
      'La tienda no lo pudo hacer. Revisá cómo está el pedido antes de volver a intentar.',
    unreachable: 'No se pudo conectar con la tienda. Volvé a intentar: nunca se hace dos veces.',
    products: 'Productos',
    refunded: 'Reembolsado',
    leftToRefund: 'Queda por reembolsar',
    shipsTo: 'Se envía a',
    payment: 'Pago',
    paymentCode: (code) => CODES_IN_SPANISH[code] ?? words(code),
    noAnswer: 'Todavía sin respuesta',
    notFound: 'Pedido no encontrado',
    orderFailed: 'No se pudo cargar el pedido.',
    loadingOrder: 'Cargando el pedido',
  },
});

export type AdminTexts = (typeof ADMIN_TEXTS)['en'];

/** What a page has to say, kept as which text it is and not as its words, so it follows the language. */
export type Message = (text: AdminTexts) => string;
