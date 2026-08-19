import { ref } from 'vue';
import { analyzeNewsPriceSignal, crawlNewsArticles } from '../api';

export const quickNewsPriceQuestions = [
  {
    label: '서울 강남구 역삼동',
    summary: '업무지구, 재건축, 교통 호재 중심',
    form: {
      sido: '서울',
      sigungu: '강남구',
      dong: '역삼동',
      keywords: '재건축, 교통, 업무지구, GTX, 상권',
      priceMomentum30d: '1.2',
      priceMomentum90d: '3.8',
      volumeChangePct: '12',
      jeonseRatio: '52',
      supplyIndex: '42',
    },
  },
  {
    label: '대전 유성구 봉명동',
    summary: '대학가, 연구단지, 상권 수요 중심',
    form: {
      sido: '대전',
      sigungu: '유성구',
      dong: '봉명동',
      keywords: '연구단지, 대학가, 상권, 도시철도, 개발',
      priceMomentum30d: '0.4',
      priceMomentum90d: '1.6',
      volumeChangePct: '8',
      jeonseRatio: '58',
      supplyIndex: '50',
    },
  },
  {
    label: '인천 연수구 송도동',
    summary: '국제도시, 공급, 기업 이전 이슈',
    form: {
      sido: '인천',
      sigungu: '연수구',
      dong: '송도동',
      keywords: '송도, 국제도시, 공급, 바이오, 기업 이전',
      priceMomentum30d: '-0.3',
      priceMomentum90d: '0.9',
      volumeChangePct: '-6',
      jeonseRatio: '49',
      supplyIndex: '74',
    },
  },
  {
    label: '부산 해운대구 우동',
    summary: '관광, 분양, 해운대 생활권 중심',
    form: {
      sido: '부산',
      sigungu: '해운대구',
      dong: '우동',
      keywords: '해운대, 관광, 분양, 교통, 상권',
      priceMomentum30d: '0.1',
      priceMomentum90d: '1.1',
      volumeChangePct: '3',
      jeonseRatio: '45',
      supplyIndex: '63',
    },
  },
];

export function createNewsPriceForm() {
  return {
    sido: '서울',
    sigungu: '강남구',
    dong: '역삼동',
    keywords: '재건축, 교통, 업무지구, 상권',
    daysBack: '90',
    maxArticles: '50',
    analysisDate: new Date().toISOString().slice(0, 10),
    horizonDays: '90',
    priceMomentum30d: '',
    priceMomentum90d: '',
    volumeChangePct: '',
    jeonseRatio: '',
    supplyIndex: '',
  };
}

export function useNewsPricePrediction() {
  const form = ref(createNewsPriceForm());
  const articles = ref([]);
  const crawlResponse = ref(null);
  const result = ref(null);
  const crawlWarnings = ref([]);
  const errorMessage = ref('');
  const crawling = ref(false);
  const analyzing = ref(false);
  const statusMessage = ref('');
  const progress = ref({ active: false, percent: 0, label: '' });

  function updateForm(nextForm) {
    form.value = { ...nextForm };
  }

  function applyQuickQuestion(question) {
    form.value = { ...form.value, ...question.form };
    articles.value = [];
    crawlResponse.value = null;
    result.value = null;
    crawlWarnings.value = [];
    errorMessage.value = '';
    progress.value = { active: false, percent: 0, label: '' };
    statusMessage.value = `${question.label} 조건을 적용했습니다.`;
  }

  async function crawlCurrentNews({ completePercent = 100 } = {}) {
    errorMessage.value = '';
    crawling.value = true;
    setProgress(12, '분석 조건을 확인하고 있습니다.');
    statusMessage.value = '뉴스를 수집하고 있습니다.';
    try {
      const region = buildRegion(form.value);
      setProgress(28, '지역 뉴스 RSS를 수집하고 있습니다.');
      const response = await crawlNewsArticles({
        region,
        keywords: parseKeywords(form.value.keywords),
        maxArticles: parseInteger(form.value.maxArticles, 50, 1, 100),
        daysBack: parseInteger(form.value.daysBack, 90, 1, 3650),
      });
      crawlResponse.value = response;
      articles.value = response.articles || [];
      crawlWarnings.value = response.warnings || [];
      setProgress(completePercent, `뉴스 ${articles.value.length}건 수집을 마쳤습니다.`);
      statusMessage.value = `뉴스 ${articles.value.length}건을 수집했습니다.`;
      return articles.value;
    } catch (error) {
      setError(error, '뉴스 수집에 실패했습니다.');
      return [];
    } finally {
      crawling.value = false;
    }
  }

  async function analyzeCurrentArticles({ autoCrawl = true, startPercent = 58 } = {}) {
    errorMessage.value = '';
    if (articles.value.length === 0 && autoCrawl) {
      await crawlCurrentNews({ completePercent: 55 });
      if (errorMessage.value) {
        return null;
      }
    }

    analyzing.value = true;
    setProgress(startPercent, '기사 감성, 카테고리, 임베딩을 분석하고 있습니다.');
    statusMessage.value = '가격 방향 신호를 계산하고 있습니다.';
    try {
      setProgress(78, 'LightGBM + CatBoost 앙상블 예측을 실행하고 있습니다.');
      result.value = await analyzeNewsPriceSignal({
        region: buildRegion(form.value),
        articles: articles.value,
        marketMetrics: buildMarketMetrics(form.value),
        analysisDate: form.value.analysisDate || null,
        horizonDays: parseInteger(form.value.horizonDays, 90, 7, 365),
      });
      setProgress(100, '분석이 완료되었습니다.', false);
      statusMessage.value = '분석이 완료되었습니다.';
      return result.value;
    } catch (error) {
      setError(error, '가격 방향 분석에 실패했습니다.');
      return null;
    } finally {
      analyzing.value = false;
    }
  }

  async function runFullAnalysis() {
    result.value = null;
    setProgress(5, '수집 후 분석을 시작합니다.');
    await crawlCurrentNews({ completePercent: 55 });
    if (errorMessage.value) {
      return null;
    }
    return analyzeCurrentArticles({ autoCrawl: false, startPercent: 68 });
  }

  function setError(error, fallback) {
    errorMessage.value = error?.message || fallback;
    setProgress(progress.value.percent || 100, fallback, false);
    statusMessage.value = fallback;
  }

  function setProgress(percent, label, active = true) {
    progress.value = {
      active,
      percent: Math.max(0, Math.min(100, Math.round(percent))),
      label,
    };
  }

  return {
    form,
    articles,
    crawlResponse,
    result,
    crawlWarnings,
    errorMessage,
    crawling,
    analyzing,
    statusMessage,
    progress,
    updateForm,
    applyQuickQuestion,
    crawlCurrentNews,
    analyzeCurrentArticles,
    runFullAnalysis,
  };
}

function buildRegion(currentForm) {
  const region = {
    sido: String(currentForm.sido || '').trim(),
    sigungu: String(currentForm.sigungu || '').trim(),
    dong: String(currentForm.dong || '').trim() || null,
  };
  if (!region.sido || !region.sigungu) {
    throw new Error('시도와 시군구를 입력해야 합니다.');
  }
  return region;
}

function parseKeywords(value) {
  return String(value || '')
    .split(/[\n,]/)
    .map((keyword) => keyword.trim())
    .filter(Boolean)
    .slice(0, 20);
}

function parseInteger(value, fallback, min, max) {
  const parsed = Number.parseInt(value, 10);
  if (!Number.isFinite(parsed)) {
    return fallback;
  }
  return Math.max(min, Math.min(max, parsed));
}

function buildMarketMetrics(currentForm) {
  return {
    priceMomentum30d: parseOptionalNumber(currentForm.priceMomentum30d),
    priceMomentum90d: parseOptionalNumber(currentForm.priceMomentum90d),
    volumeChangePct: parseOptionalNumber(currentForm.volumeChangePct),
    jeonseRatio: parseOptionalNumber(currentForm.jeonseRatio),
    supplyIndex: parseOptionalNumber(currentForm.supplyIndex),
  };
}

function parseOptionalNumber(value) {
  if (value === '' || value === null || value === undefined) {
    return null;
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}
