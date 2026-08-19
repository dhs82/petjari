<template>
  <!-- ===== PETJARI HEADER ===== -->
  <header ref="headerEl" class="header" :class="{ 'menu-open': menuOpen, scrolled: scrolled }">
    <div class="header-inner">
      <!-- Logo -->
      <RouterLink to="/" class="logo" aria-label="펫자리 홈">
        <span class="logo-mark"><span aria-hidden="true">🐾</span> PETJARI</span>
        <span class="logo-sub">반려동물 동반 주거</span>
      </RouterLink>

      <!-- Main nav -->
      <nav
        class="gnb"
        aria-label="주요 메뉴"
        @mouseenter="menuOpen = true"
        @mouseleave="menuOpen = false"
        @focusin="menuOpen = true"
        @focusout="onMenuFocusOut"
        @keydown.esc="closeMenu"
      >
        <ul class="gnb-list">
          <li class="gnb-item">
            <button
              type="button"
              class="gnb-link"
              aria-controls="gnb-explore"
              :aria-expanded="String(menuOpen)"
              @click="menuOpen = true"
            >
              탐색
            </button>
            <div id="gnb-explore" class="sub">
              <ul>
                <li><RouterLink to="/map">매물 탐색</RouterLink></li>
                <li><RouterLink to="/recommendations">맞춤 매물</RouterLink></li>
              </ul>
            </div>
          </li>
          <li class="gnb-item">
            <button
              type="button"
              class="gnb-link"
              aria-controls="gnb-pet-life"
              :aria-expanded="String(menuOpen)"
              @click="menuOpen = true"
            >
              반려생활
            </button>
            <div id="gnb-pet-life" class="sub">
              <ul>
                <li><RouterLink to="/pet-fit/scores">펫자리 적합도</RouterLink></li>
                <li><RouterLink to="/nearby-facilities">반려생활 주변 시설</RouterLink></li>
                <li><RouterLink to="/my-analysis">우리 아이 맞춤 분석</RouterLink></li>
              </ul>
            </div>
          </li>
          <li class="gnb-item">
            <button
              type="button"
              class="gnb-link"
              aria-controls="gnb-community"
              :aria-expanded="String(menuOpen)"
              @click="menuOpen = true"
            >
              커뮤니티
            </button>
            <div id="gnb-community" class="sub">
              <ul>
                <li><RouterLink to="/notices">게시판</RouterLink></li>
                <li><RouterLink to="/reviews">반려생활 후기</RouterLink></li>
                <li><RouterLink to="/press">반려생활 주거 뉴스</RouterLink></li>
              </ul>
            </div>
          </li>
          <li class="gnb-item">
            <button
              type="button"
              class="gnb-link"
              aria-controls="gnb-transaction"
              :aria-expanded="String(menuOpen)"
              @click="menuOpen = true"
            >
              거래
            </button>
            <div id="gnb-transaction" class="sub">
              <ul>
                <li><RouterLink to="/properties/new">매물 등록</RouterLink></li>
                <li v-if="canViewPropertyManagement">
                  <RouterLink to="/properties/manage">내 매물 관리</RouterLink>
                </li>
                <li v-if="canCreateOffers"><RouterLink to="/offers">중개 제안하기</RouterLink></li>
                <li><RouterLink to="/offers/received">받은 제안</RouterLink></li>
              </ul>
            </div>
          </li>
          <li v-if="canViewAdminNavigation" class="gnb-item">
            <button
              type="button"
              class="gnb-link"
              aria-controls="gnb-admin"
              :aria-expanded="String(menuOpen)"
              @click="menuOpen = true"
            >
              관리자 페이지
            </button>
            <div id="gnb-admin" class="sub">
              <ul>
                <li><RouterLink to="/admin/users">회원 관리</RouterLink></li>
                <li><RouterLink to="/admin/properties">매물 상태 및 신고 처리</RouterLink></li>
                <li><RouterLink to="/admin/statistics">통계</RouterLink></li>
              </ul>
            </div>
          </li>
        </ul>
        <!-- background panel that expands on hover -->
        <div class="gnb-bg"></div>
      </nav>

      <!-- Utility icons -->
      <div class="util">
        <RouterLink to="/menu-search" class="util-btn" aria-label="메뉴 검색" title="메뉴 검색">
          <svg
            viewBox="0 0 24 24"
            width="20"
            height="20"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <circle cx="11" cy="11" r="7"></circle>
            <line x1="16.5" y1="16.5" x2="21" y2="21"></line>
          </svg>
        </RouterLink>

        <!-- 알림 종 — 로그인 시에만. 안읽음 수를 숫자 배지로 표시(색만으로 전달하지 않음). -->
        <RouterLink
          v-if="auth.isAuthenticated"
          to="/notifications"
          class="util-btn bell-btn"
          :aria-label="
            notifications.unreadCount > 0 ? `알림, 안읽음 ${notifications.unreadCount}건` : '알림'
          "
          title="알림"
        >
          <svg
            viewBox="0 0 24 24"
            width="20"
            height="20"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
            <path d="M13.7 21a2 2 0 0 1-3.4 0" />
          </svg>
          <span v-if="notifications.unreadCount > 0" class="bell-badge" aria-hidden="true">{{
            notifications.unreadCount > 99 ? '99+' : notifications.unreadCount
          }}</span>
        </RouterLink>

        <!-- 회원(사람) 아이콘 버튼 — 로그인 여부와 무관하게 항상 메뉴바에 있고,
             로그인/회원가입 또는 마이페이지 메뉴를 토글 드롭다운으로 연다 -->
        <div class="mypage" :class="{ 'is-open': mypageOpen }">
          <button
            class="util-btn mypage-btn"
            :aria-label="auth.isAuthenticated ? '마이페이지' : '로그인'"
            :aria-expanded="String(mypageOpen)"
            @click.stop="mypageOpen = !mypageOpen"
          >
            <svg
              viewBox="0 0 24 24"
              width="22"
              height="22"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
            >
              <circle cx="12" cy="8" r="4" />
              <path d="M4 21c0-4 4-7 8-7s8 3 8 7" />
            </svg>
          </button>

          <!-- 로그인 상태: 마이페이지 메뉴 -->
          <div v-if="auth.isAuthenticated" class="mypage-menu" @click.stop>
            <div class="mp-head">
              <p class="mp-name">{{ auth.user?.name || '회원' }} 님</p>
              <p class="mp-email">{{ auth.user?.email || auth.user?.id || '' }}</p>
            </div>
            <RouterLink to="/member" class="mp-item">회원정보 수정</RouterLink>
            <RouterLink to="/member/analysis" class="mp-item">우리 아이 맞춤 분석</RouterLink>
            <RouterLink to="/offers/received" class="mp-item">받은 제안</RouterLink>
            <RouterLink to="/favorites" class="mp-item">관심 매물</RouterLink>
            <div class="mp-divider"></div>
            <button
              type="button"
              class="mp-item mp-logout"
              :disabled="isLoggingOut"
              @click="logout"
            >
              {{ isLoggingOut ? '로그아웃 중' : '로그아웃' }}
            </button>
          </div>

          <!-- 로그아웃 상태: 로그인/회원가입 -->
          <div v-else class="mypage-menu" @click.stop>
            <div class="mp-head">
              <p class="mp-name">로그인이 필요합니다</p>
              <p class="mp-email">계정으로 반려동물 프로필·관심 매물·제안을 관리하세요</p>
            </div>
            <RouterLink to="/login" class="mp-item">로그인</RouterLink>
            <RouterLink to="/signup" class="mp-item">회원가입</RouterLink>
            <RouterLink to="/find-password" class="mp-item">계정 복구</RouterLink>
          </div>
        </div>
      </div>

      <!-- 새 알림을 스크린리더로 안내(OS 토스트 미허용 환경 대비). 시각적으로 숨김. -->
      <p class="sr-only" role="status" aria-live="polite">{{ notifications.announcement }}</p>
    </div>
  </header>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { auth } from '../stores/auth';
import { notifications } from '../stores/notifications';
import { canManageProperties, isAdmin, isAgentOrAdmin } from '../utils/auth-role';

const route = useRoute();
const router = useRouter();

const headerEl = ref(null);
const menuOpen = ref(false);
const scrolled = ref(false);
const mypageOpen = ref(false);
const isLoggingOut = ref(false);
const canViewAdminNavigation = computed(() => isAdmin(auth.user));
const canViewPropertyManagement = computed(() => canManageProperties(auth.user));
const canCreateOffers = computed(() => isAgentOrAdmin(auth.user));

// 스크롤 시 헤더 축소 (script.js: window scroll → header.scrolled)
function handleScroll() {
  scrolled.value = window.scrollY > 10;
}

// 마이페이지 메뉴 바깥 클릭 시 닫기 (script.js: document click → mypage.is-open 제거)
function handleDocumentClick() {
  mypageOpen.value = false;
}

function onMenuFocusOut(event) {
  if (!event.currentTarget.contains(event.relatedTarget)) {
    menuOpen.value = false;
  }
}

function closeMenu() {
  menuOpen.value = false;
  document.activeElement?.blur();
}

async function logout() {
  if (isLoggingOut.value) {
    return;
  }
  mypageOpen.value = false;
  isLoggingOut.value = true;
  try {
    await auth.logout();
  } catch {
    auth.setUser(null);
  } finally {
    isLoggingOut.value = false;
    router.push('/');
  }
}

// 라우트 이동 시 마이페이지 드롭다운만 닫는다.
// menuOpen(헤더 흰 배경)은 절대 여기서 끄지 않는다 — 서브메뉴 흰 패널은
// .gnb:hover(CSS)로 유지되므로, 여기서 끄면 헤더 배경만 먼저 돌아가 색이 어긋난다.
// 헤더 배경은 mouseleave(hover 해제) 시점에 패널과 함께 닫힌다.
watch(
  () => route.fullPath,
  () => {
    mypageOpen.value = false;
  }
);

onMounted(() => {
  window.addEventListener('scroll', handleScroll);
  document.addEventListener('click', handleDocumentClick);
  handleScroll();
});

onBeforeUnmount(() => {
  window.removeEventListener('scroll', handleScroll);
  document.removeEventListener('click', handleDocumentClick);
});
</script>

<style scoped>
.bell-btn {
  position: relative;
}
.bell-badge {
  position: absolute;
  top: 4px;
  right: 4px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 16px;
  text-align: center;
}
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: -1px;
  padding: 0;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  border: 0;
}
</style>
