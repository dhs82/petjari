<template>
  <div class="address-map-preview" aria-label="선택한 주소 지도 미리보기">
    <div :id="previewId" class="address-map-canvas"></div>
    <div class="address-map-meta">
      <strong>위치 확인 완료</strong>
      <span>위도 {{ coordinateText(latitude) }} · 경도 {{ coordinateText(longitude) }}</span>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, watch } from 'vue';
import { createKakaoMap } from '../utils/kakaoMap';

const props = defineProps({
  latitude: {
    type: Number,
    required: true,
  },
  longitude: {
    type: Number,
    required: true,
  },
});

const previewId = `property-address-preview-${Math.random().toString(36).slice(2)}`;
let mapBundle = null;
let marker = null;

function coordinateText(value) {
  return Number(value).toFixed(6);
}

async function refreshPreview() {
  await nextTick();
  const coordinates = [props.latitude, props.longitude];

  if (!mapBundle) {
    mapBundle = await createKakaoMap(previewId, coordinates, 16);
  }

  if (mapBundle.failed) {
    return;
  }

  mapBundle.map.setView(coordinates, 16);
  marker?.remove?.();
  marker = mapBundle.L.marker(coordinates).addTo(mapBundle.map);
}

watch(() => [props.latitude, props.longitude], refreshPreview, { immediate: true });

onBeforeUnmount(() => {
  marker?.remove?.();
  mapBundle?.map?.remove?.();
});
</script>

<style scoped>
.address-map-preview {
  border: 1px solid #d8e6fb;
  border-radius: 10px;
  overflow: hidden;
  background: #f8fbff;
}
.address-map-canvas {
  width: 100%;
  height: 210px;
}
.address-map-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  font-size: 13px;
  color: #4b5f79;
}
.address-map-meta strong {
  color: #2f7d5c;
}

@media (max-width: 720px) {
  .address-map-meta {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
