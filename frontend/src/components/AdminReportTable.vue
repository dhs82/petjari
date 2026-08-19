<template>
  <section aria-label="관리자 신고 목록">
    <div v-if="loading && !reports.length" class="admin-reports-empty">
      신고 목록을 불러오는 중입니다.
    </div>

    <div v-else-if="!reports.length" class="admin-reports-empty">조건에 맞는 신고가 없습니다.</div>

    <div v-else class="admin-reports-table-scroll">
      <table class="board-table adm-table admin-reports-table">
        <caption>
          관리자 신고 목록. 상태와 처리 메모를 저장하면 신고 처리 상태가 변경됩니다.
        </caption>
        <thead>
          <tr>
            <th scope="col">신고 대상</th>
            <th scope="col">신고자</th>
            <th scope="col">신고 내용</th>
            <th scope="col">현재 상태</th>
            <th scope="col">처리</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="report in reports" :key="report.id">
            <td>
              <div class="admin-report-target">
                <strong>{{ targetLabel(report) }}</strong>
                <span>{{ report.propertyTitle || '대상 정보 없음' }}</span>
                <small v-if="report.reviewExcerpt">후기: {{ report.reviewExcerpt }}</small>
              </div>
            </td>
            <td>
              <strong>{{ report.reporterName || '-' }}</strong>
              <span class="admin-reports-muted">{{ report.reporterEmail || '-' }}</span>
            </td>
            <td>
              <span class="admin-report-type">{{ reportTypeLabel(report.reportType) }}</span>
              <p>{{ report.reason }}</p>
              <span class="admin-reports-muted">접수: {{ formatDate(report.createdAt) }}</span>
            </td>
            <td>
              <span class="admin-report-status" :class="statusClass(report.status)">
                {{ reportStatusLabel(report.status) }}
              </span>
              <span v-if="report.resultMessage" class="admin-reports-muted">
                {{ report.resultMessage }}
              </span>
              <span v-if="report.handledByName" class="admin-reports-muted">
                처리자: {{ report.handledByName }}
              </span>
            </td>
            <td>
              <div class="admin-report-editor">
                <label :for="`report-status-${report.id}`" class="visually-hidden">
                  {{ targetLabel(report) }} 신고 상태
                </label>
                <select
                  :id="`report-status-${report.id}`"
                  :value="drafts[report.id].status"
                  class="form-select form-select-sm"
                  @change="
                    $emit('update-draft', {
                      reportId: report.id,
                      field: 'status',
                      value: $event.target.value,
                    })
                  "
                >
                  <option
                    v-for="option in reportStatusOptions"
                    :key="option.value"
                    :value="option.value"
                  >
                    {{ option.label }}
                  </option>
                </select>
                <label :for="`report-message-${report.id}`" class="visually-hidden">
                  {{ targetLabel(report) }} 신고 처리 메모
                </label>
                <textarea
                  :id="`report-message-${report.id}`"
                  :value="drafts[report.id].resultMessage"
                  class="form-control form-control-sm"
                  rows="3"
                  maxlength="1000"
                  placeholder="처리 결과 메모"
                  @input="
                    $emit('update-draft', {
                      reportId: report.id,
                      field: 'resultMessage',
                      value: $event.target.value,
                    })
                  "
                ></textarea>
                <button
                  type="button"
                  class="tbl-btn primary"
                  :disabled="isBusy(report.id)"
                  @click="$emit('update-status', report)"
                >
                  저장
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup>
import { REPORT_STATUS_OPTIONS, reportStatusLabel, reportTypeLabel } from '../utils/report-admin';

const props = defineProps({
  reports: { type: Array, required: true },
  drafts: { type: Object, required: true },
  busyIds: { type: Object, required: true },
  loading: { type: Boolean, default: false },
});

defineEmits(['update-status', 'update-draft']);

const reportStatusOptions = REPORT_STATUS_OPTIONS;

function isBusy(reportId) {
  return props.busyIds.has(reportId);
}

function targetLabel(report) {
  return report.reviewId ? '후기 신고' : '매물 신고';
}

function formatDate(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '-';
}

function statusClass(status) {
  return {
    'admin-report-status--received': status === 'RECEIVED',
    'admin-report-status--reviewing': status === 'REVIEWING',
    'admin-report-status--resolved': status === 'RESOLVED',
    'admin-report-status--rejected': status === 'REJECTED',
  };
}
</script>

<style scoped>
.admin-reports-empty {
  padding: 2rem;
  color: #888;
  text-align: center;
  border-top: 2px solid #333;
  border-bottom: 1px solid #eee;
}

.admin-reports-table-scroll {
  overflow-x: auto;
}

.admin-reports-table {
  min-width: 980px;
}

.admin-reports-table caption {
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

.admin-reports-muted {
  color: #888;
  font-size: 12px;
}

.admin-report-target strong,
.admin-report-target span,
.admin-report-target small,
.admin-reports-muted {
  display: block;
}

.admin-report-target {
  min-width: 13rem;
}

.admin-report-target strong {
  color: #222;
}

.admin-report-target small {
  max-width: 22rem;
  color: #999;
  font-size: 12px;
}

.admin-report-type {
  display: inline-flex;
  margin-bottom: 0.35rem;
  color: #2f7d5c;
  font-size: 0.78rem;
  font-weight: 800;
}

.admin-reports-table p {
  max-width: 28rem;
  margin: 0 0 0.35rem;
  white-space: pre-wrap;
}

.admin-report-status {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 600;
  background: #eef0f2;
  color: #666;
}

.admin-report-status--received {
  background: #fff3e0;
  color: #c77700;
}

.admin-report-status--reviewing {
  background: #e8f0fd;
  color: #2f7d5c;
}

.admin-report-status--resolved {
  background: #e6f4ec;
  color: #1f9254;
}

.admin-report-status--rejected {
  background: #fdecea;
  color: #d6452c;
}

.admin-report-editor {
  min-width: 16rem;
  display: grid;
  gap: 0.45rem;
}

.admin-report-editor .form-select,
.admin-report-editor .form-control {
  border-color: #d9dce1;
  border-radius: 5px;
  font-size: 12px;
}
</style>
