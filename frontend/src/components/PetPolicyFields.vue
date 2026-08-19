<script setup>
const props = defineProps({
  modelValue: { type: Object, required: true },
});

const emit = defineEmits(['update:modelValue']);

const petTypes = [
  { value: 'DOG', label: '강아지' },
  { value: 'CAT', label: '고양이' },
  { value: 'OTHER', label: '그 외 반려동물' },
];

const safetyItems = [
  { key: 'hasElevator', label: '엘리베이터' },
  { key: 'hasSafetyGate', label: '안전문 설치 또는 설치 가능' },
  { key: 'hasNonSlipFloor', label: '미끄럼 방지 바닥' },
  { key: 'hasBalconySafety', label: '창문·발코니 안전장치' },
  { key: 'hasPetWashStation', label: '반려동물 세척 공간' },
  { key: 'hasSoundproofing', label: '층간·세대 간 소음 저감' },
];

function updateField(key, value) {
  emit('update:modelValue', { ...props.modelValue, [key]: value });
}

function triStateValue(value) {
  if (value === true) return 'true';
  if (value === false) return 'false';
  return '';
}

function updateTriState(key, value) {
  updateField(key, value === '' ? null : value === 'true');
}

function togglePetType(type) {
  const selected = new Set(props.modelValue.allowedPetTypes || []);
  if (selected.has(type)) {
    selected.delete(type);
  } else {
    selected.add(type);
  }
  updateField('allowedPetTypes', [...selected]);
}
</script>

<template>
  <fieldset class="pet-policy">
    <legend>반려동물 동반 정책 <span class="required">★</span></legend>
    <p class="pet-policy__intro">
      광고 문구가 아니라 임대인에게 확인한 조건을 입력해 주세요. 계약 전에는 허용 범위와 추가 비용을
      특약으로 다시 확인해야 합니다.
    </p>

    <div class="pet-policy__grid">
      <div class="pet-policy__field">
        <label for="pet-allowed">동반 가능 여부</label>
        <select
          id="pet-allowed"
          class="form-select"
          :value="typeof modelValue.petAllowed === 'boolean' ? String(modelValue.petAllowed) : ''"
          @change="
            updateField(
              'petAllowed',
              $event.target.value === '' ? null : $event.target.value === 'true'
            )
          "
        >
          <option value="">확인 필요</option>
          <option value="true">가능</option>
          <option value="false">불가</option>
        </select>
      </div>

      <div class="pet-policy__field">
        <label for="pet-size">허용 크기</label>
        <select
          id="pet-size"
          class="form-select"
          :value="modelValue.maxPetSize"
          :disabled="modelValue.petAllowed !== true"
          @change="updateField('maxPetSize', $event.target.value)"
        >
          <option value="ANY">크기 제한 없음</option>
          <option value="SMALL">소형까지</option>
          <option value="MEDIUM">중형까지</option>
          <option value="LARGE">대형까지</option>
        </select>
      </div>

      <div class="pet-policy__field">
        <label for="pet-count">최대 마릿수</label>
        <input
          id="pet-count"
          class="form-input"
          type="number"
          min="1"
          max="20"
          :value="modelValue.maxPetCount"
          :disabled="modelValue.petAllowed !== true"
          @input="updateField('maxPetCount', $event.target.value)"
        />
      </div>

      <div class="pet-policy__field">
        <label for="pet-extra-deposit">추가 보증금(만원)</label>
        <input
          id="pet-extra-deposit"
          class="form-input"
          type="number"
          min="0"
          :value="modelValue.extraDeposit"
          :disabled="modelValue.petAllowed !== true"
          placeholder="없으면 0"
          @input="updateField('extraDeposit', $event.target.value)"
        />
      </div>
    </div>

    <fieldset class="pet-policy__sub" :disabled="modelValue.petAllowed !== true">
      <legend>허용 동물</legend>
      <div class="pet-policy__checks">
        <label v-for="type in petTypes" :key="type.value">
          <input
            type="checkbox"
            :checked="modelValue.allowedPetTypes?.includes(type.value)"
            @change="togglePetType(type.value)"
          />
          <span>{{ type.label }}</span>
        </label>
      </div>
    </fieldset>

    <fieldset class="pet-policy__sub">
      <legend>주거 안전·편의</legend>
      <p class="pet-policy__hint">확인한 사실만 선택하고, 모르는 항목은 확인 필요로 남겨주세요.</p>
      <div class="pet-policy__safety-grid">
        <div v-for="item in safetyItems" :key="item.key" class="pet-policy__field">
          <label :for="`pet-policy-${item.key}`">{{ item.label }}</label>
          <select
            :id="`pet-policy-${item.key}`"
            class="form-select"
            :value="triStateValue(modelValue[item.key])"
            @change="updateTriState(item.key, $event.target.value)"
          >
            <option value="">확인 필요</option>
            <option value="true">있음</option>
            <option value="false">없음</option>
          </select>
        </div>
      </div>
    </fieldset>

    <div class="pet-policy__field pet-policy__field--full">
      <label for="pet-policy-note">정책·특약 메모</label>
      <textarea
        id="pet-policy-note"
        class="reg-textarea"
        rows="4"
        maxlength="500"
        :value="modelValue.note"
        placeholder="예: 고양이 2마리 가능, 퇴거 시 전문 청소 특약 협의"
        @input="updateField('note', $event.target.value)"
      ></textarea>
    </div>
  </fieldset>
</template>

<style scoped>
.pet-policy {
  margin: 0;
  padding: 0;
  border: 0;
}

.pet-policy > legend {
  margin-bottom: 0.45rem;
  color: #222;
  font-size: 1rem;
  font-weight: 800;
}

.required {
  color: #c73e3a;
}

.pet-policy__intro {
  margin: 0 0 1rem;
  color: #68736f;
  font-size: 0.86rem;
  line-height: 1.65;
}

.pet-policy__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1rem;
}

.pet-policy__field {
  display: grid;
  gap: 0.4rem;
}

.pet-policy__field label,
.pet-policy__sub legend {
  color: #333;
  font-size: 0.86rem;
  font-weight: 700;
}

.pet-policy__sub {
  margin: 1.25rem 0 0;
  padding: 0;
  border: 0;
}

.pet-policy__checks {
  display: flex;
  flex-wrap: wrap;
  gap: 0.6rem;
  margin-top: 0.55rem;
}

.pet-policy__checks label {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  min-height: 42px;
  padding: 0.55rem 0.75rem;
  border: 1px solid #d7dfdc;
  border-radius: 10px;
  background: #fff;
  color: #35423e;
  font-size: 0.84rem;
}

.pet-policy__checks input {
  width: 18px;
  height: 18px;
  accent-color: #146c5b;
}

.pet-policy__hint {
  margin: 0.35rem 0 0;
  color: #68736f;
  font-size: 0.8rem;
}

.pet-policy__safety-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.85rem 1rem;
  margin-top: 0.75rem;
}

.pet-policy__field--full {
  margin-top: 1.25rem;
}

@media (max-width: 640px) {
  .pet-policy__grid {
    grid-template-columns: 1fr;
  }

  .pet-policy__safety-grid {
    grid-template-columns: 1fr;
  }
}
</style>
