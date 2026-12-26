import { ref, computed, watch, unref } from "vue";

/**
 * Reusable client-side pagination composable.
 * Automatically clamps the current page when source list length changes.
 */
export function usePagination(sourceRef, options = {}) {
  const defaultPageSize = options.pageSize || 10;
  const pageSizes = options.pageSizes || [10, 20, 50, 100];
  const page = ref(1);
  const pageSize = ref(defaultPageSize);

  const total = computed(() => {
    const arr = unref(sourceRef);
    return Array.isArray(arr) ? arr.length : 0;
  });

  const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)));

  watch([total, pageSize], () => {
    if (page.value > totalPages.value) {
      page.value = totalPages.value;
    }
    if (page.value < 1) {
      page.value = 1;
    }
  });

  const pagedItems = computed(() => {
    const arr = unref(sourceRef);
    if (!Array.isArray(arr) || !arr.length) return [];
    const start = (page.value - 1) * pageSize.value;
    return arr.slice(start, start + pageSize.value);
  });

  function resetPage() {
    page.value = 1;
  }

  return {
    page,
    pageSize,
    pageSizes,
    total,
    totalPages,
    pagedItems,
    resetPage,
  };
}
