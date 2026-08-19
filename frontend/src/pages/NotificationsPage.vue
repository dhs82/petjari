<script setup>
import { computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { notifications } from '../stores/notifications';
import { floatingChat } from '../stores/floatingChat';

const router = useRouter();

// 같은 채팅방(link)에서 온 알림은 하나로 묶는다(최신 1건 + 누적 건수). 채팅이 아닌 알림은 개별 유지.
const groupedItems = computed(() => {
  const result = [];
  const indexByLink = new Map();
  for (const item of notifications.items) {
    const isChat = /^\/chats\/\d+$/.test(item.link || '');
    const unread = item.read_at ? 0 : 1;
    if (isChat && indexByLink.has(item.link)) {
      const group = result[indexByLink.get(item.link)];
      group.count += 1;
      group.unreadCount += unread;
    } else {
      const group = { ...item, count: 1, unreadCount: unread };
      if (isChat) {
        indexByLink.set(item.link, result.length);
      }
      result.push(group);
    }
  }
  return result;
});
const hasUnread = computed(() => notifications.unreadCount > 0);
const canAskPermission = computed(
  () => notifications.permission !== 'granted' && notifications.permission !== 'unsupported'
);

function formatTime(value) {
  if (!value) return '';
  const date = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(date.getTime())) return '';
  const now = new Date();
  const sameDay = date.toDateString() === now.toDateString();
  const hh = String(date.getHours()).padStart(2, '0');
  const mm = String(date.getMinutes()).padStart(2, '0');
  if (sameDay) return `${hh}:${mm}`;
  return `${date.getMonth() + 1}.${date.getDate()} ${hh}:${mm}`;
}

async function openItem(group) {
  const chatMatch = /^\/chats\/(\d+)$/.exec(group.link || '');
  if (chatMatch) {
    // 그 방의 묶인 알림을 모두 읽음 처리 후 채팅창 열기.
    await notifications.markByLink(group.link);
    floatingChat.openSeller(Number(chatMatch[1]));
  } else {
    await notifications.markRead(group.id);
    if (group.link) {
      router.push(group.link);
    }
  }
}

async function enableOsAlerts() {
  await notifications.requestPermission();
}

onMounted(() => {
  notifications.load();
});
</script>

<template>
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">NOTIFICATION</p>
      <h1 id="noti-heading" class="page-hero-title">알림</h1>
    </div>
  </section>

  <main class="noti-page" aria-labelledby="noti-heading">
    <div class="noti-shell">
      <div class="noti-actions">
        <button v-if="canAskPermission" type="button" class="noti-btn" @click="enableOsAlerts">
          데스크톱 알림 켜기
        </button>
        <button
          type="button"
          class="noti-btn"
          :disabled="!hasUnread"
          @click="notifications.markAllRead()"
        >
          모두 읽음
        </button>
      </div>

      <p v-if="notifications.permission === 'denied'" class="noti-hint" role="status">
        브라우저에서 알림이 차단되어 있어 창을 접어둔 동안 데스크톱 토스트가 뜨지 않습니다. 주소창
        자물쇠 아이콘에서 알림을 허용하면 백그라운드에서도 받을 수 있어요.
      </p>

      <ul v-if="groupedItems.length > 0" class="noti-list">
        <li v-for="group in groupedItems" :key="group.id">
          <button
            type="button"
            class="noti-item"
            :class="{ 'is-unread': group.unreadCount > 0 }"
            @click="openItem(group)"
          >
            <span
              class="noti-dot"
              :class="{ 'is-on': group.unreadCount > 0 }"
              aria-hidden="true"
            ></span>
            <span class="noti-body">
              <span class="noti-title">
                {{ group.title }}
                <span v-if="group.unreadCount > 1" class="noti-count">{{ group.unreadCount }}</span>
                <span v-if="group.unreadCount > 0" class="sr-only">(안읽음)</span>
              </span>
              <span v-if="group.body" class="noti-text">{{ group.body }}</span>
            </span>
            <span class="noti-time">{{ formatTime(group.created_at) }}</span>
          </button>
        </li>
      </ul>

      <p v-else class="noti-empty">받은 알림이 없습니다.</p>
    </div>
  </main>
</template>

<style scoped>
.noti-shell {
  max-width: 720px;
  margin: 0 auto;
  padding: 24px 20px 48px;
}
.noti-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-bottom: 16px;
}
.noti-btn {
  border: 1px solid #d7dde5;
  background: #fff;
  color: #344054;
  border-radius: 8px;
  padding: 8px 12px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.noti-btn:hover:not(:disabled) {
  background: #f2f5f9;
}
.noti-btn:disabled {
  opacity: 0.5;
  cursor: default;
}
.noti-hint {
  background: #fff7ed;
  border: 1px solid #ffe0b2;
  color: #9a3412;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.5;
  margin-bottom: 16px;
}
.noti-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.noti-item {
  width: 100%;
  display: flex;
  align-items: flex-start;
  gap: 10px;
  text-align: left;
  border: 1px solid #eceef1;
  background: #fff;
  border-radius: 10px;
  padding: 12px 14px;
  cursor: pointer;
}
.noti-item:hover {
  background: #f7fafe;
}
.noti-item:focus-visible {
  outline: 2px solid #2f7d5c;
  outline-offset: 2px;
}
.noti-item.is-unread {
  background: #f1f7ff;
  border-color: #cfe0f7;
}
.noti-dot {
  flex: 0 0 auto;
  width: 8px;
  height: 8px;
  margin-top: 6px;
  border-radius: 50%;
  background: transparent;
}
.noti-dot.is-on {
  background: #2f7d5c;
}
.noti-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.noti-title {
  font-size: 14px;
  font-weight: 700;
  color: #1a1a1a;
}
.noti-count {
  display: inline-block;
  min-width: 18px;
  margin-left: 4px;
  padding: 0 5px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  vertical-align: middle;
}
.noti-text {
  font-size: 13px;
  color: #5f718a;
  word-break: break-word;
}
.noti-time {
  flex: 0 0 auto;
  font-size: 11px;
  color: #98a2b3;
}
.noti-empty {
  color: #98a2b3;
  text-align: center;
  padding: 48px 0;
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
