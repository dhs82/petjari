import { computed, onMounted, ref } from 'vue';
import { auth } from '../stores/auth';
import { canManageProperties, isAdmin, isAgentOrAdmin } from '../utils/auth-role';

const PAGE_SIZE = 15;
const CATEGORY_TONES = [
  'menu-category--blue',
  'menu-category--green',
  'menu-category--amber',
  'menu-category--rose',
  'menu-category--teal',
  'menu-category--indigo',
  'menu-category--slate',
  'menu-category--orange',
  'menu-category--cyan',
  'menu-category--lime',
  'menu-category--red',
  'menu-category--violet',
];

export function useMenuSearch(router) {
  const keyword = ref('');
  const selectedCategory = ref('전체');
  const viewMode = ref('table');
  const currentPage = ref(1);
  const searchInput = ref(null);

  const menus = computed(() =>
    router
      .getRoutes()
      .filter(
        (route) =>
          route.meta?.title &&
          !route.path.includes(':') &&
          route.path !== '/menu-search' &&
          canAccessRoute(route.meta)
      )
      .map((route) => ({
        path: route.path,
        title: route.meta.title,
        category: route.meta.category || '기타',
        summary: route.meta.summary || `${route.meta.title} 페이지로 이동합니다.`,
      }))
      .sort((a, b) => `${a.category}${a.title}`.localeCompare(`${b.category}${b.title}`, 'ko'))
  );
  const categories = computed(() => ['전체', ...new Set(menus.value.map((menu) => menu.category))]);
  const categoryToneMap = computed(
    () =>
      new Map(
        categories.value
          .filter((category) => category !== '전체')
          .map((category, index) => [category, CATEGORY_TONES[index % CATEGORY_TONES.length]])
      )
  );
  const filteredMenus = computed(() => {
    const query = normalize(keyword.value);
    return menus.value.filter(
      (menu) =>
        (selectedCategory.value === '전체' || menu.category === selectedCategory.value) &&
        (!query || normalize(searchText(menu)).includes(query))
    );
  });
  const totalPages = computed(() => Math.max(1, Math.ceil(filteredMenus.value.length / PAGE_SIZE)));
  const pageNumbers = computed(() =>
    Array.from({ length: totalPages.value }, (_, index) => index + 1)
  );
  const activePage = computed(() => Math.min(currentPage.value, totalPages.value));
  const pagedMenus = computed(() =>
    filteredMenus.value.slice((activePage.value - 1) * PAGE_SIZE, activePage.value * PAGE_SIZE)
  );

  function resetPage() {
    currentPage.value = 1;
  }
  function clearKeyword() {
    keyword.value = '';
    resetPage();
  }
  function selectCategory(category) {
    selectedCategory.value = category;
    resetPage();
  }
  function getCategoryTone(category) {
    return categoryToneMap.value.get(category) || CATEGORY_TONES[0];
  }
  function setPage(page) {
    currentPage.value = Math.min(Math.max(page, 1), totalPages.value);
  }

  onMounted(() => searchInput.value?.focus());

  return {
    activePage,
    categories,
    clearKeyword,
    filteredMenus,
    getCategoryTone,
    keyword,
    pagedMenus,
    pageNumbers,
    resetPage,
    searchInput,
    selectCategory,
    selectedCategory,
    setPage,
    totalPages,
    viewMode,
  };
}

function searchText(menu) {
  return [menu.title, menu.category, menu.summary].join(' ');
}
function normalize(value) {
  return String(value || '')
    .trim()
    .toLowerCase();
}
function canAccessRoute(meta) {
  return !(
    (meta.requiresAuth && !auth.isAuthenticated) ||
    (meta.guestOnly && auth.isAuthenticated) ||
    (meta.requiresPropertyManager && !canManageProperties(auth.user)) ||
    (meta.requiresAgent && !isAgentOrAdmin(auth.user)) ||
    (meta.requiresAdmin && !isAdmin(auth.user))
  );
}
