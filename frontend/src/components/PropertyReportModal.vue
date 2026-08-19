<script setup>
import { onMounted, onUnmounted, ref } from 'vue';
import { apiFetch } from '../api';

const props = defineProps({
  propertyId: { type: Number, required: true },
  propertyTitle: { type: String, default: '' },
});
const emit = defineEmits(['created', 'close']);

const reportTypes = [
  { value: 'FALSE_PROPERTY', label: '허위 매물' },
  { value: 'WRONG_PET_POLICY', label: '반려동물 정책 정보 오류' },
  { value: 'FRAUD', label: '사기/의심 거래' },
  { value: 'OTHER', label: '기타' },
];

const reportType = ref(reportTypes[0].value);
const reason = ref('');
const submitting = ref(false);
const errorMessage = ref('');
const dialogRef = ref(null);
const reasonRef = ref(null);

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
  if (!enabled.length) {
    return;
  }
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
  const text = reason.value.trim();
  if (text.length < 5) {
    errorMessage.value = '신고 사유는 5자 이상 입력해주세요.';
    return;
  }

  submitting.value = true;
  try {
    const payload = await apiFetch(`/reports/properties/${props.propertyId}`, {
      method: 'POST',
      body: JSON.stringify({
        reportType: reportType.value,
        reason: text,
      }),
    });
    emit('created', payload);
  } catch (error) {
    errorMessage.value = error.message || '신고 접수에 실패했습니다.';
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  document.addEventListener('keydown', onKeydown);
  reasonRef.value?.focus();
});

onUnmounted(() => {
  document.removeEventListener('keydown', onKeydown);
});
</script>

<template>
  <!-- 매물 신고 모달 -->
  <div class="modal-overlay" @click.self="close">
    <div
      ref="dialogRef"
      class="modal"
      role="dialog"
      aria-modal="true"
      aria-labelledby="propertyReportModalTitle"
      aria-describedby="propertyReportModalHelp"
    >
      <div class="modal-head">
        <h3 id="propertyReportModalTitle">
          매물 신고<template v-if="propertyTitle"> — {{ propertyTitle }}</template>
        </h3>
        <button type="button" class="modal-close" aria-label="매물 신고 닫기" @click="close">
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
          <p id="propertyReportModalHelp" class="reg-access-note">
            허위 매물, 반려동물 허용 정책 정보 오류, 의심 거래를 신고할 수 있습니다.
          </p>

          <div class="reg-field">
            <label class="pp-label" for="propertyReportType">신고 유형</label>
            <select id="propertyReportType" v-model="reportType" class="form-select pp-full">
              <option v-for="type in reportTypes" :key="type.value" :value="type.value">
                {{ type.label }}
              </option>
            </select>
          </div>

          <div class="reg-field">
            <label class="pp-label" for="propertyReportReason">신고 사유</label>
            <textarea
              id="propertyReportReason"
              ref="reasonRef"
              v-model="reason"
              class="reg-textarea"
              style="min-height: 130px"
              minlength="5"
              maxlength="1000"
              placeholder="문제 내용을 구체적으로 적어주세요."
              required
            ></textarea>
            <div class="reg-desc-foot">
              <span class="char-count"
                ><strong>{{ reason.trim().length }}</strong> / 1,000자</span
              >
            </div>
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
            {{ submitting ? '접수 중…' : '신고 접수' }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>
