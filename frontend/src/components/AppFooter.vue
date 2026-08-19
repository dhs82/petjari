<template>
  <footer class="footer">
    <div class="footer-inner">
      <div class="footer-top">
        <RouterLink to="/" class="footer-logo" aria-label="펫자리 홈">PETJARI</RouterLink>
        <div class="footer-cols">
          <div class="footer-col">
            <h4>이용 안내</h4>
            <p><RouterLink to="/notices">서비스 공지</RouterLink></p>
            <p><RouterLink to="/reports/new">정책·매물 정보 신고</RouterLink></p>
          </div>
          <div class="footer-col">
            <h4>서비스</h4>
            <p><RouterLink to="/map">반려동물 동반 매물</RouterLink></p>
            <p><RouterLink to="/pet-fit/scores">펫자리 적합도</RouterLink></p>
          </div>
          <div class="footer-col">
            <h4>커뮤니티</h4>
            <p><RouterLink to="/notices">게시판</RouterLink></p>
            <p><RouterLink to="/reviews">반려생활 후기</RouterLink></p>
            <p><RouterLink to="/press">반려생활 주거 뉴스</RouterLink></p>
          </div>
          <div class="footer-col">
            <h4>안내</h4>
            <p>매물의 반려동물 허용 여부는 계약 전 임대인·중개사에게 다시 확인하세요.</p>
            <p>주변 시설의 진료 대상·운영 시간·출입 규정은 각 시설에 확인하세요.</p>
          </div>
        </div>
      </div>
      <div class="footer-bottom"><p>© 2026 PETJARI. All rights reserved.</p></div>
    </div>
  </footer>
</template>
