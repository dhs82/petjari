<template>
  <section class="page-hero board-hero">
    <div class="page-hero-overlay"></div>
    <div class="page-hero-inner">
      <p class="page-hero-label">ACCOUNT RECOVERY</p>
      <h2 class="page-hero-title">계정 복구</h2>
    </div>
  </section>

  <main class="board auth-board">
    <div class="auth-card">
      <div class="auth-head">
        <h3 class="auth-title">안전한 복구 채널을 준비하고 있습니다.</h3>
        <p class="auth-sub">
          현재 펫자리는 본인 확인이 완료된 이메일·문자 복구 채널을 제공하지 않습니다. 이름과
          연락처만으로 비밀번호를 바꾸거나 화면에 임시 비밀번호를 표시하지 않습니다.
        </p>
      </div>

      <div class="auth-notice" role="status">
        <p>계정 지원이 필요하면 프로젝트 운영자에게 문의해 주세요.</p>
        <p>기존 비밀번호나 인증번호를 다른 사람에게 전달하지 마세요.</p>
      </div>

      <div class="auth-links">
        <RouterLink to="/login">로그인으로 돌아가기</RouterLink>
      </div>
    </div>
  </main>
</template>

<style scoped>
.auth-board {
  display: flex;
  justify-content: center;
  align-items: flex-start;
}

.auth-card {
  width: 100%;
  max-width: 520px;
  margin: 20px auto;
  padding: 40px 36px;
  background: #fff;
  border: 1px solid #e7e7e7;
  border-radius: 14px;
  box-shadow: 0 18px 48px rgba(31, 45, 61, 0.06);
}

.auth-head {
  text-align: center;
}

.auth-title {
  font-size: 22px;
  font-weight: 700;
  color: #1a1a1a;
}

.auth-sub {
  margin-top: 14px;
  font-size: 14px;
  color: #666;
  line-height: 1.7;
}

.auth-notice {
  display: grid;
  gap: 8px;
  margin: 24px 0;
  padding: 18px;
  border-radius: 10px;
  background: #eef7f1;
  color: #285c45;
  font-size: 14px;
  line-height: 1.6;
}

.auth-links {
  display: flex;
  justify-content: center;
  font-size: 14px;
  color: #2f7d5c;
}

.auth-links a:hover {
  text-decoration: underline;
}
</style>
