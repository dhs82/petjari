import { formatKrw } from './price';

export const PROPERTY_TYPE_OPTIONS = [
  { value: 'APARTMENT', label: '아파트' },
  { value: 'OFFICETEL', label: '오피스텔' },
  { value: 'VILLA', label: '빌라' },
  { value: 'HOUSE', label: '주택' },
  { value: 'ROOM', label: '원룸' },
  { value: 'OTHER', label: '기타' },
];

export const TRADE_TYPE_OPTIONS = [
  { value: 'MONTHLY_RENT', label: '월세' },
  { value: 'JEONSE', label: '전세' },
  { value: 'SALE', label: '매매' },
];

export const PROPERTY_STATUS_LABELS = {
  PENDING: '검토 대기',
  ACTIVE: '게시 중',
  REJECTED: '반려',
};

export const PROPERTY_STATUS_OPTIONS = [
  { value: 'PENDING', label: PROPERTY_STATUS_LABELS.PENDING },
  { value: 'ACTIVE', label: PROPERTY_STATUS_LABELS.ACTIVE },
  { value: 'REJECTED', label: PROPERTY_STATUS_LABELS.REJECTED },
];

export function createEmptyPropertyDraft() {
  return {
    region: {
      sido: '',
      sidoName: '',
      gugun: '',
      gugunName: '',
      dong: '',
      dongName: '',
    },
    title: '',
    description: '',
    propertyType: 'OFFICETEL',
    tradeType: 'MONTHLY_RENT',
    sold: false,
    address: '',
    addressDetail: '',
    latitude: '',
    longitude: '',
    depositAmount: '',
    monthlyRent: '',
    saleAmount: '',
    maintenanceFee: '',
    areaM2: '',
    floor: '',
    totalFloors: '',
    roomCount: '',
    bathroomCount: '',
    availableFrom: '',
    images: [''],
    petPolicy: {
      petAllowed: null,
      allowedPetTypes: [],
      maxPetSize: 'ANY',
      maxPetCount: 1,
      extraDeposit: 0,
      hasElevator: null,
      hasSafetyGate: null,
      hasNonSlipFloor: null,
      hasBalconySafety: null,
      hasPetWashStation: null,
      hasSoundproofing: null,
      note: '',
    },
  };
}

export function normalizePropertyDraft(value = {}) {
  const base = createEmptyPropertyDraft();
  return {
    ...base,
    ...value,
    region: {
      ...base.region,
      ...(value.region || {}),
      sido: value.region?.sidoCode || value.region?.sido || base.region.sido,
      gugun: value.region?.sigunguCode || value.region?.gugun || base.region.gugun,
      dong: value.region?.dongCode || value.region?.dong || base.region.dong,
      sidoName: value.region?.sidoName || base.region.sidoName,
      gugunName: value.region?.sigunguName || base.region.gugunName,
      dongName: value.region?.dongName || base.region.dongName,
    },
    images:
      value.images && value.images.length
        ? value.images.map((image) => image.imageUrl || image.image_url || '')
        : base.images,
    petPolicy: {
      ...base.petPolicy,
      ...(value.petPolicy || {}),
    },
  };
}

export function buildPropertyPayload(form) {
  const petAllowed =
    typeof form.petPolicy.petAllowed === 'boolean' ? form.petPolicy.petAllowed : null;
  return {
    region: {
      sidoCode: form.region.sido,
      sidoName: form.region.sidoName,
      sigunguCode: form.region.gugun,
      sigunguName: form.region.gugunName,
      dongCode: form.region.dong,
      dongName: form.region.dongName,
    },
    title: trim(form.title),
    description: trim(form.description),
    propertyType: form.propertyType,
    tradeType: form.tradeType,
    sold: Boolean(form.sold),
    address: trim(form.address),
    addressDetail: trim(form.addressDetail),
    latitude: numberOrNull(form.latitude),
    longitude: numberOrNull(form.longitude),
    depositAmount: integerOrNull(form.depositAmount),
    monthlyRent: integerOrNull(form.monthlyRent),
    saleAmount: integerOrNull(form.saleAmount),
    maintenanceFee: integerOrNull(form.maintenanceFee),
    areaM2: numberOrNull(form.areaM2),
    floor: integerOrNull(form.floor),
    totalFloors: integerOrNull(form.totalFloors),
    roomCount: integerOrNull(form.roomCount),
    bathroomCount: integerOrNull(form.bathroomCount),
    availableFrom: trim(form.availableFrom),
    images: form.images
      .map((imageUrl) => trim(imageUrl))
      .filter(Boolean)
      .map((imageUrl, index) => ({ imageUrl, imageType: 'GENERAL', sortOrder: index })),
    petPolicy: {
      petAllowed,
      allowedPetTypes: petAllowed === true ? [...(form.petPolicy.allowedPetTypes || [])] : [],
      maxPetSize: petAllowed === true ? form.petPolicy.maxPetSize || 'ANY' : null,
      maxPetCount:
        petAllowed === true
          ? integerOrNull(form.petPolicy.maxPetCount)
          : petAllowed === false
            ? 0
            : null,
      extraDeposit:
        petAllowed === true
          ? integerOrNull(form.petPolicy.extraDeposit)
          : petAllowed === false
            ? 0
            : null,
      hasElevator: booleanOrNull(form.petPolicy.hasElevator),
      hasSafetyGate: booleanOrNull(form.petPolicy.hasSafetyGate),
      hasNonSlipFloor: booleanOrNull(form.petPolicy.hasNonSlipFloor),
      hasBalconySafety: booleanOrNull(form.petPolicy.hasBalconySafety),
      hasPetWashStation: booleanOrNull(form.petPolicy.hasPetWashStation),
      hasSoundproofing: booleanOrNull(form.petPolicy.hasSoundproofing),
      note: trim(form.petPolicy.note),
    },
  };
}

export function propertyTypeLabel(value) {
  return PROPERTY_TYPE_OPTIONS.find((option) => option.value === value)?.label || value || '-';
}

export function propertyTradeLabel(property) {
  if (property.tradeType === 'SALE') {
    return `매매 ${formatKrw(property.saleAmount)}`;
  }
  if (property.tradeType === 'JEONSE') {
    return `전세 ${formatKrw(property.depositAmount)}`;
  }
  return `월세 ${formatKrw(property.depositAmount)} / ${formatKrw(property.monthlyRent)}`;
}

export function propertyStatusLabel(status) {
  return PROPERTY_STATUS_LABELS[status] || status || '-';
}

function trim(value) {
  return typeof value === 'string' ? value.trim() : value;
}

function integerOrNull(value) {
  if (value === '' || value === null || value === undefined) {
    return null;
  }
  const parsed = Number.parseInt(value, 10);
  return Number.isNaN(parsed) ? null : parsed;
}

function numberOrNull(value) {
  if (value === '' || value === null || value === undefined) {
    return null;
  }
  const parsed = Number(value);
  return Number.isNaN(parsed) ? null : parsed;
}

function booleanOrNull(value) {
  return typeof value === 'boolean' ? value : null;
}
