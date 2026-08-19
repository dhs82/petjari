<template>
  <section id="firstPage" class="hero" aria-label="펫자리 주요 서비스">
    <div class="hero-slides">
      <div
        v-for="(slide, idx) in slides"
        :key="idx"
        class="hero-slide"
        :class="{ 'is-active': current === idx }"
        :style="{ backgroundImage: `url('${slide.image}')` }"
      >
        <div class="hero-overlay"></div>
        <div class="hero-text">
          <p class="hero-tag">{{ slide.tag }}</p>
          <h2 class="hero-title">{{ slide.title }}</h2>
          <p class="hero-desc">{{ slide.desc }}</p>
          <RouterLink :to="slide.to" class="hero-cta">{{ slide.cta }}</RouterLink>
        </div>
      </div>
    </div>

    <!-- left vertical indicator -->
    <div class="hero-nav">
      <button class="hero-arrow prev" aria-label="이전" @click="prev">
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
        >
          <polyline points="15 18 9 12 15 6"></polyline>
        </svg>
      </button>
      <ul class="hero-dots">
        <li
          v-for="(slide, idx) in slides"
          :key="idx"
          class="dot"
          :class="{ 'is-active': current === idx }"
          :data-idx="idx"
          role="button"
          tabindex="0"
          :aria-label="`${idx + 1}번 슬라이드로 이동`"
          :aria-current="current === idx ? 'true' : undefined"
          @click="goTo(idx)"
          @keydown.enter.prevent="goTo(idx)"
          @keydown.space.prevent="goTo(idx)"
        >
          <span class="num">{{ String(idx + 1).padStart(2, '0') }}</span>
        </li>
      </ul>
      <button class="hero-arrow next" aria-label="다음" @click="next">
        <svg
          viewBox="0 0 24 24"
          width="16"
          height="16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
        >
          <polyline points="9 18 15 12 9 6"></polyline>
        </svg>
      </button>
    </div>

    <!-- scroll hint -->
    <div class="scroll-hint"><span></span></div>
  </section>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue';

import homeHero from '../assets/images/home-hero.jpg';
import petjariDogHome from '../assets/images/hero/petjari-dog-home.png';
import petjariSafeHome from '../assets/images/hero/petjari-safe-home.png';

const slides = [
  {
    image: petjariDogHome,
    tag: 'PETJARI · 반려동물과 함께 사는 집',
    title: '함께 살 수 있는지부터 정확하게',
    desc: '허용 동물·크기·마릿수와 추가 보증금, 주거 안전 조건을 매물마다 확인하세요',
    to: '/map',
    cta: '반려동물 동반 매물 찾기',
  },
  {
    image: homeHero,
    tag: '우리 아이 생활권까지 한눈에',
    title: '산책부터 진료까지, 동네도 함께',
    desc: '동물병원·산책로·공원·펫 서비스와 대중교통을 펫자리 적합도로 비교하세요',
    to: '/pet-fit/scores',
    cta: '우리 아이 맞춤 기준 만들기',
  },
  {
    image: petjariSafeHome,
    tag: '반려동물 정책을 확인하는 중개 제안',
    title: '계약 전 확인할 조건까지 제안받기',
    desc: '현장 방문과 반려동물 허용 확인, 계약 특약 협의를 포함한 중개사 제안을 비교하세요',
    to: '/offers/received',
    cta: '중개사 제안 살펴보기',
  },
];

const INTERVAL = 5500;
const current = ref(0);
let timer = null;

function goTo(idx) {
  current.value = (idx + slides.length) % slides.length;
  startAuto();
}

function next() {
  goTo(current.value + 1);
}

function prev() {
  goTo(current.value - 1);
}

function startAuto() {
  stopAuto();
  timer = setInterval(() => {
    current.value = (current.value + 1) % slides.length;
  }, INTERVAL);
}

function stopAuto() {
  if (timer) {
    clearInterval(timer);
    timer = null;
  }
}

onMounted(startAuto);
onBeforeUnmount(stopAuto);
</script>

<style scoped>
.hero-cta {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  margin-top: 30px;
  padding: 0 22px;
  border: 1px solid rgba(255, 255, 255, 0.72);
  border-radius: 999px;
  background: rgba(20, 108, 91, 0.78);
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  backdrop-filter: blur(4px);
  transition:
    background-color 0.2s ease,
    transform 0.2s ease;
}

.hero-cta:hover,
.hero-cta:focus-visible {
  background: #146c5b;
  color: #fff;
  transform: translateY(-2px);
}

.hero-cta:focus-visible {
  outline: 3px solid #fff;
  outline-offset: 3px;
}
</style>
