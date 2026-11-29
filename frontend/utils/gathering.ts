/** "38 400 ₴" */
export function formatMoney(sum: number): string {
  return `${new Intl.NumberFormat('uk-UA').format(sum)} ₴`;
}

/** Never above 100, and 100 only when the goal is really reached. */
export function progressPercent(collected: number, goal: number): number {
  return goal > 0 ? Math.min(100, Math.floor((collected / goal) * 100)) : 0;
}

export const jarLabel = (url: string): string => url.replace(/^https:\/\//, '');
