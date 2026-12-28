#!/usr/bin/env python3
"""Rebuild regional indexes for locally acquired, personal-use papers.
Does not download any data or commit/publish it.
"""
from pathlib import Path
import argparse, json
from import_gwy import build_banks, dump

def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--root',type=Path,default=Path('app/public/study-data'))
    args=ap.parse_args()
    root=args.root.resolve()
    papers=[]; seen=set()
    for path in sorted((root/'papers').glob('*.json')):
        if path.name=='index.json': continue
        p=json.loads(path.read_text(encoding='utf-8'))
        if p.get('province') not in ('云南','国考') or p.get('subject') not in ('xingce','shenlun'):
            raise SystemExit('Unclassified personal paper: '+path.name)
        if p['id'] in seen or path.stem!=p['id']: raise SystemExit('Duplicate or mismatched ID '+path.name)
        seen.add(p['id']); papers.append(p)
    meta=[]
    for p in papers:
        row={k:p.get(k) for k in ['id','title','shortTitle','year','subject','province','examType','durationMinutes','totalScore','sourceNote','sourceUrl','declaredCount']}
        row.update(questionCount=len(p.get('questions',p.get('tasks',[]))), file=f"study-data/papers/{p['id']}.json", tags=p.get('tags',['回忆/整理版','个人学习']))
        meta.append(row)
    dump(root/'papers/index.json',{'version':'1.0','papers':meta})
    for area,scope in [('云南','yn'),('国考','national')]:
        build_banks([p for p in papers if p['province']==area],root,'banks/'+scope)
        for sub in ('xingce','shenlun'):
            pp=[p for p in papers if p['province']==area and p['subject']==sub]
            print(area,sub,len(pp),sum(len(p.get('questions',p.get('tasks',[]))) for p in pp),'years',sorted({p['year'] for p in pp}))
if __name__=='__main__': main()
