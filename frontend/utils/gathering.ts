import type { GatheringStatus } from '~/types/gathering';

/** "38 400 ₴" */
export function formatMoney(sum: number): string {
  return `${new Intl.NumberFormat('uk-UA').format(sum)} ₴`;
}

/** Never above 100, and 100 only when the goal is really reached. */
export function progressPercent(collected: number, goal: number): number {
  return goal > 0 ? Math.min(100, Math.floor((collected / goal) * 100)) : 0;
}

export const jarLabel = (url: string): string => url.replace(/^https:\/\//, '');

/** The real share of the goal, so it may go past 100: "175" when 1 750 ₴ of 1 000 ₴ is collected. */
export function fundedPercent(collected: number, goal: number): number {
  return goal > 0 ? Math.floor((collected / goal) * 100) : 0;
}

export type ProgressState = 'collecting' | 'reached' | 'closed';

/**
 * What the progress bar shows: orange while money is still needed, green once the goal is reached
 * (going past it is good news, not an error), muted when the gathering is closed whatever it collected.
 * Urgency has its own badge and does not change the bar.
 */
export function progressState(collected: number, goal: number, status: GatheringStatus): ProgressState {
  if (status !== 'Active') return 'closed';
  return goal > 0 && collected >= goal ? 'reached' : 'collecting';
}
