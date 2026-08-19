<script setup>
import { CATEGORY_META, DEFAULT_WEIGHTS } from '../utils/pet-fit-score';

const props = defineProps({
  modelValue: { type: Object, required: true },
  saving: { type: Boolean, default: false },
  // 로그인 사용자만 가중치를 저장할 수 있다
  canSave: { type: Boolean, default: false },
});

const emit = defineEmits(['update:modelValue', 'save']);

const categories = CATEGORY_META;

function onInput(key, event) {
  const value = Number(event.target.value);
  emit('update:modelValue', { ...props.modelValue, [key]: value });
}

function reset() {
  emit('update:modelValue', { ...DEFAULT_WEIGHTS });
}
</script>

<template>
  <section class="weight-panel" aria-labelledby="weight-panel-title">
    <header class="weight-panel__head">
      <h3 id="weight-panel-title" class="weight-panel__title">우리 아이 맞춤 기준</h3>
      <button type="button" class="weight-panel__reset" @click="reset">기본값으로</button>
    </header>

    <p class="weight-panel__desc">
      반려동물과 살 집에서 중요한 항목을 높이세요. 적합도는 즉시 다시 계산됩니다.
    </p>

    <div v-for="category in categories" :key="category.key" class="weight-panel__row">
      <label :for="`weight-${category.key}`" class="weight-panel__label">
        {{ category.label }}
        <output :for="`weight-${category.key}`" class="weight-panel__value">
          {{ modelValue[category.key] ?? 0 }}
        </output>
      </label>
      <input
        :id="`weight-${category.key}`"
        type="range"
        min="0"
        max="50"
        step="1"
        :value="modelValue[category.key] ?? 0"
        class="weight-panel__slider"
        :aria-valuenow="modelValue[category.key] ?? 0"
        aria-valuemin="0"
        aria-valuemax="50"
        @input="onInput(category.key, $event)"
      />
    </div>

    <div class="weight-panel__actions">
      <button
        v-if="canSave"
        type="button"
        class="btn-submit weight-panel__save"
        :disabled="saving"
        @click="emit('save')"
      >
        {{ saving ? '저장 중…' : '내 가중치 저장' }}
      </button>
      <p v-else class="weight-panel__login-hint">로그인하면 가중치를 저장할 수 있어요.</p>
    </div>
  </section>
</template>

<style scoped>
.weight-panel {
  border: 1px solid #e3e6eb;
  border-radius: 12px;
  padding: 16px;
  background: #fafbfc;
}

.weight-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.weight-panel__title {
  font-size: 1rem;
  font-weight: 700;
  margin: 0;
}

.weight-panel__reset {
  border: none;
  background: none;
  color: #146c5b;
  font-size: 0.8rem;
  cursor: pointer;
  text-decoration: underline;
}

.weight-panel__desc {
  font-size: 0.8rem;
  color: #6c757d;
  margin: 0 0 12px;
}

.weight-panel__row {
  margin-bottom: 10px;
}

.weight-panel__label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  font-size: 0.85rem;
  font-weight: 600;
  margin-bottom: 2px;
}

.weight-panel__value {
  font-variant-numeric: tabular-nums;
  color: #146c5b;
  font-weight: 700;
}

.weight-panel__slider {
  width: 100%;
  accent-color: #146c5b;
}

.weight-panel__actions {
  margin-top: 12px;
}

.weight-panel__login-hint {
  font-size: 0.78rem;
  color: #8a8f98;
  margin: 0;
}
</style>
