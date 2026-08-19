<template>
  <!-- ===== PAGE HERO ===== -->
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <svg class="board-deco" viewBox="0 0 200 200" fill="none" aria-hidden="true">
      <path
        d="M30 40h120a16 16 0 0 1 16 16v66a16 16 0 0 1-16 16H78l-30 28v-28H30a16 16 0 0 1-16-16V56a16 16 0 0 1 16-16Z"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
      />
      <line
        x1="44"
        y1="74"
        x2="136"
        y2="74"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
      <line
        x1="44"
        y1="100"
        x2="110"
        y2="100"
        stroke="rgba(255,255,255,0.18)"
        stroke-width="6"
        stroke-linecap="round"
      />
    </svg>
    <div class="page-hero-inner">
      <p class="page-hero-label">COMMUNITY</p>
      <h2 class="page-hero-title">게시판</h2>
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
        <span>커뮤니티</span>
        <span class="bc-sep">›</span>
        <RouterLink to="/notices" class="bc-link">게시판</RouterLink>
        <span class="bc-sep">›</span>
        <span class="bc-current">{{ isEdit ? '글 수정' : '글쓰기' }}</span>
      </div>
    </div>
  </section>

  <!-- ===== CONTENT ===== -->
  <main class="board">
    <div class="write-inner">
      <div class="section-head section-head--left">
        <p class="section-head-light">{{ isEdit ? '게시글 수정' : '새 글 작성' }}</p>
        <p class="section-head-bold">{{ isEdit ? '글 수정' : '글쓰기' }}</p>
      </div>

      <form class="write-form" novalidate @submit.prevent="submit">
        <!-- 분류 + 제목 -->
        <div class="form-row">
          <label class="form-label" for="w-cat">분류 <span class="req">*</span></label>
          <div class="form-field">
            <select id="w-cat" v-model="form.category" class="form-select">
              <option value="">분류를 선택하세요</option>
              <option>자유</option>
              <option>질문</option>
              <option>정보·팁</option>
            </select>
          </div>
        </div>

        <div class="form-row">
          <label class="form-label" for="w-title">제목 <span class="req">*</span></label>
          <div class="form-field">
            <input
              id="w-title"
              v-model="form.title"
              type="text"
              class="form-input"
              maxlength="100"
              placeholder="제목을 입력하세요 (최대 100자)"
              required
            />
          </div>
        </div>

        <!-- 본문 에디터 -->
        <div class="form-row form-row--editor">
          <label class="form-label" for="w-content">내용 <span class="req">*</span></label>
          <div class="form-field">
            <div class="editor">
              <textarea
                id="w-content"
                v-model="form.content"
                class="editor-area"
                maxlength="5000"
                required
                placeholder="내용을 입력하세요.&#10;&#10;· 서로를 존중하는 댓글 문화를 지켜주세요.&#10;· 허위 매물, 광고성 글은 통보 없이 삭제될 수 있습니다."
              ></textarea>
              <div class="editor-foot">
                <span>현재 텍스트 공지만 지원합니다.</span>
                <span class="char-count"
                  ><strong>{{ contentLength }}</strong> / 5,000자</span
                >
              </div>
            </div>
          </div>
        </div>

        <p v-if="message" class="reg-access-note" role="alert" style="color: #c0392b">
          {{ message }}
        </p>

        <!-- 버튼 -->
        <div class="write-actions">
          <RouterLink to="/notices" class="btn-cancel">취소</RouterLink>
          <div class="write-actions-right">
            <button type="submit" class="btn-submit">{{ isEdit ? '저장' : '등록' }}</button>
          </div>
        </div>
      </form>
    </div>
  </main>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { apiFetch } from '../api';

const route = useRoute();
const router = useRouter();
const isEdit = computed(() => Boolean(route.params.id));
const form = reactive({ title: '', content: '', category: '' });
const message = ref('');
const contentLength = computed(() => form.content.length.toLocaleString());

async function loadNotice() {
  if (!isEdit.value) {
    return;
  }
  const notice = await apiFetch(`/notices/${route.params.id}?incrementViews=false`);
  form.title = notice.title;
  form.content = notice.content;
  form.category = notice.category || '';
}

async function submit() {
  message.value = '';
  if (!form.category) {
    message.value = '분류를 선택해주세요.';
    return;
  }
  if (!form.title.trim()) {
    message.value = '제목을 입력해주세요.';
    return;
  }
  if (!form.content.trim()) {
    message.value = '내용을 입력해주세요.';
    return;
  }
  try {
    if (isEdit.value) {
      await apiFetch(`/notices/${route.params.id}`, { method: 'PUT', body: JSON.stringify(form) });
      router.push(`/notices/${route.params.id}`);
    } else {
      const payload = await apiFetch('/notices', { method: 'POST', body: JSON.stringify(form) });
      router.push(`/notices/${payload.notice.id}`);
    }
  } catch (error) {
    message.value = error.message;
  }
}

onMounted(loadNotice);
</script>
