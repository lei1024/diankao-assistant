import 'fake-indexeddb/auto';
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {runNativeStudyCommand} from '../src/core/nativeStudyBridge.js';
import {storage} from '../src/core/storage.js';
import {analyzeXingceAttempt} from '../src/core/analytics.js';

const paper={
  id:'native-synthetic',title:'Synthetic practice',subject:'xingce',province:'云南',
  year:2026,durationMinutes:5,totalScore:100,
  sections:[{id:'a',name:'训练',start:1,end:2,count:2,weight:100}],
  questions:[
    {id:1,uid:'native-synthetic__q1',sectionId:'a',stem:'1 + 1?',options:{A:'2',B:'3',C:'4',D:'5'},answer:'A'},
    {id:2,uid:'native-synthetic__q2',sectionId:'a',stem:'2 + 2?',options:{A:'1',B:'2',C:'3',D:'4'},answer:'D'}
  ]
};
test('native and existing web storage share drafts, submission scoring and wrong book',async ()=>{
  await storage.saveCustomPaper(paper);
  const attempt={id:'native-att',paperId:paper.id,paperTitle:paper.title,subject:'xingce',status:'draft',
    startedAt:123,elapsedSeconds:18,answers:{1:'A',2:'C'},uncertain:{2:true},questionTimes:{1:8,2:10}};
  await runNativeStudyCommand('save',{attempt});
  assert.equal(storage.backend,'indexeddb');
  assert.deepEqual((await storage.getLatestDraft(paper.id)).answers,attempt.answers);
  const snapshot=await runNativeStudyCommand('state');
  assert.equal(snapshot.attempts.find(x=>x.id===attempt.id).status,'draft');
  assert.equal(snapshot.custom.find(x=>x.id===paper.id).questionCount,2);
  const r=await runNativeStudyCommand('submit',{paper,attempt});
  assert.equal(r.report.weightedScore,analyzeXingceAttempt(paper,attempt).weightedScore);
  assert.equal(r.report.correctCount,1);assert.equal(r.report.wrongCount,1);
  assert.equal((await storage.getAttempt(attempt.id)).status,'submitted');
  assert.equal((await storage.listWrongQuestions()).length,1);
  assert.equal((await runNativeStudyCommand('wrong')).questions.length,1);
});
test('old web draft remains accessible after moving to native',async()=>{
  const a=await storage.saveAttempt({id:'old-web-draft',paperId:'old-web-paper',paperTitle:'Older',subject:'shenlun',status:'draft',shenlunAnswers:{1:'旧草稿'}});
  assert.deepEqual((await runNativeStudyCommand('draft',{paperId:a.paperId})).shenlunAnswers,{1:'旧草稿'});
  await runNativeStudyCommand('save',{attempt:{id:a.id,paperId:a.paperId,subject:'shenlun',shenlunAnswers:{1:'新版继续写'}}});
  assert.deepEqual((await storage.getAttempt(a.id)).shenlunAnswers,{1:'新版继续写'});
});
