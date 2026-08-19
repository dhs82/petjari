<script setup>
import { onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import { floatingChat } from '../stores/floatingChat';
import TemperatureBadge from '../components/TemperatureBadge.vue';

const rooms = ref([]);
const loading = ref(false);
const errorMessage = ref('');

function relTime(value) {
  if (!value) return '';
  const d = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(d.getTime())) return '';
  const min = Math.floor((Date.now() - d.getTime()) / 60000);
  if (min < 1) return '방금 전';
  if (min < 60) return `${min}분 전`;
  const hr = Math.floor(min / 60);
  if (hr < 24) return `${hr}시간 전`;
  const day = Math.floor(hr / 24);
  return day === 1 ? '어제' : `${day}일 전`;
}

async function load() {
  loading.value = true;
  errorMessage.value = '';
  try {
    rooms.value = await apiFetch('/chats');
  } catch (error) {
    errorMessage.value = error.message || '채팅 목록을 불러오지 못했습니다.';
  } finally {
    loading.value = false;
  }
}

function openRoom(room) {
  floatingChat.openSeller(room.id);
}

onMounted(load);
</script>

<template>
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">CHAT</p>
      <h1 class="page-hero-title">채팅</h1>
    </div>
  </section>

  <main class="board">
    <div class="chat-list-wrap">
      <p v-if="errorMessage" class="reg-access-note" role="alert">{{ errorMessage }}</p>
      <p v-if="loading" class="chat-empty" role="status">채팅을 불러오는 중…</p>
      <p v-else-if="rooms.length === 0" class="chat-empty">
        아직 채팅이 없습니다. 매물 상세에서 <strong>채팅하기</strong>로 등록자에게 문의해 보세요.
      </p>

      <ul v-else class="chat-list">
        <li v-for="room in rooms" :key="room.id">
          <button type="button" class="chat-row" @click="openRoom(room)">
            <span
              class="chat-thumb"
              :style="
                room.property_thumbnail
                  ? { backgroundImage: `url('${room.property_thumbnail}')` }
                  : {}
              "
              aria-hidden="true"
            ></span>
            <span class="chat-main">
              <span class="chat-top">
                <strong class="chat-name">{{ room.other_name }}</strong>
                <TemperatureBadge :temperature="room.other_temperature" size="sm" />
                <span class="chat-time">{{ relTime(room.last_message_at) }}</span>
              </span>
              <span class="chat-prop">{{ room.property_title }}</span>
              <span class="chat-last">{{ room.last_message || '대화를 시작해 보세요.' }}</span>
            </span>
            <span v-if="Number(room.unread_count) > 0" class="chat-unread">{{
              room.unread_count
            }}</span>
          </button>
        </li>
      </ul>
    </div>
  </main>
</template>

<style scoped>
.chat-list-wrap {
  max-width: 720px;
  margin: 0 auto;
  padding: 24px 20px;
}
.chat-empty {
  border: 1px solid #e4e9f1;
  border-radius: 12px;
  background: #f8fafc;
  color: #60708a;
  padding: 40px 24px;
  text-align: center;
}
.chat-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.chat-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  border: 1px solid #eceef1;
  border-radius: 12px;
  background: #fff;
  padding: 12px 14px;
  cursor: pointer;
  text-align: left;
}
.chat-row:hover,
.chat-row:focus-visible {
  border-color: #cfe0f6;
  background: #f8fbff;
}
.chat-thumb {
  flex: 0 0 auto;
  width: 52px;
  height: 52px;
  border-radius: 10px;
  background: #e9eef5 center/cover;
}
.chat-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.chat-top {
  display: flex;
  align-items: center;
  gap: 7px;
}
.chat-name {
  color: #1a1a1a;
  font-size: 15px;
}
.chat-time {
  margin-left: auto;
  color: #98a2b3;
  font-size: 12px;
}
.chat-prop {
  color: #5f718a;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.chat-last {
  color: #344054;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.chat-unread {
  flex: 0 0 auto;
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: 999px;
  background: #e8590c;
  color: #fff;
  font-size: 11px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
</style>
