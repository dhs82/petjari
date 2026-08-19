let postcodeLoader;

function postcodeConstructor() {
  return window.kakao?.Postcode || window.daum?.Postcode || null;
}

export function loadKakaoPostcode() {
  const existingConstructor = postcodeConstructor();
  if (existingConstructor) {
    return Promise.resolve(existingConstructor);
  }

  if (!postcodeLoader) {
    postcodeLoader = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://t1.kakaocdn.net/mapjsapi/bundle/postcode/prod/postcode.v2.js';
      script.async = true;
      script.onload = () => {
        const Constructor = postcodeConstructor();
        if (Constructor) {
          resolve(Constructor);
          return;
        }
        reject(new Error('Kakao 우편번호 서비스를 초기화하지 못했습니다.'));
      };
      script.onerror = () => reject(new Error('Kakao 우편번호 서비스를 불러오지 못했습니다.'));
      document.head.appendChild(script);
    });
  }

  return postcodeLoader;
}
