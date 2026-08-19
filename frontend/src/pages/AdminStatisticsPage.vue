<template>
  <section class="page-hero board-hero" aria-labelledby="admin-statistics-title">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M34 142h132"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <path
        d="M48 132V88"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <path
        d="M82 132V68"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <path
        d="M116 132V98"
        stroke="rgba(255,255,255,0.2)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <path
        d="M150 132V54"
        stroke="rgba(255,255,255,0.16)"
        stroke-width="10"
        stroke-linecap="round"
      />
      <path
        d="M42 74c28 20 52 22 76-12 16-22 30-26 46-18"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">ADMIN</p>
      <h2 id="admin-statistics-title" class="page-hero-title">운영 통계</h2>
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
        <span class="bc-current">운영 통계</span>
      </div>
    </div>
  </section>

  <main class="board">
    <div class="board-inner">
      <div v-if="!isAllowed" class="pp-card" role="status" aria-live="polite">
        <h3 class="pp-card-title">접근 권한이 없습니다.</h3>
        <p class="reg-access-note">관리자 계정에서만 운영 통계를 확인할 수 있습니다.</p>
      </div>

      <template v-else>
        <div class="board-toolbar stats-toolbar">
          <p class="board-total" role="status" aria-live="polite">
            기준 시각 <strong>{{ generatedAtLabel }}</strong>
            <span v-if="loading"> · 불러오는 중…</span>
          </p>
          <button
            type="button"
            class="btn-write stats-refresh"
            :disabled="loading"
            @click="loadDashboard"
          >
            <svg
              viewBox="0 0 24 24"
              width="17"
              height="17"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              aria-hidden="true"
            >
              <path d="M21 12a9 9 0 0 1-15.4 6.3"></path>
              <path d="M3 12a9 9 0 0 1 15.4-6.3"></path>
              <path d="M18 3v5h-5"></path>
              <path d="M6 21v-5h5"></path>
            </svg>
            {{ loading ? '갱신 중' : '새로고침' }}
          </button>
        </div>

        <p v-if="message" class="reg-access-note" role="alert">{{ message }}</p>

        <div v-if="loading && !dashboard" class="pp-card" role="status" aria-live="polite">
          <h3 class="pp-card-title">통계를 불러오는 중입니다.</h3>
          <p class="reg-access-note">
            회원, 매물, 신고, 반려생활 적합도 데이터를 집계하고 있습니다.
          </p>
        </div>

        <template v-if="dashboard">
          <section class="adm-summary stats-kpis" aria-label="핵심 운영 지표">
            <AdminMetricCard
              v-for="metric in metricCards"
              :key="metric.label"
              :label="metric.label"
              :value="metric.value"
              :unit="metric.unit"
              :caption="metric.caption"
              :tone="metric.tone"
            />
          </section>

          <AdminTrendChart :points="dashboard.activityTrend" />

          <section class="stats-queue" aria-labelledby="stats-queue-title">
            <div class="stats-section-head">
              <h3 id="stats-queue-title">운영 처리 큐</h3>
              <p>승인, 신고, 집주인 제안, 반려 매물의 현재 처리량입니다.</p>
            </div>
            <div class="stats-queue-grid">
              <article
                v-for="metric in dashboard.queueMetrics"
                :key="metric.key"
                class="stats-queue-card"
              >
                <p>{{ metric.label }}</p>
                <strong>{{ metric.count.toLocaleString() }}<span>건</span></strong>
                <em>{{ queueMeta(metric) }}</em>
              </article>
            </div>
          </section>

          <section class="stats-chart-grid" aria-label="운영 분포 차트">
            <AdminDonutChart
              title="회원 구성"
              eyebrow="Users"
              :items="dashboard.userRoles"
              unit="명"
            />
            <AdminDonutChart
              title="회원 상태"
              eyebrow="User Status"
              :items="dashboard.userStatuses"
              unit="명"
            />
            <AdminDonutChart
              title="매물 상태"
              eyebrow="Properties"
              :items="dashboard.propertyStatuses"
            />
            <AdminDonutChart
              title="신고 처리 상태"
              eyebrow="Reports"
              :items="dashboard.reportStatuses"
            />
            <AdminDonutChart title="제안 상태" eyebrow="Offers" :items="dashboard.offerStatuses" />
            <AdminBarChart
              title="매물 유형"
              eyebrow="Property Type"
              :items="dashboard.propertyTypes"
            />
            <AdminBarChart title="거래 유형" eyebrow="Trade Type" :items="dashboard.tradeTypes" />
            <AdminBarChart
              title="신고 유형 Top 8"
              eyebrow="Report Type"
              :items="dashboard.reportTypes"
            />
            <AdminBarChart
              title="펫자리 적합도 분포"
              eyebrow="Pet-fit Score"
              :items="dashboard.petFitScoreDistribution"
            />
            <AdminBarChart
              title="데이터 품질 커버리지"
              eyebrow="Data Coverage"
              :items="dashboard.petFitCoverage"
            />
          </section>

          <section class="stats-rank-grid" aria-label="운영 랭킹">
            <article class="pp-card stats-rank-card">
              <h3 class="pp-card-title">지역별 매물 현황</h3>
              <div class="stats-table-wrap">
                <table class="board-table adm-table stats-table">
                  <caption class="visually-hidden">
                    지역별 매물 수, 게시 중 매물 수, 평균 펫자리 적합도
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">지역</th>
                      <th scope="col">전체</th>
                      <th scope="col">게시 중</th>
                      <th scope="col">평균 점수</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-if="!dashboard.topRegions.length">
                      <td colspan="4">표시할 지역 데이터가 없습니다.</td>
                    </tr>
                    <tr v-for="region in dashboard.topRegions" :key="region.regionName">
                      <td class="stats-table__name">{{ region.regionName || '-' }}</td>
                      <td>{{ region.propertyCount.toLocaleString() }}</td>
                      <td>
                        <span class="stats-inline-bar">
                          <span
                            :style="{
                              width: `${percent(region.activeCount, region.propertyCount)}%`,
                            }"
                          ></span>
                        </span>
                        {{ region.activeCount.toLocaleString() }}
                      </td>
                      <td>{{ region.averagePetFitScore.toFixed(1) }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </article>

            <article class="pp-card stats-rank-card">
              <h3 class="pp-card-title">중개사별 매물 처리</h3>
              <div class="stats-table-wrap">
                <table class="board-table adm-table stats-table">
                  <caption class="visually-hidden">
                    중개사별 전체 매물, 게시 중, 상태 보류, 반려 매물 수
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">중개사</th>
                      <th scope="col">전체</th>
                      <th scope="col">게시 중</th>
                      <th scope="col">대기</th>
                      <th scope="col">반려</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-if="!dashboard.topAgents.length">
                      <td colspan="5">표시할 중개사 데이터가 없습니다.</td>
                    </tr>
                    <tr v-for="agent in dashboard.topAgents" :key="agent.agentEmail">
                      <td class="stats-table__name">
                        <strong>{{ agent.agentName || '-' }}</strong>
                        <span>{{ agent.agentEmail }}</span>
                      </td>
                      <td>{{ agent.totalProperties.toLocaleString() }}</td>
                      <td>{{ agent.activeProperties.toLocaleString() }}</td>
                      <td>{{ agent.pendingProperties.toLocaleString() }}</td>
                      <td>{{ agent.rejectedProperties.toLocaleString() }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </article>
          </section>
        </template>
      </template>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { apiFetch } from '../api';
import AdminBarChart from '../components/AdminBarChart.vue';
import AdminDonutChart from '../components/AdminDonutChart.vue';
import AdminMetricCard from '../components/AdminMetricCard.vue';
import AdminTrendChart from '../components/AdminTrendChart.vue';
import { auth } from '../stores/auth';
import { isAdmin } from '../utils/auth-role';

const dashboard = ref(null);
const loading = ref(false);
const message = ref('');
const isAllowed = computed(() => isAdmin(auth.user));
const kpis = computed(() => dashboard.value?.kpis || {});

const generatedAtLabel = computed(() => {
  if (!dashboard.value?.generatedAt) {
    return '-';
  }
  return dashboard.value.generatedAt.replace('T', ' ').slice(0, 16);
});

const metricCards = computed(() => [
  {
    label: '전체 회원',
    value: kpis.value.totalUsers || 0,
    unit: '명',
    caption: `활성 ${formatNumber(kpis.value.activeUsers)}명 · 중개사 ${formatNumber(kpis.value.agentUsers)}명`,
    tone: 'accent',
  },
  {
    label: '게시 중 매물',
    value: kpis.value.activeProperties || 0,
    unit: '건',
    caption: `전체 ${formatNumber(kpis.value.totalProperties)}건 중 현재 노출`,
    tone: 'good',
  },
  {
    label: '상태 보류',
    value: kpis.value.pendingProperties || 0,
    unit: '건',
    caption: '운영상 게시를 보류한 매물',
    tone: Number(kpis.value.pendingProperties || 0) > 0 ? 'warn' : 'default',
  },
  {
    label: '미처리 신고',
    value: kpis.value.openReports || 0,
    unit: '건',
    caption: `처리율 ${formatPercent(kpis.value.reportResolutionRate)}`,
    tone: Number(kpis.value.openReports || 0) > 0 ? 'danger' : 'default',
  },
  {
    label: '펫자리 평균 적합도',
    value: kpis.value.averagePetFitScore || 0,
    unit: '점',
    caption: `점수 산정 매물 ${formatNumber(kpis.value.scoredProperties)}건`,
    tone: 'accent',
  },
  {
    label: '펫자리 적합도 커버리지',
    value: kpis.value.petFitCoverageRate || 0,
    unit: '%',
    caption: '전체 매물 중 점수 산정 완료 비율',
    tone: Number(kpis.value.petFitCoverageRate || 0) >= 70 ? 'good' : 'warn',
  },
  {
    label: '제안 선택률',
    value: kpis.value.offerSelectionRate || 0,
    unit: '%',
    caption: `선택 ${formatNumber(kpis.value.selectedOffers)}건 / 전체 ${formatNumber(kpis.value.totalOffers)}건`,
    tone: 'accent',
  },
  {
    label: '반려 매물',
    value: kpis.value.rejectedProperties || 0,
    unit: '건',
    caption: '보완 안내와 재등록 관리가 필요한 매물',
    tone: 'warn',
  },
]);

async function loadDashboard() {
  loading.value = true;
  message.value = '';
  try {
    dashboard.value = await apiFetch('/admin/statistics');
  } catch (error) {
    message.value = error.message;
  } finally {
    loading.value = false;
  }
}

function queueMeta(metric) {
  if (metric.key === 'openReports' && Number(metric.value || 0) > 0) {
    return `평균 ${metric.value.toFixed(1)}일 경과`;
  }
  return metric.unit || '건';
}

function percent(count, total) {
  return total > 0 ? Math.min(100, Math.max(0, (count / total) * 100)) : 0;
}

function formatNumber(value) {
  return Number(value || 0).toLocaleString();
}

function formatPercent(value) {
  return `${Number(value || 0).toFixed(1)}%`;
}

onMounted(() => {
  if (isAllowed.value) {
    loadDashboard();
  }
});
</script>

<style scoped>
.stats-toolbar {
  align-items: center;
}

.stats-refresh:disabled {
  cursor: wait;
  opacity: 0.72;
}

.stats-kpis {
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin-top: 0;
}

.stats-section-head {
  margin: 30px 0 14px;
}

.stats-section-head h3 {
  margin: 0 0 6px;
  color: #1a1a1a;
  font-size: 18px;
  font-weight: 800;
}

.stats-section-head p {
  margin: 0;
  color: #777;
  font-size: 13px;
}

.stats-queue-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.stats-queue-card {
  min-height: 122px;
  border: 1px solid #eceef1;
  border-radius: 10px;
  background: #fff;
  padding: 18px;
}

.stats-queue-card p {
  margin: 0 0 12px;
  color: #777;
  font-size: 13px;
}

.stats-queue-card strong {
  display: block;
  color: #1a1a1a;
  font-size: 28px;
  font-weight: 800;
}

.stats-queue-card strong span {
  margin-left: 2px;
  color: #999;
  font-size: 13px;
  font-weight: 500;
}

.stats-queue-card em {
  display: block;
  margin-top: 9px;
  color: #2f7d5c;
  font-size: 12px;
  font-style: normal;
  font-weight: 700;
}

.stats-chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin-top: 28px;
}

.stats-rank-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 14px;
  margin-top: 28px;
}

.stats-rank-card {
  min-width: 0;
}

.stats-table-wrap {
  overflow-x: auto;
}

.stats-table {
  min-width: 520px;
  border-top-color: #2f7d5c;
}

.stats-table th,
.stats-table td {
  padding: 13px 10px;
}

.stats-table__name {
  text-align: left !important;
  white-space: normal !important;
}

.stats-table__name strong,
.stats-table__name span {
  display: block;
}

.stats-table__name strong {
  color: #222;
  font-weight: 800;
}

.stats-table__name span {
  margin-top: 3px;
  color: #888;
  font-size: 12px;
}

.stats-inline-bar {
  display: inline-block;
  width: 58px;
  height: 8px;
  margin-right: 7px;
  overflow: hidden;
  vertical-align: middle;
  border-radius: 999px;
  background: #eef1f5;
}

.stats-inline-bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: #1f9254;
}

@media (max-width: 1024px) {
  .stats-kpis,
  .stats-queue-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .stats-chart-grid,
  .stats-rank-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 767px) {
  .stats-toolbar {
    align-items: stretch;
  }

  .stats-kpis,
  .stats-queue-grid {
    grid-template-columns: 1fr;
  }
}
</style>
