export const GATHERINGS_PAGE_SIZE = 20;
export const MAX_ACTIVE_GATHERINGS = 10;
/** Photos of the gathering and photos of its report are limited separately. */
export const MAX_GATHERING_PHOTOS = 5;
export const MAX_GOAL = 100_000_000;
/** Money is never handled by HelpRadar: the gathering only links to the author's monobank jar. */
export const JAR_URL_REGEX =
  /^https:\/\/send\.monobank\.ua\/jar\/[A-Za-z0-9]{5,30}$/;
