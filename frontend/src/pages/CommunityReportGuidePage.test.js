import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import CommunityReportGuidePage from './CommunityReportGuidePage.vue';

describe('CommunityReportGuidePage privacy boundary', () => {
  it('guides target-scoped reporting without rendering a community report list', () => {
    const wrapper = mount(CommunityReportGuidePage, {
      global: { stubs: { RouterLink: true } },
    });

    expect(wrapper.text()).toContain('다른 사용자의 신고 내용과 처리 내역은 공개하지 않습니다');
    expect(wrapper.find('.community-report-list').exists()).toBe(false);
    expect(wrapper.find('form').exists()).toBe(false);
  });
});
