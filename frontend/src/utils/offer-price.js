import { formatKrw } from './price';

export function formatOfferAmount(row = {}) {
  const offerAmount = row.offer_amount;
  if (row.trade_type === 'SALE') {
    return formatKrw(row.sale_amount ?? offerAmount);
  }
  if (row.trade_type === 'MONTHLY_RENT') {
    const deposit = formatKrw(row.deposit_amount ?? offerAmount);
    return row.monthly_rent === null || row.monthly_rent === undefined
      ? deposit
      : `${deposit} / ${formatKrw(row.monthly_rent)}`;
  }
  return formatKrw(row.deposit_amount ?? offerAmount);
}
