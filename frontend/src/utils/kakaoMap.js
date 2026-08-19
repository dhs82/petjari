const KAKAO_MAP_APP_KEY = import.meta.env.VITE_KAKAO_MAP_APP_KEY;
const INFO_WINDOW_Z_INDEX = 1000;
let kakaoMapLoader;
let activePopup = null;

function loadKakaoMaps() {
  if (!KAKAO_MAP_APP_KEY) {
    throw new Error('VITE_KAKAO_MAP_APP_KEY가 설정되지 않았습니다.');
  }

  if (window.kakao?.maps) {
    return new Promise((resolve) => window.kakao.maps.load(() => resolve(window.kakao)));
  }

  if (!kakaoMapLoader) {
    kakaoMapLoader = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${KAKAO_MAP_APP_KEY}&autoload=false&libraries=services,clusterer`;
      script.async = true;
      script.onload = () => window.kakao.maps.load(() => resolve(window.kakao));
      script.onerror = () =>
        reject(
          new Error(
            'Kakao Map API를 불러오지 못했습니다. JavaScript 키, Kakao Map API 활성화, 등록 도메인을 확인해주세요.'
          )
        );
      document.head.appendChild(script);
    });
  }

  return kakaoMapLoader;
}

function toKakaoLevel(zoom) {
  return Math.min(14, Math.max(1, 18 - Number(zoom || 13)));
}

function toPosition(kakao, coordinates) {
  return new kakao.maps.LatLng(coordinates[0], coordinates[1]);
}

function popupContent(html) {
  return `<div class="kakao-info-window">${html}</div>`;
}

function createOverlayPopupContent(html, onClose) {
  const popup = document.createElement('div');
  popup.className = 'kakao-info-window kakao-info-window--overlay';
  popup.innerHTML = `<button type="button" class="kakao-info-window__close" aria-label="세부정보 닫기">&times;</button>${html}`;
  popup.querySelector('.kakao-info-window__close')?.addEventListener('click', onClose);
  return popup;
}

function renderMapError(container, message) {
  if (!container) {
    return;
  }

  const panel = document.createElement('div');
  panel.className = 'map-load-error';
  panel.role = 'alert';
  panel.textContent = message;
  container.replaceChildren(panel);
}

function createNoopMarker() {
  return {
    addTo() {
      return this;
    },
    bindPopup() {
      return this;
    },
    getLatLng() {
      return { lat: Number.NaN, lng: Number.NaN };
    },
    on() {
      return this;
    },
    openPopup() {
      return this;
    },
    remove() {},
  };
}

function createNoopMapBundle(container, message) {
  renderMapError(container, message);

  return {
    failed: true,
    kakao: null,
    L: {
      divIcon(options) {
        return { ...options, type: 'divIcon' };
      },
      marker() {
        return createNoopMarker();
      },
    },
    map: {
      instance: null,
      setView() {},
      removeLayer(marker) {
        marker?.remove?.();
      },
      remove() {
        container?.replaceChildren();
      },
    },
    searchCategoryPlaces() {
      return Promise.resolve([]);
    },
    setClusteredMarkers() {},
    clearClusteredMarkers() {},
    setMode() {},
  };
}

function createDivMarker(kakao, coordinates, options) {
  const position = toPosition(kakao, coordinates);
  const element = document.createElement('button');
  element.type = 'button';
  element.className = options.icon.className || '';
  if (options.icon.ariaLabel) {
    element.setAttribute('aria-label', options.icon.ariaLabel);
  }
  element.innerHTML = options.icon.html || '';

  // 핀 종류별 앵커: 꼬리 달린 가격핀은 하단 끝점(0.5,1)이 좌표에 닿게 한다.
  const anchor = options.icon.anchor || { x: 0.5, y: 0.5 };
  const overlay = new kakao.maps.CustomOverlay({
    position,
    content: element,
    xAnchor: anchor.x,
    yAnchor: anchor.y,
    zIndex: options.icon.zIndex ?? 10,
  });

  return createMarkerAdapter(kakao, overlay, position, element);
}

function createDefaultMarker(kakao, coordinates) {
  const nativeMarker = new kakao.maps.Marker({
    position: toPosition(kakao, coordinates),
  });

  return createMarkerAdapter(kakao, nativeMarker, nativeMarker.getPosition());
}

function createMarkerAdapter(kakao, nativeMarker, position, element) {
  let mapInstance;
  let infoWindow;
  let overlayPopup;
  const clickHandlers = [];
  const isDefaultMarker = nativeMarker instanceof kakao.maps.Marker;

  function closePopup() {
    infoWindow?.close();
    overlayPopup?.setMap(null);
    if (activePopup === popupController) {
      activePopup = null;
    }
  }

  const popupController = {
    close: closePopup,
  };

  function openPopup() {
    if ((!infoWindow && !overlayPopup) || !mapInstance) {
      return markerAdapter;
    }

    if (activePopup && activePopup !== popupController) {
      activePopup.close();
    }
    activePopup = popupController;

    if (isDefaultMarker) {
      infoWindow.setZIndex(INFO_WINDOW_Z_INDEX);
      infoWindow.open(mapInstance, nativeMarker);
      return markerAdapter;
    }

    overlayPopup.setPosition(position);
    overlayPopup.setMap(mapInstance);
    return markerAdapter;
  }

  function handleClick(event) {
    openPopup();
    clickHandlers.forEach((handler) => handler(event));
  }

  if (isDefaultMarker) {
    kakao.maps.event.addListener(nativeMarker, 'click', handleClick);
  } else if (element) {
    element.addEventListener('click', handleClick);
    element.addEventListener('keydown', (event) => {
      if (event.key === 'Enter' || event.key === ' ') {
        event.preventDefault();
        handleClick(event);
      }
    });
  }

  const markerAdapter = {
    addTo(mapAdapter) {
      mapInstance = mapAdapter.instance;
      nativeMarker.setMap(mapInstance);
      return this;
    },
    bindPopup(html) {
      if (!isDefaultMarker) {
        overlayPopup = new kakao.maps.CustomOverlay({
          position,
          content: createOverlayPopupContent(html, closePopup),
          xAnchor: 0.5,
          yAnchor: 1,
          zIndex: INFO_WINDOW_Z_INDEX,
        });
        return this;
      }

      infoWindow = new kakao.maps.InfoWindow({
        content: popupContent(html),
        removable: true,
        zIndex: INFO_WINDOW_Z_INDEX,
      });
      return this;
    },
    getLatLng() {
      return {
        lat: position.getLat(),
        lng: position.getLng(),
      };
    },
    on(eventName, handler) {
      if (eventName !== 'click') {
        return this;
      }
      clickHandlers.push(handler);
      return this;
    },
    openPopup,
    remove() {
      nativeMarker.setMap(null);
      closePopup();
    },
  };

  return markerAdapter;
}

function createCompatibilityLayer(kakao) {
  return {
    divIcon(options) {
      return { ...options, type: 'divIcon' };
    },
    marker(coordinates, options = {}) {
      if (options.icon?.type === 'divIcon') {
        return createDivMarker(kakao, coordinates, options);
      }
      return createDefaultMarker(kakao, coordinates);
    },
  };
}

const OVERLAY_MARKER_SIZE = { width: 32, height: 38 };
const OVERLAY_MARKER_ICONS = {
  veterinary:
    '<circle cx="15" cy="14" r="3" fill="currentColor"/><circle cx="27" cy="14" r="3" fill="currentColor"/><circle cx="11" cy="22" r="3" fill="currentColor"/><circle cx="31" cy="22" r="3" fill="currentColor"/><path d="M21 20c-5 0-8 5-6 9 1.5 3 4.5 1.5 6 1.5s4.5 1.5 6-1.5c2-4-1-9-6-9z" fill="currentColor"/>',
  walking:
    '<path d="M21 10v20M21 12c-7-5-11 0-8 5 2 3 5 3 8 1M21 16c7-5 11 0 8 5-2 3-5 3-8 1M15 31h12" stroke="currentColor" stroke-width="2.6"/>',
  petService:
    '<path d="M13 12l16 16M29 12L13 28" stroke="currentColor" stroke-width="2.7"/><circle cx="11" cy="10" r="4" stroke="currentColor" stroke-width="2.5"/><circle cx="31" cy="10" r="4" stroke="currentColor" stroke-width="2.5"/>',
  subway:
    '<rect x="12" y="10" width="18" height="20" rx="4" fill="none" stroke="currentColor" stroke-width="2.4"/><path d="M15 17h12M16 25h10" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/><circle cx="17" cy="22" r="1.8" fill="currentColor"/><circle cx="25" cy="22" r="1.8" fill="currentColor"/><path d="M16 32l4-4M26 32l-4-4" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/>',
  facility:
    '<path d="M12 16h18l-2.4-5H14.4z" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linejoin="round"/><path d="M14 16v14h14V16" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linejoin="round"/><path d="M17 21h8M19 30v-6h4v6" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/>',
  default: '<circle cx="21" cy="20" r="7" fill="none" stroke="currentColor" stroke-width="3"/>',
};

function normalizeSvgColor(color) {
  const value = String(color || '').trim();
  return /^#[0-9a-f]{3,8}$/i.test(value) ? value : '#2f7d5c';
}

export async function geocodeAddress(address) {
  const query = String(address || '').trim();
  if (!query) {
    throw new Error('좌표로 변환할 주소가 없습니다.');
  }

  const kakao = await loadKakaoMaps();
  const geocoder = new kakao.maps.services.Geocoder();

  return new Promise((resolve, reject) => {
    geocoder.addressSearch(query, (result, status) => {
      if (status === kakao.maps.services.Status.ZERO_RESULT) {
        reject(new Error('선택한 주소의 좌표를 찾지 못했습니다.'));
        return;
      }

      if (status !== kakao.maps.services.Status.OK || !result?.[0]) {
        reject(new Error('주소 좌표 변환에 실패했습니다.'));
        return;
      }

      resolve({
        lat: Number(result[0].y),
        lng: Number(result[0].x),
        raw: result[0],
      });
    });
  });
}

export async function createKakaoMap(elementId, initialView = [37.5665, 126.978], zoom = 13) {
  const container = document.getElementById(elementId);
  let kakao;

  try {
    kakao = await loadKakaoMaps();
  } catch (error) {
    return createNoopMapBundle(container, error.message || 'Kakao Map API를 불러오지 못했습니다.');
  }

  const instance = new kakao.maps.Map(container, {
    center: toPosition(kakao, initialView),
    level: toKakaoLevel(zoom),
  });
  const places = new kakao.maps.services.Places(instance);

  const map = {
    instance,
    setView(coordinates, nextZoom) {
      instance.setCenter(toPosition(kakao, coordinates));
      if (nextZoom !== undefined) {
        instance.setLevel(toKakaoLevel(nextZoom));
      }
    },
    removeLayer(marker) {
      marker?.remove();
    },
    remove() {
      container.replaceChildren();
    },
  };

  function setMode(mode) {
    instance.setMapTypeId(
      mode === 'satellite' ? kakao.maps.MapTypeId.HYBRID : kakao.maps.MapTypeId.ROADMAP
    );
  }

  function searchCategoryPlaces(categoryGroupCode, options = {}) {
    const { center = initialView, radius = 3000, size = 10 } = options;

    return new Promise((resolve, reject) => {
      places.categorySearch(
        categoryGroupCode,
        (result, status) => {
          if (status === kakao.maps.services.Status.ZERO_RESULT) {
            resolve([]);
            return;
          }

          if (status !== kakao.maps.services.Status.OK) {
            reject(new Error('Kakao 장소 검색 결과를 불러오지 못했습니다.'));
            return;
          }

          resolve(result);
        },
        {
          location: toPosition(kakao, center),
          radius,
          size,
          sort: kakao.maps.services.SortBy.DISTANCE,
        }
      );
    });
  }

  // ---- 마커 클러스터링 (동물병원·산책 공간 등 대량 오버레이) ----
  let clusterer = null;
  const clusterImageCache = new Map();

  function getClusterer() {
    if (!clusterer) {
      clusterer = new kakao.maps.MarkerClusterer({
        map: instance,
        averageCenter: true,
        minLevel: 5, // 이 레벨 이상(축소)에서 묶음, 확대하면 펼쳐짐
        gridSize: 70,
        disableClickZoom: false,
        styles: [
          {
            width: '40px',
            height: '40px',
            background: 'rgba(47,111,143,0.85)',
            borderRadius: '20px',
            color: '#fff',
            textAlign: 'center',
            lineHeight: '40px',
            fontWeight: '800',
            border: '2px solid #fff',
            boxShadow: '0 2px 8px rgba(0,0,0,0.3)',
          },
        ],
      });
    }
    return clusterer;
  }

  function markerImage(item = {}, state = 'idle') {
    const color = normalizeSvgColor(item.color);
    const layer = item.layer || 'default';
    const hover = state === 'hover';
    const key = `${state}:${layer}:${color}`;
    if (!clusterImageCache.has(key)) {
      const icon = OVERLAY_MARKER_ICONS[layer] || OVERLAY_MARKER_ICONS.default;
      const liftPath = hover ? '0 1;0 -3;0 0' : '0 2;0 0';
      const liftDuration = hover ? '220ms' : '180ms';
      const svg =
        `<svg xmlns="http://www.w3.org/2000/svg" width="${OVERLAY_MARKER_SIZE.width}" height="${OVERLAY_MARKER_SIZE.height}" viewBox="0 0 32 38">` +
        '<defs><filter id="shadow" x="-45%" y="-35%" width="190%" height="190%"><feDropShadow dx="0" dy="2" stdDeviation="1.7" flood-color="#111827" flood-opacity="0.28"/></filter></defs>' +
        '<g class="overlay-pin" filter="url(#shadow)">' +
        `<animateTransform attributeName="transform" type="translate" values="${liftPath}" dur="${liftDuration}" begin="0s" fill="freeze"/>` +
        `<path d="M16 35l-5.5-9.5h11z" fill="${color}" stroke="#fff" stroke-width="1.6" stroke-linejoin="round"/>` +
        `<circle cx="16" cy="15" r="11" fill="${color}" stroke="#fff" stroke-width="1.8"/>` +
        `<g transform="translate(16 15) scale(0.56) translate(-21 -20)" color="#fff" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round">${icon}</g>` +
        '</g>' +
        '</svg>';
      const url = 'data:image/svg+xml;base64,' + btoa(svg);
      clusterImageCache.set(
        key,
        new kakao.maps.MarkerImage(
          url,
          new kakao.maps.Size(OVERLAY_MARKER_SIZE.width, OVERLAY_MARKER_SIZE.height),
          {
            offset: new kakao.maps.Point(16, 36),
          }
        )
      );
    }
    return clusterImageCache.get(key);
  }

  function setClusteredMarkers(items, onClick) {
    const cl = getClusterer();
    cl.clear();
    const markers = (items || []).map((item) => {
      const marker = new kakao.maps.Marker({
        position: toPosition(kakao, [item.lat, item.lng]),
        image: markerImage(item),
        title: item.title,
      });
      if (typeof onClick === 'function') {
        kakao.maps.event.addListener(marker, 'click', () => onClick(item));
      }
      kakao.maps.event.addListener(marker, 'mouseover', () =>
        marker.setImage(markerImage(item, 'hover'))
      );
      kakao.maps.event.addListener(marker, 'mouseout', () => marker.setImage(markerImage(item)));
      return marker;
    });
    cl.addMarkers(markers);
  }

  function clearClusteredMarkers() {
    if (clusterer) {
      clusterer.clear();
    }
  }

  return {
    kakao,
    L: createCompatibilityLayer(kakao),
    map,
    searchCategoryPlaces,
    setClusteredMarkers,
    clearClusteredMarkers,
    setMode,
  };
}
