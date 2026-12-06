import { describe, expect, it } from 'vitest';
import { buttonClasses } from '../utils/button';

describe('buttonClasses', () => {
  it('gives every variant and size the same case, weight, shape and icon size', () => {
    for (const variant of ['primary', 'secondary', 'danger', 'inverse'] as const) {
      for (const size of ['sm', 'md', 'lg'] as const) {
        const classes = buttonClasses(variant, size).split(' ');
        expect(classes).toEqual(expect.arrayContaining(['uppercase', 'font-bold', 'rounded-full', 'border-2', 'items-center', '[&_svg]:h-4']));
      }
    }
  });

  it('keeps a label on one line unless the button fills its parent', () => {
    expect(buttonClasses('primary', 'md').split(' ')).toContain('whitespace-nowrap');
    const block = buttonClasses('primary', 'md', true).split(' ');
    expect(block).toContain('w-full');
    expect(block).not.toContain('whitespace-nowrap');
  });
});
