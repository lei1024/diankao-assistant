// The Android Compose client and compatibility screens use one existing IndexedDB.
// No duplicate store, account, cloud service, or extra permissions.
import { storage } from './storage.js';
import { analyzeXingceAttempt } from './analytics.js';
import { buildTopicPracticePaper } from './training.js';

async function readAsset(file) {
  if (!/^study-data\/(papers|banks)\/[\w/-]+\.json$/.test(file)) throw Error('试卷路径无效');
  const response = await fetch('./' + file);
  if (!response.ok) throw Error('无法读取题库');
  return response.json();
}

export async function runNativeStudyCommand(command, input = {}) {
  switch (command) {
    case 'state': {
      const [attempts, custom, wrong] = await Promise.all([
        storage.listAttempts(), storage.listCustomPapers(), storage.listWrongQuestions(),
      ]);
      return {
        attempts: attempts.map(({ scoreSummary, ...a }) => ({
          id:a.id, paperId:a.paperId, paperTitle:a.paperTitle, subject:a.subject, status:a.status,
          updatedAt:a.updatedAt, elapsedSeconds:a.elapsedSeconds, totalScore:a.totalScore,
          answeredCount:scoreSummary?.answeredCount ?? Object.keys(a.answers || a.shenlunAnswers || {}).length,
        })),
        custom: custom.map(({ id, title, shortTitle, subject, province, year, examType, questions, tasks }) =>
          ({ id,title,shortTitle,subject,province,year,examType,questionCount:(questions || tasks || []).length })),
        wrong: wrong.map(({ id, paperId, paperTitle, sectionName, sourceShortTitle, mastered, lastWrongAt, questionSnapshot }) =>
          ({ id,paperId,paperTitle,sectionName,sourceShortTitle,mastered,lastWrongAt,stem:questionSnapshot?.stem || '' })),
        backend: storage.backend,
      };
    }
    case 'draft': return (await storage.getLatestDraft(input.paperId)) || {};
    case 'attempt': return (await storage.getAttempt(input.id)) || {};
    case 'custom': return (await storage.getCustomPaper(input.id)) || {};
    case 'save':
      await storage.saveAttempt(input.attempt);
      if (storage.backend !== 'indexeddb') throw Error('本地存储不可用，作答尚未持久化');
      return { ok:true };
    case 'submit': {
      const paper = input.file ? await readAsset(input.file) : input.paper;
      if (!paper) throw Error('试卷未找到');
      const attempt = { ...input.attempt, status:'submitted', submittedAt:Date.now() };
      const report = paper.subject === 'xingce' ? analyzeXingceAttempt(paper, attempt) : null;
      if (report) { attempt.scoreSummary = report; attempt.totalScore = report.weightedScore; }
      const result = await storage.submitAttempt(attempt, paper);
      if (storage.backend !== 'indexeddb') throw Error('本地存储不可用，交卷尚未持久化');
      return { report, attempt: result.attempt || attempt };
    }
    case 'topic': {
      const bank = await readAsset(input.file);
      const paper = buildTopicPracticePaper(bank, {
        sourceScope:input.scope, sectionId:input.sectionId, sectionName:input.name,
        count:input.count || 20, order:'shuffle', prioritizeUnseen:true,
        attemptedUids:await storage.getAttemptedQuestionUids(),
      });
      if (!paper) throw Error('这个模块暂时没有可用题目');
      return paper;
    }
    case 'wrong': return (await storage.buildWrongBookPaper({}, {limit:30,shuffle:true})) || {};
    case 'legacy':
      window.dispatchEvent(new CustomEvent('diankao:native-legacy', {detail:input}));
      return {ok:true};
    default: throw Error('未知操作');
  }
}
export function installNativeStudyBridge() {
  const plugin = window.Capacitor?.Plugins?.NativeStudy;
  if (!plugin) return;
  window.DianKaoNative = {
    async request(id, command, json) {
      try {
        const data = await runNativeStudyCommand(command, JSON.parse(json));
        await plugin.complete({id, value:JSON.stringify(data ?? {})});
      } catch (error) {
        await plugin.complete({id, error:String(error?.message || error)});
      }
    },
  };
  plugin.ready().catch(() => {});
}
