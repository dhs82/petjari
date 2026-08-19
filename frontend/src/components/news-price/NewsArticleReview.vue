<template>
  <section class="article-panel" aria-labelledby="news-article-title">
    <div class="article-head">
      <div>
        <p>Collected News</p>
        <h2 id="news-article-title">수집된 뉴스</h2>
      </div>
      <strong>{{ articles.length }}건</strong>
    </div>

    <dl v-if="crawlResponse" class="crawl-meta">
      <div>
        <dt>검색식</dt>
        <dd>{{ crawlResponse.query || '-' }}</dd>
      </div>
      <div>
        <dt>공급자</dt>
        <dd>{{ crawlResponse.provider || '-' }}</dd>
      </div>
      <div>
        <dt>재정렬</dt>
        <dd>{{ crawlResponse.rerankerBackend || '사용 안 함' }}</dd>
      </div>
    </dl>

    <p v-if="loading" class="article-state" role="status">뉴스를 수집하고 있습니다.</p>
    <p v-else-if="articles.length === 0" class="article-state">
      아직 수집된 뉴스가 없습니다. 지역과 키워드를 입력한 뒤 뉴스 수집을 실행하세요.
    </p>

    <ul v-else class="article-list">
      <li v-for="article in articles" :key="`${article.title}-${article.url}`">
        <a v-if="article.url" :href="article.url" target="_blank" rel="noreferrer">
          {{ article.title }}
        </a>
        <span v-else>{{ article.title }}</span>
        <small
          >{{ article.source || '출처 없음' }} · {{ article.publishedAt || '날짜 없음' }}</small
        >
        <p v-if="article.summary">{{ article.summary }}</p>
      </li>
    </ul>

    <ul v-if="warnings.length" class="warning-list" aria-label="수집 경고">
      <li v-for="warning in warnings" :key="warning">{{ warning }}</li>
    </ul>
  </section>
</template>

<script setup>
defineProps({
  articles: { type: Array, default: () => [] },
  crawlResponse: { type: Object, default: null },
  warnings: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
});
</script>

<style scoped>
.article-panel {
  display: grid;
  gap: 14px;
  border: 1px solid #d8dee8;
  border-radius: 8px;
  background: #fff;
  padding: 16px;
}

.article-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.article-head p {
  margin: 0 0 4px;
  color: #667085;
  font-size: 0.78rem;
  font-weight: 800;
  text-transform: uppercase;
}

.article-head h2 {
  margin: 0;
  color: #172033;
  font-size: 1.25rem;
}

.article-head strong {
  color: #276a50;
}

.crawl-meta {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin: 0;
}

.crawl-meta div {
  display: grid;
  gap: 4px;
  border-radius: 6px;
  background: #f6f8fb;
  padding: 10px;
}

.crawl-meta dt {
  color: #667085;
  font-size: 0.78rem;
  font-weight: 800;
}

.crawl-meta dd {
  margin: 0;
  color: #172033;
  overflow-wrap: anywhere;
}

.article-state {
  margin: 0;
  color: #55606f;
}

.article-list {
  display: grid;
  gap: 10px;
  max-height: 420px;
  overflow: auto;
  margin: 0;
  padding: 0;
  list-style: none;
}

.article-list li {
  border-top: 1px solid #edf0f5;
  padding-top: 10px;
}

.article-list a,
.article-list span {
  color: #172033;
  font-weight: 800;
}

.article-list small {
  display: block;
  margin-top: 4px;
  color: #667085;
}

.article-list p {
  margin: 6px 0 0;
  color: #55606f;
}

.warning-list {
  margin: 0;
  border-radius: 6px;
  background: #fffaf0;
  padding: 10px 10px 10px 28px;
  color: #8a4b00;
}

@media (max-width: 720px) {
  .crawl-meta {
    grid-template-columns: 1fr;
  }
}
</style>
