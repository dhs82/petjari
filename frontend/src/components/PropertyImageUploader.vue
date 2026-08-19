<script setup>
import { computed, ref } from 'vue';
import { apiUpload } from '../api';

const MAX_IMAGES = 5;
const MAX_FILE_SIZE = 5 * 1024 * 1024;

const props = defineProps({
  disabled: { type: Boolean, default: false },
  modelValue: { type: Array, default: () => [] },
});
const emit = defineEmits(['update:modelValue', 'files-selected']);

const fileInput = ref(null);
const uploading = ref(false);
const errorMessage = ref('');
const canAdd = computed(() => props.modelValue.length < MAX_IMAGES);
// 업로드 직후 ai-service 가 비율 왜곡(가로 늘림)으로 판정한 사진이 하나라도 있으면
// 등록자가 교체할지 그대로 등록할지 선택할 수 있도록 알린다.
const hasDistortedImage = computed(() =>
  props.modelValue.some((image) => image?.distorted === true)
);

async function handleFiles(event) {
  const files = Array.from(event.target.files || []);
  event.target.value = '';
  if (!files.length) {
    return;
  }

  errorMessage.value = '';
  const slots = MAX_IMAGES - props.modelValue.length;
  const selectedFiles = files.slice(0, slots).filter(validateFile);
  if (files.length > slots) {
    errorMessage.value = `사진은 최대 ${MAX_IMAGES}장까지 등록할 수 있습니다.`;
  }
  if (!selectedFiles.length) {
    return;
  }

  // 원본 파일을 상위로 전달 — 옵션 AI 자동 인식에 사용한다(업로드와 병행).
  emit('files-selected', selectedFiles);

  uploading.value = true;
  const nextImages = [...props.modelValue];
  try {
    for (const file of selectedFiles) {
      const formData = new FormData();
      formData.append('file', file);
      const uploaded = await apiUpload('/properties/images', formData);
      nextImages.push({
        imageUrl: uploaded.imageUrl,
        imageType: uploaded.imageType || 'GENERAL',
        sortOrder: nextImages.length,
        // 업로드 시 ai-service 가 판정한 비율 왜곡(가로 늘림) 여부. 미검사면 null.
        distorted: uploaded.distorted ?? null,
      });
    }
    updateImages(nextImages);
  } catch (error) {
    errorMessage.value = error.message || '사진 업로드에 실패했습니다.';
  } finally {
    uploading.value = false;
  }
}

function validateFile(file) {
  if (!file.type.startsWith('image/')) {
    errorMessage.value = '이미지 파일만 등록할 수 있습니다.';
    return false;
  }
  if (file.size > MAX_FILE_SIZE) {
    errorMessage.value = '사진은 장당 5MB 이하만 등록할 수 있습니다.';
    return false;
  }
  return true;
}

function removeImage(index) {
  updateImages(props.modelValue.filter((_, currentIndex) => currentIndex !== index));
}

function updateImages(images) {
  emit(
    'update:modelValue',
    images.map((image, index) => ({ ...image, sortOrder: index }))
  );
}
</script>

<template>
  <section class="reg-section property-image-uploader">
    <h3 class="reg-sec-title">사진 등록</h3>
    <p id="property-image-help" class="reg-access-note">
      매물 사진은 최대 5장까지 등록할 수 있습니다. 첫 번째 사진이 대표 이미지로 사용됩니다.
    </p>

    <div class="reg-photos property-image-uploader__grid">
      <div
        v-for="(image, index) in modelValue"
        :key="image.imageUrl"
        class="reg-photo property-image-uploader__preview"
      >
        <img
          :src="image.imageUrl"
          :alt="`${index + 1}번째 매물 사진 미리보기${
            image.distorted === true ? ' (비율 왜곡 의심)' : ''
          }`"
        />
        <span v-if="index === 0" class="property-image-uploader__badge">대표</span>
        <span v-if="image.distorted === true" class="property-image-uploader__ratio-badge">
          <span aria-hidden="true">⚠️</span> 비율 왜곡 의심
        </span>
        <button
          type="button"
          class="property-image-uploader__remove"
          :disabled="disabled || uploading"
          :aria-label="`${index + 1}번째 사진 삭제`"
          @click="removeImage(index)"
        >
          삭제
        </button>
      </div>

      <label
        v-if="canAdd"
        class="reg-photo property-image-uploader__add"
        :class="{ 'is-disabled': disabled || uploading }"
        for="property-image-input"
      >
        <span class="ph-plus" aria-hidden="true">+</span>
        <span class="ph-label">{{ uploading ? '업로드 중' : '사진 추가' }}</span>
        <input
          id="property-image-input"
          ref="fileInput"
          type="file"
          accept="image/*"
          multiple
          :disabled="disabled || uploading"
          aria-describedby="property-image-help"
          @change="handleFiles"
        />
      </label>
    </div>

    <p
      v-if="hasDistortedImage"
      class="reg-access-note property-image-uploader__ratio-warning"
      role="status"
    >
      <span aria-hidden="true">⚠️</span>
      비율이 왜곡된(가로로 늘린) 것으로 의심되는 사진이 있어요. 다른 사진으로 교체하거나, 그대로
      등록할 수 있습니다.
    </p>
    <p v-if="uploading" class="reg-access-note" role="status">사진을 업로드하고 있습니다.</p>
    <p v-if="errorMessage" class="reg-access-note property-image-uploader__error" role="alert">
      {{ errorMessage }}
    </p>
  </section>
</template>

<style scoped>
.property-image-uploader__add {
  cursor: pointer;
  position: relative;
}

.property-image-uploader__add input {
  height: 1px;
  opacity: 0;
  overflow: hidden;
  position: absolute;
  width: 1px;
}

.property-image-uploader__add:focus-within {
  border-color: #2f7d5c;
  box-shadow: 0 0 0 3px rgba(47, 125, 92, 0.14);
}

.property-image-uploader__add.is-disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.property-image-uploader__preview {
  border-style: solid;
  overflow: hidden;
  padding: 0;
  position: relative;
}

.property-image-uploader__preview img {
  height: 100%;
  object-fit: cover;
  width: 100%;
}

.property-image-uploader__badge,
.property-image-uploader__remove {
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  position: absolute;
}

.property-image-uploader__badge {
  background: #2f7d5c;
  color: #fff;
  left: 8px;
  padding: 5px 8px;
  top: 8px;
}

.property-image-uploader__remove {
  background: rgba(17, 24, 39, 0.82);
  color: #fff;
  padding: 6px 9px;
  right: 8px;
  top: 8px;
}

.property-image-uploader__remove:disabled {
  cursor: not-allowed;
  opacity: 0.55;
}

.property-image-uploader__error {
  color: #c0392b;
}

.property-image-uploader__ratio-badge {
  align-items: center;
  background: #b45309;
  border-radius: 6px;
  bottom: 8px;
  color: #fff;
  display: inline-flex;
  font-size: 12px;
  font-weight: 700;
  gap: 3px;
  left: 8px;
  padding: 4px 8px;
  position: absolute;
  right: 8px;
  justify-content: center;
}

.property-image-uploader__ratio-warning {
  color: #92400e;
  font-weight: 600;
}
</style>
