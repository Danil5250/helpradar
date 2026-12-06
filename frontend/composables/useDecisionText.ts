/**
 * The API stores a complaint's decision as "<code>" or "<code>: <reason>" (for example "hide: Spam").
 * This turns the code into the words of the interface language and keeps the reason as it was written.
 */
export const useDecisionText = () => {
  const { t, te } = useI18n();
  return (decision: string | null): string => {
    if (!decision) return '';
    const separator = decision.indexOf(': ');
    const code = separator < 0 ? decision : decision.slice(0, separator);
    const reason = separator < 0 ? '' : decision.slice(separator + 2);
    const key = code === 'block' ? 'admin.users.block' : `admin.decision.${code}`;
    if (!te(key)) return decision;
    return reason ? `${t(key)}: ${reason}` : t(key);
  };
};
