import React, { useEffect, useState } from 'react';
import { YUNNAN_2026_LINES, YUNNAN_CITIES, compareYunnanLine } from '../core/regions.js';

const sources = [
  ['云南省 2026 年度考试录用公务员公告（澄江市政府转载）', 'https://www.yncj.gov.cn/cj/gwyzlcjs/20260121/1650663.html'],
  ['2026 年笔试合格分数线公告（蒙自市政府）', 'https://www.hhmz.gov.cn/info/57511/653351.htm'],
  ['云南省公务员招录专题', 'https://ylxf.1237125.cn/TopicWeb/ynskslygwy/index.html'],
  ['云南人事考试网', 'https://zwfw.hrss.yn.gov.cn/ynrsksw/index.html'],
];

export function KaoqingView({ latestXingceScore, latestShenlunScore, scoreOverride, defaultCity = '全部', onGoShenlunPractice }) {
  const [xc, setXc] = useState(scoreOverride?.xingceScore ?? latestXingceScore ?? '');
  const [sl, setSl] = useState(latestShenlunScore ?? '');
  const [city, setCity] = useState(YUNNAN_CITIES.includes(defaultCity) ? defaultCity : '全部');
  useEffect(() => {
    if (typeof scoreOverride?.xingceScore === 'number') setXc(scoreOverride.xingceScore);
  }, [scoreOverride]);
  const valid = val => val !== '' && Number.isFinite(Number(val)) && Number(val) >= 0 && Number(val) <= 100;
  const total = valid(xc) && valid(sl) ? Math.round((Number(xc) + Number(sl)) * 10) / 10 : null;
  return <div className="stack-lg">
    <div className="page-header"><div><p className="dian-eyebrow">云岭 · 考情档案</p><h1 className="page-title">云南省考参考</h1><p className="page-subtitle">2026 年官方公告口径 · 往年参考，不代表 2027 年招录政策或实际进面分。</p></div></div>
    <section className="card stack-md">
      <div className="row-between"><h2>我的成绩对照</h2><span className="badge badge-accent">200 分制 · 两科</span></div>
      <div className="grid-2">
        <label className="field"><span className="field-label">行测（0–100）</span><input className="input" type="number" min="0" max="100" step="0.1" value={xc} onChange={e=>setXc(e.target.value)} placeholder="输入实际或模考成绩"/></label>
        <label className="field"><span className="field-label">申论（0–100）</span><input className="input" type="number" min="0" max="100" step="0.1" value={sl} onChange={e=>setSl(e.target.value)} placeholder="输入实际或模考成绩"/></label>
      </div>
      <div className="dian-score"><span>笔试两科合计</span><strong>{total === null ? '—' : total.toFixed(1)}</strong><small>百分制合成：{total === null ? '—' : (total/2).toFixed(1)}</small></div>
      <p className="field-hint">练习评分仅为估计。公安人民警察三科合格线为 145/300，合成成绩按 40% / 30% / 30%，本对照不适用于该类岗位。</p>
      <div className="stack-sm">{YUNNAN_2026_LINES.map(row=>{
        const diff=compareYunnanLine(total,row.min);
        return <div className="dian-line" key={row.title}><span>{row.title}</span><strong>{row.min} 分</strong><span className={diff===null?'badge badge-neutral':diff>=0?'badge badge-success':'badge badge-danger'}>{diff===null?'待输入':diff>=0?`高于合格线 ${diff.toFixed(1)}`:`差 ${Math.abs(diff).toFixed(1)}`}</span></div>;
      })}</div>
      <p className="field-hint">达到笔试合格线不等于进入资格复审，仍需按岗位排名和计划数筛选。这里不估算没有来源的岗位进面成绩。</p>
    </section>
    <section className="card stack-md">
      <h2>云南考区与科目</h2>
      <label className="field"><span className="field-label">查看目标考区</span><select className="select" value={city} onChange={e=>setCity(e.target.value)}>{YUNNAN_CITIES.map(name=><option key={name}>{name}</option>)}</select></label>
      <p className="page-subtitle">{city === '红河' ? '红河州含弥勒、蒙自等县市。' : city === '昆明' ? '省级单位（含监狱系统）笔试统一安排在昆明。' : '考区按报考职位所在州（市）安排，请以准考证为准。'} 2026 年申论分省州（市）级、县乡级、行政执法三类。</p>
      <div className="grid-2"><div className="card-subtle"><strong>行测</strong><p>120 分钟 / 100 分，六模块。</p></div><div className="card-subtle"><strong>申论</strong><p>150 分钟 / 100 分，按职位类别选择。</p></div></div>
      <button className="btn btn-primary" type="button" onClick={onGoShenlunPractice}>回题库练习</button>
      <p className="field-hint">职位级进面分与命题频次尚未取得可核实数据，暂不显示预测。官方信息入口：</p>
      {sources.map(([title,url])=><a key={url} href={url} target="_blank" rel="noreferrer">{title} ↗</a>)}
    </section>
  </div>;
}
