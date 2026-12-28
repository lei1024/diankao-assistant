#!/usr/bin/env python3
"""Convert a personally obtained ProfessorZhi/gwy-zhenti checkout, not for public redistribution.
Usage: python3 import_gwy.py --repo /path/to/gwy-zhenti --out /path/to/data
Outputs papers/banks/media plus import-audit.json. No fabricated data; source gaps remain explicit.
"""
import argparse, collections, hashlib, html, json, pathlib, re, shutil, sys, urllib.parse

SECTIONS = [('sec1','政治理论',('政治','时政')),('sec2','常识判断',('常识',)),('sec3','言语理解',('言语','阅读理解')),('sec4','数量关系',('数量','数学运算','数字推理')),('sec5','判断推理',('判断','逻辑','图形','类比','定义')),('sec6','资料分析',('资料分析',))]
LABEL = {i:n for i,n,_ in SECTIONS}
IMAGES = re.compile(r'!\[([^\]]*)\]\(<?([^)>]+?)>?(?:\s+"[^"]*")?\)|<img\b[^>]*?\bsrc\s*=\s*["\']([^"\']+)["\'][^>]*>',re.I)
QHDR = re.compile(r'(?m)^#{2,3}\s+第\s*([0-9]+)\s*题\s*$')
XHEAD = re.compile(r'(?m)^##\s+材料\s*([0-9]+)\s*$')
SHEAD = re.compile(r'(?m)^###\s+材料\s*([0-9]+)\s*$')
OPT = re.compile(r'(?m)^\s*([ABCD])\s*[.．、:：)）]\s*')
ANSWER_LABEL = re.compile(r'(?m)^\s*\*\*(?:参考)?答案(?:[（(][^）)\n]*[）)])?\*\*\s*[:：]?\s*')
ANALYSIS_LABEL = re.compile(r'(?m)^\s*\*\*解析(?:[（(][^）)\n]*[）)])?\*\*\s*[:：]?\s*')
OTHER_LABEL = re.compile(r'(?m)^\s*\*\*(?:考点|来源|答案状态|题目状态|解析状态)(?:[^*\n]*)\*\*')
DETAIL = re.compile(r'(?is)<details\b[^>]*>\s*(?:<summary\b[^>]*>.*?</summary>)?(.*?)</details>')
ASSOC = re.compile(r'(?m)^\s*关联材料\s*[:：]\s*(.*)$')
REQ = re.compile(r'(?m)^\s*作答要求\s*[:：]\s*')
SCORE = re.compile(r'[（(]\s*(\d{1,2})\s*分\s*[）)]')
SCORE2 = re.compile(r'(?:本题|满分|共)\s*(\d{1,2})\s*分')
LIMIT = re.compile(r'(?:不超过|不少于|不低于|限|约|在)?\s*(\d{2,4})(?:\s*[—–－~～至-]\s*(\d{2,4}))?\s*字')
SLUG = {'统考':'general','副省级':'central','地市级':'city','行政执法':'enforcement','乡镇卷':'town','县级卷':'county','州县卷':'region-county','省级卷':'province','县乡卷':'county-town','省市卷':'province-city','省州市卷':'province-prefecture-city'}
def slug(s): return SLUG.get(s, hashlib.sha1(s.encode()).hexdigest()[:9])
def dump(path,obj):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(obj,ensure_ascii=False,separators=(',',':'))+'\n',encoding='utf-8')
def plain(t):
 t=re.sub(r'<!--.*?-->', '', t, flags=re.S)
 t=re.sub(r'<br\s*/?>','\n',t,flags=re.I)
 t=re.sub(r'</(?:p|div|li|tr)>','\n',t,flags=re.I)
 t=re.sub(r'<[^>]+>','',t)
 t=re.sub(r'(?m)^\s*>\s?','',t)
 t=re.sub(r'\*\*(.*?)\*\*',r'\1',t)
 return html.unescape(t).strip()
def clean_lines(t):
 return re.sub(r'(?m)^\s*(?:---|\*\*题目来源\*\*.*)\s*$','',t).strip()
class Assets:
 def __init__(self,root,out,md):
  self.root=root.resolve();self.out=out;self.md=md;self.bad=[]
 def replace(self,text,mode='md'):
  used=[]
  def sub(m):
   alt=m.group(1) or ''; raw=(m.group(2) or m.group(3) or '').strip().strip('<>')
   raw=urllib.parse.unquote(html.unescape(raw))
   if urllib.parse.urlsplit(raw).scheme or raw.startswith('/'):
    self.bad.append(raw);return '[来源图片不可用]'
   p=(self.md.parent/raw).resolve()
   try:p.relative_to(self.root)
   except ValueError:self.bad.append(raw);return '[来源图片越界]'
   ext=p.suffix.lower()
   if ext not in ('.png','.jpeg','.jpg','.webp','.gif','.bmp') or not p.is_file():
    self.bad.append(raw);return '[来源图片缺失]'
   dest=self.out/'media'/('gwy-'+hashlib.sha256(p.read_bytes()).hexdigest()[:24]+ext)
   if not dest.exists():dest.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(p,dest)
   url='./study-data/media/'+dest.name;used.append(url)
   return '![配图]('+url+')' if mode=='md' else ''
  return IMAGES.sub(sub,text).strip(),used
def inline(t):
 # Only construct known-safe markup; linked images are rewritten by Assets first.
 t=html.escape(plain(t))
 return re.sub(r'!\[[^\]]*\]\((\./study-data/media/[a-zA-Z0-9._-]+)\)',lambda m:'<img src="'+m.group(1)+'" alt="配图">',t)
def blocks(t):
 out=[];rows=[]; para=[]
 def flush():
  if para:out.append('<p>'+'<br>'.join(inline(x) for x in para)+'</p>');para.clear()
  if rows:
   out.append('<table><tbody>'+''.join('<tr>'+''.join('<td>'+inline(c.strip())+'</td>' for c in r)+'</tr>' for r in rows)+'</tbody></table>');rows.clear()
 for l in t.splitlines():
  l=l.strip()
  if not l:flush();continue
  if l.startswith('|') and l.endswith('|'):
   if para:flush()
   if not re.fullmatch(r'[| :\-]+',l):rows.append(l.strip('|').split('|'))
  else:
   if rows:flush()
   para.append(l)
 flush();return ''.join(out)
def meta(t,key):
 m=re.search(r'(?m)^'+key+r'\s*:\s*(.+)$',t)
 return m.group(1).strip().strip('"\'') if m else ''
def answer_parts(body):
 m=DETAIL.search(body);question=(body[:m.start()] if m else body).strip(); detail=m.group(1) if m else ''
 a=ANSWER_LABEL.search(detail);an=ANALYSIS_LABEL.search(detail)
 def stop(start):
  ends=[x.start() for x in (ANALYSIS_LABEL.search(detail,start),OTHER_LABEL.search(detail,start)) if x]
  return min(ends) if ends else len(detail)
 ans=detail[a.end():stop(a.end())].strip() if a else ''
 # Only an isolated A-D is valid, never infer from explanation.
 analysis=detail[an.end():].strip() if an else ''
 return question,ans,analysis
def module(name):
 for i,n,ks in SECTIONS:
  if any(k in name for k in ks):return i,n
 return 'sec_other',name
def parse_sections(t):
 out=[]
 for line in t.splitlines():
  if not line.startswith('|'):continue
  cols=[x.strip() for x in line.strip('|').split('|')]
  if len(cols)!=3 or not cols[1].isdigit():continue
  x=re.fullmatch(r'(\d+)\s*[–—－至~～-]\s*(\d+)',cols[2])
  if not x and re.fullmatch(r'\d+',cols[2]):x=(None,cols[2],cols[2])
  if not x:continue
  sid,name=module(cols[0])
  if sid=='sec_other':continue
  start,end=int(x[1]),int(x[2]);out.append((sid,name,start,end))
 return out
def source_taxonomy(content,sid):
 m=re.search(r'(?m)^\s*\*\*考点\*\*\s*[:：]\s*([^\n]+)',content)
 kp=plain(m[1]) if m else ''
 rules={'sec3':[('逻辑填空','填空|词的辨析'),('语句表达','接语|横线|确定顺序|确定首句|确定尾句|语句在文中|确定捆绑'),('片段阅读','标题填入|细节判断|主题词|主旨|意图')], 'sec5':[('图形推理','位置规律|样式规律|数量规律|属性规律|空间类|黑白块|特殊规律'),('类比推理','逻辑关系-|语义关系-|语法关系-'),('定义判断','单定义|多定义|定义判断'),('逻辑判断','假设|削弱|加强|搭桥|拆桥|补充论据|论证|翻译|原因解释|逻辑推理|真假')], 'sec6':[('综合分析','综合分析'),('平均数','平均数'),('比重','比重'),('倍数','倍数'),('增长率','增长率'),('增长量','增长量'),('基期量','基期'),('现期量','现期'),('直接找数','直接找数')]}
 return next((label for label,pattern in rules.get(sid,[]) if re.search(pattern,kp)),kp.split('、')[0]),kp

def parse_x(t,p,assets,audit):
 secdefs=parse_sections(t); headings=sorted([(m.start(),m.end(),'q',int(m[1])) for m in QHDR.finditer(t)]+[(m.start(),m.end(),'m',int(m[1])) for m in XHEAD.finditer(t)])
 raw_mats={}; qrows=[];current=None;material_sec=None
 for idx,(start,end,kind,n) in enumerate(headings):
  content=t[end:(headings[idx+1][0] if idx+1<len(headings) else len(t))].strip()
  if kind=='m':
   current=n; material_sec=None; raw_mats[n]=content;continue
  q,answer,analysis=answer_parts(content);ass=ASSOC.search(q)
  explicit=[int(x) for x in re.findall(r'材料\s*(\d+)',ass[1])] if ass else []
  q=ASSOC.sub('',q).strip()
  opts=list(OPT.finditer(q)); stem=q[:opts[0].start()].strip() if opts else q
  choices={}
  for i,o in enumerate(opts):choices[o[1]]=q[o.end(): (opts[i+1].start() if i+1<len(opts) else len(q))].strip()
  s=next((i for i in secdefs if i[2]<=n<=i[3]),None)
  secid=s[0] if s else 'sec_all'
  if current is not None:
   if material_sec is None:material_sec=secid
   elif material_sec!=secid:current=None;material_sec=None
  if set(choices)!=set('ABCD') or not stem or any((not plain(v).strip() and not IMAGES.search(v)) or re.fullmatch(r'[（(【\[]?(?:缺失|未收录|暂无|缺选项|题目缺失|选项缺失|未提供)[）)】\]]?[。.]?',plain(v).strip()) for v in choices.values()):
   audit['skipped'].append([n,'题干或四选项缺失']);continue
  before=len(assets.bad)
  stem,imgs=assets.replace(stem)
  choice_vals={};rich=False
  for k,v in choices.items():
   v,vi=assets.replace(v);rich=rich or bool(vi);choice_vals[k]=v
  am,aim=assets.replace(analysis)
  if len(assets.bad)>before:
   audit['skipped'].append([n,'题面或解析图片缺失']);continue
  ans=plain(answer).strip()
  if not re.fullmatch('[A-D]',ans):
   audit['missingAnswers'].append(n);audit['skipped'].append([n,'缺参考答案']);continue
  mats=explicit or ([current] if current is not None and (secid in ('sec3','sec5','sec6') or not s) else [])
  # Do not silently use a stale material after leaving its original section.
  matkey='-'.join(map(str,mats)) if mats else None
  subtype,kp=source_taxonomy(content,secid)
  qt={'id':n,'sourceQid':n,'sourcePaperId':p['id'],'sourcePaperTitle':p['title'],'sourceShortTitle':p['shortTitle'],'year':p['year'],'examType':p['examType'],'uid':f"{p['id']}__q{n}",'sectionId':secid,'sectionName':LABEL.get(secid,'综合行测'),'subType':subtype,'knowledgePoint':kp,'materialId':f"{p['id']}_m{matkey}" if mats else None,'stem':plain(stem),'options':{k:(inline(v) if rich else plain(v)) for k,v in choice_vals.items()},'isHtmlOpts':rich,'img':'','imgs':imgs,'answer':ans,'analysis':plain(am),'analysisImgs':aim,'disputed':not bool(ans),'altAnswers':[]}
  # Retain inline formula images inside textual stems through Markdown; rich renderer can render them.
  qt['stem']=stem if imgs else plain(stem);qt['imgs']=[] if imgs else imgs
  qrows.append((qt,mats))
 mats_map={}; valid=[]
 for q,nums in qrows:
  if nums:
   mid=q['materialId']
   if mid not in mats_map:
    if any(n not in raw_mats for n in nums):audit['skipped'].append([q['id'],'引用材料不存在']);continue
    before=len(assets.bad); body,_=assets.replace('\n\n'.join(raw_mats[n] for n in nums))
    if len(assets.bad)>before or not body.strip():audit['skipped'].append([q['id'],'材料/配图缺失']);continue
    mats_map[mid]={'id':mid,'title':'材料 '+ '、'.join(map(str,nums)),'html':blocks(body),'start':q['id'],'end':q['id']}
   else:mats_map[mid]['end']=q['id']
  valid.append(q)
 if not valid:return None
 # Weight is explicitly uniform practice scoring; official per-question weights are not published.
 weight=100/len(valid); groups=collections.OrderedDict()
 for q in valid:groups.setdefault(q['sectionId'],[]).append(q['id'])
 sections=[{'id':k,'name':LABEL.get(k,'综合行测'),'title':LABEL.get(k,'综合行测'),'start':min(ids),'end':max(ids),'count':len(ids),'weight':round(weight,8),'recommendedMinutes':round(120*len(ids)/len(valid),2)} for k,ids in groups.items()]
 p.update(sections=sections,questions=valid,materials=list(mats_map.values()),scoreNote='等权练习估分；非官方单题计分规则');return p
def parse_s(t,p,assets,audit):
 qhdr=list(QHDR.finditer(t));mhdr=list(SHEAD.finditer(t)); mats=[]
 if qhdr:
  mhdr=[m for m in mhdr if m.start()<qhdr[0].start()]
  for i,m in enumerate(mhdr):
   end=mhdr[i+1].start() if i+1<len(mhdr) else qhdr[0].start()
   body=re.split(r'(?m)^##\s+题目\s*$',t[m.end():end])[0].strip()
   body,_=assets.replace(body)
   mids=int(m[1]);mats.append({'id':f"{p['id']}_m{mids}",'title':f'材料 {mids}','paragraphs':[x.strip() for x in re.split(r'\n\s*\n',body) if x.strip()]})
 tasks=[]
 for i,m in enumerate(qhdr):
  n=int(m[1]);body=t[m.end():qhdr[i+1].start() if i+1<len(qhdr) else len(t)]
  question,answer,analysis=answer_parts(body)
  ref=ASSOC.search(question); question=ASSOC.sub('',question);req=REQ.search(question)
  prompt=question[:req.start()].strip() if req else question.strip()
  reqtxt=question[req.end():].strip() if req else ''
  score=SCORE.search(prompt) or SCORE.search(reqtxt) or SCORE2.search(prompt) or SCORE2.search(reqtxt)
  sc=int(score[1]) if score else 0
  if not sc:audit['unknownScore'].append(n)
  lim=LIMIT.search(reqtxt) or LIMIT.search(prompt);maxchars=int(lim[2] or lim[1]) if lim else 0
  minchars=int(lim[1]) if lim and lim[2] else 0
  if maxchars and '不少于' in lim[0] and not lim[2]:minchars=maxchars;maxchars=0
  prompt,_=assets.replace(prompt); ans,_=assets.replace(answer); analysis,imgs=assets.replace(analysis)
  if not plain(prompt):audit['skipped'].append([n,'题干缺失']);continue
  tasks.append({'id':n,'label':f'第{n}题','title':f'第{n}题','score':sc,'scoreUnverified':not bool(sc),'limitText':lim[0] if lim else '', 'minChars':minchars,'maxChars':maxchars,'materialHint':ref[1].strip() if ref else '', 'prompt':plain(prompt),'requirements':[plain(reqtxt)] if reqtxt else [],'rubric':[],'referenceAnswer':ans,'analysis':analysis,'analysisImgs':imgs,'subType':''})
 if not tasks:return None
 p.update(materials=mats,tasks=tasks,scoreNote='分值与要求取自来源；未标注的分值为空缺，勿按官方估分。机构参考答案不等于官方答案。');return p
def process(row,repo,out,allow_missing=False):
 path=repo/row['path']; a={'path':row['path'],'declared':row.get('declared_questions'),'skipped':[],'missingAnswers':[],'unknownScore':[],'missingAssets':[]}
 if not path.is_file():a['error']='缺少源文件';return None,a
 raw=path.read_bytes()
 if row.get('sha256') and hashlib.sha256(raw).hexdigest()!=row['sha256']:
  a['error']='源文件校验值不符';return None,a
 t=raw.decode('utf-8-sig');subject='xingce' if row['subject'] in ('行测','xingce') else 'shenlun'
 year=int(row['year']); area=row['area'];variant=row['paper_type'];pid=f"{'yn' if area=='云南' else 'gk'}-{year}-{subject}-{slug(variant)}"
 title=next((x[2:].strip() for x in t.splitlines() if x.startswith('# ')),f'{year} {area} {variant}')
 p={'id':pid,'title':title,'shortTitle':f"{year} {area}{'行测' if subject=='xingce' else '申论'} {variant}",'subject':subject,'province':area,'year':year,'examType':variant,'durationMinutes':120 if subject=='xingce' else 150 if area=='云南' else 180 if year>=2014 else 150,'totalScore':100,'sourceNote':'整理版/回忆版，仅供个人学习；非官方原卷、参考答案非官方。','sourceUrl':'https://github.com/ProfessorZhi/gwy-zhenti/blob/main/'+urllib.parse.quote(row['path']),'sourceSha256':row.get('sha256'),'sourceValidation':row.get('source_validation'),'declaredCount':row.get('declared_questions')}
 assets=Assets(repo,out,path)
 try:p=(parse_x if subject=='xingce' else parse_s)(t,p,assets,a)
 except Exception as e:a['error']=f'{type(e).__name__}: {e}';p=None
 a['missingAssets']=sorted(set(assets.bad)); a['actual']=len((p or {}).get('questions',(p or {}).get('tasks',[])))
 if p:
  p['sourceNote']+=f" 来源题量 {a['declared']}；可用 {a['actual']}；缺答案 {len(a['missingAnswers'])}。"
  p['importAudit']=a
 return p,a
def build_banks(papers,out,prefix='banks'):
 idx=[]
 for sid,name,_ in SECTIONS:
  qs=[];mats={}
  for p in papers:
   if p['subject']!='xingce':continue
   pq=[dict(q) for q in p['questions'] if q['sectionId']==sid and q['answer']]
   qs.extend(pq)
   mids={q.get('materialId') for q in pq}; mats.update({m['id']:dict(m) for m in p.get('materials',[]) if m['id'] in mids})
  years=sorted(set(q['year'] for q in qs)); st=collections.Counter(q['subType'] for q in qs if q.get('subType'))
  meta={'id':sid,'name':name,'totalQuestions':len(qs),'yearRange':[min(years),max(years)] if years else [],'years':years,'subTypes':[{'name':k,'count':v} for k,v in st.items()],'materialGroupCount':len(mats)}
  dump(out/prefix/f'{sid}.json',dict(version='1.0',questions=qs,materials=mats,**meta))
  idx.append(dict(meta,file=f'study-data/{prefix}/{sid}.json'))
 years=sorted({y for x in idx for y in x['years']});dump(out/prefix/'index.json',{'version':'1.0','totalQuestions':sum(x['totalQuestions'] for x in idx),'yearRange':[min(years),max(years)] if years else [],'modules':idx})
def main():
 ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--repo',type=pathlib.Path,required=True);ap.add_argument('--out',type=pathlib.Path,required=True);ap.add_argument('--area',choices=['云南','国考','all'],default='all');args=ap.parse_args()
 repo,out=args.repo.resolve(),args.out.resolve();out.mkdir(parents=True,exist_ok=True)
 rows=[json.loads(line) for line in (repo/'catalog/manifest.jsonl').read_text(encoding='utf-8').splitlines() if line.strip()]
 rows=[r for r in rows if r.get('area') in ('云南','国考') and (args.area=='all' or r.get('area')==args.area) and 2008<=int(r['year'])<=2026]
 papers=[]; audits=[]
 for row in rows:
  p,a=process(row,repo,out);audits.append(a)
  if not p:continue
  dump(out/'papers'/f"{p['id']}.json",p);papers.append(p)
 meta=[]
 for p in papers:
  one={k:p[k] for k in ['id','title','shortTitle','year','subject','province','examType','durationMinutes','totalScore','sourceNote','sourceUrl','declaredCount']}
  one.update(questionCount=len(p.get('questions',p.get('tasks',[]))),file=f"study-data/papers/{p['id']}.json",tags=['回忆/整理版','个人学习'])
  meta.append(one)
 dump(out/'papers/index.json',{'version':'1.0','papers':meta})
 for a,prefix in [('云南','banks/yn'),('国考','banks/national')]:build_banks([p for p in papers if p['province']==a],out,prefix)
 dump(out/'import-audit.json',{'source':'https://github.com/ProfessorZhi/gwy-zhenti','notices':['来源仅供个人学习研究，禁止公开再分发；不可把回忆版声称官方原卷','题面、答案和图片缺失不补造；无参考答案不进入专项题库','题号取源内锚点，实际原卷题号可能存在偏差'],'sourcePapers':len(rows),'convertedPapers':len(papers),'audits':audits})
 print('Converted',len(papers),'of',len(rows),'papers')
 for a in ('云南','国考'):
  for s in ('xingce','shenlun'):
   pp=[p for p in papers if p['province']==a and p['subject']==s]; years=sorted(set(p['year'] for p in pp)); print(a,s,len(pp),sum(len(p.get('questions',p.get('tasks',[]))) for p in pp),'years:',years)
 print('Further details:',out/'import-audit.json')
if __name__=='__main__':main()
