<template>
  <main class="placeholder-page" :aria-labelledby="headingId">
    <div class="container placeholder-shell">
      <section class="placeholder-header">
        <p class="placeholder-kicker">{{ category }}</p>
        <h1 :id="headingId">{{ title }}</h1>
        <p>{{ summary }}</p>
      </section>

      <section class="placeholder-panel" aria-label="요구사항 연결 정보">
        <div>
          <p class="placeholder-panel__label">연결된 요구사항</p>
          <div class="placeholder-tags" aria-label="요구사항 ID">
            <span v-for="id in requirementIds" :key="id" class="placeholder-tag">
              {{ id }}
            </span>
          </div>
        </div>

        <div class="placeholder-empty" aria-label="준비 중인 기능">
          <span class="placeholder-empty__mark" aria-hidden="true"></span>
          <strong>준비 중</strong>
          <span>정책과 데이터 계약을 검증한 뒤 안전하게 제공하겠습니다.</span>
        </div>
      </section>
    </div>
  </main>
</template>

<script setup>
import { computed } from 'vue';
import { useRoute } from 'vue-router';

const route = useRoute();

const title = computed(() => route.meta.title || '준비 중인 기능');
const category = computed(() => route.meta.category || '기능');
const summary = computed(() => route.meta.summary || '세부 기능을 준비하고 있습니다.');
const requirementIds = computed(() => route.meta.requirementIds || []);
const headingId = computed(
  () => `placeholder-${String(route.name || route.path).replace(/[^a-zA-Z0-9_-]/g, '-')}`
);
</script>
