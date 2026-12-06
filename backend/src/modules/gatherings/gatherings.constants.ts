export const GATHERINGS_PAGE_SIZE = 20;
export const MAX_ACTIVE_GATHERINGS = 10;
/** Photos of the gathering and photos of its report are limited separately. */
export const MAX_GATHERING_PHOTOS = 5;
export const MAX_GOAL = 100_000_000;
export const JAR_URL_REGEX =
  /^https:\/\/send\.monobank\.ua\/jar\/[A-Za-z0-9]{5,30}$/;
/** SRS 3.2.25.2: a gathering runs 1 to 30 days; 30 when the author does not choose. */
export const GATHERING_MAX_DAYS = 30;
export const GATHERING_DEFAULT_DAYS = 30;
/** SRS 3.2.26: one extension adds up to 14 days. */
export const GATHERING_MAX_EXTENSION_DAYS = 14;
