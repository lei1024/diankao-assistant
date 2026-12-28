import { test } from 'node:test';
import assert from 'node:assert/strict';
import { regionOf, compareYunnanLine, YUNNAN_2026_LINES } from '../src/core/regions.js';
test('Yunnan and national papers cannot be silently mixed', () => {
  assert.equal(regionOf({province:'云南', title:'云南省考 2026'}), 'yn');
  assert.equal(regionOf({province:'国考', title:'国考地市级'}), 'national');
  assert.equal(regionOf({province:'福建'}), 'other');
});
test('official 2026 historic eligibility comparison is not entry prediction', () => {
  assert.equal(YUNNAN_2026_LINES.find(r=>r.title.startsWith('县')).min,95);
  assert.equal(compareYunnanLine(95,95),0);
  assert.equal(compareYunnanLine(93.3,95),-1.7);
  assert.equal(compareYunnanLine('',95),null);
  assert.equal(compareYunnanLine(201,95),null);
});
