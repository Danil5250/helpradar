/**
 * The single button style of the site. Every button and every link that looks like a button uses it, so
 * all of them share the case (upper), the weight (bold), the shape, the height and the icon alignment.
 * Only the colour (variant) and the size change.
 */
export type ButtonVariant = 'primary' | 'secondary' | 'danger' | 'inverse';
export type ButtonSize = 'sm' | 'md' | 'lg';

const BASE =
  'inline-flex items-center justify-center gap-2 rounded-full border-2 text-center uppercase font-montserratRegular font-bold tracking-wide leading-tight ' +
  // every icon in a button has one size and sits on the text's middle line
  '[&_svg]:h-4 [&_svg]:w-4 [&_svg]:shrink-0 ' +
  'transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/60 disabled:opacity-60 disabled:cursor-not-allowed';

const VARIANTS: Record<ButtonVariant, string> = {
  // the main action of a place: one per block
  primary: 'border-radar bg-radar text-charcoal hover:brightness-95 hover:ring-2 hover:ring-olive/40',
  // other actions next to it
  secondary: 'border-forest bg-transparent text-forest hover:bg-forest/5 hover:ring-2 hover:ring-olive/40',
  // actions that remove something
  danger: 'border-red-700 bg-transparent text-red-700 hover:bg-red-50 hover:ring-2 hover:ring-red-700/20',
  // on a dark background
  inverse: 'border-almost-white bg-transparent text-almost-white hover:border-olive',
};

const SIZES: Record<ButtonSize, string> = {
  sm: 'min-h-9 px-4 py-1.5 text-xs',
  md: 'min-h-11 px-6 py-2 text-sm',
  lg: 'min-h-12 px-8 py-3 text-sm md:text-base',
};

export function buttonClasses(variant: ButtonVariant = 'primary', size: ButtonSize = 'md', block = false): string {
  // a button keeps its label on one line; a full-width one may wrap a long label instead of overflowing
  return `${BASE} ${VARIANTS[variant]} ${SIZES[size]} ${block ? 'w-full' : 'whitespace-nowrap shrink-0'}`;
}
