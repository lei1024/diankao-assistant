import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { validatePaper } from '../src/core/schema.js';
import { buildTopicPracticePaper } from '../src/core/training.js';
import { regionOf } from '../src/core/regions.js';
const root=path.resolve('public/study-data');
const index=path.join(root,'papers/index.json');
test('personal dataset contents and regional module isolation', {skip: !fs.existsSync(index)}, ()=>{
  const list=JSON.parse(fs.readFileSync(index)).papers;
  const ids=new Set();
  for(const meta of list){
    assert.ok(!ids.has(meta.id),meta.id);ids.add(meta.id);
    const p=JSON.parse(fs.readFileSync(path.join(root,'papers',meta.id+'.json')));
    assert.equal(p.province,meta.province);
    assert.equal(p.subject,meta.subject);
    assert.equal(p.questions?.length ?? p.tasks?.length,meta.questionCount);
    const validation=validatePaper(p);
    assert.ok(validation.valid,p.id+' '+validation.errors.join(';'));
    for(const m of JSON.stringify(p).matchAll(/\.\/study-data\/media\/[a-zA-Z0-9_.-]+/g)) {
      assert.ok(fs.existsSync(path.resolve('public',m[0])),p.id+' missing asset '+m[0]);
    }
  }
  for(const scope of ['yn','national']){
    const province=scope==='yn'?'云南':'国考';
    const b=JSON.parse(fs.readFileSync(path.join(root,'banks',scope,'index.json')));
    for(const m of b.modules){
      const bank=JSON.parse(fs.readFileSync(path.join(root,'banks',scope,m.id+'.json')));
      assert.equal(bank.questions.length,m.totalQuestions);
      for(const q of bank.questions) {
        assert.ok(/^[A-D]$/.test(q.answer),q.uid);
        assert.ok(ids.has(q.sourcePaperId),q.uid);
        assert.equal(regionOf(list.find(p=>p.id===q.sourcePaperId)),scope);
      }
      if(bank.questions.length){
        const p=buildTopicPracticePaper(bank,{sectionId:m.id,sectionName:m.name,sourceScope:scope,count:10,order:'sequential'});
        assert.equal(p.province,province);
        assert.ok(validatePaper(p).valid,p.id+JSON.stringify(validatePaper(p).errors));
      }
    }
  }
  console.log('Verified',list.length,'personal papers; no cross-region questions or missing local image paths');
});
