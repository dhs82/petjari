import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, test } from 'vitest';

const sourcePath = join(process.cwd(), 'src/pages/PropertyMapPage.vue');
const source = readFileSync(sourcePath, 'utf8');
const kakaoMapSourcePath = join(process.cwd(), 'src/utils/kakaoMap.js');
const kakaoMapSource = readFileSync(kakaoMapSourcePath, 'utf8');

function layerColor(layerKey) {
  const match = source.match(new RegExp(`${layerKey}:\\s*'([^']+)'`));
  return match?.[1] || null;
}

function cssBlock(selector) {
  const escapedSelector = selector.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = source.match(new RegExp(`${escapedSelector}\\s*\\{([^}]+)\\}`));
  return match?.[1] || '';
}

function cssValue(selector, property) {
  const block = cssBlock(selector);
  const match = block.match(new RegExp(`${property}:\\s*([^;]+);`));
  return match?.[1]?.trim() || null;
}

describe('PropertyMapPage marker palette', () => {
  test('uses distinct colors for pet-life facility layers', () => {
    const expectedColors = {
      veterinary: '#d9485f',
      walking: '#258b63',
      petService: '#d66a2f',
      subway: '#0284c7',
    };

    expect(
      Object.fromEntries(Object.keys(expectedColors).map((key) => [key, layerColor(key)]))
    ).toEqual(expectedColors);
  });

  test('renders facility marker icons smaller than property markers', () => {
    expect(cssValue('.map-pin__poi', 'width')).toBe('22px');
    expect(cssValue('.map-pin__poi', 'height')).toBe('22px');
    expect(cssValue('.map-pin__poi', 'border-radius')).toBe('50%');
    expect(cssValue('.map-pin__poi::after', 'width')).toBe('10px');
    expect(cssValue('.map-pin__poi::after', 'height')).toBe('10px');
    expect(cssValue('.map-pin__poi-ico', 'font-size')).toBe('11px');
  });

  test('uses compact animated Kakao overlay markers for facility layers', () => {
    expect(kakaoMapSource).toContain('const OVERLAY_MARKER_SIZE = { width: 32, height: 38 };');
    expect(kakaoMapSource).toContain('viewBox="0 0 32 38"');
    expect(kakaoMapSource).toContain('class="overlay-pin"');
    expect(kakaoMapSource).toContain('<animateTransform');
    expect(kakaoMapSource).toContain('<circle cx="16" cy="15" r="11"');
    expect(kakaoMapSource).toContain('<path d="M16 35l-5.5-9.5h11z"');
    expect(kakaoMapSource).toContain('new kakao.maps.Point(16, 36)');
  });

  test('replays facility marker animation when hovering Kakao overlay markers', () => {
    expect(kakaoMapSource).toContain("function markerImage(item = {}, state = 'idle')");
    expect(kakaoMapSource).toContain("const hover = state === 'hover';");
    expect(kakaoMapSource).toContain('const key = `${state}:${layer}:${color}`;');
    expect(kakaoMapSource).toContain("hover ? '0 1;0 -3;0 0' : '0 2;0 0'");
    expect(kakaoMapSource).toContain("hover ? '220ms' : '180ms'");
    expect(kakaoMapSource).toContain("kakao.maps.event.addListener(marker, 'mouseover'");
    expect(kakaoMapSource).toContain("marker.setImage(markerImage(item, 'hover'))");
    expect(kakaoMapSource).toContain("kakao.maps.event.addListener(marker, 'mouseout'");
    expect(kakaoMapSource).toContain('marker.setImage(markerImage(item))');
  });

  test('animates fallback facility marker icons on hover', () => {
    expect(cssValue('.map-pin__poi:hover', 'animation')).toBe('map-poi-hover 260ms ease-out both');
    expect(source).toContain('@keyframes map-poi-hover');
  });
});
