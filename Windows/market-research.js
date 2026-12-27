/* Descriptive research calculations. Inputs must be observed data. No orders. */
(function(root){
  'use strict';
  const finite=Number.isFinite,positive=x=>finite(x)&&x>0,clamp=(x,a,b)=>Math.max(a,Math.min(b,x));
  const sum=(a,f)=>a.reduce((n,x)=>n+f(x),0);
  function greeks(s,k,t,iv,type){
    if(![s,k,t,iv].every(positive))return null;
    const r=.065,q=0,v=iv>1?iv/100:iv,rt=Math.sqrt(t),d1=(Math.log(s/k)+(r-q+v*v/2)*t)/(v*rt),d2=d1-v*rt;
    const pdf=Math.exp(-d1*d1/2)/Math.sqrt(2*Math.PI),gamma=pdf/(s*v*rt),vega=s*pdf*rt;
    const cdf=x=>{const z=Math.abs(x),w=1/(1+.2316419*z),tail=Math.exp(-z*z/2)/Math.sqrt(2*Math.PI)*(.31938153*w-.356563782*w*w+1.781477937*w**3-1.821255978*w**4+1.330274429*w**5);return x>=0?1-tail:tail;};
    const delta=type==='CE'?cdf(d1):cdf(d1)-1;
    const theta=(-(s*pdf*v)/(2*rt)+(type==='CE'?-r*k*Math.exp(-r*t)*cdf(d2):r*k*Math.exp(-r*t)*cdf(-d2)))/365;
    const charm=-pdf*(2*r*t-d2*v*rt)/(2*t*v*rt)/365;
    const rho=(type==='CE'?1:-1)*k*t*Math.exp(-r*t)*cdf(type==='CE'?d2:-d2)*.01;
    return {delta,gamma,theta,vega:vega*.01,rho,charm,vanna:-pdf*d2/v,volga:vega*.01*d1*d2/v,speed:-gamma/s*(d1/(v*rt)+1),gammaVelocity:gamma};
  }
  function chain(legs,spot,t,lot,future){
    if(!positive(spot)||!legs.length)return {};
    const valid=legs.filter(x=>positive(x.k)&&finite(x.oi)&&x.oi>=0&&['CE','PE'].includes(x.type));
    const rows=valid.map(x=>({...x,g:greeks(spot,x.k,t,x.iv,x.type)}));
    const ce=rows.filter(x=>x.type==='CE'),pe=rows.filter(x=>x.type==='PE'),oi=x=>x.oi;
    const out={},co=sum(ce,oi),po=sum(pe,oi),cv=sum(ce,x=>x.volume||0),pv=sum(pe,x=>x.volume||0);
    if(co>0)out.oiPcr=po/co;if(cv>0)out.volumePcr=pv/cv;
    if(!rows.some(x=>x.g))return {...out,profile:[]};
    const strikes=[...new Set(rows.map(x=>x.k))].sort((a,b)=>a-b),factor=spot*spot*.01*Math.max(1,lot||1);
    out.profile=strikes.map(k=>{const c=ce.find(x=>x.k===k),p=pe.find(x=>x.k===k),cg=(c?.g?.gamma||0)*(c?.oi||0)*factor,pg=(p?.g?.gamma||0)*(p?.oi||0)*factor;return {k,call:cg,put:pg,net:cg-pg};});
    out.net=sum(out.profile,x=>x.net);const abs=sum(out.profile,x=>x.call+x.put);out.intensity=abs>0?out.net/abs:null;
    out.greeks=rows.filter(x=>x.g).sort((a,b)=>Math.abs(a.k-spot)-Math.abs(b.k-spot)).slice(0,6).map(x=>({strike:x.k,type:x.type,...x.g}));
    out.gammaPin=out.profile.slice().sort((a,b)=>b.call+b.put-a.call-a.put)[0]?.k;
    // Reprice gamma at hypothetical spot, using a CE-positive/PE-negative proxy convention.
    const netAt=s=>sum(rows,x=>{const g=greeks(s,x.k,t,x.iv,x.type);return (x.type==='CE'?1:-1)*(g?.gamma||0)*x.oi;});
    let prev=Math.max(spot*.9,strikes[0]),end=Math.min(spot*1.1,strikes[strikes.length-1]),v=netAt(prev);
    if(end>prev)for(let i=1;i<=32;i++){let x=Math.max(spot*.9,strikes[0])+(end-Math.max(spot*.9,strikes[0]))*i/32,n=netAt(x);
      if(v*n<0){let lo=prev,hi=x,lv=v;for(let j=0;j<25;j++){const mid=(lo+hi)/2,m=netAt(mid);if(lv*m<=0)hi=mid;else{lo=mid;lv=m;}}out.gammaFlip=(lo+hi)/2;break;}prev=x;v=n;}
    const gammaShares=sum(rows,x=>(x.type==='CE'?1:-1)*(x.g?.gamma||0)*x.oi*Math.max(1,lot||1));
    out.hedgeProxy25=gammaShares*25;out.hedgeProxy50=gammaShares*50;
    const atm=strikes.slice().sort((a,b)=>Math.abs(a-spot)-Math.abs(b-spot))[0],idx=strikes.indexOf(atm),window=strikes.slice(Math.max(0,idx-1),idx+2);
    const pos=x=>finite(x.prevOi)?Math.max(0,x.oi-x.prevOi):0;
    if(rows.some(x=>finite(x.prevOi))){const c=sum(ce,pos),p=sum(pe,pos);out.assI={call:c?100*sum(ce.filter(x=>window.includes(x.k)),pos)/c:0,put:p?100*sum(pe.filter(x=>window.includes(x.k)),pos)/p:0};
      out.spurts=rows.filter(x=>finite(x.prevOi)&&Math.abs(x.oi-x.prevOi)>=500000).map(x=>({k:x.k,type:x.type,change:x.oi-x.prevOi})).sort((a,b)=>Math.abs(b.change)-Math.abs(a.change)).slice(0,5);
      out.writerBias=sum(pe,x=>finite(x.prevOi)?x.oi-x.prevOi:0)-sum(ce,x=>finite(x.prevOi)?x.oi-x.prevOi:0);}
    if(positive(future)){const c=ce.find(x=>x.k===atm),p=pe.find(x=>x.k===atm);if(positive(c?.ltp)&&positive(p?.ltp)){out.synthetic=atm+c.ltp-p.ltp;out.basis=future-out.synthetic;}}
    const c25=ce.filter(x=>x.g).sort((a,b)=>Math.abs(a.g.delta-.25)-Math.abs(b.g.delta-.25))[0],p25=pe.filter(x=>x.g).sort((a,b)=>Math.abs(a.g.delta+.25)-Math.abs(b.g.delta+.25))[0];
    if(c25&&p25)out.skew25=p25.iv-c25.iv;
    return out;
  }
  function session(bars,prior){
    if(!bars.length)return {};
    const out={},brackets=new Map(),volumes=new Map();let pv=0,vol=0;
    for(const b of bars){if(![b.h,b.l,b.c].every(positive))continue;
      const minute=b.minute;if(!finite(minute)||minute<555||minute>=930)continue;
      const n=Math.floor((minute-555)/30);let p=brackets.get(n);if(!p){p={n,h:b.h,l:b.l,o:b.o,c:b.c};brackets.set(n,p);}else{p.h=Math.max(p.h,b.h);p.l=Math.min(p.l,b.l);p.c=b.c;}
      if(positive(b.v)){vol+=b.v;pv+=b.v*(b.h+b.l+b.c)/3;const step=Math.max(1,Math.round(b.c/5000)),lo=Math.floor(b.l/step),hi=Math.floor(b.h/step);
        if(hi-lo<=500)for(let k=lo;k<=hi;k++){const price=k*step;volumes.set(price,(volumes.get(price)||0)+b.v/(hi-lo+1));}}
    }
    if(vol>0){out.vwapEstimate=pv/vol;const sorted=[...volumes].sort((a,b)=>b[1]-a[1]);if(sorted.length){out.volumePocEstimate=sorted[0][0];
      let acc=sorted[0][1],selected=[sorted[0][0]];for(let i=1;i<sorted.length&&acc<vol*.7;i++){acc+=sorted[i][1];selected.push(sorted[i][0]);}out.volumeValue=[Math.min(...selected),Math.max(...selected)];out.val=out.volumeValue[0];out.vah=out.volumeValue[1];}}
    const tail=bars.slice(-21,-1).filter(b=>positive(b.v)),last=bars[bars.length-1];
    if(tail.length>=10&&positive(last.v)){const avg=sum(tail,b=>b.v)/tail.length;out.volumeAcceleration=last.v/avg;}
    const ps=[...brackets.values()].sort((a,b)=>a.n-b.n);if(!ps.length)return out;
    const first=ps[0],ib=ps.filter(p=>p.n<2);out.ibHigh=Math.max(...ib.map(p=>p.h));out.ibLow=Math.min(...ib.map(p=>p.l));out.ibComplete=ps.some(p=>p.n>=2);
    if(first.n===0&&prior&&positive(prior.vah)&&positive(prior.val)){
      out.openType=first.o>prior.vah?(first.l>prior.vah&&first.c>first.o?'Open drive up':'Open above value'):first.o<prior.val?(first.h<prior.val&&first.c<first.o?'Open drive down':'Open below value'):'Open in prior value';
    }
    let up=0,down=0;for(let i=1;i<ps.length;i++){if(ps[i].n!==ps[i-1].n+1){up=down=0;continue;}up=ps[i].l>ps[i-1].l?up+1:0;down=ps[i].h<ps[i-1].h?down+1:0;}
    out.framing=up>=2?'Up framing':down>=2?'Down framing':'Balanced';
    if(out.ibComplete){const last=ps[ps.length-1];out.dayType=last.c>out.ibHigh?'Upper range extension':last.c<out.ibLow?'Lower range extension':'Inside initial balance';
      const a=ps[ps.length-2];out.acceptance=a&&a.n+1===last.n&&a.c>out.ibHigh&&last.c>out.ibHigh?'Two bracket closes above IB':a&&a.n+1===last.n&&a.c<out.ibLow&&last.c<out.ibLow?'Two bracket closes below IB':'No two-bracket acceptance';}
    if(prior&&first.n===0&&positive(prior.vah)&&positive(prior.val)){
      out.openType=first.o>prior.vah?(first.l>prior.vah&&first.c>first.o?'Open drive up':'Open above value'):first.o<prior.val?(first.h<prior.val&&first.c<first.o?'Open drive down':'Open below value'):'Open in prior value';
    }
    return out;
  }
  function priorProfile(bars){
    if(!bars?.length)return null;
    const lastDay=bars.map(b=>b.day||'').sort().pop();if(!lastDay)return null;
    const sessionBars=bars.filter(b=>b.day===lastDay),p=session(sessionBars,null);
    return positive(p.vah)&&positive(p.val)?p:null;
  }
  function memoryLifecycle(levels,bars,flowState,previous,basis=0,futureBar=null){
    if(!flowState||!bars.length)return [];
    const bar=futureBar?{...futureBar,day:bars[bars.length-1].day}:bars[bars.length-1],out=[];
    const day=bar.day||'';
    for(const l of levels){const key=String(l.price),old=previous[key]||{};
      if(old.day===day&&old.time===bar.t){if(old.kind)out.push({price:l.price,event:old.kind});continue;}
      const event=memoryEvent(l.price+basis,bar,old.day===day?old:{},flowState,1);
      if(event){out.push({price:l.price,event});previous[key]={kind:event,time:bar.t,day};}
      else if(old.day!==day)delete previous[key];}
    return out;
  }
  function depth(bids,asks){
    if(!Array.isArray(bids)||!Array.isArray(asks)||!bids.length||!asks.length)return null;
    const weight=a=>a.reduce((n,x,i)=>n+Math.max(0,Number(x.quantity)||0)/(i+1),0),b=weight(bids),a=weight(asks);
    if(!(a+b>0))return null;const bp=Number(bids[0].price),ap=Number(asks[0].price),bq=Number(bids[0].quantity),aq=Number(asks[0].quantity);
    return {imbalance:(b-a)/(b+a),microprice:positive(bp)&&positive(ap)&&bq+aq>0?(ap*bq+bp*aq)/(bq+aq):null,levels:Math.min(bids.length,asks.length)};
  }
  // Aggressor quantities must come from an actual trade feed. Unknown stays unknown.
  function flow(bars,lot){
    if(!bars.length||!bars.every(b=>finite(b.delta)))return null;
    const last=bars[bars.length-1],prev=bars[bars.length-2],d=last.delta/Math.max(1,lot),change=last.c-last.o;
    const scale=Math.max(.25,last.c*.0000625),atHigh=last.h>=Math.max(...bars.map(b=>b.h))-Math.max(1,last.c*.00035),atLow=last.l<=Math.min(...bars.map(b=>b.l))+Math.max(1,last.c*.00035);
    const state=atHigh&&d>=35&&change<=scale?'Bearish absorption':atLow&&d<=-35&&change>=-scale?'Bullish absorption':prev&&last.h>prev.h&&d<0?'Bearish delta divergence':prev&&last.l<prev.l&&d>0?'Bullish delta divergence':d>=40&&change>scale?'Bullish delta expansion':d<=-40&&change< -scale?'Bearish delta expansion':'Balanced flow';
    const deltas=bars.map(b=>b.delta/Math.max(1,lot)),mean=sum(deltas,x=>x)/deltas.length,sd=Math.sqrt(sum(deltas,x=>(x-mean)**2)/deltas.length);
    return {state,deltaLots:d,cumulativeLots:sum(deltas,x=>x),z:sd>1?(d-mean)/sd:0};
  }
  function importBars(data,symbol){
    if(data?.example===true||data?.instrumentType!=='FUT'||!data?.source||!Array.isArray(data?.bars))return [];
    return data.bars.filter(b=>b.symbol===symbol&&Number.isFinite(Date.parse(b.time))&&[b.open,b.high,b.low,b.close].every(positive)&&b.high>=b.low&&Array.isArray(b.levels)&&b.levels.length&&b.levels.every(l=>positive(l.price)&&finite(l.buy)&&l.buy>=0&&finite(l.sell)&&l.sell>=0))
      .map(b=>({t:Date.parse(b.time)/1000,o:b.open,h:b.high,l:b.low,c:b.close,v:sum(b.levels,l=>l.buy+l.sell),delta:sum(b.levels,l=>l.buy-l.sell),levels:b.levels})).sort((a,b)=>a.t-b.t);
  }
  function footprint(bars,lot){
    if(!bars.length||!bars.every(b=>Array.isArray(b.levels)))return null;
    const byPrice=new Map();let stackedBuy=0,stackedSell=0;
    for(const b of bars){let up=0,down=0;for(const l of b.levels.slice().sort((a,b)=>a.price-b.price)){
      const v=byPrice.get(l.price)||{buy:0,sell:0};v.buy+=l.buy;v.sell+=l.sell;byPrice.set(l.price,v);
      up=l.buy>=3*Math.max(1,l.sell)?up+1:0;down=l.sell>=3*Math.max(1,l.buy)?down+1:0;
      stackedBuy=Math.max(stackedBuy,up);stackedSell=Math.max(stackedSell,down);
    }}
    const rows=[...byPrice].map(([price,v])=>({price,...v,volume:v.buy+v.sell,delta:v.buy-v.sell})).sort((a,b)=>b.volume-a.volume);
    const total=sum(rows,x=>x.volume);if(!total)return null;
    let acc=rows[0].volume,selected=[rows[0].price];for(let i=1;i<rows.length&&acc<total*.7;i++){acc+=rows[i].volume;selected.push(rows[i].price);}
    return {poc:rows[0].price,vah:Math.max(...selected),val:Math.min(...selected),total,stackedBuy,stackedSell,rows:rows.slice(0,20),flow:flow(bars,lot)};
  }
  function memoryEvent(level,bar,previous,flowState,lot){
    if(!positive(level)||!bar||!flowState)return null;
    const d=flowState.deltaLots,kind=previous?.kind||'',tol=Math.max(1,bar.c*.0003);
    if(kind==='break-up'&&bar.l<=level+tol&&bar.c>=level-tol&&d>=80)return 'retest-up';
    if(kind==='break-down'&&bar.h>=level-tol&&bar.c<=level+tol&&d<=-80)return 'retest-down';
    if(kind)return null;
    if(bar.o<level-tol&&bar.c>level+tol&&d>=150)return 'break-up';
    if(bar.o>level+tol&&bar.c<level-tol&&d<=-150)return 'break-down';
    if(bar.l<level&&bar.c>level&&(d>=50||flowState.state==='Bullish absorption'))return 'sweep-up';
    if(bar.h>level&&bar.c<level&&(d<=-50||flowState.state==='Bearish absorption'))return 'sweep-down';
    return null;
  }
  function thetaMinutes(dte,vix,archetype,minute=0){
    if(!finite(dte)||!positive(vix))return null;
    const md=dte===0&&minute>=765?.55:clamp(.65+.18*Math.sqrt(Math.max(0,dte)),.55,1.5),mv=vix>=16.5?.85:vix<=11.5?1.2:1,ma=archetype==='breakout'?.8:archetype==='rotation'?1.2:1;
    return clamp(14*md*mv*ma,5,25);
  }
  function tradingDays(expiry,now=new Date()){
    const day=d=>Date.parse(d+'T00:00:00Z'),today=new Date(now.getTime()+19800000).toISOString().slice(0,10);
    let t=day(today),end=day(expiry),n=0;if(!finite(t)||!finite(end))return null;
    while(t<end&&n<3660){t+=86400000;const w=new Date(t).getUTCDay();if(w!==0&&w!==6)n++;}return n;
  }
  function anomalies(leg,g,lot){
    if(!leg||!g||!positive(leg.ltp))return [];
    const a=[],change=finite(leg.prevOi)?leg.oi-leg.prevOi:null;
    if(Math.abs(g.delta)>=.2&&Math.abs(g.delta)<=.4&&g.gamma/Math.max(1,leg.ltp)*10000>.05)a.push('Low delta / high gamma');
    if(change!=null&&change< -300*lot)a.push('Large OI unwind');
    if(leg.volume>2*leg.oi&&leg.volume>=500*lot)a.push('Volume surge');
    if(Math.abs(g.vanna)>.25)a.push('High vanna');
    if(change!=null&&change< -100*lot&&leg.prevLtp>0&&leg.ltp>leg.prevLtp*1.02)a.push('Possible writer unwind');
    return a;
  }
  function obas(g,leg,context){
    if(!g||!leg)return null;
    const delta=Math.abs(g.delta),velocity=positive(leg.ltp)?g.gamma/Math.max(1,leg.ltp)*10000:0,p1=Math.min(12,velocity*200)+(delta>=.25&&delta<=.45?8:delta>=.15&&delta<=.6?4:0);
    const p2=Math.min(7.5,Math.abs(g.vanna)/.25*7.5)+Math.min(7.5,Math.abs(g.volga)/.8*7.5);
    const change=leg.oi-leg.prevOi;
    const p3=finite(leg.prevOi)?change<0?Math.min(12,-change/Math.max(1,20*(context.lot||1)))+(leg.itm?8:4):change>0&&leg.prevLtp>0&&leg.ltp>leg.prevLtp?10:0:null;
    const p4=context.flow?((leg.type==='CE'?1:-1)*context.flow.deltaLots>0?15:2.5):null;
    const p5=finite(context.gammaIntensity)&&positive(context.vix)?(context.gammaIntensity<0?7.5:3)+(context.vix>=11.5&&context.vix<=16.5?7.5:4):null;
    const p6=context.depth?clamp(7.5+7.5*(leg.type==='CE'?1:-1)*context.depth.imbalance,0,15):null;
    const pillars=[p1,p2,p3,p4,p5,p6],known=pillars.reduce((n,x)=>n+(x==null?0:1),0);
    return {pillars,known,score:known===6?sum(pillars,x=>x):null};
  }
  function assess(bars,levels,flowState,depthState){
    const bar=bars[bars.length-1];if(!bar)return {};
    const events=[];
    for(const l of levels||[]){const event=memoryEvent(l.price,bar,l,flowState,1);if(event)events.push({price:l.price,event});}
    const profile=session(bars,null);
    const veto=profile.framing==='Up framing'||flowState?.state==='Bullish delta expansion'?'down':profile.framing==='Down framing'||flowState?.state==='Bearish delta expansion'?'up':null;
    return {events,profile,flow:flowState,depth:depthState,veto};
  }
  function exit(record,bid,now){
    if(!positive(bid))return null;
    const peak=Math.max(record.peak||record.entry,bid),trough=Math.min(record.trough||record.entry,bid);
    let status=null,stop=record.stop;
    if(bid>=record.target2)status='Target 2 observed';
    else if(bid<=stop)status='Stop observed';
    else if(record.t1Seen&&bid<=Math.max(stop,record.entry))status='Breakeven after T1';
    else if(positive(record.deadline)&&now>=record.deadline&&peak<=record.entry*1.02)status='Theta time limit observed';
    return {peak,trough,t1Seen:!!record.t1Seen||bid>=record.target,stop,status};
  }
  root.MarketResearch={greeks,chain,session,priorProfile,depth,flow,footprint,importBars,memoryEvent,memoryLifecycle,thetaMinutes,tradingDays,anomalies,obas,assess,exit};
  if(typeof module!=='undefined'&&module.exports)module.exports=root.MarketResearch;
})(typeof globalThis!=='undefined'?globalThis:this);
