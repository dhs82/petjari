import { flushPromises, mount } from '@vue/test-utils';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiFetch } from '../api';
import AddressSearchField from '../components/AddressSearchField.vue';
import PropertyCreatePage from './PropertyCreatePage.vue';

vi.mock('../api', () => ({
  apiFetch: vi.fn(),
  detectPropertyOptions: vi.fn(() => Promise.resolve({ detections: [] })),
  queryString: (params) => {
    const entries = Object.entries(params || {}).filter(
      ([, v]) => v !== undefined && v !== null && v !== ''
    );
    const q = new URLSearchParams(entries).toString();
    return q ? `?${q}` : '';
  },
}));

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: {}, params: {}, name: 'PropertyCreate' }),
  useRouter: () => ({ push: vi.fn(), replace: vi.fn() }),
}));

// 로그인(중개사) 상태로 폼이 렌더되도록 auth 스토어 모킹.
vi.mock('../stores/auth', () => ({
  auth: {
    user: { memberId: 9, role: 'AGENT', name: '데모 중개사' },
    isAuthenticated: true,
  },
}));

const Stub = { template: '<div><slot /></div>' };

function elevatorSelect(wrapper) {
  return wrapper.find('#pet-policy-hasElevator');
}

describe('PropertyCreatePage 엘리베이터 자동 반영', () => {
  afterEach(() => vi.clearAllMocks());

  it('주소 선택 → 건축물대장 조회결과로 엘리베이터 토글이 새로고침 없이 바뀐다', async () => {
    apiFetch.mockImplementation((path) => {
      if (path.startsWith('/buildings/lookup')) {
        return Promise.resolve({
          found: true,
          hasElevator: true,
          elevatorCount: 1,
          buildingName: '청운벽산빌리지',
        });
      }
      if (path.startsWith('/regions')) return Promise.resolve([]);
      return Promise.resolve({});
    });

    const wrapper = mount(PropertyCreatePage, {
      global: {
        stubs: {
          RouterLink: Stub,
          PropertyImageUploader: true,
          RegionSelectors: true,
        },
      },
    });
    await flushPromises();

    const elevator = elevatorSelect(wrapper);
    expect(elevator.exists(), '엘리베이터 3상태 선택 렌더').toBe(true);
    expect(elevator.element.value, '조회 전에는 확인 필요').toBe('');

    // 주소 선택 이벤트 발생(카카오 우편번호 data 모사). 실제로 selected가 2회 온다(좌표 전/후).
    const addr = wrapper.findComponent(AddressSearchField);
    const selection = {
      data: {
        bcode: '1111010100',
        jibunAddress: '서울특별시 종로구 청운동 1',
        bname: '청운동',
        sido: '서울특별시',
        sigungu: '종로구',
      },
      address: '서울특별시 종로구 청운동 1',
    };
    addr.vm.$emit('selected', selection);
    addr.vm.$emit('selected', selection);
    await flushPromises();

    // 중복 호출 방지: selected 2회여도 외부 조회는 1회만
    const lookupCalls = apiFetch.mock.calls.filter(([p]) => p.startsWith('/buildings/lookup'));
    expect(lookupCalls.length, '건축물대장 조회는 1회만(중복 방지)').toBe(1);

    expect(elevatorSelect(wrapper).element.value, '엘리베이터 있음으로 자동 전환').toBe('true');

    // 자동 반영 안내 노출
    expect(wrapper.text()).toContain('자동');

    wrapper.unmount();
  });

  it('지번을 못 읽으면 조용히 끝내지 않고 수동 선택을 안내한다', async () => {
    apiFetch.mockResolvedValue([]);

    const wrapper = mount(PropertyCreatePage, {
      global: {
        stubs: { RouterLink: Stub, PropertyImageUploader: true, RegionSelectors: true },
      },
    });
    await flushPromises();

    const addr = wrapper.findComponent(AddressSearchField);
    addr.vm.$emit('selected', {
      data: { bcode: '1111010100', jibunAddress: '', autoJibunAddress: '', bname: '청운동' },
      address: '서울특별시 종로구 청운동',
    });
    await flushPromises();

    // 외부 조회는 호출하지 않지만 안내 메시지는 보인다(조용한 실패 제거)
    expect(apiFetch.mock.calls.some(([p]) => p.startsWith('/buildings/lookup'))).toBe(false);
    expect(wrapper.text()).toContain('직접 선택');
    expect(elevatorSelect(wrapper).element.value, '미확인 값을 없음으로 바꾸지 않음').toBe('');

    wrapper.unmount();
  });

  it('건축물대장에서 엘리베이터 없음이 확인된 경우에만 false를 자동 입력한다', async () => {
    apiFetch.mockImplementation((path) => {
      if (path.startsWith('/buildings/lookup')) {
        return Promise.resolve({ found: true, hasElevator: false, elevatorCount: 0 });
      }
      if (path.startsWith('/regions')) return Promise.resolve([]);
      return Promise.resolve({});
    });

    const wrapper = mount(PropertyCreatePage, {
      global: {
        stubs: { RouterLink: Stub, PropertyImageUploader: true, RegionSelectors: true },
      },
    });
    await flushPromises();

    wrapper.findComponent(AddressSearchField).vm.$emit('selected', {
      data: {
        bcode: '1111010100',
        jibunAddress: '서울특별시 종로구 청운동 1',
        bname: '청운동',
        sido: '서울특별시',
        sigungu: '종로구',
      },
      address: '서울특별시 종로구 청운동 1',
    });
    await flushPromises();

    expect(elevatorSelect(wrapper).element.value).toBe('false');
    wrapper.unmount();
  });
});
