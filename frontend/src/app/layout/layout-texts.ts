import { count, defineTexts } from '../shared/language/language';

export const LAYOUT_TEXTS = defineTexts({
  en: {
    skip: 'Skip to content',
    store: 'Store',
    catalog: 'Catalog',
    backToCatalog: 'Back to the catalog',
    cart: (units: number) => `Cart, ${units === 0 ? 'empty' : count(units, 'item', 'items')}`,
    demo: 'A demo store. Payments go through the',
    orchestrator: 'payment orchestrator',
    testMode: 'in test mode: use its test cards, never a real one.',
    backOffice: 'Back office',
  },
  es: {
    skip: 'Ir al contenido',
    store: 'Tienda',
    catalog: 'Catálogo',
    backToCatalog: 'Volver al catálogo',
    cart: (units) => `Carrito, ${units === 0 ? 'vacío' : count(units, 'unidad', 'unidades')}`,
    demo: 'Una tienda de demostración. Los pagos pasan por el',
    orchestrator: 'orquestador de pagos',
    testMode: 'en modo de prueba: usá sus tarjetas de prueba, nunca una real.',
    backOffice: 'Administración',
  },
});
