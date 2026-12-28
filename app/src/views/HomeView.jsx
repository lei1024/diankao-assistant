import React, { useEffect, useMemo, useState } from 'react';
import { REGIONS } from '../core/regions.js';
import { DEFAULT_FJ_SECTIONS } from '../core/schema.js';
import {
  EmptyState,
  ErrorState,
  SegmentedTabs,
  SkeletonList,
  formatDateTime,
} from '../components/UI.jsx';
import {
  IconArrowRight,
  IconBook,
  IconChevronDown,
  IconClock,
  IconLayers,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconShuffle,
  IconTrash,
} from '../components/Icons.jsx';

const EXAM_TYPE_FILTERS = [
  { value: 'all', label: '全部卷别' },
  { value: 'tongkao', label: '统考 / 联考参考' },
  { value: 'tongyong', label: '通用卷' },
  { value: 'shengshi', label: '省州（市）级 / 副省级' },
  { value: 'xianxiang', label: '县乡 / 县级 / 地市级' },
  { value: 'xiangzhen', label: '乡镇卷' },
  { value: 'zhifa', label: '行政执法' },
  { value: 'xuandiaosheng', label: '选调生' },
];

const ORDER_OPTIONS = [
  { value: 'shuffle', label: '乱序随机' },
  { value: 'newest', label: '按年份最新' },
  { value: 'sequential', label: '按题库顺序' },
];

const TOPIC_YEAR_OPTIONS = [
  { value: 'all', label: '全部 (2008–2026)' },
  { value: '5y', label: '近5年 (2022–2026)' },
  { value: '3y', label: '近3年 (2024–2026)' },
];

const NORMAL_COUNTS = [10, 15, 20, 30, 50];
const MATERIAL_COUNTS = [10, 15, 20, 30];
const DEFAULT_VISIBLE_YEARS = 4;

function matchesExamTypeFilter(paper, filterVal) {
  if (filterVal === 'all') return true;
  const et = String(paper?.examType || '');
  const title = String(paper?.title || '');
  switch (filterVal) {
    case 'tongkao':
      return (
        et === '统考' ||
        et.includes('联考') ||
        et === '春季' ||
        et === '上半年' ||
        (!et && (title.includes('统考') || title.includes('联考')))
      );
    case 'tongyong':
      return et === '通用卷' || title.includes('通用卷');
    case 'shengshi':
      return /省市|省州|副省/.test(et + title);
    case 'xianxiang':
      return /县乡|县级|地市/.test(et + title);
    case 'xiangzhen':
      return et === '乡镇卷' || title.includes('乡镇卷');
    case 'zhifa':
      return et === '行政执法' || title.includes('行政执法');
    case 'xuandiaosheng':
      return et === '选调生' || title.includes('选调生');
    default:
      return true;
  }
}

export function HomeView({
  sourceScope, onSourceScope,
  builtInPapers,
  customPapers,
  attempts,
  loading,
  error,
  banksIndex,
  banksLoading,
  banksError,
  startingTopic,
  openingPaperId,
  canResumeDraft,
  onRetryLoad,
  onRetryBanks,
  onOpenPaper,
  onStartTopicPractice,
  onOpenImport,
  onDeleteCustomPaper,
  onResumeDraft,
}) {
  // 历年真题库筛选状态
  const [subjectFilter, setSubjectFilter] = useState('all');
  const [yearFilter, setYearFilter] = useState('all');
  const [examTypeFilter, setExamTypeFilter] = useState('all');
  const [keyword, setKeyword] = useState('');
  const [showAllYears, setShowAllYears] = useState(false);

  // 题型专项与乱序训练状态
  const bankModules = useMemo(() => {
    if (Array.isArray(banksIndex?.modules) && banksIndex.modules.length > 0) {
      return banksIndex.modules;
    }
    return DEFAULT_FJ_SECTIONS.map((s) => ({
      id: s.id,
      name: s.name,
      totalQuestions: 0,
      yearRange: [],
      subTypes: [],
      materialGroupCount: 0,
    }));
  }, [banksIndex]);

  const [selectedModuleId, setSelectedModuleId] = useState('sec5');
  const [selectedSubType, setSelectedSubType] = useState('all');
  const [orderMode, setOrderMode] = useState('shuffle');
  const [topicYearRange, setTopicYearRange] = useState('all');
  const [topicCount, setTopicCount] = useState(20);
  const [prioritizeUnseen, setPrioritizeUnseen] = useState(true);
  const [showCoverage, setShowCoverage] = useState(false);
  const [showTopicTags, setShowTopicTags] = useState(false);
  useEffect(() => { setSelectedSubType('all'); setSubjectFilter('all'); setYearFilter('all'); setExamTypeFilter('all'); setKeyword(''); }, [sourceScope]);

  // 若默认 sec5 不存在则回退第一个模块
  useEffect(() => {
    if (bankModules.length === 0) return;
    if (!bankModules.some((m) => m.id === selectedModuleId)) {
      setSelectedModuleId(bankModules[0].id);
    }
  }, [bankModules, selectedModuleId]);

  const activeModule = useMemo(
    () => bankModules.find((m) => m.id === selectedModuleId) || bankModules[0] || null,
    [bankModules, selectedModuleId]
  );

  const isMaterialModule = activeModule?.id === 'sec6';
  const countOptions = isMaterialModule ? MATERIAL_COUNTS : NORMAL_COUNTS;

  // 切换模块时重置子题型，并对齐资料分析合理默认题量
  const handleSelectModule = (modId) => {
    setSelectedModuleId(modId);
    setSelectedSubType('all');
    setShowTopicTags(false);
    if (modId === 'sec6' && !MATERIAL_COUNTS.includes(topicCount)) {
      setTopicCount(15);
    }
  };

  const allPapers = useMemo(() => {
    const builtIns = (builtInPapers || []).map((p) => ({ ...p, isCustom: false }));
    const customs = (customPapers || []).map((p) => ({
      ...p,
      isCustom: true,
      questionCount:
        p.subject === 'shenlun'
          ? (p.tasks || []).length
          : (p.questions || []).length,
    }));
    return [...builtIns, ...customs];
  }, [builtInPapers, customPapers]);

  const availableYears = useMemo(() => {
    const set = new Set();
    for (const p of allPapers) {
      if (typeof p.year === 'number' && Number.isFinite(p.year)) {
        set.add(p.year);
      }
    }
    return Array.from(set).sort((a, b) => b - a);
  }, [allPapers]);

  const latestYear = availableYears[0] || 2026;
  const earliestYear = availableYears[availableYears.length - 1] || 2008;

  const filteredPapers = useMemo(() => {
    const kw = keyword.trim().toLowerCase();
    return allPapers.filter((p) => {
      if (subjectFilter !== 'all' && p.subject !== subjectFilter) return false;
      if (!matchesExamTypeFilter(p, examTypeFilter)) return false;

      if (yearFilter !== 'all') {
        const y = Number(p.year);
        if (yearFilter === '3y') {
          if (!Number.isFinite(y) || y < latestYear - 2) return false;
        } else if (yearFilter === '5y') {
          if (!Number.isFinite(y) || y < latestYear - 4) return false;
        } else if (yearFilter === '10y') {
          if (!Number.isFinite(y) || y < latestYear - 9) return false;
        } else {
          const targetY = Number(yearFilter);
          if (Number.isFinite(targetY) && y !== targetY) return false;
        }
      }

      if (kw) {
        const hay = `${p.title || ''} ${p.shortTitle || ''} ${p.year || ''} ${p.examType || ''} ${(p.tags || []).join(' ')} ${p.sourceNote || ''}`.toLowerCase();
        if (!hay.includes(kw)) return false;
      }

      return true;
    });
  }, [allPapers, subjectFilter, yearFilter, examTypeFilter, keyword, latestYear]);

  const hasActiveFilters =
    subjectFilter !== 'all' ||
    yearFilter !== 'all' ||
    examTypeFilter !== 'all' ||
    keyword.trim() !== '';

  // 按自定义与年份分组，避免 50 套卷形成过长滚动墙
  const { customGroup, yearGroups, hiddenYearGroupsCount, hiddenPapersCount } = useMemo(() => {
    const customs = [];
    const byYear = new Map();
    const unyear = [];

    for (const p of filteredPapers) {
      if (p.isCustom) {
        customs.push(p);
      } else if (typeof p.year === 'number' && Number.isFinite(p.year)) {
        if (!byYear.has(p.year)) byYear.set(p.year, []);
        byYear.get(p.year).push(p);
      } else {
        unyear.push(p);
      }
    }

    const sortedYears = Array.from(byYear.entries())
      .sort((a, b) => b[0] - a[0])
      .map(([year, papers]) => ({ key: String(year), label: `${year} 年`, year, papers }));

    if (unyear.length > 0) {
      sortedYears.push({ key: 'other', label: '其他试卷', year: 0, papers: unyear });
    }

    const shouldCollapse = !showAllYears && !hasActiveFilters && sortedYears.length > DEFAULT_VISIBLE_YEARS;
    const visibleGroups = shouldCollapse ? sortedYears.slice(0, DEFAULT_VISIBLE_YEARS) : sortedYears;
    const hiddenGroups = shouldCollapse ? sortedYears.slice(DEFAULT_VISIBLE_YEARS) : [];
    const hiddenCount = hiddenGroups.reduce((sum, g) => sum + g.papers.length, 0);

    return {
      customGroup: customs,
      yearGroups: visibleGroups,
      hiddenYearGroupsCount: hiddenGroups.length,
      hiddenPapersCount: hiddenCount,
    };
  }, [filteredPapers, showAllYears, hasActiveFilters]);

  const latestDraft = useMemo(() => {
    const drafts = (attempts || []).filter((a) => a.status === 'draft');
    if (typeof canResumeDraft === 'function') {
      return drafts.find((d) => canResumeDraft(d)) || null;
    }
    return drafts[0] || null;
  }, [attempts, canResumeDraft]);

  const latestByPaperId = useMemo(() => {
    const map = new Map();
    for (const a of attempts || []) {
      if (!map.has(a.paperId)) {
        map.set(a.paperId, a);
      }
    }
    return map;
  }, [attempts]);

  const draftSummary = useMemo(() => {
    if (!latestDraft) return null;
    const answeredCount =
      latestDraft.subject === 'shenlun'
        ? Object.values(latestDraft.shenlunAnswers || {}).filter((v) => String(v || '').trim()).length
        : Object.keys(latestDraft.answers || {}).length;
    return {
      ...latestDraft,
      answeredCount,
    };
  }, [latestDraft]);

  const activeSubTypes = Array.isArray(activeModule?.subTypes) ? [...activeModule.subTypes].sort((a,b)=>b.count-a.count) : [];
  const coverage = ['xingce','shenlun'].map(subject=>{ const rows=builtInPapers.filter(p=>p.subject===subject); const years=new Set(rows.map(p=>Number(p.year))); return {subject, count: rows.length, actualYears: [...years].sort((a,b)=>a-b), missing: Array.from({length:19},(_,i)=>2008+i).filter(y=>!years.has(y))}; });
  const bankYearSpan =
    Array.isArray(banksIndex?.yearRange) && banksIndex.yearRange.length === 2
      ? `${banksIndex.yearRange[0]}–${banksIndex.yearRange[1]}`
      : `${earliestYear}–${latestYear}`;

  const handleLaunchTopic = () => {
    if (!activeModule || startingTopic) return;
    onStartTopicPractice({
      sectionId: activeModule.id,
      sourceScope,
      sectionName: activeModule.name,
      subType: selectedSubType,
      yearRange: topicYearRange,
      count: topicCount,
      order: orderMode,
      prioritizeUnseen,
    });
  };

  const renderPaperCard = (paper) => {
    const latest = latestByPaperId.get(paper.id);
    const hasDraft = latest?.status === 'draft';
    const lastScore =
      latest?.status === 'submitted' && typeof latest.totalScore === 'number'
        ? latest.totalScore
        : null;
    const isXingce = paper.subject === 'xingce';
    const isOpening = openingPaperId === paper.id;

    return (
      <div
        key={paper.id}
        className="card card-compact stack-sm"
        style={{ justifyContent: 'space-between' }}
      >
        <div className="stack-sm">
          <div className="row-between">
            <div className="row-wrap" style={{ gap: 6 }}>
              <span className={`badge ${isXingce ? 'badge-accent' : 'badge-neutral'}`}>
                {isXingce ? '行测' : '申论'}
              </span>
              {paper.examType && <span className="badge badge-neutral">{paper.examType}</span>}
              {paper.year && (
                <span className="badge badge-neutral tabular">
                  {paper.province || '自定义'} {paper.year}
                </span>
              )}
              {paper.isCustom && <span className="badge badge-warn">自导试卷</span>}
              {!paper.isCustom && <span className="badge badge-neutral">回忆整理 · 非官方发布</span>}
            </div>
            {paper.isCustom && (
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                style={{ padding: '0 6px', color: 'var(--text-muted)' }}
                title="删除此自导试卷"
                aria-label={`删除 ${paper.title}`}
                onClick={() => onDeleteCustomPaper(paper.id)}
              >
                <IconTrash size={14} />
              </button>
            )}
          </div>

          <div>
            <h3 style={{ fontSize: 15.5, fontWeight: 620, lineHeight: 1.42 }}>
              {paper.title}
            </h3>
            {paper.sourceNote && (
              <p
                style={{
                  fontSize: 12,
                  color: 'var(--text-secondary)',
                  marginTop: 4,
                  display: '-webkit-box',
                  WebkitLineClamp: 2,
                  WebkitBoxOrient: 'vertical',
                  overflow: 'hidden',
                }}
              >
                {paper.sourceNote}
              </p>
            )}
          </div>

          <div
            className="row-wrap tabular"
            style={{ fontSize: 12, color: 'var(--text-secondary)', gap: 6 }}
          >
            <span>
              {paper.questionCount ?? 0} {isXingce ? '道选择题' : '道大题'}
            </span>
            <span>·</span>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
              <IconClock size={12} />
              {paper.durationMinutes || (isXingce ? 120 : 150)} 分钟
            </span>
            <span>·</span>
            <span>满分 {paper.totalScore || 100} 分</span>
          </div>
        </div>

        <div
          className="row-between"
          style={{
            marginTop: 8,
            paddingTop: 10,
            borderTop: '1px solid var(--border-subtle)',
          }}
        >
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }} className="tabular">
            {hasDraft
              ? `未交卷草稿（${formatDateTime(latest.updatedAt)}）`
              : lastScore !== null
                ? `最近得分 ${lastScore.toFixed(1)} 分`
                : '尚未作答'}
          </div>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            disabled={Boolean(openingPaperId)}
            onClick={() => onOpenPaper(paper)}
          >
            {isOpening ? <span className="spinner" /> : null}
            {hasDraft ? '继续刷题' : '开始刷题'}
            {!isOpening && <IconArrowRight size={13} />}
          </button>
        </div>
      </div>
    );
  };

  return (
    <div className="stack-lg">
      {/* 顶部紧凑操作头 */}
      <div className="page-header" style={{ marginBottom: 0 }}>
        <div>
          <h1 className="page-title">题库与沉浸刷题</h1>
          <p className="page-subtitle">
            云南省考与国考分库训练 · 错题自动归档 · 本地记录
          </p>
        </div>
        <div className="row-wrap">
          <button type="button" className="btn btn-secondary" onClick={onOpenImport}>
            <IconPlus size={15} />
            导入试卷
          </button>
        </div>
      </div>

      <section className="dian-hero" aria-label="云南主题欢迎卡"><div className="dian-hero-copy"><p className="dian-eyebrow">DIAN · 云岭自习室</p><h2>山水之间，<br/> 每天进一步。</h2><p>选定考区，从一道题开始。<br/>不需要追求题量，稳稳积累。</p></div><img src="./diankao-landscape.svg" alt="滇池海鸥、群山与亚洲象" /></section>
      <div className="dian-source"><strong>选择题库</strong><SegmentedTabs ariaLabel="选择考试题库" value={sourceScope} onChange={onSourceScope} options={REGIONS.map(r=>({value:r.id,label:r.label}))}/><span className="field-hint">{builtInPapers.length} 套内置 · {customPapers.length} 套自导</span></div>
      <div className="card card-compact stack-sm">
        <div className="row-between"><span><strong>题库覆盖</strong> <span className="field-hint">2008–2026 · 回忆整理版，非官方原卷</span></span><button type="button" className="btn btn-ghost btn-sm" aria-expanded={showCoverage} onClick={()=>setShowCoverage(x=>!x)}>{showCoverage?'收起':'查看详情'}</button></div>
        <div className="row-wrap">{coverage.map(c=><span key={c.subject} className="badge badge-neutral">{c.subject==='xingce'?'行测':'申论'} {c.count} 套 · {c.actualYears.length}/19 年有资料</span>)}</div>
        {showCoverage&&<div className="stack-sm">{coverage.map(c=><div key={c.subject} className="card-subtle"><strong>{c.subject==='xingce'?'行测':'申论'}</strong><p className="field-hint">{c.missing.length?'未收录年份：'+c.missing.join('、'):'各年份均有收录；不代表每一种卷别或每道题完整。'}</p></div>)}<p className="field-hint">已收录的跨省联考参考题均保留来源文字；与独立核验的云南卷不等同。题面或答案缺失题不纳入自动计分。</p></div>}
      </div>
      {/* 续做快捷入口条 */}
      {draftSummary && (
        <div
          className="card card-compact row-between"
          style={{
            borderColor: 'var(--color-primary-border)',
            background: 'var(--bg-surface)',
            flexWrap: 'wrap',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
            <span className="badge badge-accent">未交卷草稿</span>
            <div style={{ minWidth: 0 }}>
              <div style={{ fontSize: 14, fontWeight: 600, color: 'var(--text-primary)' }}>
                {draftSummary.paperTitle || '上次未完成作答'}
              </div>
              <div style={{ fontSize: 12, color: 'var(--text-secondary)' }} className="tabular">
                已作答 {draftSummary.answeredCount} 题 · 上次保存 {formatDateTime(draftSummary.updatedAt)}
              </div>
            </div>
          </div>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => onResumeDraft(draftSummary)}
          >
            继续作答
            <IconArrowRight size={14} />
          </button>
        </div>
      )}

      {/* 跨年份题型专项与乱序训练中心 */}
      <section className="topic-studio" aria-label="题型专项与乱序训练">
        <div className="row-between" style={{ flexWrap: 'wrap' }}>
          <div>
            <h2 style={{ fontSize: 16.5, fontWeight: 650, display: 'flex', alignItems: 'center', gap: 8 }}>
              <IconShuffle size={16} />
              题型专项与乱序训练
            </h2>
            <p style={{ fontSize: 12.5, color: 'var(--text-secondary)', marginTop: 2 }}>
              {sourceScope === 'yn' ? '云南省考' : '国考'} · 按模块抽题，资料分析按整组材料训练
            </p>
          </div>
          {banksIndex?.totalQuestions ? (
            <span className="badge badge-accent tabular">
              跨年题库 {banksIndex.totalQuestions.toLocaleString()} 题（{bankYearSpan}）
            </span>
          ) : banksLoading ? (
            <span className="badge badge-neutral">题库索引加载中…</span>
          ) : null}
        </div>

        {banksError ? (
          <div className="card-subtle row-between" style={{ flexWrap: 'wrap' }}>
            <span style={{ fontSize: 13, color: 'var(--color-danger)' }}>{banksError}</span>
            <button type="button" className="btn btn-secondary btn-sm" onClick={onRetryBanks}>
              <IconRefresh size={13} />
              重试加载题库
            </button>
          </div>
        ) : (
          <>
            {/* 六大行测模块选择器 */}
            <div className="topic-module-grid" role="group" aria-label="选择行测训练模块">
              {bankModules.map((mod) => {
                const isSelected = activeModule?.id === mod.id;
                const yearText =
                  Array.isArray(mod.yearRange) && mod.yearRange.length === 2
                    ? mod.yearRange[0] === mod.yearRange[1]
                      ? `${mod.yearRange[0]}年`
                      : `${mod.yearRange[0]}–${mod.yearRange[1]}`
                    : '';
                return (
                  <button
                    key={mod.id}
                    type="button"
                    className={`topic-module-card ${isSelected ? 'is-active' : ''}`}
                    aria-pressed={isSelected}
                    onClick={() => handleSelectModule(mod.id)}
                  >
                    <span className="topic-module-name">{mod.name}</span>
                    <span className="topic-module-meta tabular">
                      {mod.totalQuestions} 题{yearText ? ` · ${yearText}` : ''}
                    </span>
                  </button>
                );
              })}
            </div>

            {/* 细分题型芯片 */}
            {activeSubTypes.length > 0 && (
              <div className="stack-sm">
                <div className="topic-control-label">细分题型（{activeModule?.name}）</div>
                <div className="row-wrap">
                  <button
                    type="button"
                    className={`chip tabular ${selectedSubType === 'all' ? 'is-active' : ''}`}
                    onClick={() => setSelectedSubType('all')}
                  >
                    全部（{activeModule?.totalQuestions || 0}）
                  </button>
                  {(showTopicTags ? activeSubTypes : activeSubTypes.slice(0,10)).map((st) => (
                    <button
                      key={st.name}
                      type="button"
                      className={`chip tabular ${selectedSubType === st.name ? 'is-active' : ''}`}
                      onClick={() => setSelectedSubType(st.name)}
                    >
                      {st.name}（{st.count}）
                    </button>
                  ))}
                  {activeSubTypes.length > 10 && <button className="chip" type="button" onClick={()=>setShowTopicTags(x=>!x)}>{showTopicTags?'收起':'更多考点（'+(activeSubTypes.length-10)+'）'}</button>}
                </div>
              </div>
            )}

            {/* 训练参数控制行 */}
            <div className="topic-controls-row">
              <div className="topic-control-group">
                <span className="topic-control-label">出题顺序</span>
                <div className="row-wrap">
                  {ORDER_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      className={`chip ${orderMode === opt.value ? 'is-active' : ''}`}
                      onClick={() => setOrderMode(opt.value)}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="topic-control-group">
                <span className="topic-control-label">年份范围</span>
                <div className="row-wrap">
                  {TOPIC_YEAR_OPTIONS.map((opt) => (
                    <button
                      key={opt.value}
                      type="button"
                      className={`chip ${topicYearRange === opt.value ? 'is-active' : ''}`}
                      onClick={() => setTopicYearRange(opt.value)}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="topic-control-group">
                <span className="topic-control-label">
                  本次题量{isMaterialModule ? '（按材料整组打乱）' : ''}
                </span>
                <div className="row-wrap">
                  {countOptions.map((num) => (
                    <button
                      key={num}
                      type="button"
                      className={`chip tabular ${topicCount === num ? 'is-active' : ''}`}
                      onClick={() => setTopicCount(num)}
                    >
                      {num}题
                    </button>
                  ))}
                </div>
              </div>
            </div>

            {/* 启动条 */}
            <div className="topic-footer-bar">
              <div className="row-wrap" style={{ gap: 14 }}>
                <label className="toggle-label">
                  <input
                    type="checkbox"
                    checked={prioritizeUnseen}
                    onChange={(e) => setPrioritizeUnseen(e.target.checked)}
                  />
                  <span>优先未做题</span>
                </label>
                {isMaterialModule && (
                  <span className="field-hint">
                    资料分析将按整篇材料随机抽取，确保材料与小题完整对应
                  </span>
                )}
              </div>

              <button
                type="button"
                className="btn btn-primary"
                disabled={banksLoading || startingTopic || !activeModule || !activeModule.totalQuestions}
                onClick={handleLaunchTopic}
              >
                {startingTopic ? <span className="spinner" /> : <IconShuffle size={15} />}
                {orderMode === 'shuffle' ? '开始乱序训练' : '开始专项训练'}
              </button>
            </div>
          </>
        )}
      </section>

      {/* 当前地区试卷库 */}
      <section className="stack-md" aria-label="历年真题套卷库">
        <div className="row-between" style={{ flexWrap: 'wrap' }}>
          <div>
            <h2 style={{ fontSize: 16.5, fontWeight: 650, display: 'flex', alignItems: 'center', gap: 8 }}>
              <IconLayers size={16} />
              {sourceScope === 'yn' ? '云南省考' : '国家公务员考试'} · 试卷库
            </h2>
            <p style={{ fontSize: 12.5, color: 'var(--text-secondary)', marginTop: 2 }}>
              按来源、年份和卷别查找 · 缺题或无答案以实际收录为准
            </p>
          </div>
          <span className="badge badge-neutral tabular">
            显示 {filteredPapers.length} / {allPapers.length} 套
          </span>
        </div>

        {/* 紧凑筛选工具栏 */}
        <div className="paper-filter-bar">
          <SegmentedTabs
            ariaLabel="按科目筛选试卷"
            value={subjectFilter}
            onChange={setSubjectFilter}
            options={[
              { value: 'all', label: '全部', count: allPapers.length },
              {
                value: 'xingce',
                label: '行测',
                count: allPapers.filter((p) => p.subject === 'xingce').length,
              },
              {
                value: 'shenlun',
                label: '申论',
                count: allPapers.filter((p) => p.subject === 'shenlun').length,
              },
            ]}
          />

          <div className="paper-filter-controls">
            <select
              className="select filter-select"
              aria-label="按年份筛选"
              value={yearFilter}
              onChange={(e) => setYearFilter(e.target.value)}
            >
              <option value="all">全部年份</option>
              <option value="3y">近3年 ({latestYear - 2}–{latestYear})</option>
              <option value="5y">近5年 ({latestYear - 4}–{latestYear})</option>
              <option value="10y">近10年 ({latestYear - 9}–{latestYear})</option>
              {availableYears.map((y) => (
                <option key={y} value={String(y)}>
                  {y} 年
                </option>
              ))}
            </select>

            <select
              className="select filter-select"
              aria-label="按卷别筛选"
              value={examTypeFilter}
              onChange={(e) => setExamTypeFilter(e.target.value)}
            >
              {EXAM_TYPE_FILTERS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>

            <div className="search-input-wrap">
              <span className="search-input-icon">
                <IconSearch size={14} />
              </span>
              <input
                type="search"
                className="input"
                aria-label="搜索试卷关键词"
                placeholder="搜索年份、卷别或标题…"
                value={keyword}
                onChange={(e) => setKeyword(e.target.value)}
              />
            </div>

            {hasActiveFilters && (
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => {
                  setSubjectFilter('all');
                  setYearFilter('all');
                  setExamTypeFilter('all');
                  setKeyword('');
                }}
              >
                重置筛选
              </button>
            )}
          </div>
        </div>

        {/* 试卷列表（按年份分组 + 展开更多年份） */}
        {loading ? (
          <SkeletonList count={4} />
        ) : error ? (
          <ErrorState
            title="内置题库加载失败"
            description={error}
            onRetry={onRetryLoad}
          />
        ) : filteredPapers.length === 0 ? (
          <EmptyState
            icon={<IconBook size={20} />}
            title="当前筛选条件下暂无试卷"
            description="你可以清空筛选条件，或直接粘贴/上传 JSON、TXT、Markdown 格式的真题与模拟卷。"
            action={
              <div className="row-wrap">
                {hasActiveFilters && (
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => {
                      setSubjectFilter('all');
                      setYearFilter('all');
                      setExamTypeFilter('all');
                      setKeyword('');
                    }}
                  >
                    清空筛选
                  </button>
                )}
                <button type="button" className="btn btn-primary" onClick={onOpenImport}>
                  <IconPlus size={15} />
                  导入试卷
                </button>
              </div>
            }
          />
        ) : (
          <div className="stack-lg">
            {customGroup.length > 0 && (
              <div>
                <div className="year-group-header">
                  <span className="year-group-title">我的自导试卷</span>
                  <span className="field-hint tabular">{customGroup.length} 套</span>
                </div>
                <div className="grid-2">{customGroup.map(renderPaperCard)}</div>
              </div>
            )}

            {yearGroups.map((group) => (
              <div key={group.key}>
                <div className="year-group-header">
                  <span className="year-group-title tabular">{group.label}</span>
                  <span className="field-hint tabular">{group.papers.length} 套</span>
                </div>
                <div className="grid-2">{group.papers.map(renderPaperCard)}</div>
              </div>
            ))}

            {hiddenPapersCount > 0 && (
              <div style={{ textAlign: 'center', paddingTop: 4 }}>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setShowAllYears(true)}
                >
                  展开更多年份（其余 {hiddenYearGroupsCount} 个年份 · 共 {hiddenPapersCount} 套）
                  <IconChevronDown size={15} />
                </button>
              </div>
            )}

            {showAllYears && !hasActiveFilters && availableYears.length > DEFAULT_VISIBLE_YEARS && (
              <div style={{ textAlign: 'center', paddingTop: 4 }}>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => setShowAllYears(false)}
                >
                  收起早期年份（仅显示近 {DEFAULT_VISIBLE_YEARS} 年）
                </button>
              </div>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
