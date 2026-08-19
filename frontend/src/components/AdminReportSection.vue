<template>
  <div class="admin-report-section">
    <AlertMessage :message="message" :type="messageType" />

    <div v-if="!isAllowed" class="admin-report-section__panel" role="status" aria-live="polite">
      <h3>접근 권한이 없습니다.</h3>
      <p>관리자 계정에서만 신고 목록과 처리 상태를 관리할 수 있습니다.</p>
    </div>

    <template v-else>
      <AdminReportControls
        v-model:status-filter="statusFilter"
        :loading="loading"
        :status-stats="statusStats"
        :report-status-options="reportStatusOptions"
        :visible-count="visibleReports.length"
        :total-count="reports.length"
        @refresh="loadReports"
      />

      <AdminReportTable
        :reports="visibleReports"
        :drafts="drafts"
        :busy-ids="busyIds"
        :loading="loading"
        @update-status="updateStatus"
        @update-draft="updateDraft"
      />
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { apiFetch } from '../api';
import AdminReportControls from './AdminReportControls.vue';
import AdminReportTable from './AdminReportTable.vue';
import AlertMessage from './AlertMessage.vue';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';
import { REPORT_STATUS_OPTIONS } from '../utils/report-admin';

const reports = ref([]);
const statusFilter = ref('ALL');
const loading = ref(false);
const message = ref('');
const messageType = ref('error');
const drafts = reactive({});
const busyIds = ref(new Set());
const reportStatusOptions = REPORT_STATUS_OPTIONS;
const isAllowed = computed(() => isAdmin(auth.user));

const visibleReports = computed(() =>
  statusFilter.value === 'ALL'
    ? reports.value
    : reports.value.filter((report) => report.status === statusFilter.value)
);

const statusStats = computed(() =>
  reportStatusOptions.map((option) => ({
    ...option,
    count: reports.value.filter((report) => report.status === option.value).length,
  }))
);

function resetDraft(report) {
  drafts[report.id] = {
    status: report.status,
    resultMessage: report.resultMessage || '',
  };
}

function updateDraft({ reportId, field, value }) {
  if (!drafts[reportId]) {
    return;
  }
  drafts[reportId][field] = value;
}

function setBusy(reportId, value) {
  const next = new Set(busyIds.value);
  if (value) {
    next.add(reportId);
  } else {
    next.delete(reportId);
  }
  busyIds.value = next;
}

async function loadReports() {
  loading.value = true;
  message.value = '';
  try {
    reports.value = await apiFetch('/admin/reports');
    reports.value.forEach(resetDraft);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    loading.value = false;
  }
}

async function updateStatus(report) {
  const draft = drafts[report.id];
  setBusy(report.id, true);
  message.value = '';
  try {
    await apiFetch(`/admin/reports/${report.id}/status`, {
      method: 'PUT',
      body: JSON.stringify(draft),
    });
    report.status = draft.status;
    report.resultMessage = draft.resultMessage;
    report.handledByName = auth.user?.name || report.handledByName;
    report.handledAt = new Date().toISOString();
    messageType.value = 'success';
    message.value = '신고 상태를 변경했습니다.';
    resetDraft(report);
  } catch (error) {
    messageType.value = 'error';
    message.value = error.message;
  } finally {
    setBusy(report.id, false);
  }
}

onMounted(() => {
  if (isAllowed.value) {
    loadReports();
  }
});
</script>

<style scoped>
.admin-report-section {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}

.admin-report-section__panel {
  padding: 1rem;
  border: 1px solid rgba(33, 60, 51, 0.14);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.08);
}
</style>
