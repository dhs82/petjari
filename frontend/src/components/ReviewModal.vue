<script setup>
import { onMounted, onUnmounted, ref } from 'vue';
import { apiFetch } from '../api';

const props = defineProps({
  propertyId: { type: Number, required: true },
  propertyTitle: { type: String, default: '' },
});
const emit = defineEmits(['auth-required', 'created', 'close']);

const rating = ref(5);
const petLivingRating = ref('');
const content = ref('');
const submitting = ref(false);
const errorMessage = ref('');
const dialogRef = ref(null);
const contentRef = ref(null);

function close() {
  if (submitting.value) {
    return;
  }
  emit('close');
}

function onKeydown(event) {
  if (event.key === 'Escape') {
    close();
    return;
  }
  if (event.key !== 'Tab') {
    return;
  }
  const focusables = dialogRef.value?.querySelectorAll(
    'button, input, select, textarea, [href], [tabindex]:not([tabindex="-1"])'
  );
  if (!focusables || !focusables.length) {
    return;
  }
  const enabled = Array.from(focusables).filter((el) => !el.disabled);
  const first = enabled[0];
  const last = enabled[enabled.length - 1];
  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault();
    last.focus();
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault();
    first.focus();
  }
}

async function submit() {
  errorMessage.value = '';
  const text = content.value.trim();
  if (!text) {
    errorMessage.value = '후기 내용을 입력해주세요.';
    return;
  }

  submitting.value = true;
  try {
    const payload = await apiFetch(`/properties/${props.propertyId}/reviews`, {
      method: 'POST',
      body: JSON.stringify({
        rating: rating.value,
        petLivingRating: petLivingRating.value === '' ? null : Number(petLivingRating.value),
        content: text,
      }),
    });
    emit('created', payload.review);
  } catch (error) {
    if (error.status === 401) {
      emit('auth-required');
      return;
    }
    errorMessage.value = error.message || '후기 등록에 실패했습니다.';
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  document.addEventListener('keydown', onKeydown);
  contentRef.value?.focus();
});

onUnmounted(() => {
  document.removeEventListener('keydown', onKeydown);
});
</script>

<template>
  <!-- 반려생활 후기 모달 -->
  <div class="modal-overlay" @click.self="close">
    <div
      ref="dialogRef"
      class="modal"
      role="dialog"
      aria-modal="true"
      aria-labelledby="reviewModalTitle"
    >
      <div class="modal-head">
        <h3 id="reviewModalTitle">
          후기 작성<template v-if="propertyTitle"> — {{ propertyTitle }}</template>
        </h3>
        <button type="button" class="modal-close" aria-label="후기 작성 닫기" @click="close">
          <svg
            viewBox="0 0 24 24"
            width="20"
            height="20"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
          >
            <line x1="6" y1="6" x2="18" y2="18" />
            <line x1="18" y1="6" x2="6" y2="18" />
          </svg>
        </button>
      </div>

      <form novalidate @submit.prevent="submit">
        <div class="modal-body">
          <div class="reg-field">
            <label class="pp-label">전체 별점</label>
            <div class="pp-seg" role="group" aria-label="전체 별점">
              <button
                v-for="n in 5"
                :key="`rating-${n}`"
                type="button"
                class="seg"
                :class="{ 'is-on': rating === n }"
                :aria-pressed="rating === n"
                @click="rating = n"
              >
                {{ n }}점
              </button>
            </div>
          </div>

          <div class="reg-field">
            <label class="pp-label" for="reviewPetLiving">반려생활 만족도 (선택)</label>
            <select id="reviewPetLiving" v-model="petLivingRating" class="form-select pp-full">
              <option value="">선택 안 함</option>
              <option v-for="n in 5" :key="`acc-${n}`" :value="n">{{ n }}점</option>
            </select>
          </div>

          <div class="reg-field">
            <label class="pp-label" for="reviewContent">후기 내용</label>
            <textarea
              id="reviewContent"
              ref="contentRef"
              v-model="content"
              class="reg-textarea"
              style="min-height: 120px"
              placeholder="반려동물 허용 정책, 소음, 산책 동선과 주변 시설 경험을 적어주세요."
              required
            ></textarea>
          </div>

          <p v-if="errorMessage" class="reg-access-note" style="color: #c0392b" role="alert">
            {{ errorMessage }}
          </p>
        </div>

        <div class="modal-foot">
          <button type="button" class="btn-cancel" :disabled="submitting" @click="close">
            취소
          </button>
          <button type="submit" class="btn-submit" :disabled="submitting">
            {{ submitting ? '등록 중…' : '후기 등록' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
