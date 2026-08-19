<template>
  <!-- 매물 등록·수정과 반려동물 정책 입력 -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M40 170V80l60-44 60 44v90"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linejoin="round"
      />
      <rect
        x="70"
        y="110"
        width="26"
        height="26"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="5"
      />
      <rect
        x="104"
        y="110"
        width="26"
        height="26"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="5"
      />
      <line
        x1="40"
        y1="170"
        x2="160"
        y2="170"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">OWNER · BROKER</p>
      <h2 class="page-hero-title">{{ pageTitle }}</h2>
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
          >
            <path d="M3 11l9-8 9 8"></path>
            <path d="M5 10v10h14V10"></path>
          </svg>
        </RouterLink>
        <span class="bc-sep">›</span>
        <span>거래</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">{{ pageTitle }}</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="reg">
      <div class="section-head section-head--left">
        <p class="section-head-bold">{{ pageTitle }}</p>
      </div>
      <p v-if="isEditMode" class="reg-lawnote">
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
        >
          <circle cx="12" cy="12" r="9" />
          <line x1="12" y1="8" x2="12" y2="13" />
          <line x1="12" y1="16" x2="12" y2="16" />
        </svg>
        <span>
          등록된 매물의 위치, 가격, 사진, 반려동물 정책을 수정합니다. 수정 내용은 저장 즉시 지도와
          관리 목록에 반영됩니다. 등록 방식은 {{ editListingTypeLabel }}입니다.
        </span>
      </p>

      <div v-if="!isAllowed" class="pp-card" role="status">
        <h3 class="pp-card-title">{{ deniedTitle }}</h3>
        <p v-if="isEditMode" class="reg-access-note">
          로그인 후 자신이 등록한 매물만 수정할 수 있습니다.
        </p>
        <p v-else class="reg-access-note">
          매물 등록은 로그인 후 이용할 수 있습니다. 집주인은 직접 올려 제안을 받고, 중개사는 직접
          등록할 수 있습니다.
        </p>
      </div>
      <div v-else-if="loadingDetail" class="pp-card" role="status">
        <h3 class="pp-card-title">매물 정보를 불러오는 중입니다.</h3>
        <p class="reg-access-note">기존 매물 정보를 확인한 뒤 수정 폼을 준비하고 있습니다.</p>
      </div>
      <div v-else-if="detailLoadFailed" class="pp-card" role="alert">
        <h3 class="pp-card-title">매물 정보를 불러오지 못했습니다.</h3>
        <p class="reg-access-note">{{ message }}</p>
        <RouterLink to="/properties/manage" class="btn-cancel">목록으로 돌아가기</RouterLink>
      </div>

      <form v-else class="reg-form" :data-mode="regMode" novalidate @submit.prevent="submit">
        <!-- 0. 등록 유형 -->
        <section v-if="!isEditMode" class="reg-section">
          <h3 class="reg-sec-title">등록 유형</h3>
          <div class="pp-seg reg-mode">
            <button
              type="button"
              class="seg"
              :class="{ 'is-on': regMode === 'owner' }"
              @click="regMode = 'owner'"
            >
              집주인 직접 등록 · 제안 받기
            </button>
            <button
              type="button"
              class="seg"
              :class="{ 'is-on': regMode === 'agent' }"
              :disabled="!canAgentMode"
              :title="canAgentMode ? '' : '중개사·관리자 계정만 선택할 수 있습니다'"
              @click="canAgentMode && (regMode = 'agent')"
            >
              중개사 직접 등록
            </button>
          </div>
          <p class="reg-mode-desc">{{ modeDesc }}</p>
        </section>

        <!-- 중개사 정보 (중개사) -->
        <section class="reg-section mode-agent">
          <h3 class="reg-sec-title">중개사 정보</h3>
          <div class="reg-broker">
            <div class="rb-item">
              <span class="rb-k">개업공인중개사</span
              ><span class="rb-v">{{ auth.user?.name || '-' }}</span>
            </div>
            <div class="rb-item">
              <span class="rb-k">계정</span
              ><span class="rb-v">{{ auth.user?.email || auth.user?.id || '-' }}</span>
            </div>
          </div>
        </section>

        <!-- 2. 위치 정보 (A안: 지역 셀렉트 추가) -->
        <section class="reg-section">
          <h3 class="reg-sec-title">위치 정보 <span class="req">★</span></h3>
          <div class="reg-field">
            <label class="pp-label"
              >지역 (시/도 · 시/군/구 · 읍/면/동) <span class="req">★</span></label
            >
            <div class="reg-region">
              <RegionSelectors v-model="region" :show-labels="false" column-class="" />
            </div>
          </div>
          <div class="reg-field">
            <AddressSearchField
              v-model:address="form.address"
              v-model:address-detail="form.addressDetail"
              v-model:latitude="location.latitude"
              v-model:longitude="location.longitude"
              :disabled="submitting"
              @selected="handleAddressSelected"
            />
          </div>
        </section>

        <!-- 3. 기본 정보 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">기본 정보 <span class="req">★</span></h3>

          <div class="reg-field">
            <label class="pp-label" for="r-title">매물명 <span class="req">★</span></label>
            <input
              id="r-title"
              v-model="form.title"
              type="text"
              class="form-input"
              placeholder="예: 상계주공 7단지 68㎡ 남향"
            />
          </div>

          <div class="reg-field">
            <label class="pp-label">거래유형 <span class="req">★</span></label>
            <div class="pp-seg reg-deal">
              <button
                type="button"
                class="seg"
                :class="{ 'is-on': dealType === 'SALE' }"
                @click="dealType = 'SALE'"
              >
                매매
              </button>
              <button
                type="button"
                class="seg"
                :class="{ 'is-on': dealType === 'JEONSE' }"
                @click="dealType = 'JEONSE'"
              >
                전세
              </button>
              <button
                type="button"
                class="seg"
                :class="{ 'is-on': dealType === 'MONTHLY_RENT' }"
                @click="dealType = 'MONTHLY_RENT'"
              >
                월세
              </button>
            </div>
          </div>

          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="r-deposit"
                >{{ dealType === 'SALE' ? '매매가(만원)' : '보증금(만원)' }}
                <span class="req">★</span></label
              >
              <input
                id="r-deposit"
                v-model="form.deposit"
                type="number"
                class="form-input"
                placeholder="예: 26500"
              />
            </div>
            <div v-show="dealType === 'MONTHLY_RENT'" class="reg-field">
              <label class="pp-label" for="r-monthly">월세(만원) <span class="req">★</span></label>
              <input
                id="r-monthly"
                v-model="form.monthly"
                type="number"
                class="form-input"
                placeholder="예: 65"
              />
            </div>
          </div>

          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="r-bldg">건물 종류 <span class="req">★</span></label>
              <select id="r-bldg" v-model="form.propertyType" class="form-select pp-full">
                <option v-for="opt in buildingTypes" :key="opt.value" :value="opt.value">
                  {{ opt.label }}
                </option>
              </select>
            </div>
            <div class="reg-field">
              <label class="pp-label" for="r-exclusive"
                >전용면적(㎡) <span class="req">★</span></label
              >
              <input
                id="r-exclusive"
                v-model="form.areaM2"
                type="number"
                min="0.01"
                step="0.01"
                class="form-input"
                placeholder="예: 68.41"
                required
              />
            </div>
          </div>

          <div class="reg-grid reg-grid-4">
            <div class="reg-field">
              <label class="pp-label" for="r-floor">해당층</label>
              <input
                id="r-floor"
                v-model="form.floor"
                type="number"
                class="form-input"
                placeholder="8"
              />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="r-total-floor">총층</label>
              <input
                id="r-total-floor"
                v-model="form.totalFloors"
                type="number"
                class="form-input"
                placeholder="15"
              />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="r-rooms">방 수</label>
              <input
                id="r-rooms"
                v-model="form.roomCount"
                type="number"
                min="0"
                max="50"
                class="form-input"
                placeholder="3"
              />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="r-baths">욕실 수</label>
              <input
                id="r-baths"
                v-model="form.bathroomCount"
                type="number"
                min="0"
                max="50"
                class="form-input"
                placeholder="1"
              />
            </div>
          </div>

          <div class="reg-grid">
            <div class="reg-field">
              <label class="pp-label" for="r-mgmt">관리비(만원)</label>
              <input
                id="r-mgmt"
                v-model="form.maintenanceFee"
                type="number"
                class="form-input"
                placeholder="예: 7"
              />
            </div>
            <div class="reg-field">
              <label class="pp-label" for="r-movein">입주가능일</label>
              <input id="r-movein" v-model="form.availableFrom" type="date" class="form-input" />
            </div>
          </div>
        </section>

        <!-- 4. 반려동물 동반 정책 -->
        <section class="reg-section">
          <p v-if="elevatorLookupLoading" class="reg-access-note" role="status">
            건축물대장에서 엘리베이터 정보를 조회하고 있습니다…
          </p>
          <p
            v-else-if="elevatorAuto.status === 'found'"
            class="reg-access-note reg-auto-note"
            role="status"
          >
            🏢 건축물대장 자동조회:
            {{
              elevatorAuto.hasElevator
                ? `엘리베이터 있음 (승강기 ${elevatorAuto.elevatorCount}대)`
                : '엘리베이터 없음'
            }}{{ elevatorAuto.buildingName ? ` · ${elevatorAuto.buildingName}` : '' }} — 자동
            반영했어요. 실제와 다르면 직접 수정하세요.
          </p>
          <p v-else-if="elevatorAuto.status === 'notfound'" class="reg-access-note" role="status">
            건축물대장에서 자동으로 찾지 못했습니다. 엘리베이터 유무를 직접 선택해주세요.
          </p>
          <PetPolicyFields
            :model-value="petPolicy"
            @update:model-value="Object.assign(petPolicy, $event)"
          />
        </section>

        <!-- 4-1. 옵션 (가전·가구) — 사진 AI 자동 인식 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">옵션 (가전·가구)</h3>
          <p class="reg-access-note">
            사진을 등록하면 AI가 냉장고·세탁기·에어컨 등 옵션을 자동으로 인식해 체크합니다. 결과를
            확인하고 직접 수정할 수 있습니다.
          </p>
          <div class="reg-options">
            <label
              v-for="opt in OPTION_DEFS"
              :key="opt.code"
              class="reg-option"
              :class="{ 'is-on': optionChecked[opt.code] }"
              :for="`opt-${opt.code}`"
            >
              <input
                :id="`opt-${opt.code}`"
                v-model="optionChecked[opt.code]"
                type="checkbox"
                class="reg-option-check"
                @change="onOptionToggle(opt.code)"
              />
              <span class="reg-option-label">{{ opt.label }}</span>
              <span
                v-if="aiPercent(opt.code) !== null"
                class="reg-option-ai"
                :title="`AI 인식 신뢰도 ${aiPercent(opt.code)}%`"
              >
                AI {{ aiPercent(opt.code) }}%
              </span>
            </label>
          </div>
          <p v-if="detecting" class="reg-access-note" role="status" aria-live="polite">
            AI가 사진에서 옵션을 인식하고 있습니다…
          </p>
          <p v-else-if="detectMessage" class="reg-access-note" role="status" aria-live="polite">
            {{ detectMessage }}
          </p>
        </section>

        <!-- 5. 상세 설명 -->
        <section class="reg-section">
          <h3 class="reg-sec-title">상세 설명</h3>
          <textarea
            id="r-desc"
            v-model="form.description"
            class="reg-textarea"
            maxlength="2000"
            aria-label="상세 설명"
            placeholder="매물의 위치·교통, 주변 편의시설, 방의 특징과 장점 등을 작성해 주세요."
          ></textarea>
          <div class="reg-desc-foot">
            <span class="char-count"
              ><strong>{{ form.description.length.toLocaleString() }}</strong> / 2,000자</span
            >
          </div>
        </section>

        <!-- 중개사 제안 받기 (집주인 모드) — CSS가 data-mode로 표시 제어 -->
        <section v-if="!isEditMode" class="reg-section mode-owner reg-offer">
          <h3 class="reg-sec-title">중개사 제안 받기 <span class="reg-auto">역경매</span></h3>
          <p class="reg-access-note">
            매물을 올리면 여러 중개사가
            <strong>거래가·중개보수·반려동물 정책 확인·계약 특약 협의</strong>를 제안합니다. 비교 후
            원하는 중개사를 선택해 진행하세요.
          </p>
          <div class="reg-field">
            <label class="pp-label">받고 싶은 제안 항목</label>
            <div class="pp-toggle">
              <button
                v-for="w in offerWantOptions"
                :key="w"
                type="button"
                :class="{ 'is-on': offerWants.includes(w) }"
                @click="toggleWant(w)"
              >
                {{ w }}
              </button>
            </div>
          </div>
          <p class="reg-offer-note">
            펫자리는 매물 노출과 연결만 제공합니다. 반려동물 허용 조건과 실제 거래 조건은 선택한
            중개사·임대인과 계약 전에 확인하세요.
          </p>
        </section>

        <PropertyImageUploader
          v-model="propertyImages"
          :disabled="submitting"
          @files-selected="detectOptionsFromFiles"
        />

        <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
          {{ message }}
        </p>

        <!-- actions -->
        <div class="write-actions">
          <RouterLink to="/properties/manage" class="btn-cancel">취소</RouterLink>
          <div class="write-actions-right">
            <button type="submit" class="btn-submit" :disabled="submitting">
              {{ submitButtonLabel }}
            </button>
          </div>
        </div>
      </form>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { apiFetch, detectPropertyOptions, queryString } from '../api';
import AddressSearchField from '../components/AddressSearchField.vue';
import PetPolicyFields from '../components/PetPolicyFields.vue';
import PropertyImageUploader from '../components/PropertyImageUploader.vue';
import RegionSelectors from '../components/RegionSelectors.vue';
import { auth } from '../stores/auth';
import { canManageProperties, canRegisterAgentProperties } from '../utils/auth-role';

const route = useRoute();
const router = useRouter();

const editPropertyId = computed(() => {
  const raw = route.params.id;
  const id = Number(Array.isArray(raw) ? raw[0] : raw);
  return Number.isFinite(id) && id > 0 ? id : null;
});
const isEditMode = computed(() => route.name === 'PropertyEdit' && editPropertyId.value !== null);
const canAgentMode = computed(() => canRegisterAgentProperties(auth.user));
// 집주인 직접 등록과 본인 매물 관리는 모든 로그인 사용자에게, BY_AGENT 등록만 중개사/관리자에게 연다.
const isAllowed = computed(() => auth.isAuthenticated && canManageProperties(auth.user));
const pageTitle = computed(() => (isEditMode.value ? '매물 수정' : '매물 등록'));
const deniedTitle = computed(() =>
  isEditMode.value ? '접근 권한이 없습니다.' : '로그인이 필요합니다.'
);

const regMode = ref(isEditMode.value && canAgentMode.value ? 'agent' : 'owner');
const editListingTypeLabel = computed(() =>
  regMode.value === 'owner' ? '집주인 직접 등록' : '중개사 등록'
);
const offerWantOptions = [
  '중개보수 할인',
  '반려동물 정책 확인',
  '현장 동반 방문',
  '계약 특약 협의',
];
const offerWants = ref(['반려동물 정책 확인', '계약 특약 협의']);
function toggleWant(w) {
  const i = offerWants.value.indexOf(w);
  if (i >= 0) {
    offerWants.value.splice(i, 1);
  } else {
    offerWants.value.push(w);
  }
}
const dealType = ref('JEONSE');
const sold = ref(false);
const petPolicy = reactive({
  petAllowed: null,
  allowedPetTypes: [],
  maxPetSize: 'ANY',
  maxPetCount: 1,
  extraDeposit: '',
  hasElevator: null,
  hasSafetyGate: null,
  hasNonSlipFloor: null,
  hasBalconySafety: null,
  hasPetWashStation: null,
  hasSoundproofing: null,
  note: '',
});
const elevatorLookupLoading = ref(false);
const elevatorAuto = reactive({
  status: 'idle',
  elevatorCount: null,
  hasElevator: null,
  buildingName: '',
});
const propertyImages = ref([]);

// 가전/가구 옵션 — 사진 등록 시 AI가 자동 인식해 체크한다(사용자 수정 가능).
const OPTION_DEFS = [
  { code: 'REFRIGERATOR', label: '냉장고' },
  { code: 'WASHER', label: '세탁기' },
  { code: 'AIR_CONDITIONER', label: '에어컨' },
  { code: 'TV', label: 'TV' },
  { code: 'BED', label: '침대' },
  { code: 'MICROWAVE', label: '전자레인지' },
];
const optionChecked = reactive(Object.fromEntries(OPTION_DEFS.map((opt) => [opt.code, false])));
const aiConfidence = reactive({});
const detecting = ref(false);
const detectMessage = ref('');
const loadingDetail = ref(isEditMode.value);
const detailLoadFailed = ref(false);
const submitting = ref(false);
const message = ref('');
const messageType = ref('error');
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));
const submitButtonLabel = computed(() => {
  if (submitting.value) {
    return isEditMode.value ? '수정 중…' : '등록 중…';
  }
  if (isEditMode.value) {
    return '매물 수정';
  }
  return '매물 등록';
});

const buildingTypes = [
  { value: 'APARTMENT', label: '아파트' },
  { value: 'OFFICETEL', label: '오피스텔' },
  { value: 'VILLA', label: '빌라·연립' },
  { value: 'HOUSE', label: '단독·다가구' },
  { value: 'ROOM', label: '원룸' },
  { value: 'OTHER', label: '상가·사무실' },
];

const region = ref({ sido: '', sidoName: '', gugun: '', gugunName: '', dong: '', dongName: '' });
const location = reactive({
  latitude: null,
  longitude: null,
});
const form = reactive({
  title: '',
  address: '',
  addressDetail: '',
  propertyType: 'APARTMENT',
  deposit: '',
  monthly: '',
  areaM2: '',
  floor: '',
  totalFloors: '',
  roomCount: '',
  bathroomCount: '',
  maintenanceFee: '',
  availableFrom: '',
  description: '',
});

const modeDesc = computed(() =>
  regMode.value === 'owner'
    ? '집주인이 매물을 올리면 여러 중개사가 반려동물 정책 확인과 계약 특약을 포함해 제안합니다.'
    : '개업공인중개사가 의뢰받은 매물을 직접 등록·광고합니다.'
);

function toWon(man) {
  const n = Number(man);
  return man === '' || Number.isNaN(n) ? null : Math.round(n * 10000);
}
function toNum(value) {
  const n = Number(value);
  return value === '' || Number.isNaN(n) ? null : n;
}

// 사진이 추가되면 ai-service 로 보내 인식된 옵션을 자동 체크한다. 실패해도 수동 선택으로 진행 가능.
async function detectOptionsFromFiles(files) {
  if (!files || !files.length) {
    return;
  }
  detecting.value = true;
  detectMessage.value = '';
  try {
    const result = await detectPropertyOptions(files);
    const detections = Array.isArray(result?.detections) ? result.detections : [];
    let newlyChecked = 0;
    for (const item of detections) {
      const code = item?.option;
      if (!code || !Object.prototype.hasOwnProperty.call(optionChecked, code)) {
        continue;
      }
      if (!optionChecked[code]) {
        newlyChecked += 1;
      }
      optionChecked[code] = true;
      aiConfidence[code] = item.confidence ?? null;
    }
    detectMessage.value =
      newlyChecked > 0
        ? `AI가 사진에서 옵션 ${newlyChecked}개를 자동으로 체크했습니다. 확인 후 수정해 주세요.`
        : 'AI가 인식한 옵션이 없습니다. 직접 선택해 주세요.';
  } catch {
    detectMessage.value = 'AI 옵션 인식을 사용할 수 없어 직접 선택해 주세요.';
  } finally {
    detecting.value = false;
  }
}

// 사용자가 직접 체크를 해제하면 AI 신뢰도 표식을 제거해 수동 선택으로 간주한다.
function onOptionToggle(code) {
  if (!optionChecked[code]) {
    delete aiConfidence[code];
  }
}

// AI 인식 신뢰도(%) — 없으면 null
function aiPercent(code) {
  const confidence = aiConfidence[code];
  return confidence === undefined || confidence === null ? null : Math.round(confidence * 100);
}

function buildOptionsPayload() {
  return OPTION_DEFS.filter((opt) => optionChecked[opt.code]).map((opt) => {
    const confidence = aiConfidence[opt.code];
    const aiDetected = confidence !== undefined && confidence !== null;
    return {
      optionType: opt.code,
      source: aiDetected ? 'AI_DETECTED' : 'USER_MANUAL',
      confidence: aiDetected ? confidence : null,
    };
  });
}

function buildPayload() {
  const deposit = toWon(form.deposit);
  const petAllowed = typeof petPolicy.petAllowed === 'boolean' ? petPolicy.petAllowed : null;
  return {
    region: {
      sidoCode: region.value.sido,
      sidoName: region.value.sidoName,
      sigunguCode: region.value.gugun,
      sigunguName: region.value.gugunName,
      dongCode: region.value.dong,
      dongName: region.value.dongName,
    },
    title: form.title.trim(),
    description: form.description.trim() || null,
    propertyType: form.propertyType,
    tradeType: dealType.value,
    sold: isEditMode.value ? sold.value : false,
    address: form.address.trim() || null,
    addressDetail: form.addressDetail.trim() || null,
    latitude: coordinateOrNull(location.latitude),
    longitude: coordinateOrNull(location.longitude),
    depositAmount: dealType.value === 'SALE' ? null : deposit,
    monthlyRent: dealType.value === 'MONTHLY_RENT' ? toWon(form.monthly) : null,
    saleAmount: dealType.value === 'SALE' ? deposit : null,
    maintenanceFee: toWon(form.maintenanceFee),
    areaM2: toNum(form.areaM2),
    floor: toNum(form.floor),
    totalFloors: toNum(form.totalFloors),
    roomCount: toNum(form.roomCount),
    bathroomCount: toNum(form.bathroomCount),
    availableFrom: form.availableFrom || null,
    images: propertyImages.value.map((image, index) => ({
      imageUrl: image.imageUrl,
      imageType: image.imageType || 'GENERAL',
      sortOrder: index,
      // 업로드 시 ai-service 가 판정한 비율 왜곡 여부를 함께 저장한다(미검사면 null).
      distorted: image.distorted ?? null,
    })),
    petPolicy: {
      ...petPolicy,
      petAllowed,
      allowedPetTypes: petAllowed === true ? [...petPolicy.allowedPetTypes] : [],
      maxPetSize: petAllowed === true ? petPolicy.maxPetSize : null,
      maxPetCount:
        petAllowed === true ? toNum(petPolicy.maxPetCount) : petAllowed === false ? 0 : null,
      extraDeposit:
        petAllowed === true ? toWon(petPolicy.extraDeposit) : petAllowed === false ? 0 : null,
      note: petPolicy.note.trim() || null,
    },
    options: buildOptionsPayload(),
  };
}

function wonToMan(value) {
  if (value === null || value === undefined || value === '') {
    return '';
  }
  const amount = Number(value);
  return Number.isNaN(amount) ? '' : String(amount / 10000);
}

function valueOrEmpty(value) {
  return value === null || value === undefined ? '' : value;
}

function coordinateOrNull(value) {
  if (value === null || value === undefined || value === '') {
    return null;
  }
  const coordinate = Number(value);
  return Number.isFinite(coordinate) ? coordinate : null;
}

function hasConfirmedLocation() {
  return Number.isFinite(location.latitude) && Number.isFinite(location.longitude);
}

async function handleAddressSelected(selection) {
  await applyRegionFromPostcode(selection?.data);
  await lookupBuildingElevator(selection?.data);
}

// 카카오 지번주소 끝의 "번지[-지번]"를 추출(산이면 platGbCd=1). 예: "서울 종로구 청운동 1-2" → {bun:'1', ji:'2'}.
function parseJibun(jibunAddress) {
  const match = String(jibunAddress || '').match(/(산)?\s*(\d+)(?:-(\d+))?\s*$/);
  if (!match) {
    return null;
  }
  return { bun: match[2], ji: match[3] || '0', platGbCd: match[1] ? '1' : '0' };
}

// 같은 필지 중복 조회 방지용(주소 선택 시 AddressSearchField가 selected를 2회 emit한다).
let lastElevatorLookupKey = '';

// 주소의 법정동코드(bcode)+번지로 건축물대장을 조회해 엘리베이터를 자동 반영한다. 실패 시 수동 입력을 유지한다.
async function lookupBuildingElevator(data) {
  const bcode = String(data?.bcode || '').trim();
  const parcel = parseJibun(data?.jibunAddress || data?.autoJibunAddress);
  if (bcode.length < 10 || !parcel) {
    // 지번을 못 읽어 자동조회가 불가하면 조용히 끝내지 않고 수동 선택을 안내한다.
    elevatorAuto.status = 'notfound';
    lastElevatorLookupKey = '';
    return;
  }
  // 주소 선택 1회당 selected가 2번 와도 외부 API는 한 번만 호출(쿼터 절약).
  const lookupKey = `${bcode}|${parcel.bun}|${parcel.ji}|${parcel.platGbCd}`;
  if (lookupKey === lastElevatorLookupKey) {
    return;
  }
  lastElevatorLookupKey = lookupKey;
  elevatorAuto.status = 'idle';
  elevatorLookupLoading.value = true;
  try {
    const res = await apiFetch(
      `/buildings/lookup${queryString({
        legalDongCode: bcode,
        bun: parcel.bun,
        ji: parcel.ji,
        platGbCd: parcel.platGbCd,
      })}`
    );
    if (res?.found && typeof res.hasElevator === 'boolean') {
      petPolicy.hasElevator = res.hasElevator;
      elevatorAuto.status = 'found';
      elevatorAuto.elevatorCount = res.elevatorCount ?? 0;
      elevatorAuto.hasElevator = res.hasElevator;
      elevatorAuto.buildingName = res.buildingName || '';
    } else {
      elevatorAuto.status = 'notfound';
    }
  } catch {
    elevatorAuto.status = 'notfound';
  } finally {
    elevatorLookupLoading.value = false;
  }
}

async function applyRegionFromPostcode(data) {
  const bcode = String(data?.bcode || '').trim();
  if (bcode.length < 5) {
    return;
  }

  const sidoCode = bcode.slice(0, 2);
  const sigunguCode = bcode.slice(0, 5);
  const dongCode = bcode.length >= 8 ? bcode.slice(0, 8) : '';

  try {
    const [sidoList, sigunguList, dongList] = await Promise.all([
      apiFetch(`/regions${queryString({ level: 'sido' })}`),
      apiFetch(`/regions${queryString({ level: 'sigungu', sidoCode })}`),
      apiFetch(`/regions${queryString({ level: 'emd', sigunguCode })}`),
    ]);

    const matchedSido = sidoList.find((item) => item.code === sidoCode);
    const matchedSigungu = sigunguList.find((item) => item.code === sigunguCode);
    const matchedDong =
      dongList.find((item) => item.code === dongCode) ||
      dongList.find((item) => normalizeRegionName(item.name) === normalizeRegionName(data.bname));

    region.value = {
      sido: matchedSido?.code || sidoCode,
      sidoName: matchedSido?.name || data.sido || '',
      gugun: matchedSigungu?.code || sigunguCode,
      gugunName: matchedSigungu?.name || data.sigungu || '',
      dong: matchedDong?.code || dongCode,
      dongName: matchedDong?.name || data.bname || '',
    };
  } catch {
    region.value = {
      ...region.value,
      sido: sidoCode,
      sidoName: data.sido || region.value.sidoName,
      gugun: sigunguCode,
      gugunName: data.sigungu || region.value.gugunName,
      dong: dongCode || region.value.dong,
      dongName: data.bname || region.value.dongName,
    };
  }
}

function normalizeRegionName(value) {
  return String(value || '').replace(/\s+/g, '');
}

function fillForm(detail) {
  regMode.value = detail.listingType === 'BY_OWNER' || !canAgentMode.value ? 'owner' : 'agent';
  sold.value = Boolean(detail.sold);
  region.value = {
    sido: detail.region?.sidoCode || '',
    sidoName: detail.region?.sidoName || '',
    gugun: detail.region?.sigunguCode || '',
    gugunName: detail.region?.sigunguName || '',
    dong: detail.region?.dongCode || '',
    dongName: detail.region?.dongName || '',
  };
  form.title = detail.title || '';
  form.address = detail.address || '';
  form.addressDetail = detail.addressDetail || '';
  location.latitude = detail.latitude ?? null;
  location.longitude = detail.longitude ?? null;
  form.propertyType = detail.propertyType || 'APARTMENT';
  dealType.value = detail.tradeType || 'JEONSE';
  form.deposit =
    dealType.value === 'SALE' ? wonToMan(detail.saleAmount) : wonToMan(detail.depositAmount);
  form.monthly = wonToMan(detail.monthlyRent);
  form.areaM2 = valueOrEmpty(detail.areaM2);
  form.floor = valueOrEmpty(detail.floor);
  form.totalFloors = valueOrEmpty(detail.totalFloors);
  form.roomCount = valueOrEmpty(detail.roomCount);
  form.bathroomCount = valueOrEmpty(detail.bathroomCount);
  form.maintenanceFee = wonToMan(detail.maintenanceFee);
  form.availableFrom = detail.availableFrom ? String(detail.availableFrom).slice(0, 10) : '';
  form.description = detail.description || '';
  Object.assign(petPolicy, {
    petAllowed: detail.petPolicy?.petAllowed ?? null,
    allowedPetTypes: detail.petPolicy?.allowedPetTypes || [],
    maxPetSize: detail.petPolicy?.maxPetSize || 'ANY',
    maxPetCount: valueOrEmpty(detail.petPolicy?.maxPetCount),
    extraDeposit: wonToMan(detail.petPolicy?.extraDeposit),
    hasElevator: detail.petPolicy?.hasElevator ?? null,
    hasSafetyGate: detail.petPolicy?.hasSafetyGate ?? null,
    hasNonSlipFloor: detail.petPolicy?.hasNonSlipFloor ?? null,
    hasBalconySafety: detail.petPolicy?.hasBalconySafety ?? null,
    hasPetWashStation: detail.petPolicy?.hasPetWashStation ?? null,
    hasSoundproofing: detail.petPolicy?.hasSoundproofing ?? null,
    note: detail.petPolicy?.note || '',
  });
  OPTION_DEFS.forEach((opt) => {
    optionChecked[opt.code] = false;
  });
  Object.keys(aiConfidence).forEach((key) => delete aiConfidence[key]);
  (detail.options || []).forEach((opt) => {
    if (!opt || !Object.prototype.hasOwnProperty.call(optionChecked, opt.optionType)) {
      return;
    }
    optionChecked[opt.optionType] = true;
    if (opt.source === 'AI_DETECTED' && opt.confidence !== null && opt.confidence !== undefined) {
      aiConfidence[opt.optionType] = opt.confidence;
    }
  });
  propertyImages.value = (detail.images || [])
    .filter((image) => image.imageUrl)
    .map((image, index) => ({
      imageUrl: image.imageUrl,
      imageType: image.imageType || 'GENERAL',
      sortOrder: image.sortOrder ?? index,
      distorted: image.distorted ?? null,
    }));
}

async function loadEditDetail() {
  if (!isEditMode.value || !editPropertyId.value || !isAllowed.value) {
    loadingDetail.value = false;
    return;
  }
  loadingDetail.value = true;
  detailLoadFailed.value = false;
  message.value = '';
  try {
    const detail = await apiFetch(`/properties/mine/${editPropertyId.value}`);
    fillForm(detail);
  } catch (error) {
    detailLoadFailed.value = true;
    messageType.value = 'error';
    message.value = error.message || '수정할 매물 정보를 불러오지 못했습니다.';
  } finally {
    loadingDetail.value = false;
  }
}

// 빈 문자열/공백이면 null, 아니면 숫자. 숫자가 아니면 NaN.
function numOrNull(value) {
  if (value === null || value === undefined || String(value).trim() === '') {
    return null;
  }
  return Number(value);
}

function validateProperty() {
  if (!region.value.gugun || !region.value.dong) {
    return '시/도, 시/군/구, 읍/면/동을 모두 선택해주세요.';
  }
  if (!form.address.trim()) {
    return '주소 검색으로 기본 주소를 선택해주세요.';
  }
  if (!hasConfirmedLocation()) {
    return '주소 검색으로 지도 위치를 확인해주세요.';
  }
  if (!form.title.trim()) {
    return '매물명을 입력해주세요.';
  }
  if (form.title.trim().length > 200) {
    return '매물명은 200자 이내로 입력해주세요.';
  }

  // 거래 유형별 필수 금액 (단위: 만원)
  const deposit = numOrNull(form.deposit);
  const monthly = numOrNull(form.monthly);
  if (dealType.value === 'SALE') {
    if (deposit === null || Number.isNaN(deposit) || deposit < 0) {
      return '매매가를 0 이상으로 입력해주세요.';
    }
  } else {
    if (deposit === null || Number.isNaN(deposit) || deposit < 0) {
      return '보증금을 0 이상으로 입력해주세요.';
    }
    if (
      dealType.value === 'MONTHLY_RENT' &&
      (monthly === null || Number.isNaN(monthly) || monthly < 0)
    ) {
      return '월세를 0 이상으로 입력해주세요.';
    }
  }

  // 면적(필수)
  const area = numOrNull(form.areaM2);
  if (area === null) {
    return '면적(㎡)을 입력해주세요.';
  }
  if (Number.isNaN(area) || area <= 0 || area > 100000) {
    return '면적은 0㎡ 초과 100,000㎡ 이하로 입력해주세요.';
  }

  // 층·방·욕실 범위
  const floor = numOrNull(form.floor);
  const totalFloors = numOrNull(form.totalFloors);
  if (floor !== null && (Number.isNaN(floor) || floor < -10 || floor > 200)) {
    return '층수를 올바르게 입력해주세요.';
  }
  if (totalFloors !== null && (Number.isNaN(totalFloors) || totalFloors < 1 || totalFloors > 200)) {
    return '총 층수를 올바르게 입력해주세요.';
  }
  if (floor !== null && totalFloors !== null && floor > totalFloors) {
    return '현재 층은 총 층수보다 클 수 없습니다.';
  }
  const roomCount = numOrNull(form.roomCount);
  const bathroomCount = numOrNull(form.bathroomCount);
  if (roomCount !== null && (Number.isNaN(roomCount) || roomCount < 0 || roomCount > 50)) {
    return '방 개수를 올바르게 입력해주세요.';
  }
  if (
    bathroomCount !== null &&
    (Number.isNaN(bathroomCount) || bathroomCount < 0 || bathroomCount > 50)
  ) {
    return '욕실 개수를 올바르게 입력해주세요.';
  }
  if (petPolicy.petAllowed && !petPolicy.allowedPetTypes.length) {
    return '허용하는 반려동물 종류를 하나 이상 선택해주세요.';
  }
  const maxPetCount = numOrNull(petPolicy.maxPetCount);
  if (
    petPolicy.petAllowed &&
    (maxPetCount === null || Number.isNaN(maxPetCount) || maxPetCount < 1 || maxPetCount > 20)
  ) {
    return '허용 마릿수는 1마리 이상 20마리 이하로 입력해주세요.';
  }
  const extraDeposit = numOrNull(petPolicy.extraDeposit);
  if (extraDeposit !== null && (Number.isNaN(extraDeposit) || extraDeposit < 0)) {
    return '반려동물 추가 보증금은 0 이상으로 입력해주세요.';
  }
  if (petPolicy.note.trim().length > 500) {
    return '반려동물 정책 안내는 500자 이내로 입력해주세요.';
  }
  return '';
}

async function submit() {
  message.value = '';
  const validationError = validateProperty();
  if (validationError) {
    messageType.value = 'error';
    message.value = validationError;
    return;
  }
  submitting.value = true;
  try {
    if (isEditMode.value) {
      await apiFetch(`/properties/${editPropertyId.value}`, {
        method: 'PUT',
        body: JSON.stringify(buildPayload()),
      });
      router.push({
        path: '/properties/manage',
        query: { propertyId: String(editPropertyId.value), updated: '1' },
      });
      return;
    }

    const listingType = regMode.value === 'owner' ? 'BY_OWNER' : 'BY_AGENT';
    const params = new URLSearchParams({ listingType });
    if (listingType === 'BY_OWNER' && offerWants.value.length > 0) {
      params.set('requestedConditions', offerWants.value.join(','));
    }
    const created = await apiFetch(`/properties?${params.toString()}`, {
      method: 'POST',
      body: JSON.stringify(buildPayload()),
    });
    if (listingType === 'BY_OWNER') {
      router.push('/offers/received');
    } else {
      router.push({
        path: '/properties/manage',
        query: { propertyId: String(created.propertyId) },
      });
    }
  } catch (error) {
    messageType.value = 'error';
    message.value =
      error.message ||
      (isEditMode.value ? '매물 수정에 실패했습니다.' : '매물 등록에 실패했습니다.');
  } finally {
    submitting.value = false;
  }
}

onMounted(() => {
  loadEditDetail();
});
</script>

<style scoped>
.reg-auto-note {
  color: #2f6f4f;
}

/* 지역 셀렉트를 등록 폼 안에서 한 줄로 배치 */
.reg-region :deep(.row) {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 0;
}
.reg-region :deep(.row > div) {
  flex: 1 1 calc(33.333% - 7px);
  min-width: 0;
  padding: 0;
}
.reg-region :deep(.form-select) {
  width: 100%;
  height: 46px;
  border: 1px solid #d9dce1;
  border-radius: 8px;
  padding: 0 12px;
  font-size: 14px;
  color: #333;
  background: #fff;
}

/* 옵션(가전·가구) 체크 칩 */
.reg-options {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.reg-option {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border: 1px solid #d9dce1;
  border-radius: 10px;
  background: #fff;
  cursor: pointer;
  font-size: 14px;
  color: #333;
}
.reg-option.is-on {
  border-color: #2f7d5c;
  background: #eef4ff;
  color: #2f7d5c;
  font-weight: 700;
}
.reg-option-check {
  width: 18px;
  height: 18px;
  accent-color: #2f7d5c;
  cursor: pointer;
}
.reg-option:focus-within {
  border-color: #2f7d5c;
  box-shadow: 0 0 0 3px rgba(47, 125, 92, 0.14);
}
.reg-option-ai {
  font-size: 12px;
  font-weight: 700;
  color: #2f7d5c;
  background: rgba(47, 125, 92, 0.1);
  border-radius: 999px;
  padding: 2px 7px;
}
</style>
