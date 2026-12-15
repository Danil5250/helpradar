/**
 * Name of a help category in the interface language. Both names are stored on the server and edited by
 * the administrator (SRS 3.2.23); the English one is used when the Ukrainian one is missing.
 */
export const useCategoryLabel = () => {
  const { locale } = useI18n();
  return (category: { name: string; nameUk?: string }): string => (locale.value === 'uk' && category.nameUk ? category.nameUk : category.name);
};
