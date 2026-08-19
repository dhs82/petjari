<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue';
import { Client } from '@stomp/stompjs';
import { apiFetch, getAuthToken } from '../api';
import { notifications } from '../stores/notifications';
import { buildStompConnectHeaders } from '../utils/stomp-auth';
import TemperatureBadge from './TemperatureBadge.vue';

const props = defineProps({
  roomId: { type: Number, required: true },
});
const emit = defineEmits(['back', 'activity']);

const header = ref(null);
const me = ref(null);
const messages = ref([]);
const draft = ref('');
const sending = ref(false);
const errorMessage = ref('');
const notice = ref('');
const connected = ref(false);
const scroller = ref(null);
const inputEl = ref(null);
const seen = new Set();
let stomp = null;

function timeLabel(value) {
  const d = new Date(typeof value === 'number' ? value : String(value));
  if (Number.isNaN(d.getTime())) return '';
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}

async function scrollToBottom() {
  await nextTick();
  if (scroller.value) {
    scroller.value.scrollTop = scroller.value.scrollHeight;
  }
}

// REST 응답과 STOMP 푸시가 같은 메시지를 중복 전달할 수 있어 id로 중복 제거.
function appendMessage(msg) {
  if (!msg || msg.id === null || msg.id === undefined || seen.has(msg.id)) {
    return;
  }
  seen.add(msg.id);
  messages.value.push(msg);
  scrollToBottom();
  if (msg.sender_user_id !== me.value) {
    emit('activity');
  }
}

async function loadHeader() {
  try {
    header.value = await apiFetch(`/chats/${props.roomId}`);
    me.value = header.value.me;
  } catch (error) {
    errorMessage.value = error.message || '채팅방을 열 수 없습니다.';
  }
}

async function loadHistory() {
  try {
    // sinceId=0 조회는 서버에서 상대 메시지를 읽음 처리한다.
    const res = await apiFetch(`/chats/${props.roomId}/messages?sinceId=0`);
    if (me.value === null) {
      me.value = res.me;
    }
    res.messages.forEach(appendMessage);
    await scrollToBottom();
  } catch (error) {
    errorMessage.value = error.message || '메시지를 불러오지 못했습니다.';
  }
}

function connect() {
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
  const connectHeaders = buildStompConnectHeaders(getAuthToken());
  if (!connectHeaders) {
    return;
  }
  stomp = new Client({
    brokerURL: `${scheme}://${window.location.host}/petjari/ws`,
    connectHeaders,
    reconnectDelay: 3000,
    onConnect: () => {
      connected.value = true;
      stomp.subscribe(`/topic/chat.${props.roomId}`, (frame) => {
        try {
          appendMessage(JSON.parse(frame.body));
        } catch {
          /* 무시 */
        }
      });
    },
    onWebSocketClose: () => {
      connected.value = false;
    },
  });
  stomp.activate();
}

async function send() {
  const text = draft.value.trim();
  if (!text || sending.value) {
    return;
  }
  sending.value = true;
  errorMessage.value = '';
  try {
    const msg = await apiFetch(`/chats/${props.roomId}/messages`, {
      method: 'POST',
      body: JSON.stringify({ content: text }),
    });
    draft.value = '';
    appendMessage(msg);
  } catch (error) {
    errorMessage.value = error.message || '메시지를 보내지 못했습니다.';
  } finally {
    sending.value = false;
  }
}

const reviewing = ref(false);

async function completeDeal() {
  try {
    const res = await apiFetch(`/chats/${props.roomId}/complete`, { method: 'POST' });
    notice.value = res.message || '거래 완료로 표시했어요.';
    if (header.value) {
      header.value.completed_at = new Date().toISOString();
    }
    setTimeout(() => (notice.value = ''), 2500);
  } catch (error) {
    errorMessage.value = error.message || '거래 완료 처리에 실패했습니다.';
  }
}

async function submitReview(rating) {
  if (reviewing.value) {
    return;
  }
  reviewing.value = true;
  errorMessage.value = '';
  try {
    const res = await apiFetch(`/chats/${props.roomId}/review`, {
      method: 'POST',
      body: JSON.stringify({ rating }),
    });
    notice.value = res.message || '거래 후기를 남겼어요.';
    if (header.value) {
      header.value.my_reviewed_at = new Date().toISOString();
      const delta = rating === 'GREAT' ? 0.5 : rating === 'GOOD' ? 0.2 : -0.5;
      header.value.other_temperature = Number(header.value.other_temperature) + delta;
    }
    setTimeout(() => (notice.value = ''), 2500);
  } catch (error) {
    errorMessage.value = error.message || '거래 후기 저장에 실패했습니다.';
  } finally {
    reviewing.value = false;
  }
}

onMounted(async () => {
  await loadHeader();
  await loadHistory();
  connect();
  // 이 방을 열었으니 관련 채팅 알림도 읽음 처리(배지 일관성).
  notifications.markByLink(`/chats/${props.roomId}`);
  emit('activity');
  inputEl.value?.focus();
});

onBeforeUnmount(() => {
  if (stomp) {
    stomp.deactivate();
  }
});
</script>

<template>
  <div class="sc">
    <header class="sc-head">
      <button type="button" class="sc-back" aria-label="대화 목록" @click="emit('back')">‹</button>
      <div class="sc-head-info">
        <strong class="sc-name">{{ header?.other_name || '채팅' }}</strong>
        <TemperatureBadge v-if="header" :temperature="header.other_temperature" size="sm" />
        <span v-if="connected" class="sc-live" aria-hidden="true" title="실시간 연결됨">●</span>
      </div>
      <button
        v-if="header && !header.completed_at"
        type="button"
        class="sc-complete"
        @click="completeDeal"
      >
        거래 완료
      </button>
    </header>
    <p v-if="header" class="sc-prop">매물: {{ header.property_title }}</p>

    <!-- 거래 완료 후 후기(아직 안 남겼을 때만) -->
    <div
      v-if="header && header.completed_at && !header.my_reviewed_at"
      class="sc-review"
      role="group"
      aria-label="거래 후기"
    >
      <span class="sc-review-q">거래는 어떠셨어요?</span>
      <div class="sc-review-btns">
        <button type="button" :disabled="reviewing" @click="submitReview('GREAT')">
          😍 최고예요
        </button>
        <button type="button" :disabled="reviewing" @click="submitReview('GOOD')">
          🙂 좋았어요
        </button>
        <button type="button" :disabled="reviewing" @click="submitReview('BAD')">
          😕 아쉬웠어요
        </button>
      </div>
    </div>
    <p v-else-if="header && header.my_reviewed_at" class="sc-reviewed" role="status">
      거래 후기를 남겼어요 ✓
    </p>

    <p v-if="notice" class="sc-notice" role="status">{{ notice }}</p>
    <p v-if="errorMessage" class="sc-error" role="alert">{{ errorMessage }}</p>

    <div ref="scroller" class="sc-messages">
      <p v-if="messages.length === 0" class="sc-empty">첫 메시지를 보내 대화를 시작하세요.</p>
      <div
        v-for="msg in messages"
        :key="msg.id"
        class="sc-msg"
        :class="msg.sender_user_id === me ? 'is-mine' : 'is-other'"
      >
        <span class="sc-bubble">{{ msg.content }}</span>
        <span class="sc-time">{{ timeLabel(msg.created_at) }}</span>
      </div>
    </div>

    <form class="sc-input" @submit.prevent="send">
      <label class="sr-only" :for="`sc-text-${roomId}`">메시지 입력</label>
      <input
        :id="`sc-text-${roomId}`"
        ref="inputEl"
        v-model="draft"
        type="text"
        placeholder="메시지를 입력하세요"
        autocomplete="off"
      />
      <button type="submit" class="sc-send" :disabled="sending || !draft.trim()">전송</button>
    </form>
  </div>
</template>

<style scoped>
.sc {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-width: 0;
  background: #fff;
}
.sc-head {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-bottom: 1px solid #eceef1;
}
.sc-back {
  border: none;
  background: none;
  font-size: 22px;
  line-height: 1;
  color: #344054;
  cursor: pointer;
  padding: 0 2px;
}
.sc-head-info {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}
.sc-name {
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.sc-live {
  color: #1f9254;
  font-size: 10px;
}
.sc-complete {
  margin-left: auto;
  border: 1px solid #b2f2bb;
  background: #ebfbee;
  color: #2b8a3e;
  border-radius: 999px;
  font-weight: 700;
  font-size: 12px;
  padding: 4px 10px;
  cursor: pointer;
  white-space: nowrap;
}
.sc-complete:hover {
  background: #d3f9d8;
}
.sc-review {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 8px 12px;
  background: #fff9db;
  border-bottom: 1px solid #ffec99;
}
.sc-review-q {
  font-size: 12px;
  font-weight: 700;
  color: #846100;
}
.sc-review-btns {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.sc-review-btns button {
  flex: 1;
  min-width: 0;
  border: 1px solid #ffe066;
  background: #fff;
  color: #5c4d00;
  border-radius: 8px;
  padding: 6px 4px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
}
.sc-review-btns button:hover:not(:disabled) {
  background: #fff3bf;
}
.sc-review-btns button:disabled {
  opacity: 0.5;
  cursor: default;
}
.sc-reviewed {
  margin: 0;
  padding: 6px 12px;
  background: #f1faf4;
  color: #1f7a48;
  font-size: 12px;
}
.sc-prop {
  margin: 0;
  padding: 6px 12px;
  background: #f7fbff;
  color: #5f718a;
  font-size: 11px;
  border-bottom: 1px solid #eef2f7;
}
.sc-notice {
  margin: 0;
  padding: 6px 12px;
  background: #f1faf4;
  color: #1f7a48;
  font-size: 12px;
}
.sc-error {
  margin: 0;
  padding: 6px 12px;
  background: #fff0f0;
  color: #c0392b;
  font-size: 12px;
}
.sc-messages {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  background: #f6f8fb;
}
.sc-empty {
  margin: auto;
  color: #98a2b3;
  font-size: 13px;
  text-align: center;
}
.sc-msg {
  display: flex;
  align-items: flex-end;
  gap: 5px;
  max-width: 82%;
}
.sc-msg.is-mine {
  align-self: flex-end;
  flex-direction: row-reverse;
}
.sc-msg.is-other {
  align-self: flex-start;
}
.sc-bubble {
  padding: 7px 11px;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.45;
  word-break: break-word;
  white-space: pre-wrap;
}
.is-mine .sc-bubble {
  background: #2f7d5c;
  color: #fff;
  border-bottom-right-radius: 3px;
}
.is-other .sc-bubble {
  background: #fff;
  color: #1a1a1a;
  border: 1px solid #e6e9ef;
  border-bottom-left-radius: 3px;
}
.sc-time {
  color: #98a2b3;
  font-size: 10px;
}
.sc-input {
  display: flex;
  gap: 6px;
  padding: 8px 10px;
  border-top: 1px solid #eceef1;
}
.sc-input input {
  flex: 1;
  min-width: 0;
  border: 1px solid #d7dde5;
  border-radius: 9px;
  padding: 9px 11px;
  font-size: 13px;
}
.sc-input input:focus {
  outline: 2px solid rgba(47, 125, 92, 0.3);
  border-color: #2f7d5c;
}
.sc-send {
  flex: 0 0 auto;
  border: none;
  background: #2f7d5c;
  color: #fff;
  border-radius: 9px;
  padding: 0 14px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.sc-send:disabled {
  opacity: 0.5;
  cursor: default;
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
/* 데스크톱(2-페인)에서는 목록이 항상 보이므로 뒤로가기 버튼 숨김. */
@media (min-width: 768px) {
  .sc-back {
    display: none;
  }
}
</style>
