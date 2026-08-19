<template>
  <div class="row g-2">
    <div :class="columnClass">
      <label v-if="showLabels" class="form-label fw-semibold mb-1">시도</label>
      <select class="form-select" :value="modelValue.sido" @change="onSidoChange">
        <option value="">시/도 선택</option>
        <option v-for="region in sidoList" :key="region.code" :value="region.code">
          {{ region.name }}
        </option>
      </select>
    </div>
    <div :class="columnClass">
      <label v-if="showLabels" class="form-label fw-semibold mb-1">시군구</label>
      <select class="form-select" :value="modelValue.gugun" @change="onGugunChange">
        <option value="">시/군/구 선택</option>
        <option v-for="region in gugunList" :key="region.code" :value="region.code">
          {{ region.name }}
        </option>
      </select>
    </div>
    <div :class="columnClass">
      <label v-if="showLabels" class="form-label fw-semibold mb-1">읍면동</label>
      <select class="form-select" :value="modelValue.dong" @change="onDongChange">
        <option value="">읍/면/동 선택</option>
        <option v-for="region in dongList" :key="region.code" :value="region.code">
          {{ region.name }}
        </option>
      </select>
    </div>
    <slot />
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue';
import { apiFetch, queryString } from '../api';

const props = defineProps({
  modelValue: {
    type: Object,
    required: true,
  },
  showLabels: {
    type: Boolean,
    default: true,
  },
  columnClass: {
    type: String,
    default: 'col-md-3',
  },
});

const emit = defineEmits(['update:modelValue', 'loaded']);
const sidoList = ref([]);
const gugunList = ref([]);
const dongList = ref([]);

async function loadRegions(params) {
  return apiFetch(`/regions${queryString(params)}`);
}

function regionName(list, code) {
  return list.find((region) => region.code === code)?.name || '';
}

async function loadSido() {
  sidoList.value = await loadRegions({ level: 'sido' });
}

async function loadSigungu(sidoCode) {
  gugunList.value = sidoCode ? await loadRegions({ level: 'sigungu', sidoCode }) : [];
}

async function loadDong(sigunguCode) {
  dongList.value = sigunguCode ? await loadRegions({ level: 'emd', sigunguCode }) : [];
}

async function onSidoChange(event) {
  const sido = event.target.value;
  await loadSigungu(sido);
  dongList.value = [];
  emit('update:modelValue', {
    ...props.modelValue,
    sido,
    sidoName: regionName(sidoList.value, sido),
    gugun: '',
    gugunName: '',
    dong: '',
    dongName: '',
  });
}

async function onGugunChange(event) {
  const gugun = event.target.value;
  await loadDong(gugun);
  emit('update:modelValue', {
    ...props.modelValue,
    gugun,
    gugunName: regionName(gugunList.value, gugun),
    dong: '',
    dongName: '',
  });
}

function onDongChange(event) {
  const dong = event.target.value;
  emit('update:modelValue', {
    ...props.modelValue,
    dong,
    dongName: regionName(dongList.value, dong),
  });
}

async function hydrate(value) {
  if (!value.sido) {
    return;
  }
  await loadSigungu(value.sido);
  if (value.gugun) {
    await loadDong(value.gugun);
  }
}

onMounted(async () => {
  await loadSido();
  await hydrate(props.modelValue);
  emit('loaded');
});

watch(
  () => [props.modelValue.sido, props.modelValue.gugun],
  async ([sido, gugun]) => {
    if (sido && !gugunList.value.some((region) => region.code === gugun)) {
      await loadSigungu(sido);
    }
    if (gugun && !dongList.value.some((region) => region.code === props.modelValue.dong)) {
      await loadDong(gugun);
    }
  }
);
</script>
