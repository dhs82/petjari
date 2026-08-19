<template>
  <section aria-label="관리자 매물 목록">
    <div v-if="loading && !properties.length" class="admin-properties-empty">
      매물 목록을 불러오는 중입니다.
    </div>

    <div v-else-if="!properties.length" class="admin-properties-empty">
      조건에 맞는 매물이 없습니다.
    </div>

    <div v-else class="admin-properties-table-scroll">
      <table class="board-table adm-table admin-properties-table">
        <caption>
          관리자 매물 목록. 상태 선택 후 저장하면 게시 상태가 변경됩니다.
        </caption>
        <thead>
          <tr>
            <th scope="col">매물</th>
            <th scope="col">등록자</th>
            <th scope="col">거래</th>
            <th scope="col">현재 상태</th>
            <th scope="col">상태 변경</th>
            <th scope="col">삭제</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="property in properties" :key="property.id">
            <td>
              <div class="admin-property-main">
                <div class="admin-property-main__thumb">
                  <img
                    v-if="property.thumbnailUrl"
                    :src="property.thumbnailUrl"
                    :alt="`${property.title} 대표 이미지`"
                  />
                  <span v-else aria-hidden="true">PETJARI</span>
                </div>
                <div>
                  <strong>{{ property.title }}</strong>
                  <span>{{ property.address || '-' }}</span>
                  <small>{{ property.regionName || '-' }}</small>
                </div>
              </div>
            </td>
            <td>
              <strong>{{ property.agentName || '-' }}</strong>
              <span class="admin-properties-muted">{{ property.agentEmail || '-' }}</span>
            </td>
            <td>{{ propertyTradeLabel(property) }}</td>
            <td>
              <span class="admin-status-pill" :class="statusClass(property.status)">
                {{ propertyStatusLabel(property.status) }}
              </span>
              <span v-if="property.rejectionReason" class="admin-properties-muted">
                {{ property.rejectionReason }}
              </span>
            </td>
            <td>
              <div class="admin-status-editor">
                <label :for="`status-${property.id}`" class="visually-hidden">
                  {{ property.title }} 상태
                </label>
                <select
                  :id="`status-${property.id}`"
                  :value="drafts[property.id].status"
                  class="form-select form-select-sm"
                  @change="
                    $emit('update-draft', {
                      propertyId: property.id,
                      field: 'status',
                      value: $event.target.value,
                    })
                  "
                >
                  <option
                    v-for="option in propertyStatusOptions"
                    :key="option.value"
                    :value="option.value"
                  >
                    {{ option.label }}
                  </option>
                </select>
                <label :for="`reason-${property.id}`" class="visually-hidden">
                  {{ property.title }} 반려 사유
                </label>
                <input
                  :id="`reason-${property.id}`"
                  :value="drafts[property.id].rejectionReason"
                  class="form-control form-control-sm"
                  :disabled="drafts[property.id].status !== 'REJECTED'"
                  placeholder="반려 사유"
                  @input="
                    $emit('update-draft', {
                      propertyId: property.id,
                      field: 'rejectionReason',
                      value: $event.target.value.trim(),
                    })
                  "
                />
                <button
                  type="button"
                  class="tbl-btn primary"
                  :disabled="isBusy(property.id)"
                  @click="$emit('update-status', property)"
                >
                  저장
                </button>
              </div>
            </td>
            <td>
              <button
                type="button"
                class="tbl-btn danger"
                :disabled="isBusy(property.id)"
                @click="$emit('force-delete', property)"
              >
                강제 삭제
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup>
import {
  PROPERTY_STATUS_OPTIONS,
  propertyStatusLabel,
  propertyTradeLabel,
} from '../utils/property-form';

const props = defineProps({
  properties: { type: Array, required: true },
  drafts: { type: Object, required: true },
  busyIds: { type: Object, required: true },
  loading: { type: Boolean, default: false },
});

defineEmits(['update-status', 'force-delete', 'update-draft']);

const propertyStatusOptions = PROPERTY_STATUS_OPTIONS;

function isBusy(propertyId) {
  return props.busyIds.has(propertyId);
}

function statusClass(status) {
  return {
    'admin-status-pill--pending': status === 'PENDING',
    'admin-status-pill--active': status === 'ACTIVE',
    'admin-status-pill--rejected': status === 'REJECTED',
  };
}
</script>

<style scoped>
.admin-properties-empty {
  padding: 2rem;
  color: #888;
  text-align: center;
  border-top: 2px solid #333;
  border-bottom: 1px solid #eee;
}

.admin-properties-table-scroll {
  overflow-x: auto;
}

.admin-properties-table {
  min-width: 980px;
}

.admin-properties-table caption {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

.admin-properties-muted {
  color: #888;
  font-size: 12px;
}

.admin-property-main {
  display: grid;
  grid-template-columns: 66px minmax(14rem, 1fr);
  gap: 12px;
  align-items: center;
  text-align: left;
}

.admin-property-main__thumb {
  width: 66px;
  height: 50px;
  border-radius: 6px;
  overflow: hidden;
  background: #e8eef8;
  display: grid;
  place-items: center;
  color: #2f7d5c;
  font-size: 11px;
  font-weight: 800;
}

.admin-property-main__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.admin-property-main span,
.admin-property-main small,
.admin-properties-muted {
  display: block;
}

.admin-property-main strong {
  color: #222;
}

.admin-property-main span {
  margin-top: 4px;
  color: #777;
  font-size: 12px;
}

.admin-property-main small {
  margin-top: 2px;
  color: #999;
  font-size: 12px;
}

.admin-status-pill {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 12px;
  background: #eef0f2;
  color: #666;
  font-size: 12px;
  font-weight: 600;
}

.admin-status-pill--pending {
  background: #fff3e0;
  color: #c77700;
}

.admin-status-pill--active {
  background: #e8f0fd;
  color: #2f7d5c;
}

.admin-status-pill--rejected {
  background: #fdecea;
  color: #d6452c;
}

.admin-status-editor {
  display: grid;
  grid-template-columns: minmax(110px, 0.7fr) minmax(150px, 1fr) auto;
  gap: 6px;
  min-width: 340px;
}

.admin-status-editor .form-select,
.admin-status-editor .form-control {
  height: 31px;
  min-height: 31px;
  border-color: #d9dce1;
  border-radius: 5px;
  font-size: 12px;
}

.admin-status-editor .tbl-btn,
td > .tbl-btn {
  white-space: nowrap;
}

.tbl-btn:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

@media (max-width: 768px) {
  .admin-status-editor {
    grid-template-columns: 1fr;
    min-width: 180px;
  }

  .admin-properties-table thead th:nth-child(6) {
    display: table-cell;
  }
}
</style>
