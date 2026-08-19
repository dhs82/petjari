<template>
  <section class="page-hero board-hero nearby-hero" aria-labelledby="nearby-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M34 142h132"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <path
        d="M50 132V84M86 132V58M122 132V98M158 132V72"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <path
        d="M38 78c30 18 52 22 78-6 19-20 34-24 52-12"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">PET LIFE AREA REPORT</p>
      <h2 id="nearby-title" class="page-hero-title">반려생활 주변 시설 리포트</h2>
    </div>
    <div class="breadcrumb">
      <div class="breadcrumb-inner">
        <RouterLink to="/" class="bc-home" aria-label="홈">
          <svg
            viewBox="0 0 24 24"
            width="15"
            height="15"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            aria-hidden="true"
          >
            <path d="M3 11l9-8 9 8"></path>
            <path d="M5 10v10h14V10"></path>
          </svg>
        </RouterLink>
        <span class="bc-sep">›</span>
        <span>생활 데이터</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">주변 시설 리포트</span>
      </div>
    </div>
  </section>

  <main class="nearby-page">
    <div class="nearby-page__inner">
      <section class="nearby-workbench" aria-labelledby="nearby-query-title">
        <aside class="nearby-query" aria-labelledby="nearby-query-title">
          <p class="nearby-query__eyebrow">질문 입력</p>
          <h3 id="nearby-query-title">지역과 반려생활 조건을 알려주세요</h3>
          <p class="nearby-query__copy">
            시·군·구와 반려동물 종류, 필요한 시설을 입력하면 동물병원·산책 공간·펫 서비스 관점으로
            정리합니다. 시설의 실제 운영 여부는 방문 전에 확인하세요.
          </p>

          <div class="nearby-query__prompts" aria-label="빠른 질문">
            <button
              v-for="prompt in quickPrompts"
              :key="`${prompt.sido}-${prompt.sigungu}-${prompt.petType}`"
              type="button"
              class="nearby-query__prompt"
              @click="selectPrompt(prompt)"
            >
              {{ prompt.sido }} {{ prompt.sigungu }} · {{ prompt.message }}
            </button>
          </div>

          <form class="nearby-query__form" @submit.prevent="sendMessage">
            <div class="nearby-query__region">
              <div>
                <label for="nearby-sido">시·도</label>
                <input
                  id="nearby-sido"
                  v-model="sido"
                  class="form-input"
                  placeholder="예: 서울특별시"
                />
              </div>
              <div>
                <label for="nearby-sigungu">시·군·구</label>
                <input
                  id="nearby-sigungu"
                  v-model="sigungu"
                  class="form-input"
                  placeholder="예: 강남구"
                />
              </div>
            </div>
            <label for="nearby-pet-type">반려동물 종류</label>
            <select id="nearby-pet-type" v-model="petType" class="form-select">
              <option value="">선택 안 함</option>
              <option value="DOG">강아지</option>
              <option value="CAT">고양이</option>
              <option value="BOTH">강아지·고양이</option>
              <option value="OTHER">그 외 반려동물</option>
            </select>
            <label for="nearby-report-input">분석 질문</label>
            <textarea
              id="nearby-report-input"
              ref="inputRef"
              v-model="draft"
              rows="6"
              maxlength="1200"
              placeholder="예: 대형견과 살기 좋은 동네를 산책 공간과 동물병원 기준으로 알려줘"
              @keydown.enter.exact.prevent="sendMessage"
            ></textarea>
            <div class="nearby-query__actions">
              <span>{{ draft.length }}/1200</span>
              <button type="button" class="tbl-btn" @click="resetChat">초기화</button>
              <button type="submit" class="btn-write" :disabled="!canSend">
                {{ loading ? '분석 중' : '리포트 생성' }}
              </button>
            </div>
          </form>

          <p v-if="errorMessage" class="reg-access-note nearby-query__error" role="alert">
            {{ errorMessage }}
          </p>
        </aside>

        <section class="nearby-readout" aria-labelledby="nearby-readout-title">
          <div class="nearby-readout__head">
            <div>
              <p class="nearby-readout__eyebrow">AI Interpretation</p>
              <h3 id="nearby-readout-title">분석 해석</h3>
            </div>
            <span>{{ modelLabel }}</span>
          </div>

          <div ref="logRef" class="nearby-readout__body" role="log" aria-live="polite">
            <article
              v-for="(message, index) in displayMessages"
              :key="`${message.role}-${index}`"
              class="nearby-message"
              :class="`is-${message.role}`"
            >
              <span class="nearby-message__role">{{
                message.role === 'assistant' ? 'AI' : '질문'
              }}</span>
              <p>{{ message.content }}</p>
            </article>
            <article v-if="loading" class="nearby-message is-assistant" role="status">
              <span class="nearby-message__role">AI</span>
              <p>반려생활 주변 시설과 지역 데이터를 비교해 리포트를 작성하고 있습니다.</p>
            </article>
          </div>
        </section>
      </section>

      <NearbyReportPanel v-if="latestAnalysis" :analysis="latestAnalysis" />
    </div>
  </main>
</template>

<script setup>
import { computed, ref } from 'vue';
import NearbyReportPanel from '../components/NearbyReportPanel.vue';
import { useNearbyFacilitiesChat } from '../composables/useNearbyFacilitiesChat';

const inputRef = ref(null);
const {
  canSend,
  draft,
  errorMessage,
  loading,
  logRef,
  messages,
  petType,
  quickPrompts,
  resetChat,
  sendMessage,
  sido,
  sigungu,
  usePrompt,
} = useNearbyFacilitiesChat();

const latestAnalysis = computed(() => {
  const analyzed = [...messages.value].reverse().find((message) => message.analysis);
  return analyzed?.analysis || null;
});

const displayMessages = computed(() => messages.value.slice(-4));
const modelLabel = computed(() => (latestAnalysis.value ? 'DB + AI' : 'AI 대기'));

function selectPrompt(prompt) {
  usePrompt(prompt);
  inputRef.value?.focus();
}
</script>

<style scoped>
.nearby-hero {
  height: 280px;
}

.nearby-page {
  background: #f3f8f4;
  padding: 42px 0 120px;
}

.nearby-page__inner {
  max-width: 1180px;
  margin: 0 auto;
  padding: 0 32px;
}

.nearby-workbench {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 18px;
  margin-bottom: 32px;
}

.nearby-query,
.nearby-readout {
  border: 1px solid #e3e8ef;
  border-radius: 8px;
  background: #fff;
}

.nearby-query {
  padding: 22px;
}

.nearby-query__eyebrow,
.nearby-readout__eyebrow {
  margin: 0 0 6px;
  color: #2f7d5c;
  font-size: 12px;
  font-weight: 900;
  letter-spacing: 0;
  text-transform: uppercase;
}

.nearby-query h3,
.nearby-readout h3 {
  margin: 0;
  color: #111827;
  font-size: 20px;
  font-weight: 900;
}

.nearby-query__copy {
  margin: 10px 0 0;
  color: #5b677a;
  font-size: 13px;
  line-height: 1.65;
}

.nearby-query__prompts {
  display: grid;
  gap: 9px;
  margin-top: 20px;
}

.nearby-query__prompt {
  width: 100%;
  padding: 12px 13px;
  border: 1px solid #dfe5ee;
  border-radius: 8px;
  background: #f8fafc;
  color: #273244;
  font: inherit;
  font-size: 13px;
  line-height: 1.45;
  text-align: left;
}

.nearby-query__prompt:hover,
.nearby-query__prompt:focus-visible {
  border-color: #2f7d5c;
  background: #f2f8f4;
  color: #2f7d5c;
}

.nearby-query__form {
  display: grid;
  gap: 10px;
  margin-top: 22px;
}

.nearby-query__region {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.nearby-query__region > div {
  display: grid;
  gap: 7px;
}

.nearby-query__form label {
  color: #111827;
  font-size: 13px;
  font-weight: 900;
}

.nearby-query__form textarea {
  width: 100%;
  resize: vertical;
  min-height: 144px;
  padding: 14px;
  border: 1px solid #d5dbe6;
  border-radius: 8px;
  color: #111827;
  font: inherit;
  font-size: 14px;
  line-height: 1.55;
  outline: none;
}

.nearby-query__form textarea:focus {
  border-color: #2f7d5c;
  box-shadow: 0 0 0 3px rgba(47, 125, 92, 0.12);
}

.nearby-query__actions {
  display: grid;
  grid-template-columns: 1fr auto auto;
  align-items: center;
  gap: 8px;
}

.nearby-query__actions span {
  color: #6b7280;
  font-size: 12px;
}

.nearby-query__actions .btn-write:disabled {
  cursor: wait;
  opacity: 0.62;
}

.nearby-query__error {
  margin-top: 14px;
}

.nearby-readout {
  min-width: 0;
  overflow: hidden;
}

.nearby-readout__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 20px 22px;
  border-bottom: 1px solid #e3e8ef;
}

.nearby-readout__head span {
  padding: 5px 10px;
  border-radius: 999px;
  background: #ecfdf3;
  color: #1f9254;
  font-size: 12px;
  font-weight: 900;
  white-space: nowrap;
}

.nearby-readout__body {
  display: grid;
  gap: 12px;
  max-height: 450px;
  overflow-y: auto;
  padding: 22px;
  background: #fbfcfe;
}

.nearby-message {
  display: grid;
  grid-template-columns: 52px minmax(0, 1fr);
  gap: 10px;
  align-items: start;
}

.nearby-message__role {
  padding: 6px 8px;
  border-radius: 999px;
  background: #2f7d5c;
  color: #fff;
  font-size: 11px;
  font-weight: 900;
  text-align: center;
}

.nearby-message.is-user .nearby-message__role {
  background: #1f9254;
}

.nearby-message p {
  margin: 0;
  padding: 13px 15px;
  border: 1px solid #e3e8ef;
  border-radius: 8px;
  background: #fff;
  color: #273244;
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
}

.nearby-message.is-user p {
  background: #f1faf5;
}

@media (max-width: 1024px) {
  .nearby-workbench {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 767px) {
  .nearby-page__inner {
    padding: 0 18px;
  }

  .nearby-query__actions {
    grid-template-columns: 1fr;
  }

  .nearby-query__actions .tbl-btn,
  .nearby-query__actions .btn-write {
    width: 100%;
  }

  .nearby-message {
    grid-template-columns: 1fr;
  }

  .nearby-message__role {
    width: fit-content;
  }
}
</style>
