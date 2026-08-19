import { describe, expect, it } from 'vitest';
import { formatOfferAmount } from './offer-price';

describe('formatOfferAmount', () => {
  it('uses property asking-price fields for available listings', () => {
    expect(formatOfferAmount({ trade_type: 'SALE', sale_amount: 300_000_000 })).toBe('3억원');
    expect(formatOfferAmount({ trade_type: 'JEONSE', deposit_amount: 125_000_000 })).toBe(
      '1억 2,500만원'
    );
    expect(
      formatOfferAmount({
        trade_type: 'MONTHLY_RENT',
        deposit_amount: 10_000_000,
        monthly_rent: 800_000,
      })
    ).toBe('1,000만원 / 80만원');
  });

  it('falls back to offer_amount for sent and received offer rows', () => {
    expect(formatOfferAmount({ trade_type: 'SALE', offer_amount: 280_000_000 })).toBe(
      '2억 8,000만원'
    );
    expect(formatOfferAmount({ trade_type: 'JEONSE', offer_amount: 95_000_000 })).toBe('9,500만원');
    expect(
      formatOfferAmount({
        trade_type: 'MONTHLY_RENT',
        offer_amount: 10_000_000,
        monthly_rent: 750_000,
      })
    ).toBe('1,000만원 / 75만원');
  });

  it('preserves an explicit zero monthly rent', () => {
    expect(
      formatOfferAmount({ trade_type: 'MONTHLY_RENT', offer_amount: 10_000_000, monthly_rent: 0 })
    ).toBe('1,000만원 / 0원');
  });
});
