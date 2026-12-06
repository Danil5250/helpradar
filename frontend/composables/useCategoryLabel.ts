/**
 * Name of a help category in the interface language. The default categories (SRS Appendix A.2) are
 * translated; a category the administrator added or renamed (SRS 3.2.23) keeps the name it was given.
 */
export const useCategoryLabel = () => {
  const { t, te } = useI18n();
  return (category: { id: number; name: string }): string => {
    const key = `category.${category.id}`;
    return te(key) && t(key, {}, { locale: 'en' }) === category.name ? t(key) : category.name;
  };
};
