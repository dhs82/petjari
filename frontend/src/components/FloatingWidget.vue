<script setup>
import { computed, nextTick, ref, watch } from 'vue';
import { apiFetch } from '../api';
import { useFloatingAiChat } from '../composables/useFloatingAiChat';
import { auth } from '../stores/auth';
import { floatingChat } from '../stores/floatingChat';
import { notifications } from '../stores/notifications';
import SellerConversation from './SellerConversation.vue';

const aiInputRef = ref(null);
const {
  canSend,
  draft,
  errorMessage,
  loading,
  logRef,
  messages,
  quickPrompts,
  resetChat,
  scrollToBottom,
  sendMessage,
  usePrompt,
} = useFloatingAiChat();

// ----- 판매자 채팅 목록 -----
const rooms = ref([]);
const roomsLoading = ref(false);
const roomsError = ref('');
// 이 세션에서 연(읽은) 방 id — 목록을 다시 불러와도(서버 읽음 반영 지연) 배지가 되살아나지 않게.
// 그 방에 진짜 새 메시지가 오면 다시 제거되어 배지가 켜진다.
const readRooms = new Set();

const unreadBadge = computed(() => notifications.unreadCount);

function relTime(value) {
  if (!value) return '';
  const d = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(d.getTime())) return '';
  const min = Math.floor((Date.now() - d.getTime()) / 60000);
  if (min < 1) return '방금';
  if (min < 60) return `${min}분 전`;
  const hr = Math.floor(min / 60);
  if (hr < 24) return `${hr}시간 전`;
  const day = Math.floor(hr / 24);
  return day === 1 ? '어제' : `${day}일 전`;
}

async function loadRooms() {
  roomsLoading.value = true;
  roomsError.value = '';
  try {
    rooms.value = await apiFetch('/chats');
    // 이 세션에서 이미 읽은 방은 0으로(서버 읽음 반영 지연으로 배지가 되살아나는 것 방지).
    rooms.value.forEach((room) => {
      if (readRooms.has(room.id)) {
        room.unread_count = 0;
      }
    });
  } catch (error) {
    roomsError.value = error.message || '채팅 목록을 불러오지 못했습니다.';
  } finally {
    roomsLoading.value = false;
  }
}

function selectRoom(roomId) {
  // 읽음 처리는 sellerRoomId watcher에서 일괄(모든 진입 경로 커버).
  floatingChat.selectRoom(roomId);
}

// 어떤 경로로든(목록 클릭·알림·매물 채팅하기·딥링크) 보는 방이 바뀌면 그 방을 읽음 처리.
watch(
  () => floatingChat.sellerRoomId,
  (roomId) => {
    if (roomId === null || roomId === undefined) {
      return;
    }
    const id = Number(roomId);
    readRooms.add(id);
    const room = rooms.value.find((r) => r.id === id);
    if (room) {
      room.unread_count = 0;
    }
    notifications.markByLink(`/chats/${roomId}`);
  },
  { immediate: true }
);

// 게스트는 판매자 채팅을 쓸 수 없으므로 AI 탭으로 연다.
function openWidget() {
  if (auth.isAuthenticated) {
    floatingChat.open();
  } else {
    floatingChat.openAi();
  }
}

async function openAiTab() {
  floatingChat.setTab('ai');
  await nextTick();
  aiInputRef.value?.focus();
  scrollToBottom();
}

function selectPrompt(prompt) {
  usePrompt(prompt);
  aiInputRef.value?.focus();
}

// 위젯이 판매자 탭으로 열릴 때 목록 로드.
watch(
  () => floatingChat.isOpen && floatingChat.tab === 'seller',
  (active) => {
    if (active) {
      loadRooms();
    }
  },
  { immediate: true }
);

// 새 채팅 알림이 오면(판매자 탭 열려 있을 때) 목록 갱신 — 최근 메시지·안읽음 반영.
watch(
  () => notifications.items.length,
  () => {
    // 지금 안 보고 있는 방에 새 메시지가 오면 '읽음' 표시를 해제(배지가 다시 켜지도록).
    const latest = notifications.items[0];
    const match = latest && /^\/chats\/(\d+)$/.exec(latest.link || '');
    if (match) {
      const id = Number(match[1]);
      if (id !== floatingChat.sellerRoomId) {
        readRooms.delete(id);
      }
    }
    if (floatingChat.isOpen && floatingChat.tab === 'seller') {
      loadRooms();
    }
  }
);
</script>

<template>
  <!-- 닫힘: FAB -->
  <button
    v-if="!floatingChat.isOpen"
    type="button"
    class="ai-chat-fab fw-fab"
    aria-label="채팅 열기 (AI 상담 · 판매자 채팅)"
    @click="openWidget"
  >
    <svg viewBox="0 0 24 24" width="28" height="28" fill="none" aria-hidden="true">
      <path
        d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5Z"
        stroke="currentColor"
        stroke-width="1.8"
        stroke-linejoin="round"
      />
      <path
        d="M8.5 12h.01M12 12h.01M15.5 12h.01"
        stroke="currentColor"
        stroke-width="2.4"
        stroke-linecap="round"
      />
    </svg>
    <span v-if="unreadBadge > 0" class="fw-fab-badge" aria-hidden="true">
      {{ unreadBadge > 99 ? '99+' : unreadBadge }}
    </span>
  </button>

  <!-- 열림: 위젯 -->
  <section
    v-else
    class="fw-panel"
    :class="floatingChat.tab === 'seller' ? 'is-seller' : 'is-ai'"
    role="dialog"
    aria-label="채팅"
    @keydown.esc="floatingChat.close()"
  >
    <!-- 탭 + 닫기 -->
    <header class="fw-tabs">
      <div class="fw-tablist" role="tablist">
        <button
          v-if="auth.isAuthenticated"
          type="button"
          class="fw-tab"
          role="tab"
          :aria-selected="String(floatingChat.tab === 'seller')"
          :class="{ 'is-active': floatingChat.tab === 'seller' }"
          @click="floatingChat.setTab('seller')"
        >
          판매자 채팅
          <span v-if="unreadBadge > 0" class="fw-tab-badge" aria-hidden="true">{{
            unreadBadge > 99 ? '99+' : unreadBadge
          }}</span>
        </button>
        <button
          type="button"
          class="fw-tab"
          role="tab"
          :aria-selected="String(floatingChat.tab === 'ai')"
          :class="{ 'is-active': floatingChat.tab === 'ai' }"
          @click="openAiTab"
        >
          AI 챗
        </button>
      </div>
      <button type="button" class="fw-close" aria-label="채팅 닫기" @click="floatingChat.close()">
        ✕
      </button>
    </header>

    <!-- ===== 판매자 채팅 탭 ===== -->
    <div v-show="floatingChat.tab === 'seller'" class="fw-seller">
      <!-- 좌측: 대화 목록 -->
      <aside class="fw-list" :class="{ 'is-hidden-mobile': floatingChat.sellerRoomId !== null }">
        <p v-if="roomsError" class="fw-list-msg" role="alert">{{ roomsError }}</p>
        <p v-else-if="roomsLoading && rooms.length === 0" class="fw-list-msg" role="status">
          불러오는 중…
        </p>
        <p v-else-if="rooms.length === 0" class="fw-list-msg">
          아직 채팅이 없어요. 매물 상세에서 <strong>채팅하기</strong>로 시작해 보세요.
        </p>
        <ul v-else class="fw-rooms">
          <li v-for="room in rooms" :key="room.id">
            <button
              type="button"
              class="fw-room"
              :class="{ 'is-active': room.id === floatingChat.sellerRoomId }"
              @click="selectRoom(room.id)"
            >
              <span
                class="fw-room-thumb"
                :style="
                  room.property_thumbnail
                    ? { backgroundImage: `url('${room.property_thumbnail}')` }
                    : {}
                "
                aria-hidden="true"
              ></span>
              <span class="fw-room-main">
                <span class="fw-room-top">
                  <strong class="fw-room-name">{{ room.other_name }}</strong>
                  <span class="fw-room-time">{{ relTime(room.last_message_at) }}</span>
                </span>
                <span class="fw-room-last">{{ room.last_message || '대화를 시작해 보세요.' }}</span>
              </span>
              <span
                v-if="Number(room.unread_count) > 0 && room.id !== floatingChat.sellerRoomId"
                class="fw-room-unread"
                aria-hidden="true"
                >{{ room.unread_count }}</span
              >
            </button>
          </li>
        </ul>
      </aside>

      <!-- 우측: 선택한 대화 -->
      <div class="fw-room-view" :class="{ 'is-hidden-mobile': floatingChat.sellerRoomId === null }">
        <SellerConversation
          v-if="floatingChat.sellerRoomId !== null"
          :key="floatingChat.sellerRoomId"
          :room-id="floatingChat.sellerRoomId"
          @back="floatingChat.backToList()"
          @activity="loadRooms"
        />
        <div v-else class="fw-room-empty">
          <p>왼쪽 목록에서 대화를 선택하세요.</p>
        </div>
      </div>
    </div>

    <!-- ===== AI 챗 탭 ===== -->
    <div v-show="floatingChat.tab === 'ai'" class="fw-ai">
      <div ref="logRef" class="ai-chat-widget__log" role="log" aria-live="polite">
        <article
          v-for="(message, index) in messages"
          :key="index"
          class="ai-chat-widget__message"
          :class="`is-${message.role}`"
        >
          <span class="ai-chat-widget__avatar" aria-hidden="true">
            {{ message.role === 'assistant' ? 'AI' : '나' }}
          </span>
          <p>{{ message.content }}</p>
        </article>

        <div v-if="messages.length === 1" class="ai-chat-widget__prompts">
          <button
            v-for="prompt in quickPrompts.slice(0, 3)"
            :key="prompt"
            type="button"
            class="ai-chat-widget__prompt"
            @click="selectPrompt(prompt)"
          >
            {{ prompt }}
          </button>
        </div>

        <article v-if="loading" class="ai-chat-widget__message is-assistant" role="status">
          <span class="ai-chat-widget__avatar" aria-hidden="true">AI</span>
          <p class="ai-chat-widget__typing-line">
            <span>답변을 작성하고 있습니다</span>
            <span class="ai-chat-widget__typing" aria-hidden="true">
              <span></span>
              <span></span>
              <span></span>
            </span>
          </p>
        </article>
      </div>

      <p v-if="errorMessage" class="ai-chat-widget__error" role="alert">{{ errorMessage }}</p>

      <form class="ai-chat-widget__form" @submit.prevent="sendMessage">
        <label for="fw-ai-input" class="sr-only">AI 챗봇 질문</label>
        <textarea
          id="fw-ai-input"
          ref="aiInputRef"
          v-model="draft"
          class="ai-chat-widget__input"
          rows="3"
          maxlength="1200"
          placeholder="AI로 무엇이든 물어보세요..."
          @keydown.enter.exact.prevent="sendMessage"
        ></textarea>
        <div class="ai-chat-widget__actions">
          <button
            type="button"
            class="ai-chat-widget__tool"
            aria-label="대화 초기화"
            @click="resetChat"
          >
            <svg viewBox="0 0 24 24" width="17" height="17" fill="none" aria-hidden="true">
              <path
                d="M21 12a9 9 0 0 1-15.3 6.4M3 12A9 9 0 0 1 18.3 5.6M18 3v5h-5M6 21v-5h5"
                stroke="currentColor"
                stroke-width="1.8"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            </svg>
          </button>
          <span>{{ draft.length }}/1200</span>
          <button
            type="submit"
            class="ai-chat-widget__send"
            :disabled="!canSend"
            aria-label="메시지 보내기"
          >
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" aria-hidden="true">
              <path d="M22 2 11 13" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
              <path
                d="m22 2-7 20-4-9-9-4Z"
                stroke="currentColor"
                stroke-width="2"
                stroke-linejoin="round"
              />
            </svg>
          </button>
        </div>
      </form>
    </div>
  </section>
</template>

<style scoped src="./FloatingAiChat.css"></style>

<style scoped>
.fw-fab {
  position: fixed;
  right: 30px;
  bottom: 28px;
  transform-origin: center;
}
.fw-fab-badge {
  position: absolute;
  top: -2px;
  right: -2px;
  min-width: 20px;
  height: 20px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 11px;
  font-weight: 800;
  line-height: 20px;
  text-align: center;
  animation: fw-badge-pop 0.22s ease-out both;
}
.fw-panel {
  position: fixed;
  right: 28px;
  bottom: 28px;
  z-index: 90;
  display: flex;
  flex-direction: column;
  height: min(560px, calc(100vh - 64px));
  overflow: hidden;
  border: 1px solid #e1e5ec;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(20, 35, 60, 0.24);
  transform-origin: calc(100% - 42px) calc(100% - 42px);
  animation: fw-panel-enter 0.24s cubic-bezier(0.2, 0.9, 0.2, 1) both;
}
.fw-panel.is-ai {
  width: min(430px, calc(100vw - 32px));
}
.fw-panel.is-seller {
  width: min(660px, calc(100vw - 32px));
}
.fw-tabs {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px solid #edf0f5;
  animation: fw-panel-child-enter 0.2s ease-out 0.05s both;
}
.fw-tablist {
  display: flex;
  gap: 4px;
  flex: 1;
}
.fw-tab {
  position: relative;
  border: none;
  background: #f3f5f8;
  color: #667386;
  border-radius: 999px;
  padding: 7px 14px;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition:
    background 0.18s ease,
    box-shadow 0.18s ease,
    color 0.18s ease,
    transform 0.18s ease;
}
.fw-tab.is-active {
  background: #2f7d5c;
  color: #fff;
  box-shadow:
    inset 0 0 0 1px rgba(255, 255, 255, 0.18),
    0 8px 18px rgba(47, 125, 92, 0.18);
}
.fw-tab:hover,
.fw-tab:focus-visible {
  transform: translateY(-1px);
}
.fw-tab-badge {
  display: inline-block;
  min-width: 16px;
  margin-left: 5px;
  padding: 0 4px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
  animation: fw-badge-pop 0.22s ease-out both;
}
.fw-close {
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border: none;
  background: #f3f5f8;
  color: #667386;
  border-radius: 50%;
  font-size: 14px;
  cursor: pointer;
  transition:
    background 0.18s ease,
    color 0.18s ease,
    transform 0.18s ease;
}
.fw-close:hover,
.fw-close:focus-visible {
  background: #e9edf3;
  color: #1d2d44;
  transform: rotate(6deg) scale(1.04);
}

/* ----- 판매자 채팅 2-페인 ----- */
.fw-seller {
  flex: 1;
  display: flex;
  min-height: 0;
  animation: fw-content-enter 0.2s ease-out both;
}
.fw-list {
  flex: 0 0 220px;
  border-right: 1px solid #eceef1;
  overflow-y: auto;
  background: #fafbfc;
}
.fw-list-msg {
  padding: 20px 16px;
  color: #60708a;
  font-size: 13px;
  text-align: center;
  line-height: 1.5;
}
.fw-rooms {
  list-style: none;
  margin: 0;
  padding: 6px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.fw-room {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  border: none;
  background: none;
  border-radius: 10px;
  padding: 8px 9px;
  cursor: pointer;
  text-align: left;
  transition:
    background 0.18s ease,
    box-shadow 0.18s ease,
    transform 0.18s ease;
}
.fw-room:hover,
.fw-room:focus-visible {
  background: #eef7f1;
  box-shadow: 0 8px 18px rgba(26, 45, 70, 0.08);
  transform: translateX(2px);
}
.fw-room.is-active {
  background: #e4eefb;
}
.fw-room-thumb {
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  border-radius: 9px;
  background: #e9eef5 center/cover;
  transition:
    box-shadow 0.18s ease,
    transform 0.18s ease;
}
.fw-room.is-active .fw-room-thumb {
  box-shadow: 0 0 0 2px rgba(47, 125, 92, 0.18);
  transform: scale(1.04);
}
.fw-room-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.fw-room-top {
  display: flex;
  align-items: center;
  gap: 6px;
}
.fw-room-name {
  font-size: 13px;
  color: #1a1a1a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fw-room-time {
  margin-left: auto;
  flex: 0 0 auto;
  color: #98a2b3;
  font-size: 11px;
}
.fw-room-last {
  font-size: 12px;
  color: #5f718a;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fw-room-unread {
  flex: 0 0 auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 10px;
  font-weight: 800;
  line-height: 18px;
  text-align: center;
  animation: fw-badge-pop 0.22s ease-out both;
}
.fw-room-view {
  flex: 1;
  min-width: 0;
  display: flex;
}
.fw-room-view > * {
  flex: 1;
  min-width: 0;
}
.fw-room-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #98a2b3;
  font-size: 13px;
  background: #f6f8fb;
}

/* ----- AI 탭 컨테이너 ----- */
.fw-ai {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  animation: fw-content-enter 0.2s ease-out both;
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

@media (max-width: 767px) {
  .fw-fab {
    right: 18px;
    bottom: 18px;
  }
  .fw-panel {
    right: 12px;
    bottom: 12px;
    width: calc(100vw - 24px);
    height: min(620px, calc(100vh - 24px));
    border-radius: 16px;
  }
  .fw-panel.is-ai,
  .fw-panel.is-seller {
    width: calc(100vw - 24px);
  }
  /* 모바일: 목록/대화 중 하나만 표시(단일 페인). */
  .fw-list {
    flex: 1;
  }
  .fw-list.is-hidden-mobile,
  .fw-room-view.is-hidden-mobile {
    display: none;
  }
}

@keyframes fw-panel-enter {
  from {
    opacity: 0;
    transform: translate3d(12px, 16px, 0) scale(0.96);
  }

  to {
    opacity: 1;
    transform: translate3d(0, 0, 0) scale(1);
  }
}

@keyframes fw-panel-child-enter {
  from {
    opacity: 0;
    transform: translateY(-4px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes fw-content-enter {
  from {
    opacity: 0;
    transform: translateY(6px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@keyframes fw-badge-pop {
  0% {
    transform: scale(0.72);
  }

  70% {
    transform: scale(1.08);
  }

  100% {
    transform: scale(1);
  }
}

@media (prefers-reduced-motion: reduce) {
  .fw-panel,
  .fw-tabs,
  .fw-seller,
  .fw-ai,
  .fw-fab-badge,
  .fw-tab-badge,
  .fw-room-unread {
    animation: none;
  }

  .fw-tab,
  .fw-close,
  .fw-room,
  .fw-room-thumb {
    transition: none;
  }

  .fw-tab:hover,
  .fw-tab:focus-visible,
  .fw-close:hover,
  .fw-close:focus-visible,
  .fw-room:hover,
  .fw-room:focus-visible,
  .fw-room.is-active .fw-room-thumb {
    transform: none;
  }
}
</style>
