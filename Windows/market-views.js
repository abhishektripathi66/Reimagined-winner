'use strict';
// Independent charts and headlines use actual feed data. Review rows never enter the alert pipeline.
const marketChartCache = new Map();
let marketChartBusy=false, marketNewsSeq=0, marketNewsLast=0, marketNewsBusy=false;
const marketNewsSeen=new Set();
const marketIndexNames={NIFTY:'NIFTY 50',BANKNIFTY:'BANK NIFTY',SENSEX:'SENSEX'};
function marketScoreLabel(p,confirmed){
  if(!confirmed || !Number.isFinite(p) || p<.6)return 'Not recommended';
  if(p>=.8)return 'Highly recommended · model estimate';
  return 'Moderate · model estimate';
}
function marketCandleSvg(bars){
  const lo=Math.min(...bars.map(b=>b.l)),hi=Math.max(...bars.map(b=>b.h)),range=Math.max(.01,hi-lo);
  const y=v=>8+124*(hi-v)/range,step=480/bars.length;
  const grid=Array.from({length:5},(_,i)=>'<line x1="4" x2="484" y1="'+(8+31*i)+'" y2="'+(8+31*i)+'" stroke="currentColor" opacity=".15"/>').join('');
  const candles=bars.map((b,i)=>{const x=4+step*(i+.5),o=y(b.o),c=y(b.c),color=b.c>=b.o?'#00b98a':'#f34e60';return '<line x1="'+x+'" x2="'+x+'" y1="'+y(b.h)+'" y2="'+y(b.l)+'" stroke="'+color+'"/><rect x="'+(x-step*.3)+'" y="'+Math.min(o,c)+'" width="'+(step*.6)+'" height="'+Math.max(1,Math.abs(o-c))+'" fill="'+color+'"/>';}).join('');
  return '<svg viewBox="0 0 488 140" width="100%" role="img" aria-label="Completed index candles">'+grid+candles+'</svg><div>Low '+lo.toFixed(2)+' · high '+hi.toFixed(2)+'</div>';
}
const marketChartLive=new Map(),marketChartRequests=new Map();
let marketChartTimer=null,marketChartActive=false;
function marketChartKeys(){
  const choice=oEl('indexChartChoice')?.value||'all';
  return choice==='all'?Object.keys(marketIndexNames):[choice];
}
function marketChartsRender(){
  const el=oEl('optCandleChart');if(!el)return;
  const keys=marketChartKeys();
  el.style.display='grid';el.style.gridTemplateColumns='repeat(auto-fit,minmax(min(100%,240px),1fr))';el.style.gap='10px';
  // Keep the chart cards mounted between polls so the page does not jump.
  if(el.dataset.keys!==keys.join(',')){
    el.dataset.keys=keys.join(',');el.replaceChildren();
    for(const k of keys){
      const card=document.createElement('div');card.style.cssText='padding:10px;border:1px solid var(--border);border-radius:8px';
      const title=document.createElement('b');title.textContent=marketIndexNames[k];card.append(title);
      for(const part of ['price','chart','status']){const node=document.createElement('div');node.id='marketChart-'+k+'-'+part;card.append(node);}
      el.append(card);
    }
  }
  keys.forEach(k=>marketChartPaint(k));
}
function marketChartPaint(k){
  const price=oEl('marketChart-'+k+'-price'),chart=oEl('marketChart-'+k+'-chart'),status=oEl('marketChart-'+k+'-status');
  if(!price||!chart||!status)return;
  const c=marketChartCache.get(k),live=marketChartLive.get(k),now=Date.now();
  const fresh=live&&now-live.at<30000&&oOpen();
  const bars=(c?.bars||[]).map(b=>({...b}));
  if(fresh){
    const pct=live.cp>0?(live.ltp/live.cp-1)*100:null;
    price.textContent='₹'+live.ltp.toLocaleString('en-IN',{maximumFractionDigits:2})+(pct==null?'':' · '+(pct>=0?'+':'')+pct.toFixed(2)+'%');
    price.style.color=pct==null?'var(--t1)':pct>=0?'var(--green)':'var(--red)';
  }else{
    const latest=c?.forming||c?.bars?.at(-1);
    price.textContent=latest?'₹'+latest.c.toLocaleString('en-IN',{maximumFractionDigits:2}):'Price unavailable';
    price.style.color=latest&&latest.c!==latest.o?(latest.c>latest.o?'var(--green)':'var(--red)'):'var(--t1)';
  }
  if(c?.forming&&oOpen()&&c.forming.t===Math.floor(now/60000)*60)bars.push({...c.forming});
  if(fresh){
    const minute=Math.floor(now/60000)*60,prior=bars.at(-1);
    if(prior&&prior.t===minute){prior.h=Math.max(prior.h,live.ltp);prior.l=Math.min(prior.l,live.ltp);prior.c=live.ltp;}
    else if(!prior||prior.t<minute)bars.push({t:minute,o:live.open,h:live.high,l:live.low,c:live.ltp});
  }
  const signature=JSON.stringify(bars);
  if(chart.dataset.signature!==signature){chart.dataset.signature=signature;chart.innerHTML=bars.length?marketCandleSvg(bars.slice(-40)):'Waiting for candle data.';}
  status.textContent=(fresh?'Live quote · forming candle':c?.source||'No source')+
    (c?.checked?' · checked '+new Date(c.checked).toLocaleTimeString('en-IN',{timeZone:'Asia/Kolkata'}):'')+
    (c?.error?' · '+c.error:'')+(!oOpen()?' · market closed':!fresh&&!c?.forming?' · waiting for current candle':'')+
    (marketChartActive?' · auto refresh 15s':'');
}
function marketChartTick(sym,tick){
  if(!marketIndexNames[sym]||!(tick.ltp>0))return;
  const at=Date.now(),exchangeAt=Number(tick.ltt)||0;
  if(exchangeAt>0&&at-exchangeAt>120000)return;
  const minute=Math.floor(at/60000)*60,old=marketChartLive.get(sym);
  const same=old&&old.minute===minute;
  marketChartLive.set(sym,{at,minute,ltp:tick.ltp,cp:tick.cp||old?.cp||0,
    open:same?old.open:tick.ltp,high:same?Math.max(old.high,tick.ltp):tick.ltp,low:same?Math.min(old.low,tick.ltp):tick.ltp});
  if(marketChartActive)marketChartPaint(sym);
}
function marketChartTimeout(promise,ms=15000){
  let timer;return Promise.race([promise,new Promise((_,reject)=>{timer=setTimeout(()=>reject(new Error('Chart feed timed out')),ms);})]).finally(()=>clearTimeout(timer));
}
async function marketChartsLoad(force=false){
  marketChartsRender();
  await Promise.all(marketChartKeys().map(async k=>{
    const old=marketChartCache.get(k),ttl=old?.error?10000:15000;
    if(marketChartRequests.has(k))return marketChartRequests.get(k);
    if(!force&&old?.checked&&Date.now()-old.checked<ttl)return;
    const task=(async()=>{
      let bars=[],source='',error='';
      try{
        if(_backendConfig?.brokers?.upstox?.marketData){
          try{bars=await marketChartTimeout(oUpstoxCandles(UPSTOX_INDEX[k]));source='Upstox';}catch(e){error=e.message;}
        }
        if(!bars.length){try{bars=(await marketChartTimeout(oYahooBars(k,'1d','1m'))).bars;source='Yahoo Finance';error='';}catch(e){error=e.message;}}
        bars=bars.filter(b=>[b.t,b.o,b.h,b.l,b.c].every(Number.isFinite)&&b.t*1000<=Date.now()).sort((a,b)=>a.t-b.t);
        const minute=Math.floor(Date.now()/60000)*60;
        const forming=bars.find(b=>b.t===minute)||null;
        bars=bars.filter(b=>b.t<minute).slice(-40);
        if(!bars.length&&!forming)error=error||'No current candles returned.';
        if(bars.length||forming)error='';
        const keep=bars.length?bars:(old?.bars||[]);
        marketChartCache.set(k,{bars:keep,forming,source:source||old?.source,error,checked:Date.now()});
        marketChartPaint(k);
        return;
      }catch(e){error=e.message||'Feed unavailable';}
      const keep=bars.length?bars:(old?.bars||[]);
      marketChartCache.set(k,{bars:keep,source:source||old?.source,error,checked:Date.now()});
      marketChartPaint(k);
    })().finally(()=>marketChartRequests.delete(k));
    marketChartRequests.set(k,task);return task;
  }));
}
function marketChartsStart(){
  marketChartActive=true;clearInterval(marketChartTimer);marketChartsLoad(true);
  marketChartTimer=setInterval(()=>{if(!document.hidden)marketChartsLoad();},15000);
}
function marketChartsStop(){marketChartActive=false;clearInterval(marketChartTimer);marketChartTimer=null;}
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&marketChartActive)marketChartsLoad(true);});
function marketReviewRender(){
  const el=oEl('optReviewRows');if(!el)return;
  const symbols=optScanSymbols().filter(k=>_optChain[k]&&_optSnap[k]&&!_optErr[k]).slice(0,3);
  if(!oOpen()||!symbols.length){el.textContent='Live quoted review candidates are available during the market session when a broker chain is connected.';return;}
  // Recompute only once per completed candle and scope.
  const key=symbols.map(k=>k+':'+_optSnap[k].signalAt).join('|');
  if(el.dataset.key!==key){
    let rows=[];for(const k of symbols){try{rows.push(...oCands(k,true).filter(c=>c.reviewReasons.length));}catch(e){}}
    rows.sort((a,b)=>b.p1-a.p1||b.quality-a.quality);el.dataset.key=key;el._rows=rows.slice(0,6);
  }
  const rows=el._rows||[];
  el.innerHTML=rows.length?rows.map(c=>'<div style="border-top:1px solid var(--border);padding:8px"><b style="color:var(--amber)">Not recommended</b> · '+journalEscape(c.label)+'<div>Model estimate '+Math.round(c.p1*100)+'% · quality '+c.quality+'/100</div><div>'+journalEscape(c.reviewReasons.join(' · '))+'</div></div>').join(''):'No live quoted candidates failed the available review filters.';
}
function marketNewsVoiceLabel(){const b=oEl('newsVoice');if(b)b.textContent=_optVoiceEnabled?'🔊 Voice on':'🔊 Enable voice';}
async function marketNewsOpen(force=false){
  const topic=oEl('newsTopic')?.value||'indices',symbol=topic==='stocks'?(oEl('newsSymbol')?.value||'').trim().toUpperCase():'';
  const status=oEl('newsStatus'),list=oEl('newsItems');if(!status||!list)return;
  marketNewsVoiceLabel();const seq=++marketNewsSeq;status.textContent='Loading Google News headlines…';
  if(symbol&&!/^[A-Z0-9.&-]{1,20}$/.test(symbol)){status.textContent='Enter a valid stock symbol.';return;}
  try{
    const root=oLocal();if(!root)throw new Error('Start dhan-proxy.js and open the local app to load news.');
    const res=await backendFetch(root.replace(/\/dhan\/?$/,'')+'/market-news?'+new URLSearchParams({topic,symbol}),{cache:'no-store'});
    const data=await res.json();if(!res.ok)throw new Error(data.errorMessage||'News unavailable.');
    if(seq!==marketNewsSeq)return;
    status.textContent=(data.source||'Google News')+' · '+new Date(data.fetchedAt).toLocaleString()+' · headlines may link to third-party publishers';
    list.replaceChildren();for(const item of data.items||[]){const card=document.createElement('article');card.style.cssText='padding:12px;margin:8px 0;border:1px solid var(--border);border-radius:10px;background:var(--card)';
      const a=document.createElement('a');try{const u=new URL(item.link);if(u.protocol!=='https:')continue;a.href=u.href;}catch(e){continue;}
      a.target='_blank';a.rel='noopener noreferrer';a.textContent=item.title;a.style.cssText='font-weight:700;color:var(--t1)';
      const meta=document.createElement('div');meta.style.cssText='font-size:11px;color:var(--t2);margin-top:5px';meta.textContent=item.source+' · '+(item.published?new Date(item.published).toLocaleString():'Date unavailable');card.append(a,meta);list.append(card);
    }
    if(!list.children.length)status.textContent+=' · No headlines returned.';
  }catch(e){if(seq===marketNewsSeq){status.textContent=e.message;list.replaceChildren();}}
}
async function marketNewsVoicePoll(){
  if(!_optVoiceEnabled||marketNewsBusy||Date.now()-marketNewsLast<300000)return;
  const root=oLocal();if(!root)return;marketNewsBusy=true;marketNewsLast=Date.now();
  try{for(const topic of ['indices','events','stocks']){
    const res=await backendFetch(root.replace(/\/dhan\/?$/,'')+'/market-news?topic='+topic,{cache:'no-store'});
    if(!res.ok)continue;const data=await res.json(),items=data.items||[],initialized=marketNewsSeen.has('baseline:'+topic);
    for(const item of items){const key=topic+'|'+item.link;if(!marketNewsSeen.has(key)&&initialized)optSpeak(topic+' news. '+item.title);marketNewsSeen.add(key);}
    marketNewsSeen.add('baseline:'+topic);
  }}catch(e){}finally{marketNewsBusy=false;}
}
function marketIndexVoice(){
  if(!_optVoiceEnabled)return;
  for(const k of Object.keys(marketIndexNames)){
    const snap=_optSnap[k];if(!snap||!snap.signalAt)continue;
    const pattern=[snap.wyckoffTag,snap.smcTag,snap.turtleSoup?.label].filter(Boolean).join(' · ');
    const prev=marketIndexVoice.last[k];marketIndexVoice.last[k]=pattern;
    if(prev&&prev!==pattern&&/spring|upthrust|break|sweep|turtle|bullish|bearish|sos|sow/i.test(pattern))optSpeak(marketIndexNames[k]+'. New chart event. '+pattern);
  }
}
marketIndexVoice.last={};
const chartVoiceSeen={};
function marketChartEvents(){
  if(!_optVoiceEnabled)return;
  for(const [k,c] of marketChartCache){const b=c.bars;if(b.length<21)continue;
    const last=b.at(-1),prev=b.slice(-21,-1),hi=Math.max(...prev.map(x=>x.h)),lo=Math.min(...prev.map(x=>x.l));
    if(chartVoiceSeen[k]===last.t)continue;const initialized=chartVoiceSeen[k]!=null;chartVoiceSeen[k]=last.t;
    if(!initialized)continue;
    const event=last.h>hi&&last.c<hi?'Bearish failed high sweep':last.l<lo&&last.c>lo?'Bullish failed low sweep':last.c>hi?'Break above the prior 20 candles':last.c<lo?'Break below the prior 20 candles':'';
    if(event)optSpeak(marketIndexNames[k]+'. '+event+'.');
  }
}
setInterval(()=>{if(marketChartActive||_optVoiceEnabled)marketChartsLoad().then(marketChartEvents);marketNewsVoicePoll();},15000);
let assetClass=0,assetEdit=-1;
const assetNames=['Indian stocks','US stocks','Mutual funds','Bonds'];
function assetRead(){try{return JSON.parse(localStorage.getItem('rw_asset_holdings_v1')||'[]');}catch(e){return [];}}
function assetWrite(rows){localStorage.setItem('rw_asset_holdings_v1',JSON.stringify(rows));}
function portfolioAssetSelect(n){
  assetClass=n;assetEdit=-1;window.selectedNavFund=null;
  for(const id of ['navSearch','navRefresh'])oEl(id).hidden=n!==2;
  oEl('navStatus').textContent='';oEl('navChoices').replaceChildren();
  document.querySelectorAll('#portfolioAssetTabs [data-asset]').forEach(b=>{const on=Number(b.dataset.asset)===n;b.setAttribute('aria-pressed',String(on));b.style.background=on?'var(--green)':'';b.style.color=on?'#09251e':'';});
  const india=oEl('indianPortfolio'),other=oEl('otherPortfolio');
  india.style.display=n===0?'flex':'none';other.hidden=n===0;
  if(n===0){india.style.flex='1';india.style.minHeight='0';india.style.flexDirection='column';return;}
  india.style.flex='1';india.style.minHeight='0';india.style.flexDirection='column';
  oEl('assetTitle').textContent=assetNames[n];
  oEl('assetDescription').textContent='Track holdings in their original currency. Enter prices manually, or select an AMFI scheme to fetch its latest published NAV.';
  portfolioAssetCancel();oEl('assetCurrency').value=n===1?'USD':'INR';portfolioAssetRender();
  if(n===2)portfolioNavRefresh();
}
function portfolioAssetCancel(){window.selectedNavFund=null;assetEdit=-1;oEl('assetForm').reset();oEl('assetCurrency').value=assetClass===1?'USD':'INR';oEl('assetSave').textContent='Add holding';oEl('assetCancel').hidden=true;}
function portfolioAssetSave(){
  const name=oEl('assetName').value.trim(),qty=Number(oEl('assetQty').value),cost=Number(oEl('assetCost').value),raw=oEl('assetPrice').value,price=raw===''?null:Number(raw),currency=oEl('assetCurrency').value;
  if(!name||!Number.isFinite(qty)||qty<=0||!Number.isFinite(cost)||cost<0||(price!==null&&(!Number.isFinite(price)||price<0)))return;
  const rows=assetRead(),fund=assetClass===2&&window.selectedNavFund?.name===name?window.selectedNavFund:null;
  const row={assetClass,name,qty,cost,price,currency,schemeCode:fund?.code||(assetEdit>=0?rows[assetEdit]?.schemeCode:null),navDate:fund?.date||(assetEdit>=0?rows[assetEdit]?.navDate:null)};if(assetEdit>=0)rows[assetEdit]=row;else rows.push(row);
  assetWrite(rows);portfolioAssetCancel();portfolioAssetRender();
}
function portfolioAssetEdit(i){const r=assetRead()[i];if(!r||r.assetClass!==assetClass)return;assetEdit=i;
  for(const [id,v] of Object.entries({assetName:r.name,assetQty:r.qty,assetCost:r.cost,assetPrice:r.price??'',assetCurrency:r.currency}))oEl(id).value=v;
  if(r.schemeCode)window.selectedNavFund={name:r.name,code:r.schemeCode,date:r.navDate};oEl('assetSave').textContent='Save changes';oEl('assetCancel').hidden=false;oEl('assetName').focus();
}
function portfolioAssetRemove(i){const rows=assetRead();if(rows[i]?.assetClass!==assetClass)return;if(!confirm('Remove this holding?'))return;rows.splice(i,1);assetWrite(rows);portfolioAssetCancel();portfolioAssetRender();}
function portfolioAssetRender(){
  const rows=assetRead(),host=oEl('assetRows'),summary=oEl('assetSummary');if(!host)return;
  host.replaceChildren();const totals={};let count=0;
  rows.forEach((r,i)=>{if(r.assetClass!==assetClass)return;count++;
    const fmt=v=>new Intl.NumberFormat('en-IN',{style:'currency',currency:r.currency,maximumFractionDigits:2}).format(v);
    if(r.price!=null){const t=totals[r.currency]||{value:0,pnl:0};t.value+=r.qty*r.price;t.pnl+=(r.price-r.cost)*r.qty;totals[r.currency]=t;}
    const card=document.createElement('article');card.style.cssText='border:1px solid var(--border);padding:12px;margin:8px 0;border-radius:10px;background:var(--card)';
    const title=document.createElement('b');title.textContent=r.name;card.append(title);
    const line=document.createElement('p');line.textContent='Units '+r.qty+' · average '+fmt(r.cost)+' · '+(r.price==null?'Price unavailable':'value '+fmt(r.qty*r.price)+' · P&L '+fmt((r.price-r.cost)*r.qty));card.append(line);if(r.navDate){const date=document.createElement('small');date.textContent='AMFI NAV date '+r.navDate;card.append(date);}
    for(const [label,fn] of [['Edit',()=>portfolioAssetEdit(i)],['Remove',()=>portfolioAssetRemove(i)]]){const b=document.createElement('button');b.textContent=label;b.onclick=fn;card.append(b);}host.append(card);
  });
  summary.textContent=count+' holding(s)'+(Object.keys(totals).length?' · '+Object.entries(totals).map(([c,t])=>c+' value '+t.value.toLocaleString('en-IN')+' · P&L '+t.pnl.toLocaleString('en-IN')).join(' | '):' · No prices entered');
}
portfolioAssetSelect(0);
async function portfolioNavSearch(){
  const q=oEl('assetName').value.trim(),status=oEl('navStatus'),choices=oEl('navChoices');if(!q){status.textContent='Enter a fund name or AMFI scheme code.';return;}
  status.textContent='Searching AMFI…';choices.replaceChildren();
  try{const r=await backendFetch('/mutual-nav?'+new URLSearchParams({q})),d=await r.json();if(!r.ok)throw new Error(d.errorMessage||'NAV unavailable');
    status.textContent=d.items.length?'Choose the exact plan and option.':'No matching schemes.';
    for(const f of d.items){const b=document.createElement('button');b.type='button';b.textContent=f.name+' · '+f.code+' · ₹'+f.nav+' · '+f.date;
      b.onclick=()=>{oEl('assetName').value=f.name;window.selectedNavFund=f;oEl('assetPrice').value=f.nav;oEl('assetCurrency').value='INR';window.selectedNavFund=f;status.textContent='Selected · NAV '+f.date;choices.replaceChildren();};choices.append(b);}
  }catch(e){status.textContent=e.message;}
}
async function portfolioNavRefresh(){
  if(assetClass!==2)return;const rows=assetRead(),codes=[...new Set(rows.filter(r=>r.assetClass===2&&r.schemeCode).map(r=>r.schemeCode))];if(!codes.length)return;
  const status=oEl('navStatus');status.textContent='Refreshing published NAVs…';
  try{for(const code of codes){const r=await backendFetch('/mutual-nav?code='+encodeURIComponent(code)),d=await r.json();if(!r.ok)throw new Error(d.errorMessage||'NAV unavailable');
      const f=d.items[0];if(f)for(const row of rows)if(row.assetClass===2&&row.schemeCode===code){row.price=f.nav;row.navDate=f.date;row.currency='INR';}}
    assetWrite(rows);portfolioAssetRender();status.textContent='Latest published AMFI NAVs loaded.';
  }catch(e){status.textContent='NAV refresh failed · '+e.message;}
}
