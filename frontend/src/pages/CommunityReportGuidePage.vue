<template>
  <main class="report-guide" aria-labelledby="report-guide-title">
    <div class="container report-guide__shell">
      <section class="report-guide__hero">
        <p class="report-guide__eyebrow">TRUST &amp; SAFETY</p>
        <h1 id="report-guide-title">반려동물 정책·매물 신고</h1>
        <p>
          신고 대상을 정확히 연결하기 위해 매물 상세에서 신고를 시작해 주세요. 다른 사용자의 신고
          내용과 처리 내역은 공개하지 않습니다.
        </p>
      </section>

      <section class="report-guide__steps" aria-label="신고 방법">
        <article>
          <span aria-hidden="true">1</span>
          <div>
            <h2>대상 찾기</h2>
            <p>지도에서 반려동물 정책이나 매물 정보에 문제가 있는 대상을 엽니다.</p>
          </div>
        </article>
        <article>
          <span aria-hidden="true">2</span>
          <div>
            <h2>신고 사유 입력</h2>
            <p>허위 반려동물 정책 등 정확한 신고 유형과 확인 가능한 내용을 작성합니다.</p>
          </div>
        </article>
        <article>
          <span aria-hidden="true">3</span>
          <div>
            <h2>운영자 검토</h2>
            <p>접수된 신고는 운영자만 열람하며 상태와 처리 메시지를 관리합니다.</p>
          </div>
        </article>
      </section>

      <nav class="report-guide__actions" aria-label="신고 대상 찾기">
        <RouterLink class="btn-submit" to="/map">매물에서 신고하기</RouterLink>
      </nav>
    </div>
  </main>
</template>

<style scoped>
.report-guide {
  min-height: 70vh;
  padding: 3rem 0;
  background:
    radial-gradient(circle at 12% 10%, rgba(181, 71, 87, 0.14), transparent 28rem),
    linear-gradient(135deg, #f8f2ef 0%, #f2f5f8 100%);
}

.report-guide__shell {
  display: grid;
  gap: 1rem;
  max-width: 920px;
}

.report-guide__hero,
.report-guide__steps,
.report-guide__actions {
  border: 1px solid rgba(33, 60, 51, 0.14);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.08);
}

.report-guide__hero {
  padding: 2rem;
  background: linear-gradient(135deg, #5f2a2a 0%, #b54757 62%, #f0c2ad 100%);
  color: #fff;
}

.report-guide__hero h1 {
  margin: 0 0 0.65rem;
  font-size: clamp(1.9rem, 4vw, 2.7rem);
}

.report-guide__hero p {
  max-width: 48rem;
  margin: 0;
  line-height: 1.7;
}

.report-guide__eyebrow {
  margin-bottom: 0.4rem;
  color: #ffe8df;
  font-size: 0.8rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.report-guide__steps {
  display: grid;
  gap: 1rem;
  padding: 1.5rem;
}

.report-guide__steps article {
  display: flex;
  gap: 1rem;
  align-items: flex-start;
}

.report-guide__steps article > span {
  display: grid;
  flex: 0 0 2rem;
  width: 2rem;
  height: 2rem;
  place-items: center;
  border-radius: 50%;
  background: #e7f5ee;
  color: #226847;
  font-weight: 800;
}

.report-guide__steps h2 {
  margin: 0 0 0.25rem;
  font-size: 1rem;
}

.report-guide__steps p {
  margin: 0;
  color: #666;
  line-height: 1.6;
}

.report-guide__actions {
  display: flex;
  gap: 0.75rem;
  justify-content: center;
  padding: 1.25rem;
}

.report-guide__actions .btn-submit {
  padding: 0.8rem 1.1rem;
  border-radius: 8px;
  text-align: center;
}

@media (max-width: 600px) {
  .report-guide {
    padding: 1.5rem 0;
  }

  .report-guide__actions {
    flex-direction: column;
  }
}
</style>
