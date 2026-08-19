<template>
  <!-- 디자인 explore 셸 + 실제 Kakao 지도/데이터/풀 기능(관심·후기·점수·신고) -->

  <!-- ===== FILTER BAR ===== -->
  <div class="filterbar">
    <div class="mode-toggle">
      <button
        class="mt-btn"
        :class="{ 'is-on': listMode === 'listing' }"
        @click="listMode = 'listing'"
      >
        매물
      </button>
      <button class="mt-btn" :class="{ 'is-on': listMode === 'deal' }" @click="listMode = 'deal'">
        실거래가
      </button>
    </div>

    <div class="fsearch">
      <svg
        viewBox="0 0 24 24"
        width="18"
        height="18"
        fill="none"
        stroke="currentColor"
        stroke-width="1.8"
      >
        <circle cx="11" cy="11" r="7"></circle>
        <line x1="16.5" y1="16.5" x2="21" y2="21"></line>
      </svg>
      <input
        v-model="keyword"
        type="text"
        placeholder="단지명·매물명 검색"
        aria-label="매물 검색"
      />
    </div>

    <div class="fchips">
      <!-- 거래유형 -->
      <div class="fchip" :class="{ 'is-open': openChip === 'trade' }" @click.stop>
        <button class="fchip-btn" @click="toggleChip('trade')">
          {{ tradeFilter || '거래유형' }} <i class="caret"></i>
        </button>
        <div class="fchip-pop">
          <p class="pop-title">거래유형</p>
          <div class="pop-seg">
            <button
              v-for="t in tradeOptions"
              :key="t"
              class="seg"
              :class="{ 'is-on': tradeFilter === t }"
              @click="tradeFilter = tradeFilter === t ? '' : t"
            >
              {{ t }}
            </button>
          </div>
        </div>
      </div>
      <!-- 가격 -->
      <div class="fchip" :class="{ 'is-open': openChip === 'price' }" @click.stop>
        <button class="fchip-btn" @click="toggleChip('price')">가격 <i class="caret"></i></button>
        <div class="fchip-pop pop-wide">
          <p class="pop-title">최대 가격</p>
          <div class="pop-range">
            <span>0</span>
            <input
              v-model.number="priceMax"
              type="range"
              min="0"
              max="50"
              aria-label="최대 가격(억)"
            />
            <span>50억</span>
          </div>
          <p class="pop-note">{{ priceMax >= 50 ? '제한없음' : priceMax + '억 이하' }}</p>
        </div>
      </div>
      <!-- 건물 유형 (property_type) -->
      <div class="fchip" :class="{ 'is-open': openChip === 'type' }" @click.stop>
        <button class="fchip-btn" @click="toggleChip('type')">
          건물 유형 <i class="caret"></i>
        </button>
        <div class="fchip-pop pop-wide">
          <p class="pop-title">건물 유형</p>
          <div class="pop-grid">
            <label v-for="o in typeOptions" :key="o.code" class="pchk"
              ><input v-model="typeSel" type="checkbox" :value="o.code" /><span>{{
                o.label
              }}</span></label
            >
          </div>
        </div>
      </div>
      <!-- 방크기 -->
      <div class="fchip" :class="{ 'is-open': openChip === 'size' }" @click.stop>
        <button class="fchip-btn" @click="toggleChip('size')">방크기 <i class="caret"></i></button>
        <div class="fchip-pop pop-wide">
          <p class="pop-title">전용면적</p>
          <div class="pop-grid">
            <label v-for="s in sizeOptions" :key="s.key" class="pchk"
              ><input v-model="sizeSel" type="checkbox" :value="s.key" /><span>{{
                s.label
              }}</span></label
            >
          </div>
        </div>
      </div>
      <!-- 보기 (반려생활 주변 시설 레이어) -->
      <div class="fchip fchip--view" :class="{ 'is-open': openChip === 'view' }" @click.stop>
        <button class="fchip-btn" @click="toggleChip('view')">
          <template v-if="selectedViewLayers.length">
            <span v-for="v in selectedViewLayers" :key="v.key" class="view-tag">
              <i class="view-dot" :style="{ background: v.color }"></i>{{ v.short }}
            </span>
          </template>
          <template v-else>보기</template>
          <i class="caret"></i>
        </button>
        <div class="fchip-pop pop-wide">
          <p class="pop-title">지도에 표시</p>
          <div class="pop-grid">
            <label v-for="v in viewOptions" :key="v.key" class="pchk"
              ><input v-model="visibleLayers[v.key]" type="checkbox" /><span
                ><i class="view-dot" :style="{ background: v.color }"></i>{{ v.label }}</span
              ></label
            >
          </div>
        </div>
      </div>
    </div>

    <div class="fright">
      <span v-if="errorMessage" class="map-error" role="alert">{{ errorMessage }}</span>
    </div>
  </div>

  <!-- ===== EXPLORE ===== -->
  <div class="explore">
    <!-- rail: 페이지 이동이 아니라 리스트 뷰 전환 (다방/직방 방식) -->
    <nav class="rail" aria-label="탐색 도구">
      <button
        class="rail-btn"
        :class="{ 'is-active': railMode === 'listing' }"
        type="button"
        @click="railMode = 'listing'"
      >
        <svg
          viewBox="0 0 24 24"
          width="22"
          height="22"
          fill="none"
          stroke="currentColor"
          stroke-width="1.7"
        >
          <line x1="8" y1="6" x2="21" y2="6" />
          <line x1="8" y1="12" x2="21" y2="12" />
          <line x1="8" y1="18" x2="21" y2="18" />
          <circle cx="3.5" cy="6" r="1" />
          <circle cx="3.5" cy="12" r="1" />
          <circle cx="3.5" cy="18" r="1" />
        </svg>
        <span>매물</span>
      </button>
      <button
        class="rail-btn"
        :class="{ 'is-active': railMode === 'favorite' }"
        type="button"
        @click="railMode = 'favorite'"
      >
        <svg
          viewBox="0 0 24 24"
          width="22"
          height="22"
          fill="none"
          stroke="currentColor"
          stroke-width="1.7"
        >
          <path d="M12 21s-7-4.5-9.5-9A5 5 0 0 1 12 6a5 5 0 0 1 9.5 6c-2.5 4.5-9.5 9-9.5 9Z" />
        </svg>
        <span>관심</span>
      </button>
      <button
        class="rail-btn"
        :class="{ 'is-active': railMode === 'recent' }"
        type="button"
        @click="railMode = 'recent'"
      >
        <svg
          viewBox="0 0 24 24"
          width="22"
          height="22"
          fill="none"
          stroke="currentColor"
          stroke-width="1.7"
        >
          <circle cx="12" cy="12" r="9" />
          <path d="M12 7v5l3 2" />
        </svg>
        <span>최근</span>
      </button>
    </nav>

    <!-- LIST PANEL -->
    <section class="panel-list">
      <!-- 지역 검색 (세로 공간 있는 리스트 패널 상단) -->
      <form class="map-region" @submit.prevent="searchRegionData">
        <RegionSelectors
          v-model="selectedRegion"
          :show-labels="false"
          column-class=""
          @loaded="onRegionsLoaded"
        />
        <div class="map-region-row">
          <button class="fbtn-primary" type="submit" :disabled="isLoading">
            {{ isLoading ? '조회 중' : '조회' }}
          </button>
        </div>
      </form>

      <div class="list-head">
        <p class="list-count">
          {{ railLabel }} <strong>{{ displayItems.length }}</strong
          >개
        </p>
        <div class="fchip fchip--sort" :class="{ 'is-open': sortMenuOpen }" @click.stop>
          <button
            type="button"
            class="fchip-btn"
            aria-haspopup="listbox"
            :aria-expanded="sortMenuOpen"
            aria-label="매물 정렬"
            @click="toggleSortMenu"
            @keydown.esc.stop="sortMenuOpen = false"
          >
            {{ selectedSortLabel }} <i class="caret"></i>
          </button>
          <div class="fchip-pop fchip-pop--sort" role="listbox" aria-label="매물 정렬">
            <button
              v-for="option in sortOptions"
              :key="option.value"
              type="button"
              class="sort-opt"
              :class="{ 'is-on': listSortMode === option.value }"
              role="option"
              :aria-selected="listSortMode === option.value"
              @click="selectSortMode(option.value)"
            >
              {{ option.label }}
            </button>
          </div>
        </div>
      </div>

      <ul class="prop-list">
        <li
          v-for="item in displayItems"
          :key="item.id"
          class="prop-item"
          :class="{ 'is-active': selectedItem?.id === item.id, 'prop-complex': !item.isProperty }"
          tabindex="0"
          role="button"
          @click="focusItem(item)"
          @keydown.enter.prevent="focusItem(item)"
        >
          <span v-if="item.isProperty" class="prop-thumb">
            <img
              v-if="item.thumbnailUrl"
              :src="item.thumbnailUrl"
              :alt="`${item.title} 대표 이미지`"
              loading="lazy"
            />
            <span v-else class="prop-thumb__empty" aria-hidden="true">매물</span>
            <span class="ptag">{{ item.typeLabel }}</span>
          </span>
          <span class="prop-body">
            <span class="prop-price">{{ item.title }}</span>
            <PetPolicyBadge v-if="item.isProperty" :policy="item.petPolicy" compact />
            <span class="prop-type">{{ item.typeLabel }}</span>
            <span class="prop-meta">{{ item.description }}</span>
          </span>
        </li>
        <li v-if="!displayItems.length" class="prop-item" style="cursor: default; color: #999">
          {{ emptyMessage }}
        </li>
      </ul>
    </section>

    <!-- DETAIL PANEL -->
    <section
      class="panel-detail"
      :class="{ 'is-open': !!selectedItem }"
      :aria-hidden="!selectedItem"
    >
      <button v-if="selectedItem" class="detail-close" aria-label="닫기" @click="clearSelection">
        <svg
          viewBox="0 0 24 24"
          width="20"
          height="20"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
        >
          <line x1="6" y1="6" x2="18" y2="18" />
          <line x1="18" y1="6" x2="6" y2="18" />
        </svg>
      </button>
      <div v-if="selectedItem" class="detail-scroll">
        <div
          class="detail-view"
          :class="{ 'has-hero': selectedItem.isProperty && selectedHeroImage }"
        >
          <section
            v-if="selectedItem.isProperty && selectedHeroImage"
            class="detail-gallery"
            aria-label="매물 사진"
          >
            <figure class="detail-hero">
              <img
                :src="selectedHeroImage.imageUrl"
                :alt="`${selectedItem.title} ${selectedImageIndex + 1}번째 사진`"
                decoding="async"
              />
              <figcaption
                v-if="selectedHeroImage.distorted === true"
                class="detail-hero__ratio-badge"
              >
                <span aria-hidden="true">⚠️</span> 비율 왜곡 의심
              </figcaption>
            </figure>
            <p v-if="hasDistortedImage" class="detail-gallery-warning" role="alert">
              <span class="detail-gallery-warning__icon" aria-hidden="true">⚠️</span>
              일부 사진의 비율이 실제와 다를 수 있어요(가로로 늘린 흔적 감지). 면적·구조는 사진보다
              매물 정보를 확인하세요.
            </p>
            <p v-if="propertyImagesLoading" class="detail-gallery-status" role="status">
              사진을 불러오는 중입니다.
            </p>
            <div
              v-if="selectedPropertyImages.length > 1"
              class="detail-thumbs"
              aria-label="다른 매물 사진"
            >
              <button
                v-for="(image, index) in selectedPropertyImages"
                :key="`${image.imageUrl}-${index}`"
                type="button"
                class="detail-thumb"
                :class="{ 'is-active': selectedImageIndex === index }"
                :aria-label="`${selectedItem.title} ${index + 1}번째 사진 보기${
                  image.distorted === true ? ' (비율 왜곡 의심)' : ''
                }`"
                :aria-pressed="selectedImageIndex === index"
                @click="selectedImageIndex = index"
              >
                <span
                  v-if="image.distorted === true"
                  class="detail-thumb__ratio-badge"
                  aria-hidden="true"
                  >⚠️</span
                >
                <img :src="image.imageUrl" :alt="`${index + 1}번째 매물 사진 썸네일`" />
              </button>
            </div>
            <p v-if="propertyImagesError" class="detail-gallery-error" role="alert">
              {{ propertyImagesError }}
            </p>
          </section>
          <div class="dt-head">
            <div class="dt-head-top">
              <span class="dt-tag">{{ selectedItem.typeLabel }}</span>
            </div>
            <h2 class="dt-price">{{ selectedItem.title }}</h2>
            <PetPolicyBadge v-if="selectedItem.isProperty" :policy="selectedItem.petPolicy" />
            <p class="dt-addr">{{ selectedItem.description }}</p>
          </div>

          <div v-if="!selectedItem.isComplex" class="dt-block">
            <h3 class="dt-block-title">기본 정보</h3>
            <table class="dt-table">
              <tr v-for="detail in selectedItem.details" :key="detail.label">
                <th>{{ detail.label }}</th>
                <td>{{ detail.value }}</td>
              </tr>
            </table>
          </div>

          <!-- 옵션 — 매물등록 시 입력한 옵션(property_options) -->
          <div v-if="selectedItem.isProperty && displayOptions.length" class="dt-block">
            <h3 class="dt-block-title">
              옵션 <span class="dt-opt-count">{{ displayOptions.length }}개</span>
            </h3>
            <ul class="dt-opt-grid">
              <li v-for="opt in displayOptions" :key="opt.code" class="dt-opt">
                <span class="dt-opt-ico" aria-hidden="true">{{ opt.icon }}</span>
                <span class="dt-opt-name">{{ opt.label }}</span>
              </li>
            </ul>
          </div>

          <!-- 위치 및 주변시설 — 매물 좌표 기준 미니 지도 + 전용 반려생활 시설 토글 -->
          <div v-if="selectedItem.isProperty" class="dt-block">
            <h3 class="dt-block-title">위치 및 주변시설</h3>
            <p v-if="selectedItem.addressText" class="dt-loc-addr">
              {{ selectedItem.addressText }}
            </p>
            <div class="dt-minimap dt-minimap--live" aria-label="매물 위치 지도">
              <!-- 카카오가 자체 DOM을 심는 캔버스. 매물마다 key로 새 노드를 만들어 Vue 패치 충돌을 막는다. -->
              <div
                id="detail-minimap"
                :key="selectedItem.propertyId"
                class="dt-minimap__canvas"
              ></div>
              <span v-if="!detailMapReady" class="dt-minimap__hint">지도를 불러오는 중…</span>
            </div>
            <div
              ref="facilScrollRef"
              class="dt-facil-cats"
              role="group"
              aria-label="주변시설 표시 선택"
              @pointerdown="onFacilPointerDown"
              @pointermove="onFacilPointerMove"
              @pointerup="onFacilPointerUp"
              @pointerleave="onFacilPointerUp"
              @click.capture="onFacilClickCapture"
            >
              <button
                v-for="cat in detailFacilityCategories"
                :key="cat.key"
                type="button"
                class="dt-facil-cat"
                :class="{ 'is-on': detailFacilityOn[cat.key] }"
                :style="{ '--c': cat.color }"
                :aria-pressed="detailFacilityOn[cat.key]"
                :disabled="!detailMapReady"
                @click="toggleDetailFacility(cat)"
              >
                <span class="dt-facil-badge" aria-hidden="true">
                  <svg
                    viewBox="0 0 24 24"
                    class="dt-facil-svg"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="1.7"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  >
                    <path :d="cat.path" />
                  </svg>
                  <span
                    v-if="detailFacilityOn[cat.key] && detailFacilityCounts[cat.key]"
                    class="dt-facil-count"
                    >{{ detailFacilityCounts[cat.key] }}</span
                  >
                </span>
                <span class="dt-facil-name">{{ cat.label }}</span>
              </button>
            </div>
          </div>

          <!-- 단지 시세 추이 (실거래가) — 디자인 deal-chart 그래프 -->
          <div v-if="selectedItem.isComplex" class="dt-block">
            <h3 class="dt-block-title">시세 추이 <span class="pp-card-sub">월별 평균</span></h3>
            <p v-if="complexLoading" class="reg-access-note">불러오는 중…</p>
            <div v-else-if="trendChart" class="deal-chart">
              <svg viewBox="0 0 600 240" preserveAspectRatio="none" class="deal-chart-svg">
                <line x1="0" y1="60" x2="600" y2="60" stroke="#f0f1f3" />
                <line x1="0" y1="120" x2="600" y2="120" stroke="#f0f1f3" />
                <line x1="0" y1="180" x2="600" y2="180" stroke="#f0f1f3" />
                <polyline
                  :points="trendChart.polyline"
                  fill="none"
                  stroke="#2f7d5c"
                  stroke-width="3"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
                <circle :cx="trendChart.last[0]" :cy="trendChart.last[1]" r="5" fill="#2f7d5c" />
              </svg>
              <div class="deal-chart-x">
                <span v-for="(l, i) in trendChart.labels" :key="i">{{ l }}</span>
              </div>
            </div>
            <p v-else class="reg-access-note">추이를 그릴 데이터가 부족합니다.</p>
          </div>

          <!-- 단지 거래 내역 (실거래가) -->
          <div v-if="selectedItem.isComplex" class="dt-block">
            <h3 class="dt-block-title">거래 내역</h3>
            <table v-if="complexDeals.length" class="board-table deal-history">
              <thead>
                <tr>
                  <th>계약일</th>
                  <th>거래</th>
                  <th>금액</th>
                  <th>면적</th>
                  <th>층</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(d, i) in complexDeals" :key="i">
                  <td>{{ String(d.deal_date).slice(0, 10) }}</td>
                  <td>{{ dealRowType(d) }}</td>
                  <td class="strong">{{ dealAmountLabel(d) }}</td>
                  <td>{{ d.exclusive_area_m2 }}㎡</td>
                  <td>{{ Number.isFinite(d.floor) ? d.floor + '층' : '-' }}</td>
                </tr>
              </tbody>
            </table>
            <p v-else-if="!complexLoading" class="reg-access-note">거래 내역이 없습니다.</p>
          </div>

          <!-- 단지 정보 -->
          <div v-if="selectedItem.isComplex" class="dt-block">
            <h3 class="dt-block-title">단지 정보</h3>
            <table class="dt-table">
              <tbody>
                <tr>
                  <th>법정동</th>
                  <td>{{ selectedItem.umdName || '-' }}</td>
                </tr>
                <tr>
                  <th>준공</th>
                  <td>{{ selectedItem.buildYear || '-' }}</td>
                </tr>
                <tr>
                  <th>면적 구성</th>
                  <td>{{ complexAreas || '-' }}</td>
                </tr>
                <tr>
                  <th>표시 거래 수</th>
                  <td>{{ complexDeals.length }}건</td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- 이 단지 매물 보기 -->
          <div v-if="selectedItem.isComplex" class="deal-cta-wrap">
            <button type="button" class="cta-main deal-goto-listing" @click="gotoListing">
              이 단지 매물 보기
            </button>
          </div>

          <!-- 관심매물 · 비교 담기 (작은 버튼 한 줄) -->
          <div v-if="selectedItem.isProperty" class="dt-block">
            <div class="dt-actions">
              <button
                v-if="selectedItem.canFavorite"
                type="button"
                class="dt-btn dt-btn--ghost dt-btn--fav"
                :class="{ 'is-fav': selectedPropertyFavorited }"
                :disabled="favoriteBusy"
                :aria-pressed="selectedPropertyFavorited"
                :aria-label="selectedPropertyFavorited ? '관심매물 해제' : '관심매물 등록'"
                @click="toggleFavorite(selectedItem)"
              >
                <svg
                  class="dt-fav-heart"
                  viewBox="0 0 24 24"
                  width="16"
                  height="16"
                  :fill="selectedPropertyFavorited ? 'currentColor' : 'none'"
                  stroke="currentColor"
                  stroke-width="1.8"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  aria-hidden="true"
                >
                  <path
                    d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"
                  />
                </svg>
                관심매물
              </button>
              <button
                type="button"
                class="dt-btn dt-btn--ghost"
                :class="{ 'is-on': isInCompare(selectedItem) }"
                @click="toggleCompare(selectedItem)"
              >
                {{ isInCompare(selectedItem) ? '비교에서 빼기' : '비교 담기' }}
              </button>
            </div>
          </div>

          <!-- 펫자리 적합도 -->
          <div v-if="selectedItem.isProperty" class="dt-block">
            <h3 class="dt-block-title">펫자리 적합도</h3>
            <p v-if="scoreLoading" class="reg-access-note">반려생활 적합도를 불러오는 중…</p>
            <template v-else>
              <PetFitScoreSummary
                :score="propertyScore"
                :weights="scoreWeights"
                :pet-policy="selectedItem.petPolicy"
              />
            </template>
          </div>

          <!-- 등록자 정보 — 중개사(중개사무소) 또는 집주인 직접 등록 -->
          <div v-if="selectedItem.isProperty && propertyRegistrant" class="dt-block">
            <h3 class="dt-block-title">{{ registrantTitle }}</h3>

            <div class="reg-card">
              <div class="reg-head">
                <span class="reg-avatar" aria-hidden="true">
                  {{ propertyRegistrant.type === 'AGENT' ? '🏢' : '👤' }}
                </span>
                <span class="reg-title">
                  <span class="reg-office">{{ registrantHeadName }}</span>
                  <span
                    v-if="propertyRegistrant.type === 'AGENT' && propertyRegistrant.verified"
                    class="reg-badge"
                    >인증</span
                  >
                  <span
                    v-else-if="propertyRegistrant.type === 'AGENT'"
                    class="reg-badge reg-badge--agent"
                    >중개사</span
                  >
                  <span v-else class="reg-badge reg-badge--owner">집주인 직접</span>
                </span>
              </div>

              <table v-if="propertyRegistrant.type === 'AGENT'" class="reg-table">
                <tbody>
                  <tr v-if="propertyRegistrant.officeAddress">
                    <th>주소</th>
                    <td>{{ propertyRegistrant.officeAddress }}</td>
                  </tr>
                  <tr v-if="propertyRegistrant.officeName && propertyRegistrant.name">
                    <th>대표명</th>
                    <td>{{ propertyRegistrant.name }}</td>
                  </tr>
                  <tr v-if="propertyRegistrant.businessRegistrationNo">
                    <th>사업자등록번호</th>
                    <td>{{ propertyRegistrant.businessRegistrationNo }}</td>
                  </tr>
                  <tr v-if="propertyRegistrant.realtorLicenseNo">
                    <th>중개사무소 등록번호</th>
                    <td>{{ propertyRegistrant.realtorLicenseNo }}</td>
                  </tr>
                  <tr v-if="propertyRegistrant.officePhone">
                    <th>대표번호</th>
                    <td>
                      <a :href="`tel:${propertyRegistrant.officePhone}`">{{
                        propertyRegistrant.officePhone
                      }}</a>
                    </td>
                  </tr>
                </tbody>
              </table>
              <p
                v-if="propertyRegistrant.type === 'AGENT' && !propertyRegistrant.officeName"
                class="reg-owner-note"
              >
                중개사가 등록한 매물입니다. 사무소 정보는 등록되어 있지 않습니다.
              </p>

              <p v-if="propertyRegistrant.type === 'OWNER'" class="reg-owner-note">
                개인이 직접 등록한 매물입니다. 문의는 아래 채팅으로 연결해 주세요.
              </p>
            </div>

            <!-- 채팅하기 — 등록자 정보 바로 아래 -->
            <div class="reg-chat">
              <button
                v-if="auth.isAuthenticated"
                type="button"
                class="dt-btn dt-btn--primary"
                :disabled="chatStarting"
                @click="startChat"
              >
                <svg
                  viewBox="0 0 24 24"
                  width="16"
                  height="16"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.8"
                  aria-hidden="true"
                >
                  <path
                    d="M21 11.5a8.38 8.38 0 0 1-8.5 8.5 9 9 0 0 1-4-1L3 20l1.5-5a8.5 8.5 0 1 1 16.5-3.5Z"
                  />
                </svg>
                {{ chatStarting ? '채팅방 여는 중…' : '등록자와 채팅하기' }}
              </button>
              <p v-else class="reg-access-note">로그인하면 매물 등록자와 채팅할 수 있어요.</p>
              <p v-if="chatError" class="reg-access-note" role="alert" style="color: #c0392b">
                {{ chatError }}
              </p>
            </div>
          </div>

          <!-- 후기 -->
          <div v-if="selectedItem.isProperty" class="dt-block">
            <h3 class="dt-block-title">
              거래 후기 ({{ propertyReviews.length }})
              <button
                type="button"
                class="dt-btn dt-btn--ghost dt-btn--sm"
                @click="openReviewModal"
              >
                후기 작성
              </button>
            </h3>
            <p class="reg-access-note">거래를 완료한 구매자는 매물당 한 번 작성할 수 있습니다.</p>
            <p v-if="reviewError" class="reg-access-note" style="color: #c0392b" role="alert">
              {{ reviewError }}
            </p>
            <p v-if="reviewsLoading" class="reg-access-note">후기를 불러오는 중…</p>
            <PropertyReviewList v-else :reviews="propertyReviews" />
          </div>

          <!-- 신고 -->
          <div v-if="selectedItem.isProperty" class="dt-block">
            <button type="button" class="dt-btn dt-btn--ghost" @click="openReportModal">
              허위·부정확 신고
            </button>
            <p v-if="reportMessage" class="reg-access-note" style="color: #2f6f4f" role="status">
              {{ reportMessage }}
            </p>
          </div>

          <div class="dt-bottom-space"></div>
        </div>
      </div>
    </section>

    <!-- MAP -->
    <section class="map">
      <div id="property-map" class="map-mount" aria-label="지역 데이터 지도"></div>
    </section>
  </div>

  <ReviewModal
    v-if="showReviewModal && selectedItem?.isProperty"
    :property-id="selectedItem.propertyId"
    :property-title="selectedItem.title"
    @auth-required="handleReviewAuthRequired"
    @created="onReviewCreated"
    @close="showReviewModal = false"
  />
  <PropertyReportModal
    v-if="showReportModal && selectedItem?.isProperty"
    :property-id="selectedItem.propertyId"
    :property-title="selectedItem.title"
    @created="onReportCreated"
    @close="showReportModal = false"
  />

  <!-- 비교 바 (매물 2개 담으면 견적 비교) -->
  <div v-if="compareItems.length" class="cmp-bar" role="region" aria-label="매물 비교 담기">
    <span class="cmp-bar-label">비교 {{ compareItems.length }}/2</span>
    <span v-for="c in compareItems" :key="c.propertyId" class="cmp-bar-chip">
      {{ c.title }}
      <button type="button" aria-label="비교에서 빼기" @click="removeCompare(c.propertyId)">
        ×
      </button>
    </span>
    <button type="button" class="cmp-bar-go" :disabled="compareItems.length < 2" @click="goCompare">
      비교하기
    </button>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { apiFetch, queryString } from '../api';
import PetFitScoreSummary from '../components/PetFitScoreSummary.vue';
import PetPolicyBadge from '../components/PetPolicyBadge.vue';
import PropertyReportModal from '../components/PropertyReportModal.vue';
import PropertyReviewList from '../components/PropertyReviewList.vue';
import RegionSelectors from '../components/RegionSelectors.vue';
import ReviewModal from '../components/ReviewModal.vue';
import { auth } from '../stores/auth';
import { floatingChat } from '../stores/floatingChat';
import { DEFAULT_WEIGHTS, toDisplayWeights } from '../utils/pet-fit-score';
import { petAllowedValue, petPolicyStatus, petSizeLabel, petTypeLabels } from '../utils/pet-policy';
import { formatKrw } from '../utils/price';
import { createKakaoMap } from '../utils/kakaoMap';

const route = useRoute();
const router = useRouter();
const selectedRegion = ref({
  sido: route.query.sido || '',
  sidoName: route.query.sidoName || '',
  gugun: route.query.gugun || '',
  gugunName: route.query.gugunName || '',
  dong: route.query.dong || '',
  dongName: route.query.dongName || '',
});
const dealType = ref(route.query.dealType || 'apt-deal');
const sigunguCoords = ref({});
const dataItems = ref([]);
const selectedItem = ref(null);
const errorMessage = ref('');
const isLoading = ref(false);
const searched = ref(false);
const regionsReady = ref(false);
const listMode = ref('listing');
const visibleLayers = reactive({
  propertyAvailable: true,
  propertySold: true,
  deal: true,
  // 오버레이 레이어 — 기본은 꺼두고 '보기' 칩에서 체크하면 마커 표시
  veterinary: false,
  walking: false,
  petService: false,
  subway: false,
});

const PROPERTY_MARKER_COLOR = '#2f6f4f';

// 보기 레이어 색상 — 색은 통일하고 아이콘 모양과 라벨로 구분
const LAYER_COLORS = {
  veterinary: '#d9485f',
  walking: '#258b63',
  petService: '#d66a2f',
  subway: '#0284c7',
};

// '보기' 칩: 지도에 켜고 끄는 표시 레이어
const viewOptions = [
  { key: 'veterinary', label: '동물병원', short: '동물병원', color: LAYER_COLORS.veterinary },
  { key: 'walking', label: '산책로·공원', short: '산책', color: LAYER_COLORS.walking },
  {
    key: 'petService',
    label: '반려동물 서비스',
    short: '펫서비스',
    color: LAYER_COLORS.petService,
  },
  { key: 'subway', label: '지하철역', short: '지하철', color: LAYER_COLORS.subway },
];

// 보기 칩에 선택된 레이어를 색 점 + 라벨로 표시 (거래유형 칩처럼)
const selectedViewLayers = computed(() => viewOptions.filter((v) => visibleLayers[v.key]));

const propertyItems = ref([]);
const propertyReviews = ref([]);
const reviewsLoading = ref(false);
const reviewError = ref('');
const propertyScore = ref(null);
const scoreLoading = ref(false);
const scoreWeights = ref({ ...DEFAULT_WEIGHTS });
const showReviewModal = ref(false);
const showReportModal = ref(false);
const reportMessage = ref('');
const complexDeals = ref([]);
const complexTrend = ref([]);
const complexLoading = ref(false);
const favoritePropertyIds = ref(new Set());
const favoriteBusy = ref(false);
const recentPropertyItems = ref([]);
const recentPropertiesLoading = ref(false);
const selectedPropertyImages = ref([]);
const selectedImageIndex = ref(0);
const propertyImagesLoading = ref(false);
const propertyImagesError = ref('');

// 상세 패널 미니 지도 — 펫자리 전용 생활시설 API와 카카오 일반 생활 카테고리를 함께 사용한다.
// 동물병원·산책 공간·펫 서비스는 전용 백엔드 데이터만 사용해 일반 시설을 오인하지 않는다.
// icon=지도 핀용 이모지, path=버튼 배지용 라인 아이콘(단일 path, 24x24 stroke)
const detailFacilityCategories = [
  {
    key: 'veterinary',
    label: '동물병원',
    icon: 'VET',
    endpoint: '/veterinary-clinics',
    color: LAYER_COLORS.veterinary,
    path: 'M5 20V8l7-4 7 4v12 M3 20h18 M12 10v6 M9 13h6',
  },
  {
    key: 'walking',
    label: '산책로·공원',
    icon: 'P',
    endpoint: '/walking-spaces',
    color: LAYER_COLORS.walking,
    path: 'M12 21V9 M7 13l5-10 5 10 M5 21h14',
  },
  {
    key: 'petService',
    label: '반려동물 서비스',
    icon: 'PET',
    endpoint: '/pet-services',
    color: LAYER_COLORS.petService,
    path: 'M8 12c-3 0-4 2-3 4 1 2 3 1 7 1s6 1 7-1c1-2 0-4-3-4 M7 8a2 2 0 1 0 0-4 M12 7a2 2 0 1 0 0-4 M17 8a2 2 0 1 0 0-4',
  },
  {
    key: 'subway',
    label: '지하철역',
    icon: '🚇',
    code: 'SW8',
    color: '#0284c7',
    path: 'M8 4h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M6 10h12 M9 19l-2 2 M15 19l2 2',
  },
  {
    key: 'convenience',
    label: '편의점',
    icon: '🏪',
    code: 'CS2',
    color: '#16a34a',
    path: 'M5 9l1-4h12l1 4 M6 9v10h12V9 M5 9h14 M10 19v-5h4v5',
  },
  {
    key: 'mart',
    label: '마트',
    icon: '🛒',
    code: 'MT1',
    color: '#ea580c',
    path: 'M3 5h2l2 10h10l2-7H6 M9 19a1 1 0 1 0 2 0 1 1 0 1 0-2 0z M15 19a1 1 0 1 0 2 0 1 1 0 1 0-2 0z',
  },
  {
    key: 'cafe',
    label: '카페',
    icon: '☕',
    code: 'CE7',
    color: '#b45309',
    path: 'M5 9h12v4a5 5 0 0 1-5 5h-2a5 5 0 0 1-5-5V9z M17 10h2a2 2 0 0 1 0 4h-2 M8 3v2 M11 3v2 M14 3v2',
  },
  {
    key: 'bank',
    label: '은행',
    icon: '🏦',
    code: 'BK9',
    color: '#7c3aed',
    path: 'M4 9l8-5 8 5 M5 9v9 M19 9v9 M9 9v9 M15 9v9 M3 20h18',
  },
];
const detailFacilityOn = reactive({});
const detailFacilityCounts = reactive({});
detailFacilityCategories.forEach((cat) => {
  detailFacilityOn[cat.key] = false;
  detailFacilityCounts[cat.key] = 0;
});
const detailMapReady = ref(false);
let detailMapBundle;
let detailPropertyMarker;
let detailRelayoutTimer;
let detailResizeObserver;
const detailFacilityMarkers = {};

// 주변시설 버튼 한 줄 가로 스크롤 — 빈 공간을 눌러 끌면 옆으로 더 보인다
const facilScrollRef = ref(null);
const facilDrag = { active: false, startX: 0, startScroll: 0, moved: false };

function onFacilPointerDown(event) {
  const el = facilScrollRef.value;
  if (!el) {
    return;
  }
  facilDrag.active = true;
  facilDrag.moved = false;
  facilDrag.startX = event.clientX;
  facilDrag.startScroll = el.scrollLeft;
  el.classList.add('is-dragging');
}

function onFacilPointerMove(event) {
  if (!facilDrag.active || !facilScrollRef.value) {
    return;
  }
  const dx = event.clientX - facilDrag.startX;
  if (Math.abs(dx) > 4) {
    facilDrag.moved = true;
  }
  facilScrollRef.value.scrollLeft = facilDrag.startScroll - dx;
}

function onFacilPointerUp() {
  facilDrag.active = false;
  facilScrollRef.value?.classList.remove('is-dragging');
}

// 끌어서 스크롤한 경우에는 버튼 토글이 눌리지 않게 클릭을 막는다
function onFacilClickCapture(event) {
  if (facilDrag.moved) {
    event.stopPropagation();
    event.preventDefault();
    facilDrag.moved = false;
  }
}

// 옵션(매물등록 시 입력) — 코드→라벨·아이콘. 백엔드 PropertyOption ENUM과 일치.
const OPTION_META = {
  REFRIGERATOR: { label: '냉장고', icon: '🧊' },
  WASHER: { label: '세탁기', icon: '🧺' },
  AIR_CONDITIONER: { label: '에어컨', icon: '❄️' },
  TV: { label: 'TV', icon: '📺' },
  BED: { label: '침대', icon: '🛏️' },
  MICROWAVE: { label: '전자레인지', icon: '🍱' },
};
const propertyOptions = ref([]);
const propertyOptionsLoading = ref(false);
const propertyRegistrant = ref(null);
const propertyRegistrantLoading = ref(false);

// 등록자 카드 표시용 — 중개사면 사무소명(없으면 중개사 이름), 집주인이면 이름
const registrantTitle = computed(() => {
  const r = propertyRegistrant.value;
  if (!r) {
    return '';
  }
  if (r.type === 'AGENT') {
    return r.officeName ? '중개사무소 정보' : '중개사 정보';
  }
  return '등록자 정보';
});
const registrantHeadName = computed(() => {
  const r = propertyRegistrant.value;
  if (!r) {
    return '';
  }
  return r.type === 'AGENT' ? r.officeName || r.name : r.name;
});

const displayOptions = computed(() =>
  propertyOptions.value
    .map((option) => {
      const code = option.optionType || option.option_type;
      const meta = OPTION_META[code];
      if (!meta) {
        return null;
      }
      return { code, label: meta.label, icon: meta.icon, source: option.source };
    })
    .filter(Boolean)
);

let mapBundle;
let markers = [];
let lastClusterLevel = null;
let initialSearchDone = false;
let propertyImagesRequestId = 0;
// 관심매물/추천 등에서 ?propertyId=로 넘어오면 그 매물로 지도 이동·상세 열기(1회성)
let pendingFocusId = Number(route.query.propertyId) || null;

const PROPERTY_LAYERS = new Set(['propertyAvailable', 'propertySold']);

const PROPERTY_TYPE_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '단독·주택',
  ROOM: '원룸',
  OTHER: '기타',
};
const PROPERTY_TYPE_SHORT_LABELS = {
  APARTMENT: '아파트',
  OFFICETEL: '오피스텔',
  VILLA: '빌라',
  HOUSE: '주택',
  ROOM: '원룸',
  OTHER: '기타',
};
const kakaoPlaceLayers = [
  {
    key: 'subway',
    label: '지하철역',
    icon: '역',
    categoryGroupCode: 'SW8',
    color: LAYER_COLORS.subway,
  },
];

const selectedRegionLabel = computed(() => {
  const label = [
    selectedRegion.value.sidoName,
    selectedRegion.value.gugunName,
    selectedRegion.value.dongName,
  ]
    .filter(Boolean)
    .join(' ');
  return label || '전체';
});

const allItems = computed(() => [...propertyItems.value, ...dataItems.value]);
const visibleItems = computed(() =>
  allItems.value.filter((item) => visibleLayers[item.layer] !== false)
);
const selectedHeroImage = computed(
  () => selectedPropertyImages.value[selectedImageIndex.value] || null
);
// 매물 사진 중 하나라도 비율 왜곡(가로 늘림)으로 감지되면 상세에 경고를 띄운다.
const hasDistortedImage = computed(() =>
  selectedPropertyImages.value.some((image) => image?.distorted === true)
);
const modeItems = computed(() =>
  listMode.value === 'deal'
    ? visibleItems.value.filter((item) => item.layer === 'deal')
    : visibleItems.value.filter((item) => item.isProperty)
);

// rail 뷰 전환 (페이지 이동 X): 매물/관심/최근
const railMode = ref('listing');
const listSortMode = ref('petFit');
const sortMenuOpen = ref(false);
const sortOptions = [
  { value: 'petFit', label: '펫자리 적합도순' },
  { value: 'latest', label: '최신순' },
  { value: 'priceHigh', label: '높은가격순' },
  { value: 'priceLow', label: '낮은가격순' },
];
const selectedSortLabel = computed(
  () => sortOptions.find((option) => option.value === listSortMode.value)?.label || '맞춤순'
);

const favoriteItems = computed(() =>
  propertyItems.value.filter((item) => favoritePropertyIds.value.has(Number(item.propertyId)))
);
const recentItems = computed(() =>
  recentPropertyItems.value.filter((item) => visibleLayers[item.layer] !== false)
);

const panelItems = computed(() => {
  if (railMode.value === 'favorite') {
    return favoriteItems.value;
  }
  if (railMode.value === 'recent') {
    return recentItems.value;
  }
  if (railMode.value === 'listing') {
    return modeItems.value;
  }
  return [];
});

const RAIL_LABELS = {
  listing: '매물',
  favorite: '관심 매물',
  recent: '최근 본 매물',
};
const railLabel = computed(() =>
  railMode.value === 'listing' ? selectedRegionLabel.value : RAIL_LABELS[railMode.value]
);
const emptyMessage = computed(() => {
  if (railMode.value === 'favorite') {
    return auth.isAuthenticated
      ? '관심 매물이 없습니다.'
      : '로그인 후 관심 매물을 확인할 수 있습니다.';
  }
  if (railMode.value === 'recent') {
    if (!auth.isAuthenticated) {
      return '로그인 후 최근 본 매물을 확인할 수 있습니다.';
    }
    return recentPropertiesLoading.value
      ? '최근 본 매물을 불러오는 중입니다.'
      : '최근 본 매물이 없습니다.';
  }
  return searched.value
    ? '표시할 데이터가 없습니다.'
    : '지역을 선택해 조회하거나 지도를 움직여 보세요.';
});

// ----- 필터 칩 상태 (디자인 필터바) -----
const openChip = ref(null);
const keyword = ref('');
const tradeFilter = ref(''); // 매매/전세/월세
const priceMax = ref(50); // 억 (50 = 제한없음)
const typeSel = ref([]); // 건물종류 코드
const sizeSel = ref([]); // 전용면적 구간 키

const tradeOptions = ['매매', '전세', '월세'];
const typeOptions = [
  { code: 'APARTMENT', label: '아파트' },
  { code: 'VILLA', label: '빌라·투룸' },
  { code: 'ROOM', label: '원룸' },
  { code: 'OFFICETEL', label: '오피스텔' },
  { code: 'OTHER', label: '상가·사무실' },
  { code: 'HOUSE', label: '주택·다가구' },
];
const sizeOptions = [
  { key: 's1', label: '~10평', max: 33 },
  { key: 's2', label: '10~20평', min: 33, max: 66 },
  { key: 's3', label: '20~30평', min: 66, max: 99 },
  { key: 's4', label: '30평~', min: 99 },
];
const TRADE_CODE = { 매매: 'SALE', 전세: 'JEONSE', 월세: 'MONTHLY_RENT' };

function toggleChip(key) {
  openChip.value = openChip.value === key ? null : key;
  sortMenuOpen.value = false;
}
function toggleSortMenu() {
  sortMenuOpen.value = !sortMenuOpen.value;
  openChip.value = null;
}
function selectSortMode(value) {
  listSortMode.value = value;
  sortMenuOpen.value = false;
}
function closeChips() {
  openChip.value = null;
  sortMenuOpen.value = false;
}
function matchesSize(area) {
  if (!sizeSel.value.length) {
    return true;
  }
  const a = Number(area);
  if (!Number.isFinite(a)) {
    return false;
  }
  return sizeOptions.some(
    (s) =>
      sizeSel.value.includes(s.key) &&
      (s.min === undefined || a >= s.min) &&
      (s.max === undefined || a < s.max)
  );
}

// 칩 필터를 적용한 최종 목록 (목록·카운트에 사용)
const displayItems = computed(() => {
  const kw = keyword.value.trim();
  const filtered = panelItems.value.filter((it) => {
    if (kw && !String(it.title || '').includes(kw)) {
      return false;
    }
    if (
      priceMax.value < 50 &&
      Number.isFinite(it.priceWon) &&
      it.priceWon > priceMax.value * 100000000
    ) {
      return false;
    }
    if (
      typeSel.value.length &&
      it.propertyTypeCode &&
      !typeSel.value.includes(it.propertyTypeCode)
    ) {
      return false;
    }
    if (
      tradeFilter.value &&
      it.tradeTypeCode &&
      it.tradeTypeCode !== TRADE_CODE[tradeFilter.value]
    ) {
      return false;
    }
    if (sizeSel.value.length && Number.isFinite(it.areaM2) && !matchesSize(it.areaM2)) {
      return false;
    }
    return true;
  });
  return [...filtered].sort(compareListItems);
});

function compareListItems(left, right) {
  if (listSortMode.value === 'latest') {
    return compareLatestItems(left, right);
  }
  if (listSortMode.value === 'priceHigh') {
    return comparePriceItems(left, right, 'desc');
  }
  if (listSortMode.value === 'priceLow') {
    return comparePriceItems(left, right, 'asc');
  }
  return comparePetFitItems(left, right);
}

function comparePetFitItems(left, right) {
  const scoreDiff = scoreValue(right) - scoreValue(left);
  if (scoreDiff !== 0) {
    return scoreDiff;
  }
  return compareLatestItems(left, right);
}

function compareLatestItems(left, right) {
  const latestDiff = timeValue(right) - timeValue(left);
  if (latestDiff !== 0) {
    return latestDiff;
  }
  return idValue(right) - idValue(left);
}

function comparePriceItems(left, right, direction) {
  const leftPrice = priceValue(left);
  const rightPrice = priceValue(right);
  const leftMissing = leftPrice === null;
  const rightMissing = rightPrice === null;

  if (leftMissing && rightMissing) {
    return compareLatestItems(left, right);
  }
  if (leftMissing) {
    return 1;
  }
  if (rightMissing) {
    return -1;
  }

  const priceDiff = direction === 'asc' ? leftPrice - rightPrice : rightPrice - leftPrice;
  if (priceDiff !== 0) {
    return priceDiff;
  }
  return compareLatestItems(left, right);
}

function scoreValue(item) {
  if (petAllowedValue(item.petPolicy) !== true) {
    return Number.NEGATIVE_INFINITY;
  }
  const score = Number(item.petFitScore);
  return Number.isFinite(score) ? score : Number.NEGATIVE_INFINITY;
}

function timeValue(item) {
  const candidates = [item.createdAt, item.viewedAt, item.updatedAt];
  for (const value of candidates) {
    const time = Date.parse(value);
    if (Number.isFinite(time)) {
      return time;
    }
  }
  return 0;
}

function priceValue(item) {
  const price = Number(item.priceWon);
  return Number.isFinite(price) && price > 0 ? price : null;
}

function idValue(item) {
  const id = Number(item.propertyId ?? item.id);
  return Number.isFinite(id) ? id : 0;
}

const isRent = computed(() => dealType.value.includes('rent'));
const selectedPropertyFavorited = computed(
  () =>
    Boolean(selectedItem.value?.isProperty) &&
    favoritePropertyIds.value.has(Number(selectedItem.value.propertyId))
);
// '보기'로 켜는 대량 오버레이 레이어 — 클러스터링 대상(매물·단지 핀은 제외)
const CLUSTER_LAYERS = new Set(['veterinary', 'walking', 'petService', 'subway']);

function clearMarkers() {
  markers.forEach((marker) => mapBundle?.map.removeLayer(marker));
  markers = [];
  mapBundle?.clearClusteredMarkers?.();
}

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

// 실거래 핀에 표시할 압축 가격: 260000000 → '2.6억', 65000000 → '6,500만'
const PRICE_LAYERS = new Set(['deal']);
function compactWon(won) {
  const n = Number(won) || 0;
  if (n <= 0) {
    return '';
  }
  if (n >= 100000000) {
    const eok = n / 100000000;
    return `${Number.isInteger(eok) ? eok : eok.toFixed(1)}억`;
  }
  return `${Math.round(n / 10000).toLocaleString()}만`;
}

function propertyTypeShortLabel(typeCode) {
  return PROPERTY_TYPE_SHORT_LABELS[typeCode] || PROPERTY_TYPE_SHORT_LABELS.OTHER;
}

function markerIcon(item) {
  if (PROPERTY_LAYERS.has(item.layer)) {
    const typeCode = item.propertyTypeCode || 'OTHER';
    const price = compactWon(item.priceWon);
    const shortType = propertyTypeShortLabel(typeCode);
    // 위 칸 = 동 이름(없으면 건물유형), 아래 칸 = 가격(없으면 건물유형) — 네이버 부동산 스타일 2단 핀
    const headLabel = escapeHtml(item.dongName || shortType);
    const priceLabel = escapeHtml(price || shortType);
    const typeLabel = escapeHtml(propertyTypeLabel(typeCode));
    return mapBundle.L.divIcon({
      className: 'map-pin',
      anchor: { x: 0.5, y: 1 },
      zIndex: 16,
      ariaLabel: `${item.title} ${propertyTypeLabel(typeCode)} ${price || shortType}`,
      html: `<span class="map-pin__prop2" style="--head:${item.sold ? '#33384a' : '#2f7d5c'}" title="${typeLabel}"><span class="map-pin__prop2-head">${headLabel}</span><span class="map-pin__prop2-price">${priceLabel}</span></span>`,
    });
  }

  // 실거래 = 매물과 동일한 2단 핀(위: 동 이름 / 아래: 평균가). 색만 달리해 레이어 구분.
  if (PRICE_LAYERS.has(item.layer)) {
    const price = compactWon(item.priceWon) || escapeHtml(item.icon);
    const headLabel = escapeHtml(item.umdName || '실거래');
    return mapBundle.L.divIcon({
      className: 'map-pin',
      anchor: { x: 0.5, y: 1 },
      zIndex: 13,
      ariaLabel: `${item.title} ${price}`,
      html: `<span class="map-pin__prop2" style="--head:${item.color}" title="${escapeHtml(item.title)}"><span class="map-pin__prop2-head">${headLabel}</span><span class="map-pin__prop2-price">${escapeHtml(price)}</span></span>`,
    });
  }
  return mapBundle.L.divIcon({
    className: 'map-pin',
    anchor: { x: 0.5, y: 1 },
    zIndex: 11,
    ariaLabel: `${item.typeLabel} ${item.title}`,
    html: `<span class="map-pin__poi" style="--c:${item.color}"><span class="map-pin__poi-ico">${escapeHtml(item.icon)}</span></span>`,
  });
}

function popupHtml(item) {
  return `
    <article class="kakao-info-window__card">
      <div class="kakao-info-window__top">
        <span class="kakao-info-window__badge">${escapeHtml(item.typeLabel)}</span>
        <strong class="kakao-info-window__title">${escapeHtml(item.title)}</strong>
      </div>
      <p class="kakao-info-window__desc">${escapeHtml(item.description)}</p>
    </article>
  `;
}

// ---- 매물·실거래 핀 클러스터링 (줌아웃 = 개수 버블, 줌인 = 가격 핀) ----
// 이 카카오 레벨 이상(축소)부터 격자로 묶는다. 이하(확대)면 개별 가격 핀을 그대로 보여준다.
const CLUSTER_FROM_LEVEL = 6;

function currentMapLevel() {
  const instance = mapBundle?.map?.instance;
  return instance && typeof instance.getLevel === 'function' ? instance.getLevel() : 1;
}

// 레벨이 커질수록(축소) 격자 셀을 키워 더 넓게 묶는다.
function clusterCellDeg(level) {
  return 0.01 * 2 ** Math.max(0, level - CLUSTER_FROM_LEVEL);
}

// displayItems 를 격자 셀로 묶는다. 셀 대표 좌표는 구성원 평균 위치.
function buildClusters(items, level) {
  const cell = clusterCellDeg(level);
  const cells = new Map();
  items.forEach((item) => {
    const lat = Number(item.lat);
    const lng = Number(item.lng);
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
      return;
    }
    const key = `${Math.floor(lat / cell)}:${Math.floor(lng / cell)}`;
    let group = cells.get(key);
    if (!group) {
      group = { items: [], latSum: 0, lngSum: 0 };
      cells.set(key, group);
    }
    group.items.push(item);
    group.latSum += lat;
    group.lngSum += lng;
  });
  return [...cells.values()].map((group) => ({
    items: group.items,
    lat: group.latSum / group.items.length,
    lng: group.lngSum / group.items.length,
  }));
}

function clusterIcon(count, layer) {
  const color = PRICE_LAYERS.has(layer) ? '#c85f3d' : '#2f7d5c';
  const size = count >= 100 ? 50 : count >= 10 ? 42 : 36;
  const label = count >= 1000 ? '999+' : String(count);
  return mapBundle.L.divIcon({
    className: 'map-pin',
    anchor: { x: 0.5, y: 0.5 },
    zIndex: 20,
    ariaLabel: `매물 ${count}건 묶음 — 클릭하면 확대됩니다`,
    html: `<span class="map-cluster" style="--cl:${color};--sz:${size}px">${label}</span>`,
  });
}

// 클러스터 클릭 → 해당 위치 기준으로 두 단계 확대(idle 이벤트가 재클러스터링).
function zoomIntoCluster(lat, lng) {
  const instance = mapBundle?.map?.instance;
  const kakao = mapBundle?.kakao;
  if (!instance || !kakao) {
    return;
  }
  const target = Math.max(1, currentMapLevel() - 2);
  instance.setLevel(target, { anchor: new kakao.maps.LatLng(lat, lng) });
}

function addPinMarker(item) {
  const marker = mapBundle.L.marker([item.lat, item.lng], { icon: markerIcon(item) })
    .addTo(mapBundle.map)
    .bindPopup(popupHtml(item));
  marker.on('click', () => selectItem(item));
  markers.push(marker);
}

function renderMarkers() {
  if (!mapBundle) {
    return;
  }
  clearMarkers();

  // 매물·단지 핀 = 필터(거래유형/가격/종류/면적/검색)가 적용된 displayItems
  const pinItems = displayItems.value;
  const level = currentMapLevel();
  lastClusterLevel = level;

  if (level >= CLUSTER_FROM_LEVEL && pinItems.length > 1) {
    // 줌아웃: 격자 클러스터링 — 1건 셀은 가격 핀, 2건 이상은 개수 버블(클릭 시 확대)
    buildClusters(pinItems, level).forEach((group) => {
      if (group.items.length === 1) {
        addPinMarker(group.items[0]);
        return;
      }
      const marker = mapBundle.L.marker([group.lat, group.lng], {
        icon: clusterIcon(group.items.length, group.items[0].layer),
      }).addTo(mapBundle.map);
      marker.on('click', () => zoomIntoCluster(group.lat, group.lng));
      markers.push(marker);
    });
  } else {
    // 줌인: 개별 가격 핀
    pinItems.forEach(addPinMarker);
  }

  // 주변 시설 오버레이는 '보기' 레이어 토글만 적용하고 클러스터로 표시한다.
  const overlayItems = visibleItems.value.filter((it) => CLUSTER_LAYERS.has(it.layer));
  mapBundle.setClusteredMarkers?.(overlayItems, (item) => selectItem(item));
}

// 지도 줌이 바뀌면 다시 클러스터링. 격자는 절대 좌표라 단순 패닝(레벨 동일)에는 다시 그리지 않는다.
function handleMapIdle() {
  if (currentMapLevel() === lastClusterLevel) {
    return;
  }
  renderMarkers();
}

// 단지 집계(/deal-complexes) 한 행 → 지도 아이템(단지 단위)
function complexAvgLabel(c) {
  if (isRent.value) {
    const dep = formatKrw(c.avg_amount);
    return c.avg_rent ? `${dep} / ${formatKrw(c.avg_rent)}` : dep;
  }
  return formatKrw(c.avg_amount);
}

// 단지 거래내역 한 건의 금액 라벨 (월세면 보증금/월세)
function dealAmountLabel(d) {
  if (isRent.value && d.monthly_rent) {
    return `${formatKrw(d.deal_amount)} / ${formatKrw(d.monthly_rent)}`;
  }
  return formatKrw(d.deal_amount);
}

function complexToMapItem(c) {
  const avg = complexAvgLabel(c);
  return {
    id: `complex-${c.sigungu_cd}-${c.umd_name}-${c.apt_name}`,
    layer: 'deal',
    isComplex: true,
    aptName: c.apt_name,
    umdName: c.umd_name,
    sigunguCd: c.sigungu_cd,
    typeLabel: '실거래',
    icon: 'D',
    color: '#c85f3d',
    lat: Number(c.lat),
    lng: Number(c.lng),
    priceWon: Number(c.avg_amount || 0),
    buildYear: c.build_year || null,
    title: c.apt_name,
    description: `평균 ${avg} · ${c.umd_name} · 실거래 ${c.cnt}건`,
    details: [
      { label: '평균 거래가', value: avg },
      { label: '법정동', value: c.umd_name || '-' },
      { label: '실거래 건수', value: `${c.cnt}건` },
      { label: '준공', value: c.build_year || '-' },
    ],
  };
}

function petAmenityToMapItem(facility, index, layer) {
  return {
    id: `${layer.key}-${index}-${facility.name}-${facility.latitude}-${facility.longitude}`,
    layer: layer.key,
    typeLabel: layer.label,
    icon: layer.icon,
    color: layer.color,
    lat: Number(facility.latitude),
    lng: Number(facility.longitude),
    title: facility.name,
    description: [facility.subType, facility.address].filter(Boolean).join(' · ') || layer.label,
    details: [
      { label: '분류', value: facility.subType || layer.label },
      { label: '주소', value: facility.address || '-' },
      { label: '전화', value: facility.phone || '-' },
    ],
  };
}

function formatDistance(distance) {
  const meters = Number(distance);
  if (!Number.isFinite(meters) || meters <= 0) {
    return '-';
  }
  if (meters >= 1000) {
    return `${(meters / 1000).toFixed(1)}km`;
  }
  return `${Math.round(meters)}m`;
}

function kakaoPlaceToMapItem(place, index, layer) {
  const distance = formatDistance(place.distance);
  const address = place.road_address_name || place.address_name || '-';
  return {
    id: `${layer.key}-${index}-${place.id || place.place_name}-${place.x}-${place.y}`,
    layer: layer.key,
    typeLabel: layer.label,
    icon: layer.icon,
    color: layer.color,
    lat: Number(place.y),
    lng: Number(place.x),
    title: place.place_name,
    description: `${place.category_name || layer.label} · ${distance}`,
    details: [
      { label: '분류', value: place.category_name || layer.label },
      { label: '거리', value: distance },
      { label: '주소', value: address },
      { label: '전화', value: place.phone || '-' },
    ],
  };
}

function propertyTypeLabel(type) {
  return PROPERTY_TYPE_LABELS[type] || '매물';
}

function propertyTradeLabel(property) {
  if (property.tradeType === 'JEONSE') {
    return `전세 ${formatKrw(property.depositAmount)}`;
  }
  if (property.tradeType === 'MONTHLY_RENT') {
    return `월세 ${formatKrw(property.depositAmount)} / ${formatKrw(property.monthlyRent)}`;
  }
  return `매매 ${formatKrw(property.saleAmount)}`;
}

function propertyToMapItem(property) {
  const sold = Boolean(property.sold);
  const petPolicy = property.petPolicy ?? {
    petAllowed: property.petAllowed ?? null,
    allowedPetTypes: property.allowedPetTypes || [],
    maxPetSize: property.maxPetSize || null,
    maxPetCount: property.maxPetCount ?? null,
    extraDeposit: property.extraDeposit ?? null,
  };
  const policyStatus = petPolicyStatus(petPolicy);
  const policyDetails =
    petAllowedValue(petPolicy) === true
      ? [
          {
            label: '허용 동물',
            value: petTypeLabels(petPolicy.allowedPetTypes).join('·') || '확인 필요',
          },
          { label: '허용 크기', value: petSizeLabel(petPolicy.maxPetSize) },
          {
            label: '최대 마릿수',
            value:
              petPolicy.maxPetCount === null || petPolicy.maxPetCount === undefined
                ? '확인 필요'
                : `${petPolicy.maxPetCount}마리`,
          },
          { label: '추가 보증금', value: formatKrw(petPolicy.extraDeposit) },
        ]
      : [];
  return {
    id: `property-${property.id}`,
    propertyId: property.id,
    isProperty: true,
    canFavorite: !sold,
    sold,
    layer: sold ? 'propertySold' : 'propertyAvailable',
    typeLabel: sold ? '거래완료 매물' : '판매중 매물',
    icon: sold ? '완' : '매',
    color: PROPERTY_MARKER_COLOR,
    lat: property.lat,
    lng: property.lng,
    // 필터용 원본 필드
    propertyTypeCode: property.propertyType,
    tradeTypeCode: property.tradeType,
    petPolicy,
    petFitScore:
      property.petFitScore === null || property.petFitScore === undefined
        ? null
        : Number(property.petFitScore),
    createdAt: property.createdAt,
    priceWon: Number(property.saleAmount || property.depositAmount || 0),
    areaM2: property.areaM2,
    title: property.title,
    addressText: property.address || '',
    dongName: property.eupmyeondong || '',
    thumbnailUrl: property.thumbnailUrl || null,
    description: `${propertyTradeLabel(property)} · ${propertyTypeLabel(property.propertyType)} · 후기 ${property.reviewCount ?? 0}`,
    details: [
      { label: '거래상태', value: sold ? '거래완료' : '판매중' },
      { label: '유형', value: propertyTypeLabel(property.propertyType) },
      { label: '거래', value: propertyTradeLabel(property) },
      { label: '반려동물 정책', value: policyStatus.label },
      ...policyDetails,
      { label: '주소', value: property.address || '-' },
      { label: '면적', value: property.areaM2 ? `${property.areaM2}㎡` : '-' },
      {
        label: '층',
        value:
          property.floor !== null && property.floor !== undefined
            ? `${property.floor}층${property.totalFloors ? ` / ${property.totalFloors}층` : ''}`
            : '-',
      },
    ],
  };
}

async function loadProperties() {
  const params = {};
  if (selectedRegion.value.sidoName) {
    params.sido = selectedRegion.value.sidoName;
  }
  if (selectedRegion.value.gugunName) {
    params.sigungu = selectedRegion.value.gugunName;
  }
  if (selectedRegion.value.dongName) {
    params.eupmyeondong = selectedRegion.value.dongName;
  }
  const list = await apiFetch(`/properties${queryString(params)}`);
  propertyItems.value = list.map(propertyToMapItem);
}

async function loadFavoritePropertyIds() {
  if (!auth.isAuthenticated) {
    favoritePropertyIds.value = new Set();
    return;
  }
  try {
    const payload = await apiFetch('/favorites/property-ids');
    favoritePropertyIds.value = new Set(payload.propertyIds || []);
  } catch {
    favoritePropertyIds.value = new Set();
  }
}

async function loadRecentProperties() {
  if (!auth.isAuthenticated) {
    recentPropertyItems.value = [];
    return;
  }
  recentPropertiesLoading.value = true;
  try {
    const list = await apiFetch('/me/recent-properties?limit=30');
    recentPropertyItems.value = list.map(propertyToMapItem);
  } catch (error) {
    recentPropertyItems.value = [];
    if (error.status === 401) {
      auth.setUser(null);
    }
  } finally {
    recentPropertiesLoading.value = false;
  }
}

function touchRecentProperty(item) {
  recentPropertyItems.value = [
    item,
    ...recentPropertyItems.value.filter(
      (recentItem) => Number(recentItem.propertyId) !== Number(item.propertyId)
    ),
  ].slice(0, 30);
}

async function recordPropertyView(item) {
  if (!auth.isAuthenticated || !item?.propertyId) {
    return;
  }
  try {
    await apiFetch(`/properties/${item.propertyId}/views`, { method: 'POST' });
    touchRecentProperty(item);
  } catch (error) {
    if (error.status === 401) {
      auth.setUser(null);
      recentPropertyItems.value = [];
    }
  }
}

async function loadReviews(propertyId) {
  reviewsLoading.value = true;
  reviewError.value = '';
  try {
    propertyReviews.value = await apiFetch(`/properties/${propertyId}/reviews`);
  } catch (error) {
    propertyReviews.value = [];
    reviewError.value = error.message || '후기를 불러오지 못했습니다.';
  } finally {
    reviewsLoading.value = false;
  }
}

async function loadPetFitScore(propertyId) {
  scoreLoading.value = true;
  propertyScore.value = null;
  try {
    propertyScore.value = await apiFetch(`/properties/${propertyId}/pet-fit-score`);
  } catch {
    propertyScore.value = null;
  } finally {
    scoreLoading.value = false;
  }
}

const chatStarting = ref(false);
const chatError = ref('');

// 매물 등록자와 1:1 채팅방 열기(없으면 생성) → 플로팅 채팅창 띄움(페이지 이동 없음).
async function startChat() {
  if (chatStarting.value || !selectedItem.value) {
    return;
  }
  chatStarting.value = true;
  chatError.value = '';
  try {
    const res = await apiFetch('/chats', {
      method: 'POST',
      body: JSON.stringify({ propertyId: selectedItem.value.propertyId }),
    });
    floatingChat.openSeller(res.roomId);
  } catch (error) {
    chatError.value = error.message || '채팅을 시작할 수 없습니다.';
  } finally {
    chatStarting.value = false;
  }
}

async function loadMyWeights() {
  if (!auth.isAuthenticated) {
    scoreWeights.value = { ...DEFAULT_WEIGHTS };
    return;
  }
  try {
    const weights = await apiFetch('/me/pet-fit-weights');
    scoreWeights.value = { ...DEFAULT_WEIGHTS, ...toDisplayWeights(weights) };
  } catch {
    scoreWeights.value = { ...DEFAULT_WEIGHTS };
  }
}

function setImageSeed(item) {
  selectedImageIndex.value = 0;
  propertyImagesError.value = '';
  selectedPropertyImages.value = item?.thumbnailUrl
    ? [{ imageUrl: item.thumbnailUrl, imageType: 'THUMBNAIL', sortOrder: 0 }]
    : [];
}

function clearPropertyImages() {
  propertyImagesRequestId += 1;
  selectedPropertyImages.value = [];
  selectedImageIndex.value = 0;
  propertyImagesLoading.value = false;
  propertyImagesError.value = '';
}

function normalizePropertyImages(images, fallbackUrl) {
  const normalized = (images || [])
    .filter((image) => image?.imageUrl)
    .map((image, index) => ({
      imageUrl: image.imageUrl,
      imageType: image.imageType || 'GENERAL',
      sortOrder: image.sortOrder ?? index,
      // 비율 왜곡(가로 늘림) 감지 결과. true=왜곡, false=정상, null=미검사.
      distorted: image.distorted ?? null,
    }));

  if (!normalized.length && fallbackUrl) {
    return [{ imageUrl: fallbackUrl, imageType: 'THUMBNAIL', sortOrder: 0 }];
  }
  return normalized;
}

async function loadPropertyImages(item) {
  const requestId = ++propertyImagesRequestId;
  setImageSeed(item);
  if (!item?.propertyId) {
    return;
  }

  propertyImagesLoading.value = true;
  try {
    const images = await apiFetch(`/properties/${item.propertyId}/images`);
    if (requestId !== propertyImagesRequestId) {
      return;
    }
    selectedPropertyImages.value = normalizePropertyImages(images, item.thumbnailUrl);
    selectedImageIndex.value = 0;
  } catch (error) {
    if (requestId !== propertyImagesRequestId) {
      return;
    }
    if (!selectedPropertyImages.value.length) {
      propertyImagesError.value = error.message || '사진을 불러오지 못했습니다.';
    }
  } finally {
    if (requestId === propertyImagesRequestId) {
      propertyImagesLoading.value = false;
    }
  }
}

async function loadPropertyOptions(item) {
  propertyOptions.value = [];
  if (!item?.propertyId) {
    return;
  }
  propertyOptionsLoading.value = true;
  try {
    const options = await apiFetch(`/properties/${item.propertyId}/options`);
    // 늦게 도착한 응답이 다른 매물 화면을 덮어쓰지 않게 가드
    if (selectedItem.value?.propertyId === item.propertyId) {
      propertyOptions.value = Array.isArray(options) ? options : [];
    }
  } catch {
    propertyOptions.value = [];
  } finally {
    propertyOptionsLoading.value = false;
  }
}

async function loadPropertyRegistrant(item) {
  propertyRegistrant.value = null;
  if (!item?.propertyId) {
    return;
  }
  propertyRegistrantLoading.value = true;
  try {
    const registrant = await apiFetch(`/properties/${item.propertyId}/registrant`);
    if (selectedItem.value?.propertyId === item.propertyId) {
      propertyRegistrant.value = registrant || null;
    }
  } catch {
    propertyRegistrant.value = null;
  } finally {
    propertyRegistrantLoading.value = false;
  }
}

// ----- 상세 패널 미니 지도 (매물 위치 + 주변시설 카테고리 토글) -----
function resetDetailFacilities() {
  detailFacilityCategories.forEach((cat) => {
    detailFacilityOn[cat.key] = false;
    detailFacilityCounts[cat.key] = 0;
  });
}

function clearDetailFacility(key) {
  (detailFacilityMarkers[key] || []).forEach((marker) => marker.remove?.());
  detailFacilityMarkers[key] = [];
  detailFacilityCounts[key] = 0;
}

function destroyDetailMap() {
  if (detailRelayoutTimer) {
    window.clearTimeout(detailRelayoutTimer);
    detailRelayoutTimer = undefined;
  }
  detailResizeObserver?.disconnect();
  detailResizeObserver = undefined;
  detailFacilityCategories.forEach((cat) => clearDetailFacility(cat.key));
  detailPropertyMarker?.remove?.();
  detailPropertyMarker = null;
  detailMapBundle?.map.remove();
  detailMapBundle = undefined;
  detailMapReady.value = false;
}

async function initDetailMap(item) {
  destroyDetailMap();
  resetDetailFacilities();
  if (!item?.isProperty || !Number.isFinite(item.lat) || !Number.isFinite(item.lng)) {
    return;
  }
  await nextTick();
  // 비동기 사이에 다른 매물로 바뀌었으면 중단
  if (selectedItem.value?.id !== item.id || !document.getElementById('detail-minimap')) {
    return;
  }
  const bundle = await createKakaoMap('detail-minimap', [item.lat, item.lng], 16);
  if (selectedItem.value?.id !== item.id) {
    bundle?.map.remove();
    return;
  }
  detailMapBundle = bundle;
  if (bundle.failed) {
    return;
  }
  const icon = bundle.L.divIcon({
    className: 'map-pin',
    anchor: { x: 0.5, y: 0.5 },
    zIndex: 30,
    ariaLabel: `${item.title} 매물 위치`,
    html: '<span class="detail-here">매물 위치</span>',
  });
  detailPropertyMarker = bundle.L.marker([item.lat, item.lng], { icon }).addTo(bundle.map);
  detailMapReady.value = true;

  // 상세 패널은 0→460px로 펼쳐지는 트랜지션이 있어 지도 생성 시점엔 컨테이너 폭이 0일 수 있다.
  // 컨테이너 크기가 바뀔 때마다(=펼쳐지는 동안 계속) relayout 해서 빈 회색 지도로 굳는 것을 막는다.
  const relayout = () => {
    if (detailMapBundle && selectedItem.value?.id === item.id) {
      detailMapBundle.map.instance?.relayout?.();
      detailMapBundle.map.setView([item.lat, item.lng]);
    }
  };
  const container = document.getElementById('detail-minimap');
  if (container && typeof ResizeObserver !== 'undefined') {
    detailResizeObserver = new ResizeObserver(() => relayout());
    detailResizeObserver.observe(container);
  }
  // ResizeObserver 미지원 환경 대비 + 트랜지션 종료 후 한 번 더 보정
  detailRelayoutTimer = window.setTimeout(relayout, 360);
}

async function toggleDetailFacility(cat) {
  if (!detailMapBundle || detailMapBundle.failed) {
    return;
  }
  if (detailFacilityOn[cat.key]) {
    detailFacilityOn[cat.key] = false;
    clearDetailFacility(cat.key);
    return;
  }
  detailFacilityOn[cat.key] = true;
  const item = selectedItem.value;
  try {
    const places = cat.endpoint
      ? await apiFetch(
          `${cat.endpoint}${queryString({
            minLat: item.lat - 0.015,
            maxLat: item.lat + 0.015,
            minLng: item.lng - 0.018,
            maxLng: item.lng + 0.018,
            limit: 15,
          })}`
        ).then((rows) =>
          rows.map((facility) => ({
            place_name: facility.name,
            y: facility.latitude,
            x: facility.longitude,
            road_address_name: facility.address,
            phone: facility.phone,
          }))
        )
      : await detailMapBundle.searchCategoryPlaces(cat.code, {
          center: [item.lat, item.lng],
          radius: 1200,
          size: 15,
        });
    // 토글을 끄거나 다른 매물로 바뀌었으면 버림
    if (!detailFacilityOn[cat.key] || selectedItem.value?.id !== item.id || !detailMapBundle) {
      return;
    }
    detailFacilityCounts[cat.key] = places.length;
    detailFacilityMarkers[cat.key] = places.map((place) => {
      const icon = detailMapBundle.L.divIcon({
        className: 'map-pin',
        anchor: { x: 0.5, y: 1 },
        zIndex: 14,
        ariaLabel: `${cat.label} ${place.place_name}`,
        html: `<span class="map-pin__poi" style="--c:${cat.color}"><span class="map-pin__poi-ico">${cat.icon}</span></span>`,
      });
      const address = escapeHtml(place.road_address_name || place.address_name || '');
      return detailMapBundle.L.marker([Number(place.y), Number(place.x)], { icon })
        .addTo(detailMapBundle.map)
        .bindPopup(
          `<article class="kakao-info-window__card"><div class="kakao-info-window__top"><span class="kakao-info-window__badge">${escapeHtml(
            cat.label
          )}</span><strong class="kakao-info-window__title">${escapeHtml(
            place.place_name
          )}</strong></div><p class="kakao-info-window__desc">${address}</p></article>`
        );
    });
  } catch {
    detailFacilityOn[cat.key] = false;
    clearDetailFacility(cat.key);
  }
}

function selectItem(item) {
  selectedItem.value = item;
  showReviewModal.value = false;
  showReportModal.value = false;
  reportMessage.value = '';
  if (item?.isProperty) {
    recordPropertyView(item);
    loadPropertyImages(item);
    loadReviews(item.propertyId);
    loadPetFitScore(item.propertyId);
    loadPropertyOptions(item);
    loadPropertyRegistrant(item);
    initDetailMap(item);
  } else {
    clearPropertyImages();
    propertyReviews.value = [];
    reviewError.value = '';
    propertyScore.value = null;
    propertyOptions.value = [];
    propertyRegistrant.value = null;
    destroyDetailMap();
  }
  if (item?.isComplex) {
    loadComplexDetail(item);
  } else {
    complexDeals.value = [];
    complexTrend.value = [];
  }
}

// 매물 비교 담기 (최대 2, 견적 비교)
const compareItems = ref([]);
function isInCompare(item) {
  return (
    Boolean(item?.isProperty) && compareItems.value.some((c) => c.propertyId === item.propertyId)
  );
}
function toggleCompare(item) {
  if (!item?.isProperty) {
    return;
  }
  const idx = compareItems.value.findIndex((c) => c.propertyId === item.propertyId);
  if (idx >= 0) {
    compareItems.value.splice(idx, 1);
    return;
  }
  compareItems.value.push({ propertyId: item.propertyId, title: item.title });
  if (compareItems.value.length > 2) {
    compareItems.value.shift();
  }
}
function removeCompare(propertyId) {
  compareItems.value = compareItems.value.filter((c) => c.propertyId !== propertyId);
}
function goCompare() {
  if (compareItems.value.length < 2) {
    return;
  }
  const ids = compareItems.value.map((c) => c.propertyId).join(',');
  router.push(`/properties/compare?ids=${ids}`);
}

async function loadComplexDetail(item) {
  complexLoading.value = true;
  complexDeals.value = [];
  complexTrend.value = [];
  try {
    const detail = await apiFetch(
      `/deal-complexes/detail${queryString({
        dealType: dealType.value,
        aptName: item.aptName,
        umdName: item.umdName,
        sigunguCd: item.sigunguCd,
      })}`
    );
    complexDeals.value = detail.deals || [];
    complexTrend.value = detail.trend || [];
  } catch {
    complexDeals.value = [];
    complexTrend.value = [];
  } finally {
    complexLoading.value = false;
  }
}

// 거래 내역 한 건의 거래 종류(거래 컬럼): 매매/전세/월세
function dealRowType(d) {
  if (!isRent.value) {
    return '매매';
  }
  return d.monthly_rent ? '월세' : '전세';
}

// 시세 추이 그래프: 월별 평균가 → viewBox(600x240) 폴리라인 좌표
const trendChart = computed(() => {
  const pts = complexTrend.value
    .map((t) => ({ ym: t.ym, v: Number(t.avg_amount) }))
    .filter((t) => Number.isFinite(t.v) && t.v > 0);
  if (pts.length < 2) {
    return null;
  }
  const vals = pts.map((p) => p.v);
  const min = Math.min(...vals);
  const max = Math.max(...vals);
  const range = max - min || 1;
  const x0 = 20;
  const x1 = 580;
  const yTop = 30;
  const yBot = 210;
  const n = pts.length;
  const coords = pts.map((p, i) => {
    const x = Math.round(x0 + ((x1 - x0) * i) / (n - 1));
    const y = Math.round(yBot - ((p.v - min) / range) * (yBot - yTop));
    return [x, y];
  });
  return {
    polyline: coords.map((c) => c.join(',')).join(' '),
    last: coords[coords.length - 1],
    labels: [pts[0].ym, pts[Math.floor((n - 1) / 2)].ym, pts[n - 1].ym],
  };
});

// 단지 정보: 표시 거래의 전용면적 구성
const complexAreas = computed(() => {
  const set = new Set(
    complexDeals.value
      .map((d) => Math.round(Number(d.exclusive_area_m2)))
      .filter((a) => Number.isFinite(a) && a > 0)
  );
  return [...set]
    .sort((a, b) => a - b)
    .slice(0, 6)
    .map((a) => `${a}㎡`)
    .join(' · ');
});

// "이 단지 매물 보기" — 매물 모드로 전환
function gotoListing() {
  listMode.value = 'listing';
  clearSelection();
}

function clearSelection() {
  selectedItem.value = null;
  clearPropertyImages();
  propertyOptions.value = [];
  propertyRegistrant.value = null;
  destroyDetailMap();
}

function redirectToLogin() {
  router.push({ path: '/login', query: { redirect: route.fullPath } });
}

async function openReviewModal() {
  try {
    await auth.refresh();
  } catch {
    auth.setUser(null);
  }
  if (!auth.isAuthenticated) {
    redirectToLogin();
    return;
  }
  showReviewModal.value = true;
}

function handleReviewAuthRequired() {
  showReviewModal.value = false;
  auth.setUser(null);
  redirectToLogin();
}

function openReportModal() {
  if (!auth.isAuthenticated) {
    redirectToLogin();
    return;
  }
  showReportModal.value = true;
}

function markFavorite(propertyId) {
  const next = new Set(favoritePropertyIds.value);
  next.add(Number(propertyId));
  favoritePropertyIds.value = next;
}

function unmarkFavorite(propertyId) {
  const next = new Set(favoritePropertyIds.value);
  next.delete(Number(propertyId));
  favoritePropertyIds.value = next;
}

async function toggleFavorite(item) {
  if (!item?.isProperty || !item.canFavorite) {
    return;
  }
  if (!auth.isAuthenticated) {
    router.push({ path: '/login', query: { redirect: route.fullPath } });
    return;
  }
  favoriteBusy.value = true;
  try {
    if (favoritePropertyIds.value.has(Number(item.propertyId))) {
      await apiFetch(`/favorites/${item.propertyId}`, { method: 'DELETE' });
      unmarkFavorite(item.propertyId);
    } else {
      await apiFetch(`/favorites/${item.propertyId}`, { method: 'POST' });
      markFavorite(item.propertyId);
    }
  } catch (error) {
    // 이미 등록돼 있던 경우(경합)는 등록 상태로 맞춰주고, 그 외 오류는 무시(하트 상태로만 표현)
    if ((error.message || '').includes('이미 등록된')) {
      markFavorite(item.propertyId);
    }
  } finally {
    favoriteBusy.value = false;
  }
}

function onReviewCreated() {
  showReviewModal.value = false;
  if (selectedItem.value?.isProperty) {
    loadReviews(selectedItem.value.propertyId);
  }
}

function onReportCreated() {
  showReportModal.value = false;
  reportMessage.value = '신고가 접수되었습니다.';
}

// 실거래가는 단지 단위(transaction_deals 집계)로 불러온다 — 디자인 실거래가 모드
async function loadDealItems() {
  const items = await apiFetch(
    `/deal-complexes${queryString({
      dealType: dealType.value,
      gugunCode: selectedRegion.value.gugun,
      dongName: selectedRegion.value.dongName,
    })}`
  );
  return items.map(complexToMapItem);
}

async function loadKakaoPlaceItems(center) {
  const radius = selectedRegion.value.dong ? 2000 : 5000;
  const results = await Promise.all(
    kakaoPlaceLayers.map(async (layer) => {
      const places = await mapBundle.searchCategoryPlaces(layer.categoryGroupCode, {
        center,
        radius,
        size: 12,
      });
      return places.map((place, index) => kakaoPlaceToMapItem(place, index, layer));
    })
  );
  return results.flat();
}

async function loadPetAmenities(center) {
  const [lat, lng] = center;
  const bounds = {
    minLat: lat - 0.06,
    maxLat: lat + 0.06,
    minLng: lng - 0.07,
    maxLng: lng + 0.07,
    limit: 300,
  };
  const layers = [
    {
      key: 'veterinary',
      label: '동물병원',
      icon: 'V',
      color: LAYER_COLORS.veterinary,
      endpoint: '/veterinary-clinics',
    },
    {
      key: 'walking',
      label: '산책로·공원',
      icon: 'P',
      color: LAYER_COLORS.walking,
      endpoint: '/walking-spaces',
    },
    {
      key: 'petService',
      label: '반려동물 서비스',
      icon: 'S',
      color: LAYER_COLORS.petService,
      endpoint: '/pet-services',
    },
  ];
  const results = await Promise.all(
    layers.map(async (layer) => {
      try {
        const rows = await apiFetch(`${layer.endpoint}${queryString(bounds)}`);
        return rows.map((facility, index) => petAmenityToMapItem(facility, index, layer));
      } catch {
        return [];
      }
    })
  );
  return results.flat();
}

async function searchRegionData() {
  if (!selectedRegion.value.gugun) {
    errorMessage.value = '시군구를 선택해주세요.';
    return;
  }
  if (!mapBundle) {
    return;
  }
  const center = sigunguCoords.value[selectedRegion.value.gugun];
  if (!center) {
    errorMessage.value = '선택한 지역의 지도 좌표를 찾을 수 없습니다.';
    return;
  }
  isLoading.value = true;
  errorMessage.value = '';
  selectedItem.value = null;
  // 실거래가는 상단 거래유형/건물유형 칩으로 dealType 결정 (지역선택 드롭다운 제거됨)
  dealType.value = computeDealType();
  try {
    await router.replace({
      path: '/map',
      query: {
        sido: selectedRegion.value.sido,
        sidoName: selectedRegion.value.sidoName,
        gugun: selectedRegion.value.gugun,
        gugunName: selectedRegion.value.gugunName,
        dong: selectedRegion.value.dong,
        dongName: selectedRegion.value.dongName,
        dealType: dealType.value,
      },
    });
    mapBundle.map.setView(center, selectedRegion.value.dong ? 15 : 13);
    const [deals, kakaoPlaces, , petAmenities] = await Promise.all([
      loadDealItems(),
      loadKakaoPlaceItems(center),
      loadProperties(),
      loadPetAmenities(center),
    ]);
    dataItems.value = [...deals, ...kakaoPlaces, ...petAmenities];
    searched.value = true;
    await nextTick();
    renderMarkers();
    focusPendingProperty();
  } catch (error) {
    errorMessage.value = error.message || '지역 데이터를 불러오지 못했습니다.';
    dataItems.value = [];
    renderMarkers();
  } finally {
    isLoading.value = false;
  }
}

function focusItem(item) {
  selectItem(item);
  mapBundle?.map.setView([item.lat, item.lng], 16);
  // 확대 레벨에선 클러스터가 풀려 개별 핀이 보이므로, 다시 그린 뒤 해당 핀의 팝업을 연다.
  renderMarkers();
  const marker = markers.find((candidate) => {
    const position = candidate.getLatLng();
    return position.lat === item.lat && position.lng === item.lng;
  });
  marker?.openPopup();
}

// 진입 시 ?propertyId= 로 지정된 매물로 지도 이동·상세 열기(1회).
// 현재 로드된 목록에 없으면(예: 추천 페이지처럼 지역 없이 진입) 단건 조회로 보강한다.
async function focusPendingProperty() {
  if (!pendingFocusId) {
    return;
  }
  const id = pendingFocusId;
  let item = propertyItems.value.find((it) => Number(it.propertyId) === id);
  if (!item) {
    try {
      const property = await apiFetch(`/properties/${id}`);
      if (property && Number.isFinite(property.lat) && Number.isFinite(property.lng)) {
        item = propertyToMapItem(property);
        if (!propertyItems.value.some((it) => Number(it.propertyId) === id)) {
          propertyItems.value = [item, ...propertyItems.value];
        }
        await nextTick();
        renderMarkers();
      }
    } catch {
      return;
    }
  }
  // 비동기 사이에 다른 포커스가 소비했으면 중단
  if (!item || pendingFocusId !== id) {
    return;
  }
  pendingFocusId = null;
  listMode.value = 'listing';
  railMode.value = 'listing';
  focusItem(item);
}

async function tryInitialSearch() {
  if (regionsReady.value && mapBundle && !initialSearchDone && selectedRegion.value.gugun) {
    initialSearchDone = true;
    await nextTick();
    await searchRegionData();
  }
}

function onRegionsLoaded() {
  regionsReady.value = true;
  tryInitialSearch();
}

watch(
  visibleLayers,
  () => {
    renderMarkers();
  },
  { deep: true }
);

// 필터(거래유형/가격/종류/면적/검색)가 바뀌면 지도 마커도 즉시 반영
watch(displayItems, () => renderMarkers());

watch(railMode, (mode) => {
  if (mode === 'recent') {
    loadRecentProperties();
  }
});

watch(
  () => auth.isAuthenticated,
  (isAuthenticated) => {
    if (isAuthenticated) {
      loadFavoritePropertyIds();
      loadRecentProperties();
      return;
    }
    favoritePropertyIds.value = new Set();
    recentPropertyItems.value = [];
  }
);

// 거래유형 칩 → 실거래가 모드 dealType (매매=*-deal, 전세/월세=*-rent)
function computeDealType() {
  const multiTypes = ['VILLA', 'HOUSE', 'ROOM'];
  const side =
    typeSel.value.length && typeSel.value.every((t) => multiTypes.includes(t)) ? 'multi' : 'apt';
  const rent = tradeFilter.value === '전세' || tradeFilter.value === '월세';
  return `${side}-${rent ? 'rent' : 'deal'}`;
}

async function reloadDeals() {
  if (!mapBundle || !selectedRegion.value.gugun) {
    return;
  }
  try {
    const deals = await loadDealItems();
    dataItems.value = [...dataItems.value.filter((it) => it.layer !== 'deal'), ...deals];
  } catch (error) {
    errorMessage.value = error.message || '실거래가를 불러오지 못했습니다.';
  }
}

watch([tradeFilter, listMode], () => {
  if (listMode.value !== 'deal') {
    return;
  }
  const next = computeDealType();
  if (next !== dealType.value) {
    dealType.value = next;
    if (searched.value) {
      reloadDeals();
    }
  }
});

onMounted(async () => {
  document.addEventListener('click', closeChips); // 필터 칩 바깥 클릭 닫기
  mapBundle = await createKakaoMap('property-map', [36.5, 127.8], 7);
  // 줌 변경 시 매물·실거래 핀을 다시 클러스터링한다.
  if (mapBundle.kakao && mapBundle.map.instance) {
    mapBundle.kakao.maps.event.addListener(mapBundle.map.instance, 'idle', handleMapIdle);
  }
  sigunguCoords.value = await apiFetch('/sigungu-coords');
  await loadMyWeights();
  try {
    await loadFavoritePropertyIds();
    await loadRecentProperties();
    await loadProperties();
    renderMarkers();
  } catch (error) {
    errorMessage.value = error.message || '매물을 불러오지 못했습니다.';
  }
  // 지역 없이 진입한 경우(추천 페이지 등)는 여기서 포커스. 지역이 있으면 searchRegionData가 처리.
  if (!selectedRegion.value.gugun) {
    await focusPendingProperty();
  }
  await tryInitialSearch();
});

onUnmounted(() => {
  document.removeEventListener('click', closeChips);
  clearMarkers();
  destroyDetailMap();
  mapBundle?.map.remove();
});
</script>

<style scoped>
/* 보기 레이어 색 점 — 칩·드롭다운에서 색으로 한눈에 구분 */
.view-dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-right: 5px;
  vertical-align: middle;
  flex-shrink: 0;
}
.view-tag {
  display: inline-flex;
  align-items: center;
  font-size: 13px;
}
/* 보기 드롭다운: 긴 반려생활 시설 라벨이 깨지지 않도록 한 열로 표시 */
.fchip--view .fchip-pop {
  min-width: 200px;
}
.fchip--view .pop-grid {
  grid-template-columns: 1fr;
  gap: 11px;
}
.fchip--view .pchk span {
  white-space: nowrap;
}

/* 지역 검색을 리스트 패널 상단에 (필터바 디자인은 건드리지 않음) */
.map-region {
  padding: 14px 18px;
  border-bottom: 1px solid #f0f0f0;
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 8px;
}
.map-region :deep(.row) {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-wrap: nowrap;
  gap: 8px;
  margin: 0;
}
.map-region :deep(.row > div) {
  flex: 1 1 0;
  min-width: 0;
  padding: 0;
}
.map-region :deep(.form-select) {
  width: 100%;
  height: 38px;
  border: 1px solid #d9dce1;
  border-radius: 8px;
  padding: 0 8px;
  font-size: 13px;
  color: #333;
  background: #fff;
}
.map-region-row {
  flex: 0 0 auto;
  display: flex;
  gap: 8px;
}
.map-region-row .fbtn-primary {
  white-space: nowrap;
}
.map-region-row .form-select {
  flex: 1;
  height: 38px;
  border: 1px solid #d9dce1;
  border-radius: 8px;
  padding: 0 8px;
  font-size: 13px;
  color: #333;
  background: #fff;
}
.map-region-row .fbtn-primary {
  flex: 0 0 auto;
}
.panel-list .list-head {
  gap: 12px;
}
.panel-list .list-count {
  min-width: 0;
}
/* 정렬 드롭다운 — 필터바의 거래유형/가격/건물유형 칩(fchip)과 동일 디자인 */
.fchip--sort {
  flex: 0 0 auto;
}
/* 리스트 우측에 있으므로 팝업을 오른쪽 정렬해 패널 밖으로 안 나가게 */
.fchip--sort .fchip-pop {
  left: auto;
  right: 0;
}
.fchip-pop--sort {
  min-width: 140px;
  padding: 6px;
}
/* 정렬 옵션 — 꾸밈 없는 일반 텍스트 목록 */
.sort-opt {
  display: block;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 6px;
  background: none;
  color: #555;
  font-family: inherit;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}
.sort-opt:hover {
  background: #f5f7fa;
}
.sort-opt.is-on {
  color: #2f7d5c;
  font-weight: 600;
}
@media (max-width: 540px) {
  .panel-list .list-head {
    align-items: stretch;
    flex-direction: column;
  }
  .fchip--sort .fchip-btn {
    width: 100%;
    justify-content: space-between;
  }
  .fchip--sort .fchip-pop {
    left: 0;
    right: 0;
  }
}
.map-error {
  color: #c0392b;
  font-size: 12px;
  font-weight: 600;
  margin-right: 8px;
}
.map {
  position: relative;
}
.map-mount {
  position: absolute;
  inset: 0;
}
.detail-view {
  padding: 48px 24px 24px;
}
.detail-view.has-hero {
  padding-top: 14px;
}
.detail-gallery {
  margin: 0 0 10px;
}
.detail-hero {
  position: relative;
  height: 380px;
  margin: 0 0 10px;
  overflow: hidden;
  border-radius: 8px;
  background: #eef1f4;
}
.detail-hero__ratio-badge {
  position: absolute;
  left: 8px;
  bottom: 8px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 9px;
  font-size: 12px;
  font-weight: 600;
  color: #fff;
  background: rgba(176, 90, 12, 0.92);
  border-radius: 999px;
}
.detail-hero img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.detail-thumbs {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 0 4px 8px;
}
.detail-thumb {
  position: relative;
  flex: 0 0 64px;
  width: 64px;
  height: 52px;
  overflow: hidden;
  border: 2px solid transparent;
  border-radius: 6px;
  background: #eef1f4;
  cursor: pointer;
  padding: 0;
}
.detail-thumb__ratio-badge {
  position: absolute;
  top: 1px;
  right: 2px;
  z-index: 1;
  font-size: 11px;
  line-height: 1;
  filter: drop-shadow(0 1px 1px rgba(0, 0, 0, 0.6));
}
.detail-thumb.is-active {
  border-color: #2f7d5c;
}
.detail-thumb:focus-visible {
  outline: 3px solid rgba(47, 125, 92, 0.28);
  outline-offset: 2px;
}
.detail-thumb img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.detail-gallery-status,
.detail-gallery-error {
  margin: 0 4px 8px;
  font-size: 12px;
  line-height: 1.5;
}
.detail-gallery-status {
  color: #5b6b80;
}
.detail-gallery-error {
  color: #c0392b;
}
.detail-gallery-warning {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin: 0 4px 8px;
  padding: 8px 10px;
  font-size: 12px;
  line-height: 1.5;
  color: #8a5300;
  background: #fff6e5;
  border: 1px solid #f0c980;
  border-radius: 6px;
}
.detail-gallery-warning__icon {
  flex: 0 0 auto;
}

/* ── 옵션 (매물등록 시 입력) ── */
.dt-opt-count {
  margin-left: 6px;
  font-size: 13px;
  font-weight: 700;
  color: #2f7d5c;
}
.dt-opt-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.dt-opt {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 14px 6px;
  border: 1px solid #eceef1;
  border-radius: 10px;
  background: #fafbfc;
}
.dt-opt-ico {
  font-size: 24px;
  line-height: 1;
}
.dt-opt-name {
  font-size: 12px;
  color: #444;
  text-align: center;
}
@media (max-width: 540px) {
  .dt-opt-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

/* ── 위치 및 주변시설: 미니 지도 + 카테고리 토글 ── */
.dt-loc-addr {
  margin: 0 0 12px;
  font-size: 13px;
  color: #555;
}
.dt-minimap--live {
  display: block;
  position: relative;
  height: 230px;
  background: #eef1f4;
  overflow: hidden;
}
.dt-minimap__canvas {
  position: absolute;
  inset: 0;
}
.dt-minimap__hint {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #9aa3ad;
}
.dt-facil-cats {
  display: flex;
  flex-wrap: nowrap;
  gap: 4px;
  margin-top: 16px;
  overflow-x: auto;
  cursor: grab;
  user-select: none;
  touch-action: pan-x;
  scrollbar-width: none;
  -ms-overflow-style: none;
}
.dt-facil-cats::-webkit-scrollbar {
  display: none;
}
.dt-facil-cats.is-dragging {
  cursor: grabbing;
}
.dt-facil-cat {
  display: inline-flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  gap: 9px;
  width: 60px;
  padding: 4px 2px;
  border: none;
  background: none;
  font-family: inherit;
  cursor: pointer;
}
.dt-facil-cats.is-dragging .dt-facil-cat {
  cursor: grabbing;
}
.dt-facil-cat:disabled {
  opacity: 0.5;
  cursor: default;
}
.dt-facil-badge {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: #eef0f3;
  color: #aab2bd;
  transition:
    background-color 0.18s ease,
    color 0.18s ease,
    box-shadow 0.18s ease,
    transform 0.12s ease;
}
.dt-facil-cat:hover:not(:disabled) .dt-facil-badge {
  background: #e3e6ea;
  color: #8b94a1;
}
.dt-facil-cat.is-on .dt-facil-badge {
  background: var(--c, #2f7d5c);
  color: #fff;
  box-shadow: 0 6px 16px -4px var(--c, #2f7d5c);
}
.dt-facil-cat.is-on:hover:not(:disabled) .dt-facil-badge {
  transform: translateY(-1px);
}
.dt-facil-cat:focus-visible {
  outline: none;
}
.dt-facil-cat:focus-visible .dt-facil-badge {
  outline: 3px solid rgba(47, 125, 92, 0.3);
  outline-offset: 2px;
}
.dt-facil-svg {
  width: 27px;
  height: 27px;
}
.dt-facil-count {
  position: absolute;
  top: -3px;
  right: -3px;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  border: 2px solid #fff;
  background: #1f2530;
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 14px;
  text-align: center;
}
.dt-facil-name {
  font-size: 12px;
  color: #6b7280;
}
.dt-facil-cat.is-on .dt-facil-name {
  color: #1a1a1a;
  font-weight: 600;
}

/* ── 등록자 정보 (중개사/집주인) ── */
.reg-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}
.reg-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 48px;
  width: 48px;
  height: 48px;
  border-radius: 12px;
  background: #eef2f7;
  font-size: 24px;
}
.reg-title {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.reg-office {
  font-size: 16px;
  font-weight: 700;
  color: #1a1a1a;
}
.reg-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: #eaf6ee;
  color: #2f8f53;
  font-size: 11px;
  font-weight: 700;
}
.reg-badge--agent {
  background: #eef7f1;
  color: #2f7d5c;
}
.reg-badge--owner {
  background: #fff3e3;
  color: #b5730a;
}
.reg-table {
  width: 100%;
  border-collapse: collapse;
}
.reg-table th,
.reg-table td {
  padding: 9px 0;
  font-size: 13.5px;
  text-align: left;
  vertical-align: top;
  border-top: 1px solid #f1f2f4;
}
.reg-table tr:first-child th,
.reg-table tr:first-child td {
  border-top: none;
}
.reg-table th {
  width: 92px;
  color: #333;
  font-weight: 600;
}
.reg-table td {
  color: #555;
}
.reg-table a {
  color: #2f7d5c;
  text-decoration: none;
}
.reg-table a:hover {
  text-decoration: underline;
}
.reg-owner-note {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: #666;
}
.reg-chat {
  margin-top: 16px;
}

/* ── 상세 액션 버튼 (작고 단정하게) ── */
.dt-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 40px;
  padding: 0 16px;
  border-radius: 9px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition:
    background-color 0.15s ease,
    border-color 0.15s ease,
    color 0.15s ease,
    box-shadow 0.15s ease;
}
.dt-btn:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}
.dt-btn--primary {
  width: 100%;
  border: none;
  background: #2f7d5c;
  color: #fff;
  box-shadow: 0 6px 14px -6px rgba(47, 125, 92, 0.7);
}
.dt-btn--primary:hover:not(:disabled) {
  background: #18437f;
}
.dt-btn--ghost {
  border: 1px solid #d4d9e0;
  background: #fff;
  color: #444;
}
.dt-btn--ghost:hover:not(:disabled) {
  border-color: #b6bdc7;
  background: #f7f9fc;
}
.dt-btn--sm {
  height: 32px;
  padding: 0 12px;
  border-radius: 8px;
  font-size: 12.5px;
}
.dt-btn--ghost.is-on {
  border-color: #2f7d5c;
  background: #eef7f1;
  color: #2f7d5c;
}
.dt-actions {
  display: flex;
  gap: 8px;
}
.dt-actions .dt-btn {
  flex: 1 1 0;
}
/* 관심매물: 하트 채움으로만 상태 표시(빨강=등록, 빈하트=해제) */
.dt-btn--fav .dt-fav-heart {
  color: #c4c8cf;
  transition:
    color 0.15s ease,
    transform 0.12s ease;
}
.dt-btn--fav.is-fav {
  border-color: #f3c2cc;
  background: #fef1f3;
}
.dt-btn--fav.is-fav .dt-fav-heart {
  color: #e11d48;
}
.dt-btn--fav:active .dt-fav-heart {
  transform: scale(1.18);
}
</style>

<style scoped>
.cmp-bar {
  position: fixed;
  left: 50%;
  bottom: 22px;
  transform: translateX(-50%);
  z-index: 1200;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  background: #1f2530;
  color: #fff;
  border-radius: 999px;
  box-shadow: 0 8px 28px rgba(0, 0, 0, 0.28);
  max-width: 92vw;
  flex-wrap: wrap;
}
.cmp-bar-label {
  font-size: 13px;
  font-weight: 800;
  color: #ffd9cb;
}
.cmp-bar-chip {
  font-size: 13px;
  background: rgba(255, 255, 255, 0.12);
  border-radius: 999px;
  padding: 5px 10px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 220px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.cmp-bar-chip button {
  background: none;
  border: none;
  color: #fff;
  cursor: pointer;
  font-size: 15px;
  line-height: 1;
}
.cmp-bar-go {
  border: none;
  background: #c85f3d;
  color: #fff;
  font-weight: 800;
  border-radius: 999px;
  padding: 8px 18px;
  cursor: pointer;
}
.cmp-bar-go:disabled {
  background: #6b7280;
  cursor: not-allowed;
}
</style>

<!-- 전역: 지도 마커(카카오 지도 DOM에 주입되어 scoped 미적용) -->
<style>
/* 지도 마커 — 직방/네이버 스타일 */
.map-pin {
  background: none;
  border: none;
  padding: 0;
  margin: 0;
  cursor: pointer;
  line-height: 1;
  font-family: inherit;
}

/* 2단 가격 핀 — 매물 (위: 동 이름 / 아래: 가격, 꼬리 달린 박스) */
.map-pin__prop2 {
  position: relative;
  display: inline-flex;
  flex-direction: column;
  min-width: 46px;
  background: #fff;
  border: 2px solid #fff;
  border-radius: 9px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.28);
  transition:
    transform 0.12s ease,
    box-shadow 0.12s ease;
}
.map-pin__prop2-head {
  padding: 3px 9px;
  background: var(--head, #33384a);
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 1.1;
  text-align: center;
  white-space: nowrap;
  border-radius: 7px 7px 0 0;
}
.map-pin__prop2-price {
  padding: 4px 9px 5px;
  color: #1f2937;
  font-size: 12.5px;
  font-weight: 800;
  line-height: 1;
  text-align: center;
  white-space: nowrap;
}
.map-pin__prop2::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: -6px;
  width: 10px;
  height: 10px;
  background: #fff;
  transform: translateX(-50%) rotate(45deg);
  box-shadow: 3px 3px 4px rgba(0, 0, 0, 0.12);
}
.map-pin__prop2:hover {
  transform: translateY(-2px) scale(1.05);
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.38);
  z-index: 30;
}

/* 매물·실거래 묶음 버블 — 줌아웃 시 개수 표시(클릭하면 확대) */
.map-cluster {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--sz, 36px);
  height: var(--sz, 36px);
  border-radius: 50%;
  background: var(--cl, #2f7d5c);
  color: #fff;
  font-size: 13px;
  font-weight: 800;
  border: 2px solid #fff;
  box-shadow: 0 3px 10px rgba(0, 0, 0, 0.32);
  cursor: pointer;
  transition: transform 0.12s ease;
}
.map-cluster:hover {
  transform: scale(1.08);
  z-index: 30;
}

/* 상세 미니 지도 — 매물 위치 표시(파란 원) */
.detail-here {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  border-radius: 50%;
  background: rgba(47, 125, 92, 0.92);
  color: #fff;
  font-size: 12px;
  font-weight: 800;
  white-space: nowrap;
  border: 3px solid #fff;
  box-shadow: 0 4px 14px rgba(47, 125, 92, 0.45);
}

/* 시설 아이콘 배지 */
.map-pin__poi {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  background: var(--c, #2f7d5c);
  color: #fff;
  border: 1.5px solid #fff;
  border-radius: 50%;
  box-shadow: 0 3px 7px rgba(0, 0, 0, 0.28);
  transition:
    transform 0.12s ease,
    box-shadow 0.12s ease;
}
.map-pin__poi::after {
  content: '';
  position: absolute;
  left: 50%;
  bottom: -6px;
  width: 10px;
  height: 10px;
  background: var(--c, #2f7d5c);
  border-right: 1.5px solid #fff;
  border-bottom: 1.5px solid #fff;
  border-radius: 2px;
  transform: translateX(-50%) rotate(45deg);
}
.map-pin__poi:hover {
  transform: translateY(-2px) scale(1.08);
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.36);
  animation: map-poi-hover 260ms ease-out both;
  z-index: 30;
}
.map-pin__poi-ico {
  font-size: 11px;
  font-weight: 800;
  line-height: 1;
}
@keyframes map-poi-hover {
  0% {
    transform: translateY(0) scale(1);
  }
  55% {
    transform: translateY(-4px) scale(1.12);
  }
  100% {
    transform: translateY(-2px) scale(1.08);
  }
}
.kakao-info-window {
  position: relative;
  min-width: 190px;
  max-width: 260px;
  padding: 0;
  color: #172033;
  font-family:
    Pretendard,
    system-ui,
    -apple-system,
    BlinkMacSystemFont,
    'Segoe UI',
    sans-serif;
}
.kakao-info-window--overlay {
  animation: map-popup-in 150ms ease-out both;
  transform: translateY(-42px);
  transform-origin: bottom center;
}
@keyframes map-popup-in {
  from {
    opacity: 0;
    transform: translateY(-34px) scale(0.96);
  }
  to {
    opacity: 1;
    transform: translateY(-42px) scale(1);
  }
}
@media (prefers-reduced-motion: reduce) {
  .map-pin__poi:hover,
  .kakao-info-window--overlay {
    animation: none;
  }
}
.kakao-info-window__close {
  position: absolute;
  top: 6px;
  right: 6px;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border: 1px solid #d7dce5;
  border-radius: 5px;
  background: #fff;
  color: #364152;
  font-size: 14px;
  font-weight: 800;
  line-height: 1;
  cursor: pointer;
}
.kakao-info-window__close:hover,
.kakao-info-window__close:focus-visible {
  border-color: #174ea6;
  color: #174ea6;
  outline: none;
}
.kakao-info-window__card {
  display: grid;
  gap: 8px;
  padding: 12px 34px 13px 14px;
  border: 0;
  border-radius: 6px;
  background: #fff;
  box-shadow: 0 6px 16px rgba(15, 23, 42, 0.1);
}
.kakao-info-window__top {
  display: grid;
  gap: 5px;
}
.kakao-info-window__badge {
  width: fit-content;
  border-radius: 999px;
  background: #e9f1ff;
  color: #174ea6;
  font-size: 11px;
  font-weight: 800;
  line-height: 1;
  padding: 5px 8px;
}
.kakao-info-window__title {
  overflow: hidden;
  color: #101828;
  font-size: 16px;
  font-weight: 850;
  letter-spacing: 0;
  line-height: 1.25;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.kakao-info-window__desc {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  color: #596579;
  font-size: 12px;
  line-height: 1.45;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
</style>
