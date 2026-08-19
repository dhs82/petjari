<template>
  <section class="page-hero board-hero" aria-labelledby="admin-properties-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <rect x="34" y="60" width="60" height="100" stroke="rgba(255,255,255,0.2)" stroke-width="6" />
      <rect
        x="106"
        y="40"
        width="60"
        height="120"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="6"
      />
      <line
        x1="50"
        y1="84"
        x2="78"
        y2="84"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="50"
        y1="110"
        x2="78"
        y2="110"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="122"
        y1="70"
        x2="150"
        y2="70"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="5"
        stroke-linecap="round"
      />
      <line
        x1="122"
        y1="96"
        x2="150"
        y2="96"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="5"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">ADMIN</p>
      <h2 id="admin-properties-title" class="page-hero-title">매물 상태 및 신고 처리</h2>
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
        <span>관리자 페이지</span>
        <span class="bc-sep">›</span>
        <span class="bc-current">매물 상태 및 신고 처리</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="board-inner">
      <div v-if="!isAllowed" class="pp-card" role="status" aria-live="polite">
        <h3 class="pp-card-title">접근 권한이 없습니다.</h3>
        <p class="reg-access-note">관리자 계정에서만 매물 상태와 신고를 관리할 수 있습니다.</p>
      </div>

      <template v-else>
        <div class="admin-tabs" role="tablist" aria-label="관리자 작업 선택">
          <button
            v-for="tab in tabs"
            :id="`admin-tab-${tab.value}`"
            :key="tab.value"
            type="button"
            role="tab"
            class="admin-tab"
            :class="{ 'is-active': activeTab === tab.value }"
            :aria-selected="activeTab === tab.value"
            :tabindex="activeTab === tab.value ? 0 : -1"
            :aria-controls="`admin-panel-${tab.value}`"
            @click="activeTab = tab.value"
            @keydown="onTabKeydown"
          >
            {{ tab.label }}
          </button>
        </div>

        <section
          v-show="activeTab === 'properties'"
          id="admin-panel-properties"
          role="tabpanel"
          aria-labelledby="admin-tab-properties"
          tabindex="0"
        >
          <p v-if="message" class="reg-access-note" role="alert" :style="{ color: messageColor }">
            {{ message }}
          </p>

          <AdminPropertyControls
            v-model:status-filter="statusFilter"
            :loading="loading"
            :status-stats="statusStats"
            :property-status-options="propertyStatusOptions"
            :visible-count="visibleProperties.length"
            :total-count="properties.length"
            @refresh="loadProperties"
          />

          <AdminPropertyTable
            :properties="visibleProperties"
            :drafts="drafts"
            :busy-ids="busyIds"
            :loading="loading"
            @update-status="updateStatus"
            @force-delete="forceDelete"
            @update-draft="updateDraft"
          />
        </section>

        <section
          v-show="activeTab === 'reports'"
          id="admin-panel-reports"
          role="tabpanel"
          aria-labelledby="admin-tab-reports"
          tabindex="0"
        >
          <AdminReportSection />
        </section>
      </template>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { apiFetch } from '../api';
import AdminPropertyControls from '../components/AdminPropertyControls.vue';
import AdminPropertyTable from '../components/AdminPropertyTable.vue';
import AdminReportSection from '../components/AdminReportSection.vue';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';
import { PROPERTY_STATUS_OPTIONS } from '../utils/property-form';

const tabs = [
  { value: 'properties', label: '매물 상태 관리' },
  { value: 'reports', label: '신고 처리' },
];
const activeTab = ref('properties');

const properties = ref([]);
const statusFilter = ref('ALL');
const loading = ref(false);
const message = ref('');
const messageType = ref('error');
const drafts = reactive({});
const busyIds = ref(new Set());
const propertyStatusOptions = PROPERTY_STATUS_OPTIONS;
const isAllowed = computed(() => isAdmin(auth.user));
const messageColor = computed(() => (messageType.value === 'success' ? '#2f6f4f' : '#c0392b'));

const visibleProperties = computed(() =>
  statusFilter.value === 'ALL'
    ? properties.value
    : properties.value.filter((property) => property.status === statusFilter.value)
);

const statusStats = computed(() =>
  propertyStatusOptions.map((option) => ({
    ...option,
    count: properties.value.filter((property) => property.status === option.value).length,
  }))
);

function onTabKeydown(event) {
  const currentIndex = tabs.findIndex((tab) => tab.value === activeTab.value);
  let nextIndex = null;
  if (event.key === 'ArrowRight' || event.key === 'ArrowDown') {
    nextIndex = (currentIndex + 1) % tabs.length;
  } else if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') {
    nextIndex = (currentIndex - 1 + tabs.length) % tabs.length;
  } else if (event.key === 'Home') {
    nextIndex = 0;
  } else if (event.key === 'End') {
    nextIndex = tabs.length - 1;
  }
  if (nextIndex === null) {
    return;
  }
  event.preventDefault();
  activeTab.value = tabs[nextIndex].value;
  document.getElementById(`admin-tab-${tabs[nextIndex].value}`)?.focus();
}

function resetDraft(property) {
  drafts[property.id] = {
    status: property.status,
    rejectionReason: property.rejectionReason || '',
  };
}

function updateDraft({ propertyId, field, value }) {
  if (!drafts[propertyId]) {
    return;
  }
  drafts[propertyId][field] = value;
}

function setBusy(propertyId, value) {
  const next = new Set(busyIds.value);
  if (value) {
    next.add(propertyId);
  } else {
    next.delete(propertyId);
  }
  busyIds.value = next;
}

async function loadProperties() {
  loading.value = true;
  message.value = '';
  try {
    properties.value = await apiFetch('/admin/properties');
    properties.value.forEach(resetDraft);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    loading.value = false;
  }
}

async function updateStatus(property) {
  const draft = drafts[property.id];
  setBusy(property.id, true);
  message.value = '';
  try {
    await apiFetch(`/admin/properties/${property.id}/status`, {
      method: 'PUT',
      body: JSON.stringify(draft),
    });
    property.status = draft.status;
    property.rejectionReason = draft.status === 'REJECTED' ? draft.rejectionReason : '';
    messageType.value = 'success';
    message.value = '매물 상태를 변경했습니다.';
    resetDraft(property);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    setBusy(property.id, false);
  }
}

async function forceDelete(property) {
  if (!confirm(`"${property.title}" 매물을 강제 삭제하시겠습니까?`)) {
    return;
  }
  setBusy(property.id, true);
  message.value = '';
  try {
    await apiFetch(`/admin/properties/${property.id}`, { method: 'DELETE' });
    properties.value = properties.value.filter((item) => item.id !== property.id);
    delete drafts[property.id];
    messageType.value = 'success';
    message.value = '매물을 강제 삭제했습니다.';
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    setBusy(property.id, false);
  }
}

onMounted(() => {
  if (isAllowed.value) {
    loadProperties();
  }
});
</script>

<style scoped>
.admin-tabs {
  display: flex;
  gap: 0.5rem;
  margin-bottom: 1.25rem;
  border-bottom: 2px solid rgba(33, 60, 51, 0.12);
}

.admin-tab {
  appearance: none;
  border: none;
  background: transparent;
  padding: 0.7rem 1.1rem;
  font-size: 1rem;
  font-weight: 600;
  color: #5a6a63;
  cursor: pointer;
  border-bottom: 3px solid transparent;
  margin-bottom: -2px;
  border-radius: 8px 8px 0 0;
}

.admin-tab:hover {
  color: #2f7d5c;
  background: rgba(47, 125, 92, 0.06);
}

.admin-tab.is-active {
  color: #2f7d5c;
  border-bottom-color: #2f7d5c;
}

.admin-tab:focus-visible {
  outline: 2px solid #2f7d5c;
  outline-offset: 2px;
}
</style>
