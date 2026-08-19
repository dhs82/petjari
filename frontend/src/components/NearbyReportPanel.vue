<template>
  <section v-if="report" class="pet-report" aria-labelledby="pet-report-title">
    <header class="pet-report__header">
      <div>
        <p>DB + AI PET LIFE REPORT</p>
        <h3 id="pet-report-title">{{ report.title }}</h3>
      </div>
      <dl aria-label="분석 기준">
        <div>
          <dt>지역</dt>
          <dd>{{ report.regionLabel || '-' }}</dd>
        </div>
        <div>
          <dt>반려동물</dt>
          <dd>{{ petTypeLabel }}</dd>
        </div>
        <div>
          <dt>비교 지역</dt>
          <dd>{{ report.districts.length }}개 동</dd>
        </div>
      </dl>
    </header>

    <div class="pet-report__notice">
      <strong>{{ report.topDistrict.dongName }}</strong
      >이 현재 데이터에서 {{ report.topDistrict.petLifeScore.toFixed(1) }}점으로 가장 높습니다.
      수치는 주변 선택지의 개수이며, 진료 동물·운영 시간·반려동물 출입 정책과 실제 보행 환경은 방문
      전에 확인하세요.
    </div>

    <section class="pet-report__metrics" aria-label="핵심 지표">
      <article v-for="card in report.summaryCards" :key="card.label">
        <span>{{ card.label }}</span>
        <strong
          >{{ card.value }}<small>{{ card.unit }}</small></strong
        >
        <p>{{ card.caption }}</p>
      </article>
    </section>

    <section class="pet-report__chart" aria-labelledby="pet-score-title">
      <h4 id="pet-score-title">동별 반려생활 점수</h4>
      <ul>
        <li v-for="bar in report.scoreBars" :key="bar.label">
          <div>
            <span>{{ bar.label }}</span
            ><strong>{{ bar.value.toFixed(1) }}점</strong>
          </div>
          <p aria-hidden="true"><span :style="{ width: `${bar.ratio}%` }"></span></p>
        </li>
      </ul>
    </section>

    <section class="pet-report__districts" aria-labelledby="pet-districts-title">
      <h4 id="pet-districts-title">동별 생활권 근거</h4>
      <div class="pet-report__grid">
        <article v-for="district in report.districts" :key="district.dongName">
          <header>
            <h5>{{ district.dongName }}</h5>
            <strong>{{ district.petLifeScore.toFixed(1) }}점</strong>
          </header>
          <dl>
            <div>
              <dt>동물병원</dt>
              <dd>{{ district.veterinaryCount }}곳</dd>
            </div>
            <div>
              <dt>산책 공간</dt>
              <dd>{{ district.walkingParkCount }}곳</dd>
            </div>
            <div>
              <dt>펫 서비스</dt>
              <dd>{{ district.petServiceCount }}곳</dd>
            </div>
            <div>
              <dt>생활 편의</dt>
              <dd>{{ district.dailyConvenienceCount }}곳</dd>
            </div>
            <div>
              <dt>대중교통</dt>
              <dd>{{ district.transitCount }}곳</dd>
            </div>
          </dl>
          <div class="pet-report__notes">
            <div v-if="district.reasons.length">
              <b>추천 근거</b>
              <ul>
                <li v-for="reason in district.reasons" :key="reason">{{ reason }}</li>
              </ul>
            </div>
            <div v-if="district.cautions.length">
              <b>확인 필요</b>
              <ul>
                <li v-for="caution in district.cautions" :key="caution">{{ caution }}</li>
              </ul>
            </div>
          </div>
        </article>
      </div>
    </section>

    <p v-if="report.dataNote" class="pet-report__data-note">{{ report.dataNote }}</p>
  </section>
</template>

<script setup>
import { computed } from 'vue';
import { buildNearbyReport } from '../utils/nearby-report';

const props = defineProps({ analysis: { type: Object, default: null } });
const report = computed(() => buildNearbyReport(props.analysis));
const petTypeLabel = computed(() => {
  const labels = { DOG: '강아지', CAT: '고양이', BOTH: '강아지·고양이', OTHER: '기타' };
  return labels[report.value?.petType] || report.value?.petType || '반려동물';
});
</script>

<style scoped>
.pet-report {
  display: grid;
  gap: 24px;
  color: #24312a;
}
.pet-report__header {
  display: flex;
  justify-content: space-between;
  gap: 24px;
  padding-top: 24px;
  border-top: 3px solid #2f7d5c;
}
.pet-report__header p {
  margin: 0 0 5px;
  color: #2f7d5c;
  font-size: 12px;
  font-weight: 900;
}
.pet-report h3,
.pet-report h4,
.pet-report h5 {
  margin: 0;
}
.pet-report__header dl {
  display: flex;
  gap: 8px;
  margin: 0;
}
.pet-report__header dl div {
  min-width: 104px;
  padding: 10px 12px;
  border-radius: 12px;
  background: #f1f7f3;
}
.pet-report dt {
  color: #68756d;
  font-size: 11px;
  font-weight: 700;
}
.pet-report dd {
  margin: 3px 0 0;
  font-weight: 800;
}
.pet-report__notice {
  padding: 16px 18px;
  border-left: 4px solid #e28b57;
  background: #fff8f2;
  line-height: 1.7;
}
.pet-report__metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}
.pet-report__metrics article,
.pet-report__chart,
.pet-report__grid > article {
  padding: 18px;
  border: 1px solid #dce8e0;
  border-radius: 16px;
  background: #fff;
}
.pet-report__metrics span {
  color: #68756d;
  font-size: 12px;
  font-weight: 800;
}
.pet-report__metrics strong {
  display: block;
  margin-top: 8px;
  color: #2f7d5c;
  font-size: 28px;
}
.pet-report__metrics small {
  margin-left: 3px;
  font-size: 13px;
}
.pet-report__metrics p {
  margin: 8px 0 0;
  color: #68756d;
  font-size: 12px;
}
.pet-report__chart ul {
  display: grid;
  gap: 13px;
  margin: 18px 0 0;
  padding: 0;
  list-style: none;
}
.pet-report__chart li div {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}
.pet-report__chart li p {
  height: 12px;
  margin: 6px 0 0;
  overflow: hidden;
  border-radius: 99px;
  background: #edf3ef;
}
.pet-report__chart li p span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #2f7d5c, #8abb75);
}
.pet-report__districts {
  display: grid;
  gap: 14px;
}
.pet-report__grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
}
.pet-report__grid header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}
.pet-report__grid header strong {
  color: #2f7d5c;
}
.pet-report__grid dl {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 6px;
  margin: 14px 0;
}
.pet-report__grid dl div {
  padding: 8px;
  border-radius: 8px;
  background: #f6f9f7;
}
.pet-report__notes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.pet-report__notes b {
  font-size: 12px;
}
.pet-report__notes ul {
  margin: 5px 0 0;
  padding-left: 18px;
  color: #526158;
  font-size: 12px;
  line-height: 1.6;
}
.pet-report__data-note {
  margin: 0;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f6f9f7;
  color: #68756d;
  font-size: 12px;
}
@media (max-width: 900px) {
  .pet-report__header {
    flex-direction: column;
  }
  .pet-report__metrics,
  .pet-report__grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
@media (max-width: 640px) {
  .pet-report__header dl,
  .pet-report__metrics,
  .pet-report__grid {
    display: grid;
    grid-template-columns: 1fr;
  }
  .pet-report__grid dl {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
