<template>
  <div class="address-search-field">
    <div class="address-search-row">
      <div class="address-search-main">
        <label class="pp-label" :for="addressInputId">기본 주소 <span class="req">★</span></label>
        <input
          :id="addressInputId"
          class="form-input"
          type="text"
          :value="address"
          readonly
          placeholder="주소 검색으로 선택하세요"
        />
      </div>
      <div class="address-search-detail">
        <label class="pp-label" :for="detailInputId">동·호수</label>
        <input
          :id="detailInputId"
          ref="detailInput"
          class="form-input"
          type="text"
          :value="addressDetail"
          :disabled="disabled"
          placeholder="예: 101동 1401호"
          @input="emit('update:addressDetail', $event.target.value)"
        />
      </div>
      <button
        class="address-search-button"
        type="button"
        :disabled="disabled || searching"
        aria-label="주소 검색 새창 열기"
        @click="openPostcode"
      >
        <svg
          viewBox="0 0 24 24"
          width="17"
          height="17"
          fill="none"
          stroke="currentColor"
          stroke-width="1.9"
          aria-hidden="true"
        >
          <circle cx="11" cy="11" r="7" />
          <path d="m16.5 16.5 4 4" />
        </svg>
        <span>{{ searching ? '검색 중' : '주소 검색' }}</span>
      </button>
    </div>

    <p
      v-if="statusMessage"
      class="address-search-status"
      :class="{ 'is-error': statusType === 'error' }"
      :role="statusType === 'error' ? 'alert' : 'status'"
    >
      {{ statusMessage }}
    </p>

    <AddressMapPreview v-if="hasCoordinates" :latitude="latitude" :longitude="longitude" />
  </div>
</template>

<script setup>
import { computed, nextTick, ref } from 'vue';
import AddressMapPreview from './AddressMapPreview.vue';
import { geocodeAddress } from '../utils/kakaoMap';
import { loadKakaoPostcode } from '../utils/kakaoPostcode';

const props = defineProps({
  address: {
    type: String,
    default: '',
  },
  addressDetail: {
    type: String,
    default: '',
  },
  latitude: {
    type: Number,
    default: null,
  },
  longitude: {
    type: Number,
    default: null,
  },
  disabled: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits([
  'update:address',
  'update:addressDetail',
  'update:latitude',
  'update:longitude',
  'selected',
]);

const uniqueId = Math.random().toString(36).slice(2);
const addressInputId = `property-address-${uniqueId}`;
const detailInputId = `property-address-detail-${uniqueId}`;
const detailInput = ref(null);
const searching = ref(false);
const statusMessage = ref('');
const statusType = ref('info');

const hasCoordinates = computed(
  () => Number.isFinite(props.latitude) && Number.isFinite(props.longitude)
);

async function openPostcode() {
  if (props.disabled || searching.value) {
    return;
  }

  searching.value = true;
  statusMessage.value = '';
  statusType.value = 'info';

  try {
    const Postcode = await loadKakaoPostcode();
    new Postcode({
      width: 500,
      height: 600,
      oncomplete: handleComplete,
      theme: {
        searchBgColor: '#2f7d5c',
        queryTextColor: '#ffffff',
      },
    }).open({
      q: props.address || undefined,
      popupTitle: '펫자리 주소 검색',
      popupKey: 'petjariPropertyAddress',
    });
  } catch (error) {
    statusType.value = 'error';
    statusMessage.value = error.message || '주소 검색을 시작하지 못했습니다.';
  } finally {
    searching.value = false;
  }
}

async function handleComplete(data) {
  const selectedAddress = selectedAddressText(data);
  emit('update:address', selectedAddress);
  emit('update:latitude', null);
  emit('update:longitude', null);
  emit('selected', {
    data,
    address: selectedAddress,
    zonecode: data.zonecode || '',
    geocoded: false,
  });

  statusType.value = 'info';
  statusMessage.value = '주소를 선택했습니다. 지도 위치를 확인하고 있습니다.';

  try {
    const coordinates = await geocodeAddress(selectedAddress);
    emit('update:latitude', coordinates.lat);
    emit('update:longitude', coordinates.lng);
    emit('selected', {
      data,
      address: selectedAddress,
      zonecode: data.zonecode || '',
      coordinates,
      geocoded: true,
    });
    statusMessage.value = '주소와 지도 위치가 입력되었습니다. 상세주소를 확인해주세요.';
  } catch (error) {
    statusType.value = 'error';
    statusMessage.value =
      error.message || '주소는 입력했지만 지도 좌표를 찾지 못했습니다. 주소를 다시 선택해주세요.';
  } finally {
    await nextTick();
    detailInput.value?.focus();
  }
}

function selectedAddressText(data) {
  if (data.userSelectedType === 'R') {
    return data.roadAddress || data.address || '';
  }
  return data.jibunAddress || data.address || '';
}
</script>

<style scoped>
.address-search-field {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.address-search-row {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(0, 0.9fr) auto;
  gap: 12px;
  align-items: end;
}
.address-search-button {
  align-self: end;
  min-width: 116px;
  height: 46px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;
  padding: 0 18px;
  border: 1px solid #d4d9e0;
  border-radius: 6px;
  background: #fff;
  color: #444;
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition:
    border-color 0.15s ease,
    background-color 0.15s ease;
}
.address-search-button:hover:not(:disabled) {
  border-color: #b6bdc7;
  background: #f7f9fc;
}
.address-search-button:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
.address-search-status {
  margin: 0;
  font-size: 13px;
  color: #2f6f4f;
}
.address-search-status.is-error {
  color: #c0392b;
}

@media (max-width: 720px) {
  .address-search-row {
    grid-template-columns: 1fr;
  }
  .address-search-button {
    align-self: stretch;
    width: 100%;
  }
}
</style>
