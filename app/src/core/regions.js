export const REGIONS = Object.freeze([
  { id: 'yn', label: '云南省考', province: '云南' },
  { id: 'national', label: '国考', province: '国考' },
]);
export const YUNNAN_CITIES = ['全部','省直','昆明','曲靖','玉溪','保山','昭通','丽江','普洱','临沧','楚雄','红河','文山','西双版纳','大理','德宏','怒江','迪庆'];
export function regionOf(paper) {
  const province = String(paper?.province || '');
  const title = String(paper?.title || '');
  if (/国考|国家|中央机关/.test(province) || /国家公务员|中央机关|国考/.test(title)) return 'national';
  if (province === '云南' || /云南|滇考/.test(title)) return 'yn';
  return 'other';
}
export const YUNNAN_2026_LINES = Object.freeze([
  { title: '省级机关', min: 110 }, { title: '州（市）级机关', min: 105 },
  { title: '县（市、区）级机关', min: 95 }, { title: '非艰苦边远乡镇 / 街道', min: 90 },
  { title: '艰苦边远乡镇', min: 85 }, { title: '行政执法 / 省属监狱基层', min: 100 },
]);
export function compareYunnanLine(score, min) {
  if (score === '' || score == null || !Number.isFinite(Number(score)) || Number(score) < 0 || Number(score) > 200) return null;
  return Math.round((Number(score) - min) * 10) / 10;
}
