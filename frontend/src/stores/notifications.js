import { reactive, readonly } from 'vue';
import { Client } from '@stomp/stompjs';
import { apiFetch, getAuthToken } from '../api';
import router from '../router';
import { buildStompConnectHeaders } from '../utils/stomp-auth';
import { floatingChat } from './floatingChat';

// 알림 링크를 연다. 채팅 링크(/chats/:id)는 페이지 이동 대신 통합 플로팅 위젯의 판매자 채팅으로 연다.
function openNotificationTarget(link) {
  const chatMatch = /^\/chats\/(\d+)$/.exec(link || '');
  if (chatMatch) {
    floatingChat.openSeller(Number(chatMatch[1]));
  } else if (link) {
    router.push(link);
  }
}

// 실시간 알림. 로그인 시 init(memberId)로 전역 STOMP를 열어 /topic/notify.{memberId}를 구독한다.
// 수신 시: 목록·안읽음수 갱신 + (권한 허용 시) 윈도우 OS 토스트.
// 웹소켓은 휘발성이라 (재)연결마다 load()로 놓친 알림을 동기화한다.

const state = reactive({
  items: [],
  unreadCount: 0,
  connected: false,
  ready: false,
  permission: typeof Notification === 'undefined' ? 'unsupported' : Notification.permission,
  // 스크린리더용 aria-live 안내(OS 토스트를 못 띄우는 환경에서도 새 알림을 음성으로 알림).
  announcement: '',
});

let stomp = null;
let currentMemberId = null;

function brokerUrl() {
  const scheme = window.location.protocol === 'https:' ? 'wss' : 'ws';
  return `${scheme}://${window.location.host}/petjari/ws`;
}

// 같은 알림이 push와 load로 중복 유입될 수 있어 id로 정리.
function upsert(item) {
  if (!item || item.id === null || item.id === undefined) {
    return false;
  }
  if (state.items.some((existing) => existing.id === item.id)) {
    return false;
  }
  state.items.unshift(item);
  return true;
}

function showOsToast(item) {
  // 캐시값이 아니라 실시간 권한을 본다(주소창에서 직접 허용한 경우까지 반영).
  // "보고 있는 방이면 생략"은 onPush에서 처리하므로 여기선 권한만 확인한다.
  if (typeof Notification === 'undefined' || Notification.permission !== 'granted') {
    return;
  }
  try {
    const toast = new Notification(item.title || '펫자리 알림', {
      body: item.body || '',
      tag: `petjari-noti-${item.id}`,
    });
    toast.onclick = () => {
      window.focus();
      openNotificationTarget(item.link);
      toast.close();
    };
  } catch (error) {
    // 데스크톱이면 new Notification이 동작하지만, 실패 시 원인을 콘솔로 남긴다.
    console.warn('OS 알림 표시 실패:', error);
  }
}

function onPush(frame) {
  let item;
  try {
    item = JSON.parse(frame.body);
  } catch {
    return;
  }
  const isNew = upsert(item);
  if (!isNew || item.read_at) {
    return;
  }

  // 지금 그 대화를 화면에서 보고 있으면 즉시 읽음 처리 — 배지도 안 올리고 토스트도 안 띄운다.
  const chatMatch = /^\/chats\/(\d+)$/.exec(item.link || '');
  if (
    document.visibilityState === 'visible' &&
    chatMatch &&
    floatingChat.isViewing(Number(chatMatch[1]))
  ) {
    item.read_at = new Date().toISOString();
    apiFetch(`/notifications/${item.id}/read`, { method: 'POST' }).catch(() => {});
    return;
  }

  state.unreadCount += 1;
  state.announcement = [item.title, item.body].filter(Boolean).join(' — ');
  showOsToast(item);
}

export const notifications = {
  get items() {
    return state.items;
  },
  get unreadCount() {
    return state.unreadCount;
  },
  get connected() {
    return state.connected;
  },
  get ready() {
    return state.ready;
  },
  get permission() {
    return state.permission;
  },
  get announcement() {
    return state.announcement;
  },

  /** 로그인 사용자 기준 실시간 구독 시작 + 초기 동기화. */
  init(memberId) {
    if (memberId === null || memberId === undefined) {
      return;
    }
    if (stomp && currentMemberId === memberId) {
      return;
    }
    this.disconnect();
    const connectHeaders = buildStompConnectHeaders(getAuthToken());
    if (!connectHeaders) {
      return;
    }
    currentMemberId = memberId;
    stomp = new Client({
      brokerURL: brokerUrl(),
      connectHeaders,
      reconnectDelay: 3000,
      onConnect: () => {
        state.connected = true;
        stomp.subscribe(`/topic/notify.${memberId}`, onPush);
        // (재)연결마다 놓친 알림 동기화.
        this.load();
      },
      onWebSocketClose: () => {
        state.connected = false;
      },
    });
    stomp.activate();
  },

  /** 서버에서 최근 알림 + 안읽음 수를 받아 채운다. */
  async load() {
    try {
      const res = await apiFetch('/notifications');
      state.items = res.notifications || [];
      state.unreadCount = res.unreadCount || 0;
    } catch {
      /* 비로그인·일시 오류 — 조용히 무시(배지는 0 유지) */
    } finally {
      state.ready = true;
    }
  },

  /** OS 알림 권한 요청. 사용자 제스처(버튼 클릭)에서 호출해야 한다. */
  async requestPermission() {
    if (typeof Notification === 'undefined') {
      state.permission = 'unsupported';
      return state.permission;
    }
    try {
      state.permission = await Notification.requestPermission();
    } catch {
      state.permission = Notification.permission;
    }
    return state.permission;
  },

  async markRead(id) {
    const target = state.items.find((item) => item.id === id);
    if (target && !target.read_at) {
      target.read_at = new Date().toISOString();
      state.unreadCount = Math.max(0, state.unreadCount - 1);
    }
    try {
      await apiFetch(`/notifications/${id}/read`, { method: 'POST' });
    } catch {
      /* 서버 실패 시 다음 load()에서 보정 */
    }
  },

  async markAllRead() {
    state.items.forEach((item) => {
      if (!item.read_at) {
        item.read_at = new Date().toISOString();
      }
    });
    state.unreadCount = 0;
    try {
      await apiFetch('/notifications/read-all', { method: 'POST' });
    } catch {
      /* 서버 실패 시 다음 load()에서 보정 */
    }
  },

  /** 특정 링크(예: /chats/12)의 안읽은 알림을 모두 읽음 처리 — 해당 대화를 열었을 때 배지 일관성 유지. */
  async markByLink(link) {
    const targets = state.items.filter((item) => item.link === link && !item.read_at);
    if (targets.length === 0) {
      return;
    }
    targets.forEach((item) => {
      item.read_at = new Date().toISOString();
    });
    state.unreadCount = Math.max(0, state.unreadCount - targets.length);
    await Promise.allSettled(
      targets.map((item) => apiFetch(`/notifications/${item.id}/read`, { method: 'POST' }))
    );
  },

  /** 로그아웃·전환 시 연결 종료 및 상태 초기화. */
  disconnect() {
    if (stomp) {
      stomp.deactivate();
      stomp = null;
    }
    currentMemberId = null;
    state.connected = false;
    state.items = [];
    state.unreadCount = 0;
    state.ready = false;
  },

  state: readonly(state),
};
