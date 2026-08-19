/** Format the backend/database monetary contract, whose unit is always Korean won (KRW). */
export function formatKrw(value, emptyLabel = '-') {
  if (value === null || value === undefined || value === '') {
    return emptyLabel;
  }

  const amount = Number(String(value).replaceAll(',', '').trim());
  if (!Number.isFinite(amount) || amount < 0) {
    return emptyLabel;
  }
  if (amount === 0) {
    return '0원';
  }

  const rounded = Math.round(amount);
  const eok = Math.floor(rounded / 100000000);
  const man = Math.floor((rounded % 100000000) / 10000);
  if (eok > 0) {
    return man > 0
      ? `${eok.toLocaleString()}억 ${man.toLocaleString()}만원`
      : `${eok.toLocaleString()}억원`;
  }
  if (man > 0) {
    return `${man.toLocaleString()}만원`;
  }
  return `${rounded.toLocaleString()}원`;
}
