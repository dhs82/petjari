import { createRouter, createWebHistory } from 'vue-router';
import { auth } from './stores/auth';
import PetFitScoresPage from './pages/PetFitScoresPage.vue';
import AdminAccountsPage from './pages/AdminAccountsPage.vue';
import AdminPropertiesPage from './pages/AdminPropertiesPage.vue';
import AdminReportsPage from './pages/AdminReportsPage.vue';
import AdminStatisticsPage from './pages/AdminStatisticsPage.vue';
import CommunityReportGuidePage from './pages/CommunityReportGuidePage.vue';
import CommunityReviewsPage from './pages/CommunityReviewsPage.vue';
import ErrorPage from './pages/ErrorPage.vue';
import FeaturePlaceholderPage from './pages/FeaturePlaceholderPage.vue';
import FavoritePropertiesPage from './pages/FavoritePropertiesPage.vue';
import FindPasswordPage from './pages/FindPasswordPage.vue';
import HomePage from './pages/HomePage.vue';
import LoginPage from './pages/LoginPage.vue';
import MemberPage from './pages/MemberPage.vue';
import MenuSearchPage from './pages/MenuSearchPage.vue';
import NearbyFacilitiesPage from './pages/NearbyFacilitiesPage.vue';
import NotificationsPage from './pages/NotificationsPage.vue';
import NoticeDetailPage from './pages/NoticeDetailPage.vue';
import NoticeFormPage from './pages/NoticeFormPage.vue';
import MyAnalysisPage from './pages/MyAnalysisPage.vue';
import NoticeListPage from './pages/NoticeListPage.vue';
import OfferCreatePage from './pages/OfferCreatePage.vue';
import OffersReceivedPage from './pages/OffersReceivedPage.vue';
import ChatListPage from './pages/ChatListPage.vue';
import { floatingChat } from './stores/floatingChat';
import PressPage from './pages/PressPage.vue';
import PricePredictionPage from './pages/PricePredictionPage.vue';
import PropertyCreatePage from './pages/PropertyCreatePage.vue';
import RecommendationsPage from './pages/RecommendationsPage.vue';
import PropertyManagePage from './pages/PropertyManagePage.vue';
import PropertyMapPage from './pages/PropertyMapPage.vue';
import PropertyComparePage from './pages/PropertyComparePage.vue';
import OAuthCallbackPage from './pages/OAuthCallbackPage.vue';
import SignupPage from './pages/SignupPage.vue';
import { canManageProperties, isAdmin, isAgentOrAdmin } from './utils/auth-role';

function featureRoute(path, name, meta) {
  return {
    path,
    name,
    component: FeaturePlaceholderPage,
    meta: {
      ...meta,
      placeholder: true,
    },
  };
}

const routes = [
  { path: '/', component: HomePage, meta: { title: '펫자리', active: 'home' } },
  {
    path: '/menu-search',
    name: 'MenuSearch',
    component: MenuSearchPage,
    meta: {
      title: '메뉴 검색',
      category: '탐색',
      summary: '펫자리의 매물, 반려생활 분석, 거래 기능을 검색하는 페이지입니다.',
      active: 'menu-search',
    },
  },
  {
    path: '/login',
    component: LoginPage,
    meta: { title: '로그인', active: 'login', guestOnly: true },
  },
  {
    path: '/oauth/callback',
    component: OAuthCallbackPage,
    meta: { title: '카카오 로그인', active: 'login' },
  },
  { path: '/signup', component: SignupPage, meta: { title: '회원 가입', active: 'signup' } },
  {
    path: '/find-password',
    component: FindPasswordPage,
    meta: { title: '계정 복구', active: 'find-password' },
  },
  {
    path: '/member',
    component: MemberPage,
    meta: { title: '회원 정보', active: 'member', activeGroup: 'my', requiresAuth: true },
  },

  {
    path: '/map',
    name: 'PropertyMap',
    component: PropertyMapPage,
    meta: {
      title: '지도 탐색',
      category: '탐색',
      summary: '지도에서 반려동물 동반 가능 매물과 동물병원·공원·펫 서비스를 확인합니다.',
      active: 'property-map',
      activeGroup: 'property',
      requirementIds: ['FR-010', 'FR-011', 'FR-023', 'FR-024', 'FR-026'],
    },
  },
  {
    path: '/properties/new',
    name: 'PropertyCreate',
    component: PropertyCreatePage,
    meta: {
      title: '매물 등록',
      category: '매물',
      summary: '집주인 또는 중개사가 매물 정보와 반려동물 정책을 등록하는 진입점입니다.',
      active: 'property-create',
      activeGroup: 'broker',
      requiresAuth: true,
      requirementIds: ['FR-012', 'FR-014', 'FR-015', 'FR-016', 'FR-017', 'FR-019', 'FR-020'],
    },
  },
  {
    path: '/properties/:id/edit',
    name: 'PropertyEdit',
    component: PropertyCreatePage,
    meta: {
      title: '매물 수정',
      category: '매물',
      summary: '집주인 또는 중개사가 자신이 등록한 매물과 반려동물 정책을 수정합니다.',
      active: 'property-manage',
      activeGroup: 'broker',
      requiresAuth: true,
      requiresPropertyManager: true,
      requirementIds: ['FR-012', 'FR-014', 'FR-015', 'FR-016', 'FR-017', 'FR-019', 'FR-020'],
    },
  },
  {
    path: '/properties/manage',
    name: 'PropertyManage',
    component: PropertyManagePage,
    meta: {
      title: '내 매물 관리',
      category: '매물',
      summary: '집주인 또는 중개사가 자신이 등록한 매물을 수정·삭제하고 상태를 확인합니다.',
      active: 'property-manage',
      activeGroup: 'broker',
      requiresAuth: true,
      requiresPropertyManager: true,
      requirementIds: ['FR-012', 'FR-013'],
    },
  },
  {
    path: '/favorites',
    name: 'PropertyFavorites',
    component: FavoritePropertiesPage,
    meta: {
      title: '관심 매물',
      category: '내 활동',
      summary: '회원이 저장한 관심 매물을 관리하는 진입점입니다.',
      active: 'favorites',
      activeGroup: 'my',
      requiresAuth: true,
      requirementIds: ['FR-033'],
    },
  },
  {
    path: '/properties/compare',
    name: 'PropertyCompare',
    component: PropertyComparePage,
    meta: {
      title: '매물 비교',
      category: '매물',
      summary: '여러 매물의 반려동물 정책과 펫자리 적합도를 한눈에 비교합니다.',
      active: 'property-compare',
      activeGroup: 'property',
      requirementIds: ['FR-035'],
    },
  },

  featureRoute('/pet-fit/checklist', 'PetPolicyChecklist', {
    title: '반려동물 정책 체크',
    category: '반려생활',
    summary: '동반 허용 동물, 크기·마릿수, 추가 보증금과 주거 안전 정보를 확인합니다.',
    active: 'pet-policy-checklist',
    activeGroup: 'pet-fit',
    requirementIds: ['FR-014', 'FR-015', 'FR-016', 'FR-017'],
  }),
  {
    path: '/pet-fit/scores',
    name: 'PetFitScores',
    component: PetFitScoresPage,
    meta: {
      title: '펫자리 적합도',
      category: '반려생활',
      summary:
        '우리 반려동물에게 중요한 주거·생활권 가중치를 조정하고 매물을 적합도 순으로 조회합니다.',
      active: 'pet-fit-scores',
      activeGroup: 'pet-fit',
      requirementIds: [
        'FR-006',
        'FR-021',
        'FR-022',
        'FR-023',
        'FR-024',
        'FR-025',
        'FR-026',
        'FR-027',
        'FR-028',
        'FR-029',
        'FR-030',
      ],
    },
  },
  featureRoute('/properties/option-image-analysis', 'PropertyOptionImageAnalysis', {
    title: '가전·가구 옵션 AI',
    category: 'AI/데이터',
    summary:
      '매물 사진에서 지원되는 가전·가구 옵션 후보를 확인합니다. 반려동물 시설은 자동 판별하지 않습니다.',
    active: 'option-image-analysis',
    activeGroup: 'property',
    requiresAuth: true,
    requirementIds: ['FR-020', 'FR-060', 'FR-061', 'FR-062'],
  }),
  featureRoute('/pet-fit/reports', 'PetFitReports', {
    title: '반려생활 리포트',
    category: '반려생활',
    summary: '매물별 반려동물 정책과 생활권 적합도 요약을 확인합니다.',
    active: 'pet-fit-reports',
    activeGroup: 'pet-fit',
    requiresAuth: true,
    requirementIds: ['FR-028', 'FR-030', 'FR-032'],
  }),

  {
    path: '/nearby-facilities',
    name: 'NearbyFacilities',
    component: NearbyFacilitiesPage,
    meta: {
      title: '주변 시설',
      category: '생활 데이터',
      summary: '관심 매물을 기준으로 동물병원, 공원, 교통, 생활·반려동물 편의시설을 확인합니다.',
      active: 'nearby-facilities',
      activeGroup: 'data',
      requiresAuth: true,
      requirementIds: ['FR-023', 'FR-024', 'FR-025', 'FR-026', 'FR-027', 'FR-032'],
    },
  },
  {
    path: '/recommendations',
    name: 'Recommendations',
    component: RecommendationsPage,
    meta: {
      title: '맞춤 추천',
      category: '탐색',
      summary: '사용자 조건과 관심 매물을 기반으로 추천을 확인하는 진입점입니다.',
      active: 'recommendations',
      activeGroup: 'data',
      requiresAuth: true,
      requirementIds: ['FR-007', 'FR-033', 'FR-034', 'FR-036'],
    },
  },
  {
    path: '/price-prediction',
    name: 'PricePrediction',
    component: PricePredictionPage,
    meta: {
      title: '기사 분석',
      category: 'AI/데이터',
      summary: '부동산 뉴스 기사를 수집·분석해 시장 분위기와 근거를 확인하는 진입점입니다.',
      active: 'price-prediction',
      activeGroup: 'data',
      requirementIds: ['FR-037', 'FR-038'],
    },
  },
  {
    path: '/my-analysis',
    name: 'MyAnalysis',
    component: MyAnalysisPage,
    meta: {
      title: '우리 아이 맞춤 분석',
      category: '분석',
      summary: '최근 본 매물, 관심 매물, 반려동물 프로필을 바탕으로 맞춤 추천 기준을 확인합니다.',
      active: 'my-analysis',
      activeGroup: 'data',
      requiresAuth: true,
      breadcrumbParent: '분석',
      heroLabel: 'PET-FIT MATCH',
      headlineBold: '반려생활 추천 기준',
    },
  },
  {
    path: '/member/analysis',
    name: 'MemberAnalysis',
    component: MyAnalysisPage,
    meta: {
      title: '우리 아이 맞춤 분석',
      category: '내 활동',
      summary: '내 계정의 최근 본 매물, 관심 매물, 반려동물 정보를 종합한 추천 진입점입니다.',
      active: 'member-analysis',
      activeGroup: 'my',
      requiresAuth: true,
      breadcrumbParent: '마이페이지',
      heroLabel: 'PET-FIT MATCH',
      headlineBold: '반려생활 추천 기준',
    },
  },
  {
    path: '/press',
    name: 'Press',
    component: PressPage,
    meta: {
      title: '반려생활 주거 뉴스',
      category: '커뮤니티',
      summary: '반려동물 동반 주거와 관련된 최신 기사를 검색해 확인합니다.',
      active: 'press',
      activeGroup: 'community',
    },
  },
  {
    path: '/offers',
    name: 'OfferCreate',
    component: OfferCreatePage,
    meta: {
      title: '제안하기',
      category: '거래',
      summary: '반려동물 허용 정책 확인, 현장 방문, 계약 특약을 포함한 중개사 제안을 등록합니다.',
      active: 'offer-create',
      activeGroup: 'broker',
      requiresAuth: true,
      requiresAgent: true,
    },
  },
  {
    path: '/offers/received',
    name: 'OffersReceived',
    component: OffersReceivedPage,
    meta: {
      title: '받은 제안',
      category: '거래',
      summary: '내게 도착한 매물 제안을 확인하고 응답하는 진입점입니다.',
      active: 'offers-received',
      activeGroup: 'broker',
      requiresAuth: true,
    },
  },
  {
    path: '/chats',
    name: 'ChatList',
    component: ChatListPage,
    meta: {
      title: '채팅',
      category: '거래',
      summary: '매물 등록자와 1:1로 채팅하는 진입점입니다.',
      active: 'chats',
      activeGroup: 'my',
      requiresAuth: true,
    },
  },
  {
    // 채팅방 전용 페이지는 없다 — 통합 플로팅 위젯의 판매자 채팅으로 연다.
    // 딥링크·새로고침·알림 클릭(/chats/:id) 대비: 위젯을 열고 채팅 목록으로 보낸다.
    path: '/chats/:id',
    name: 'ChatRoom',
    component: ChatListPage,
    beforeEnter: (to) => {
      floatingChat.openSeller(Number(to.params.id));
      return { path: '/chats' };
    },
    meta: { title: '채팅', active: 'chats', activeGroup: 'my', requiresAuth: true },
  },

  {
    path: '/reviews',
    name: 'Reviews',
    component: CommunityReviewsPage,
    meta: {
      title: '후기와 검증',
      category: '커뮤니티',
      summary: '실거주자의 반려생활 후기와 매물 정책 확인 경험을 살펴봅니다.',
      active: 'reviews',
      activeGroup: 'community',
      requirementIds: ['FR-050'],
    },
  },
  {
    path: '/reports/new',
    name: 'ReportCreate',
    component: CommunityReportGuidePage,
    meta: {
      title: '신고하기',
      category: '커뮤니티',
      summary: '허위 매물 또는 부정확한 반려동물 허용 정책을 신고합니다.',
      active: 'report-create',
      activeGroup: 'community',
      requirementIds: ['FR-051', 'FR-052'],
    },
  },
  {
    path: '/notifications',
    name: 'Notifications',
    component: NotificationsPage,
    meta: {
      title: '알림',
      category: '내 활동',
      summary: '관심 매물, 추천, 신고 처리, 매물 상태 변경 알림을 확인하는 진입점입니다.',
      active: 'notifications',
      activeGroup: 'my',
      requiresAuth: true,
      requirementIds: ['FR-053'],
    },
  },

  {
    path: '/admin/users',
    name: 'AdminUsers',
    component: AdminAccountsPage,
    props: { mode: 'users' },
    meta: {
      title: '회원 관리',
      category: '관리자',
      summary: '관리자가 회원 계정을 조회하고 관리하는 진입점입니다.',
      active: 'admin-users',
      activeGroup: 'admin',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-004', 'FR-005'],
    },
  },
  {
    path: '/admin/agents',
    name: 'AdminAgents',
    component: AdminAccountsPage,
    props: { mode: 'agents' },
    meta: {
      title: '중개사 관리',
      category: '관리자',
      summary: '관리자가 중개사 계정을 조회하고 관리하는 진입점입니다.',
      active: 'admin-agents',
      activeGroup: 'admin',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-005'],
    },
  },
  {
    path: '/admin/properties',
    name: 'AdminProperties',
    component: AdminPropertiesPage,
    meta: {
      title: '매물 상태 및 신고 처리',
      category: '관리자',
      summary: '관리자가 매물 게시 상태·비공개 처리·삭제와 접수된 신고를 관리하는 진입점입니다.',
      active: 'admin-properties',
      activeGroup: 'admin',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-013', 'FR-054'],
    },
  },
  {
    path: '/admin/reports',
    name: 'AdminReports',
    component: AdminReportsPage,
    meta: {
      title: '신고 처리',
      category: '관리자',
      summary: '관리자가 접수된 신고를 검토하고 처리하는 진입점입니다.',
      active: 'admin-reports',
      activeGroup: 'admin',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-054'],
    },
  },
  {
    path: '/admin/statistics',
    name: 'AdminStatistics',
    component: AdminStatisticsPage,
    meta: {
      title: '통계',
      category: '관리자',
      summary: '회원, 매물, 신고 관련 통계를 확인하는 진입점입니다.',
      active: 'admin-statistics',
      activeGroup: 'admin',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-055'],
    },
  },

  {
    path: '/notices',
    component: NoticeListPage,
    meta: {
      title: '공지사항',
      active: 'notice',
      activeGroup: 'legacy',
      requirementIds: ['FR-055'],
    },
  },
  {
    path: '/notices/new',
    component: NoticeFormPage,
    meta: {
      title: '공지사항 등록',
      active: 'notice',
      activeGroup: 'legacy',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-055'],
    },
  },
  {
    path: '/notices/:id',
    component: NoticeDetailPage,
    meta: {
      title: '공지사항 상세',
      active: 'notice',
      activeGroup: 'legacy',
      requirementIds: ['FR-055'],
    },
  },
  {
    path: '/notices/:id/edit',
    component: NoticeFormPage,
    meta: {
      title: '공지사항 수정',
      active: 'notice',
      activeGroup: 'legacy',
      requiresAuth: true,
      requiresAdmin: true,
      requirementIds: ['FR-055'],
    },
  },

  {
    path: '/error',
    name: 'Error',
    component: ErrorPage,
    meta: { title: '오류' },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: ErrorPage,
    meta: { title: '페이지를 찾을 수 없습니다' },
  },
];

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior() {
    return { top: 0 };
  },
});

// 이전 북마크는 새 반려생활 화면으로 안전하게 연결한다.
router.addRoute({ path: '/accessibility/scores', redirect: '/pet-fit/scores' });
router.addRoute({ path: '/accessibility/checklist', redirect: '/pet-fit/checklist' });
router.addRoute({ path: '/accessibility/reports', redirect: '/pet-fit/reports' });
router.addRoute({
  path: '/accessibility/image-analysis',
  redirect: '/properties/option-image-analysis',
});

router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} | 펫자리` : '펫자리';
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { path: '/login', query: { redirect: to.fullPath } };
  }
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return '/';
  }
  if (to.meta.requiresPropertyManager && !canManageProperties(auth.user)) {
    return '/';
  }
  if (to.meta.requiresAgent && !isAgentOrAdmin(auth.user)) {
    return '/';
  }
  if (to.meta.requiresAdmin && !isAdmin(auth.user)) {
    return '/';
  }
  return true;
});

export default router;
