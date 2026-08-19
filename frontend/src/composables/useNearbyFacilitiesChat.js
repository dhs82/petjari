import { computed, nextTick, ref } from 'vue';
import { apiFetch } from '../api';

const initialMessage =
  '지역과 반려동물 생활 조건을 알려주시면 동물병원, 산책 공간, 펫 서비스와 교통 데이터를 근거로 비교해드릴게요.';

const quickPrompts = [
  {
    message: '대형견과 살기 좋은 동네를 산책 공간과 동물병원 기준으로 알려줘',
    sido: '서울특별시',
    sigungu: '강남구',
    petType: 'DOG',
  },
  {
    message: '고양이와 살 때 동물병원이 가까운 동네를 비교해줘',
    sido: '부산광역시',
    sigungu: '해운대구',
    petType: 'CAT',
  },
  {
    message: '노령견과 살 집을 고를 때 확인할 주변 시설을 알려줘',
    sido: '대구광역시',
    sigungu: '수성구',
    petType: 'DOG',
  },
  {
    message: '반려동물 미용·돌봄 서비스를 이용하기 편한 동네를 알려줘',
    sido: '광주광역시',
    sigungu: '북구',
    petType: 'OTHER',
  },
];

export function useNearbyFacilitiesChat() {
  const messages = ref([{ role: 'assistant', content: initialMessage }]);
  const draft = ref('');
  const loading = ref(false);
  const errorMessage = ref('');
  const logRef = ref(null);
  const sido = ref('');
  const sigungu = ref('');
  const petType = ref('');
  const canSend = computed(() => draft.value.trim().length > 0 && !loading.value);

  function usePrompt(prompt) {
    draft.value = prompt.message;
    sido.value = prompt.sido;
    sigungu.value = prompt.sigungu;
    petType.value = prompt.petType;
  }

  function resetChat() {
    messages.value = [{ role: 'assistant', content: initialMessage }];
    draft.value = '';
    sido.value = '';
    sigungu.value = '';
    petType.value = '';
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
        body: JSON.stringify({
          message: content,
          history,
          sido: sido.value.trim() || undefined,
          sigungu: sigungu.value.trim() || undefined,
          petType: petType.value || undefined,
        }),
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
    petType,
    quickPrompts,
    resetChat,
    scrollToBottom,
    sendMessage,
    sido,
    sigungu,
    usePrompt,
  };
}
