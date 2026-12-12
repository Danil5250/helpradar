import { emptyFilters, feedQuery, filterError, type FeedSelection } from '~/utils/feedFilters';
import type { AnnouncementTypeFilter } from '~/types/announcement';

export function useFeedFilters(scope: string, initialType?: AnnouncementTypeFilter) {
  const key = `feed.${useAuth().user.value?.id ?? 'guest'}.${scope}`;
  const { t } = useI18n();
  const selection = ref<FeedSelection>(emptyFilters(initialType));
  try {
    const saved = sessionStorage.getItem(key);
    if (saved) selection.value = { ...selection.value, ...JSON.parse(saved) };
  } catch {
    /* Storage may be disabled. */
  }
  const invalid = computed(() => filterError(selection.value));
  const filters = ref(feedQuery(invalid.value ? emptyFilters(initialType) : selection.value));
  const filtered = computed(() => Object.keys(filters.value).length > 0);
  const emptyMessage = computed(() => (filters.value.q ? t('search.empty', { query: filters.value.q }) : t('search.no_matches')));
  const errorKey = computed(() => (filters.value.q ? 'search.unavailable' : 'search.failed'));
  watch(
    selection,
    (value, _, cleanup) => {
      if (invalid.value) return;
      const next = feedQuery(value);
      const apply = () => {
        try {
          sessionStorage.setItem(key, JSON.stringify(value));
        } catch {
          /* In-memory filters still work. */
        }
        if (JSON.stringify(next) !== JSON.stringify(filters.value)) filters.value = next;
      };
      if (next.q !== filters.value.q && next.q) {
        const timer = setTimeout(apply, 300);
        cleanup(() => clearTimeout(timer));
      } else apply();
    },
    { deep: true }
  );
  return { selection, filters, filtered, emptyMessage, errorKey };
}
