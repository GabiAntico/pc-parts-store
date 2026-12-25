import { count, defineTexts } from '../../shared/language/language';
import { Sort } from './catalog-api';

export const CATALOG_TEXTS = defineTexts({
  en: {
    categories: 'Categories',
    all: 'All components',
    /** While the categories load, or for one that does not exist. */
    catalog: 'Catalog',
    products: (total: number) => count(total, 'product', 'products'),
    sortBy: 'Sort by',
    sorts: {
      brand: 'Brand',
      'price-asc': 'Price: low to high',
      'price-desc': 'Price: high to low',
    } as Readonly<Record<Sort, string>>,
    noCategory: 'There is no such category.',
    seeAll: 'See every product',
    listFailed: 'The catalog could not be loaded.',
    tryAgain: 'Try again',
    noProducts: 'There are no products on this page.',
    pages: 'Pages',
    previous: 'Previous',
    next: 'Next',
    pageOf: (page: number, pages: number) => `Page ${page} of ${pages}`,
    loadingList: 'Loading products',
    /** What the stock tells a customer: few units left is worth knowing before checkout. */
    stock: (units: number) =>
      units <= 0 ? 'Out of stock' : units <= 3 ? `Only ${units} left` : 'In stock',

    breadcrumb: 'Breadcrumb',
    specifications: 'Specifications',
    priceNote: 'Argentine pesos, taxes included',
    addToCart: 'Add to cart',
    inCart: (units: number) => `${units} in your cart.`,
    inCartTheMost: (units: number) => `${units} in your cart, the most you can buy.`,
    inCartTooMany: (units: number, stock: number) =>
      `${units} in your cart, more than the ${stock} left.`,
    viewCart: 'View cart',
    notFound: 'Product not found',
    notFoundWhy: 'This product is not in the catalog, or its address changed.',
    backToCatalog: 'Back to the catalog',
    productFailed: 'The product could not be loaded.',
    loadingProduct: 'Loading the product',
  },
  es: {
    categories: 'Categorías',
    all: 'Todos los componentes',
    catalog: 'Catálogo',
    products: (total) => count(total, 'producto', 'productos'),
    sortBy: 'Ordenar por',
    sorts: {
      brand: 'Marca',
      'price-asc': 'Precio: de menor a mayor',
      'price-desc': 'Precio: de mayor a menor',
    },
    noCategory: 'Esa categoría no existe.',
    seeAll: 'Ver todos los productos',
    listFailed: 'No se pudo cargar el catálogo.',
    tryAgain: 'Reintentar',
    noProducts: 'No hay productos en esta página.',
    pages: 'Páginas',
    previous: 'Anterior',
    next: 'Siguiente',
    pageOf: (page, pages) => `Página ${page} de ${pages}`,
    loadingList: 'Cargando los productos',
    stock: (units) =>
      units <= 0
        ? 'Sin stock'
        : units <= 3
          ? units === 1
            ? 'Queda 1'
            : `Quedan ${units}`
          : 'En stock',

    breadcrumb: 'Ruta de navegación',
    specifications: 'Especificaciones',
    priceNote: 'Pesos argentinos, impuestos incluidos',
    addToCart: 'Agregar al carrito',
    inCart: (units) => `Tenés ${units} en el carrito.`,
    inCartTheMost: (units) => `Tenés ${units} en el carrito, el máximo que podés comprar.`,
    inCartTooMany: (units, stock) =>
      `Tenés ${units} en el carrito, más de lo que queda (${stock}).`,
    viewCart: 'Ver el carrito',
    notFound: 'Producto no encontrado',
    notFoundWhy: 'Este producto no está en el catálogo, o cambió su dirección.',
    backToCatalog: 'Volver al catálogo',
    productFailed: 'No se pudo cargar el producto.',
    loadingProduct: 'Cargando el producto',
  },
});
