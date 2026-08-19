import { computed, nextTick, ref } from 'vue';
import { apiFetch } from '../api';

const initialMessage =
  '지역과 반려동물 생활 조건을 알려주시면 동물병원·산책 공간·펫 서비스 관점으로 살펴볼게요.';

const quickPrompts = [
  '서울 강남구에서 대형견과 살기 좋은 동네를 산책 공간 기준으로 알려줘',
  '부산 해운대구에서 고양이와 살 때 동물병원이 가까운 곳을 알려줘',
  '대구 수성구에서 노령견과 살 집을 고를 때 확인할 점을 알려줘',
  '광주 북구에서 펫 서비스를 이용하기 편한 동네를 알려줘',
];

export function useFloatingAiChat() {
  const messages = ref([{ role: 'assistant', content: initialMessage }]);
  const draft = ref('');
  const loading = ref(false);
  const errorMessage = ref('');
  const logRef = ref(null);
  const canSend = computed(() => draft.value.trim().length > 0 && !loading.value);

  function usePrompt(prompt) {
    draft.value = prompt;
  }

  function resetChat() {
    messages.value = [{ role: 'assistant', content: initialMessage }];
    draft.value = '';
    errorMessage.value = '';
    scrollToBottom();
  }

  async function sendMessage() {
    const content = draft.value.trim();
    if (!content || loading.value) {
      return;
    }

    const history = messages.value.slice(-8).map(({ role, content: messageContent }) => ({
      role,
      content: messageContent,
    }));
    messages.value.push({ role: 'user', content });
    draft.value = '';
    loading.value = true;
    errorMessage.value = '';
    await scrollToBottom();

    try {
      const response = await apiFetch('/nearby-facilities/chat', {
        method: 'POST',
        body: JSON.stringify({ message: content, history }),
      });
      messages.value.push({
        role: 'assistant',
        content: response.answer,
        analysis: response.analysis || null,
      });
    } catch (error) {
      errorMessage.value = error.message || 'AI 응답을 불러오지 못했습니다.';
    } finally {
      loading.value = false;
      await scrollToBottom();
    }
  }

  async function scrollToBottom() {
    await nextTick();
    if (logRef.value) {
      logRef.value.scrollTop = logRef.value.scrollHeight;
    }
  }

  return {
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
  };
}
