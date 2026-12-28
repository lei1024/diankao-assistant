"""Collect public source metadata. Do not mirror articles or infer unreported facts."""
import argparse, datetime as dt, hashlib, json, re, urllib.request, urllib.parse
from html.parser import HTMLParser
from pathlib import Path
from zoneinfo import ZoneInfo

CN=ZoneInfo("Asia/Shanghai")
SOURCES=[
 ("中国政府网","全国","https://www.gov.cn/zhengce/zuixin/ZUIXINZHENGCE.json","gov"),
 ("中国政府网","全国","https://www.gov.cn/yaowen/liebiao/YAOWENLIEBIAO.json","gov"),
 ("国家统计局","全国","https://www.stats.gov.cn/sj/zxfb/","stats"),
 ("云南网","云南","https://yn.yunnan.cn/","yn"),
 ("财政部","全国","https://www.mof.gov.cn/zhengwuxinxi/zhengcefabu/","mof"),
]
# Theme mapping is a study prompt, not a forecast or a claim about the source.
THEMES=[
 ("生态文明",r"生态|环境|绿色|低碳|湿地|自然保护|能源|生物多样性","从保护对象、治理机制、产业转型三个角度梳理；区分环境目标和已经实现的结果。"),
 ("乡村振兴",r"农业|农村|农民|乡村|粮食|脱贫|农产品|返乡","记录当地资源、经营主体、增收路径；思考产业发展怎样与群众收入建立联系。"),
 ("科技创新",r"科技|科学|人工智能|数字|算力|创新|研发|航天|知识产权","区分基础研究、成果转化、产业应用与人才支撑；弄清主体、目标及措施。"),
 ("民生保障",r"就业|教育|医疗|健康|养老|托育|民生|社会保障|救助|工会|群众|住房","用服务对象、供给方式、落实机制三格记录，关注可及性、公平性。"),
 ("经济发展",r"经济|财政|投资|消费|利润|出口|关税|贸易|金融|产业|生产总值|制造|市场","分清统计期、统计口径、政策工具与结果；关注供需两侧，勿把目标当成实际成效。"),
 ("基层治理",r"治理|执法|法治|安全|应急|改革|监督|政务|政策|规划|工作会议|通知|管理|条例|办法","按问题—主体—措施—反馈梳理；区分文件发布、实施日期、工作目标及完成情况。"),
 ("文化与开放",r"文化|旅游|旅居|非遗|口岸|铁路|开放|文旅|博物馆","记录资源、服务、产业及开放通道，思考如何让地方优势转化为发展优势。"),
]
class Links(HTMLParser):
 def __init__(self): super().__init__(convert_charrefs=True); self.rows=[];self.current=None
 def handle_starttag(self,tag,attrs):
  if tag=="a":
   a=dict(attrs);self.current=[a.get("href",""),a.get("title",""),[]]
 def handle_data(self,data):
  if self.current:self.current[2].append(data)
 def handle_endtag(self,tag):
  if tag=="a" and self.current:
   href,title,parts=self.current
   self.rows.append((href,title or ''.join(parts)));self.current=None

def clean(s):return re.sub(r"\s+"," ",str(s)).strip()
def allowed(url):
 p=urllib.parse.urlparse(url)
 return p.scheme=="https" and bool(p.hostname) and (p.hostname.endswith(".gov.cn") or p.hostname in ("yn.yunnan.cn","www.yunnan.cn","news.yunnan.cn"))
def fetch(url):
 req=urllib.request.Request(url,headers={"User-Agent":"DianKaoStudy/1.0 (public-source educational index; low frequency)"})
 with urllib.request.urlopen(req,timeout=18) as r:
  if not allowed(r.geturl()):raise ValueError("unexpected redirect")
  b=r.read(2_000_001)
  if len(b)>2_000_000:raise ValueError("response too large")
  return b.decode(r.headers.get_content_charset() or "utf-8",errors="replace")
def extract(text,base,kind):
 if kind=="gov":
  for r in json.loads(text):
   yield clean(r.get("TITLE","")),urllib.parse.urljoin(base,r.get("URL","")),str(r.get("DOCRELPUBTIME",""))[:10]
  return
 parser=Links();parser.feed(text)
 for href,title in parser.rows:
  url=urllib.parse.urljoin(base,href)
  if url.startswith("http://"):url="https://"+url[7:]
  if kind=="yn":
   m=re.search(r"/system/(\d{4})/(\d{2})/(\d{2})/\d+\.shtml$",url)
   if m:yield clean(title),url,"-".join(m.groups())
  else:
   m=re.search(r"/(\d{4})(\d{2})/t(\d{4})(\d{2})(\d{2})_\d+\.(?:html|htm)$",url)
   if m:yield clean(title),url,"-".join(m.groups()[2:])
def card(title,url,date,source,region,today):
 if not allowed(url) or len(title)<10 or len(title)>120:return
 try:
  age=(today-dt.date.fromisoformat(date)).days
 except ValueError:return
 if not 0<=age<=10:return
 theme=next(((n,h) for n,r,h in THEMES if re.search(r,title)),None)
 if theme is None:return
 # metadata only, no article-body copying, no invented facts
 n,h=theme
 return {"id":hashlib.sha256(url.encode()).hexdigest()[:20],"title":title,"url":url,"date":date,"source":source,"region":region,"theme":n,"kind":"metadata","summary":"来源发布了这项信息。以下是学习切入点，具体事实和实施时间请查看原文。","exam":h,"essay":"练习把来源中的具体举措整理成「问题—做法—效果」；尚未公布的效果不要写成事实。","recall":"不看标题，复述这条信息的发布主体、主题与适用范围；再对照原文核实。"}
def collect(old,today):
 by_url={x["url"]:x for x in old if allowed(x.get("url",""))}
 checks=[];fresh=[]
 for source,region,url,kind in SOURCES:
  try:
   items={c["url"]:c for t,u,d in extract(fetch(url),url,kind) if (c:=card(t,u,d,source,region,today))}
   rows=sorted(items.values(),key=lambda x:x["date"],reverse=True)
   # Cap per source, and prioritize diversity over quantity.
   picked=[];themes=set()
   for c in rows:
    if c["theme"] not in themes:picked.append(c);themes.add(c["theme"])
    if len(picked)>=3:break
   if len(picked)<3:picked.extend([x for x in rows if x not in picked][:3-len(picked)])
   fresh.extend(picked)
   checks.append({"source":source,"status":"ok","candidates":len(rows),"endpoint":url})
  except Exception as e:
   checks.append({"source":source,"status":"unavailable","candidates":0,"endpoint":url})
   print(source,type(e).__name__,str(e)[:120])
 for c in fresh:by_url[c["url"]]=c
 cutoff=(today-dt.timedelta(days=120)).isoformat()
 rows=sorted((x for x in by_url.values() if cutoff<=x["date"]<=today.isoformat()),key=lambda x:(x["date"],x["region"]=="云南",x["source"]=="中国政府网"),reverse=True)[:450]
 return {"schema":1,"updatedAt":dt.datetime.now(CN).isoformat(timespec="seconds"),"date":today.isoformat(),"checks":checks,"cards":rows},len(fresh)
def main():
 p=argparse.ArgumentParser();p.add_argument("--out",required=True);a=p.parse_args()
 path=Path(a.out);old=json.loads(path.read_text())["cards"] if path.exists() else []
 data,n=collect(old,dt.datetime.now(CN).date())
 if not n:raise SystemExit("No verified new candidates; retained existing feed")
 path.parent.mkdir(parents=True,exist_ok=True);tmp=path.with_suffix(".tmp");tmp.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n");tmp.replace(path)
 print(f"Verified source candidates: {n}; total archived: {len(data['cards'])}; sources: {data['checks']}")
if __name__=="__main__":main()
