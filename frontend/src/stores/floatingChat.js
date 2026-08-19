import { reactive, readonly } from 'vue';

// 통합 플로팅 위젯 상태. 우하단 FAB 하나로 열고, 상단 탭으로 AI 챗 / 판매자 채팅을 전환한다.
// 판매자 채팅은 좌측 대화 목록 + 우측 대화(2-페인). sellerRoomId가 현재 보고 있는 대화.

const state = reactive({
  isOpen: false,
  tab: 'seller', // 'ai' | 'seller'
  sellerRoomId: null,
});

export const floatingChat = {
  get isOpen() {
    return state.isOpen;
  },
  get tab() {
    return state.tab;
  },
  get sellerRoomId() {
    return state.sellerRoomId;
  },

  open() {
    state.isOpen = true;
  },
  close() {
    state.isOpen = false;
  },
  toggle() {
    state.isOpen = !state.isOpen;
  },

  setTab(tab) {
    state.tab = tab === 'ai' ? 'ai' : 'seller';
  },

  /** AI 챗 탭으로 연다. */
  openAi() {
    state.tab = 'ai';
    state.isOpen = true;
  },

  /** 판매자 채팅 탭으로 연다. roomId를 주면 그 대화를 바로 표시. */
  openSeller(roomId) {
    state.tab = 'seller';
    state.isOpen = true;
    if (roomId !== undefined && roomId !== null) {
      const id = Number(roomId);
      state.sellerRoomId = Number.isFinite(id) ? id : null;
    }
  },

  selectRoom(roomId) {
    const id = Number(roomId);
    state.sellerRoomId = Number.isFinite(id) ? id : null;
  },

  /** 모바일 단일 페인에서 목록으로 돌아가기. */
  backToList() {
    state.sellerRoomId = null;
  },

  /** 그 방 대화를 지금 위젯에서 보고 있는가(중복 토스트 억제용). */
  isViewing(roomId) {
    return state.isOpen && state.tab === 'seller' && state.sellerRoomId === Number(roomId);
  },

  state: readonly(state),
};
