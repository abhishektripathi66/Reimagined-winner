package com.reimagined.winner;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/** Descriptive calculations over observed quotes, candles and optional imported trade-side bars. */
public final class ResearchEngine {
    private static final double R=.065;
    private static final Map<Integer,Feed> FEEDS=new HashMap<>();
    private static final class Feed {long at;Double future,imbalance,microprice;double vix;String key="";}
    private static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    public static final class Greeks {public double delta,gamma,theta,vega,rho,charm,vanna,volga,speed,gammaVelocity;}
    public static final class Context {
        public Double net,intensity,flip,hedge25,synthetic,basis,callAtmPct,putAtmPct,vwap,volumePoc,depthImbalance,microprice,obas,skew25,writerBias;
        public Greeks nearestGreeks;public String oiSpurts="Unavailable";
        public String framing="Unavailable",dayType="Developing",openType="Prior value unavailable",acceptance="Developing",flow="Unavailable",memory="None confirmed";
        public Double flowLots,flowZ,footprintPoc,futureOffset;
        public NativeApi.Bar flowBar;
        public double vix,spot,days;public int lot=1;
    }
    private static boolean pos(double x){return Double.isFinite(x)&&x>0;}
    private static double cdf(double x){double z=Math.abs(x),w=1/(1+.2316419*z),tail=Math.exp(-z*z/2)/Math.sqrt(2*Math.PI)*(.31938153*w-.356563782*w*w+1.781477937*Math.pow(w,3)-1.821255978*Math.pow(w,4)+1.330274429*Math.pow(w,5));return x>=0?1-tail:tail;}
    public static Greeks greeks(double s,double k,double t,double iv,boolean call){
        if(!pos(s)||!pos(k)||!pos(t)||!pos(iv))return null;
        double v=iv>1?iv/100:iv,rt=Math.sqrt(t),d1=(Math.log(s/k)+(R+v*v/2)*t)/(v*rt),d2=d1-v*rt,pdf=Math.exp(-d1*d1/2)/Math.sqrt(2*Math.PI),vega=s*pdf*rt;
        Greeks g=new Greeks();g.delta=call?cdf(d1):cdf(d1)-1;g.gamma=pdf/(s*v*rt);
        g.theta=(-s*pdf*v/(2*rt)+(call?-R*k*Math.exp(-R*t)*cdf(d2):R*k*Math.exp(-R*t)*cdf(-d2)))/365;
        g.vega=vega*.01;g.rho=(call?1:-1)*k*t*Math.exp(-R*t)*cdf(call?d2:-d2)*.01;
        g.charm=-pdf*(2*R*t-d2*v*rt)/(2*t*v*rt)/365;g.vanna=-pdf*d2/v;g.volga=vega*.01*d1*d2/v;
        g.speed=-g.gamma/s*(d1/(v*rt)+1);g.gammaVelocity=g.gamma;return g;
    }
    private static final class Leg {double k,oi,iv,ltp,prev;boolean call,hasPrev;Greeks g;}
    public static Context chain(JSONArray rows,double spot,double days,int lot,Double future){
        Context c=new Context();c.spot=spot;c.days=days;c.lot=Math.max(1,lot);if(rows==null||!pos(spot)||!pos(days))return c;
        List<Leg> legs=new ArrayList<>();List<Double> strikes=new ArrayList<>();double atm=0,dist=Double.MAX_VALUE;
        for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;double k=row.optDouble("strike_price",0);if(!pos(k))continue;
            if(!strikes.contains(k))strikes.add(k);if(Math.abs(k-spot)<dist){dist=Math.abs(k-spot);atm=k;}
            for(boolean call:new boolean[]{true,false}){JSONObject side=row.optJSONObject(call?"call_options":"put_options");if(side==null)continue;
                JSONObject m=side.optJSONObject("market_data"),g=side.optJSONObject("option_greeks");if(m==null||g==null)continue;
        Leg l=new Leg();l.k=k;l.call=call;l.oi=m.optDouble("oi",Double.NaN);l.iv=g.optDouble("iv",Double.NaN);l.ltp=m.optDouble("ltp",0);l.prev=m.optDouble("prev_oi",m.optDouble("previous_oi",Double.NaN));l.hasPrev=Double.isFinite(l.prev)&&l.prev>=0;l.g=greeks(spot,k,days/365,l.iv,call);
                if(l.g!=null&&Double.isFinite(l.oi)&&l.oi>=0)legs.add(l);
            }
        }
        if(legs.isEmpty())return c;strikes.sort(Double::compare);int atmIndex=strikes.indexOf(atm);double net=0,abs=0,cc=0,pc=0,ct=0,pt=0,ce=0,pe=0,cb=0,pb=0;Leg c25=null,p25=null;
        List<String> spurts=new ArrayList<>();double nearest=Double.MAX_VALUE;
        for(Leg l:legs){double gamma=l.g.gamma*l.oi;net+=(l.call?1:-1)*gamma;abs+=gamma;
            if(Math.abs(l.k-spot)<nearest){nearest=Math.abs(l.k-spot);c.nearestGreeks=l.g;}
            if(l.call&&(c25==null||Math.abs(l.g.delta-.25)<Math.abs(c25.g.delta-.25)))c25=l;
            if(!l.call&&(p25==null||Math.abs(l.g.delta+.25)<Math.abs(p25.g.delta+.25)))p25=l;
            if(l.hasPrev){double change=l.oi-l.prev,d=Math.max(0,change);if(l.call){ct+=d;cb+=change;}else{pt+=d;pb+=change;}
                if(Math.abs(change)>=500000)spurts.add(l.k+" "+(l.call?"CE":"PE")+" "+Math.round(change));
                int idx=strikes.indexOf(l.k);if(Math.abs(idx-atmIndex)<=1){if(l.call)cc+=d;else pc+=d;}}
            if(l.k==atm&&l.ltp>0){if(l.call)ce=l.ltp;else pe=l.ltp;}
        }
        c.net=net*spot*spot*.01*c.lot;if(abs>0)c.intensity=net/abs;c.hedge25=net*c.lot*25;
        if(legs.stream().anyMatch(l->l.hasPrev)){c.writerBias=pb-cb;c.oiSpurts=spurts.isEmpty()?"None above 500k":String.join(" · ",spurts);}
        if(c25!=null&&p25!=null)c.skew25=p25.iv-c25.iv;
        if(ct>0)c.callAtmPct=100*cc/ct;if(pt>0)c.putAtmPct=100*pc/pt;
        if(future!=null&&pos(future)&&ce>0&&pe>0){c.synthetic=atm+ce-pe;c.basis=future-c.synthetic;}
        double lo=Math.max(spot*.9,strikes.stream().min(Double::compare).orElse(spot)),hi=Math.min(spot*1.1,strikes.stream().max(Double::compare).orElse(spot));
        double prev=lo,pv=netAt(legs,prev,days/365);
        if(hi>lo)for(int i=1;i<=32;i++){double x=lo+(hi-lo)*i/32,n=netAt(legs,x,days/365);
            if(pv*n<0){double a=prev,b=x,av=pv;for(int j=0;j<25;j++){double mid=(a+b)/2,m=netAt(legs,mid,days/365);if(av*m<=0)b=mid;else{a=mid;av=m;}}c.flip=(a+b)/2;break;}prev=x;pv=n;}
        return c;
    }
    private static double netAt(List<Leg> legs,double s,double t){double n=0;for(Leg l:legs){Greeks g=greeks(s,l.k,t,l.iv,l.call);if(g!=null)n+=(l.call?1:-1)*g.gamma*l.oi;}return n;}
    public static void session(Context c,List<NativeApi.Bar> bars){
        if(bars.isEmpty())return;Map<Integer,NativeApi.Bar> brackets=new java.util.TreeMap<>();double pv=0,vol=0;Map<Long,Double> prices=new HashMap<>();
        for(NativeApi.Bar b:bars){java.time.ZonedDateTime dt=Instant.ofEpochSecond(b.time).atZone(IST);int minute=dt.getHour()*60+dt.getMinute();if(minute<555||minute>=930)continue;
            int n=(minute-555)/30;NativeApi.Bar p=brackets.get(n);if(p==null){p=new NativeApi.Bar();p.open=b.open;p.high=b.high;p.low=b.low;brackets.put(n,p);}p.high=Math.max(p.high,b.high);p.low=Math.min(p.low,b.low);p.close=b.close;
            if(b.volume>0){vol+=b.volume;pv+=b.volume*(b.high+b.low+b.close)/3;double step=Math.max(1,Math.round(b.close/5000));int low=(int)Math.floor(b.low/step),high=(int)Math.floor(b.high/step);
                if(high-low<=500)for(int k=low;k<=high;k++){long price=Math.round(k*step);prices.put(price,prices.getOrDefault(price,0.0)+b.volume/(high-low+1));}}
        }
        if(vol>0){c.vwap=pv/vol;c.volumePoc=prices.entrySet().stream().max(Map.Entry.comparingByValue()).map(e->e.getKey().doubleValue()).orElse(null);}
        List<Integer> keys=new ArrayList<>(brackets.keySet());int up=0,down=0;
        for(int i=1;i<keys.size();i++){if(keys.get(i)!=keys.get(i-1)+1){up=down=0;continue;}NativeApi.Bar a=brackets.get(keys.get(i-1)),b=brackets.get(keys.get(i));up=b.low>a.low?up+1:0;down=b.high<a.high?down+1:0;}
        c.framing=up>=2?"Up framing":down>=2?"Down framing":"Balanced";
        if(keys.contains(0)&&keys.contains(1)&&keys.size()>=3){NativeApi.Bar a=brackets.get(0),b=brackets.get(1),last=brackets.get(keys.get(keys.size()-1)),prev=brackets.get(keys.get(keys.size()-2));double hi=Math.max(a.high,b.high),lo=Math.min(a.low,b.low);
            c.dayType=last.close>hi?"Upper range extension":last.close<lo?"Lower range extension":"Inside initial balance";
            c.acceptance=last.close>hi&&prev.close>hi?"Two bracket closes above IB":last.close<lo&&prev.close<lo?"Two bracket closes below IB":"No two-bracket acceptance";}
    }
    public static void priorSession(Context c,List<NativeApi.Bar> history,List<NativeApi.Bar> today){
        if(history.isEmpty()||today.isEmpty())return;
        LocalDate day=Instant.ofEpochSecond(history.get(history.size()-1).time).atZone(IST).toLocalDate();
        List<NativeApi.Bar> prior=new ArrayList<>();
        for(NativeApi.Bar b:history)if(Instant.ofEpochSecond(b.time).atZone(IST).toLocalDate().equals(day))prior.add(b);
        Map<Double,Double> prices=new HashMap<>();double total=0;
        for(NativeApi.Bar b:prior){if(b.volume<=0)continue;double step=Math.max(1,Math.round(b.close/5000));
            int lo=(int)Math.floor(b.low/step),hi=(int)Math.floor(b.high/step);if(hi-lo>500)continue;
            for(int k=lo;k<=hi;k++){double v=b.volume/(hi-lo+1);prices.put(k*step,prices.getOrDefault(k*step,0.0)+v);total+=v;}}
        if(total<=0||prices.isEmpty())return;
        List<Map.Entry<Double,Double>> sorted=new ArrayList<>(prices.entrySet());sorted.sort((a,b)->Double.compare(b.getValue(),a.getValue()));
        double accumulated=0,lo=Double.MAX_VALUE,hi=0;
        for(Map.Entry<Double,Double> p:sorted){lo=Math.min(lo,p.getKey());hi=Math.max(hi,p.getKey());accumulated+=p.getValue();if(accumulated>=total*.70)break;}
        NativeApi.Bar first=today.get(0);java.time.ZonedDateTime dt=Instant.ofEpochSecond(first.time).atZone(IST);
        if(dt.getHour()*60+dt.getMinute()>559)return;
        double firstHigh=first.high,firstLow=first.low,close=first.close;
        for(NativeApi.Bar b:today){if(b.time>=first.time+1800)break;firstHigh=Math.max(firstHigh,b.high);firstLow=Math.min(firstLow,b.low);close=b.close;}
        c.openType=first.open>hi?(firstLow>hi&&close>first.open?"Open drive up":"Open above value"):first.open<lo?(firstHigh<lo&&close<first.open?"Open drive down":"Open below value"):"Open in prior value";
    }
    public static Double depth(JSONArray bids,JSONArray asks){
        if(bids==null||asks==null||bids.length()==0||asks.length()==0)return null;double b=0,a=0;
        for(int i=0;i<bids.length();i++){JSONObject x=bids.optJSONObject(i);if(x!=null)b+=Math.max(0,x.optDouble("quantity",0))/(i+1);}
        for(int i=0;i<asks.length();i++){JSONObject x=asks.optJSONObject(i);if(x!=null)a+=Math.max(0,x.optDouble("quantity",0))/(i+1);}
        return a+b>0?(b-a)/(a+b):null;
    }
    public static Context enrich(Context c,NativeApi api,int index,String expiry,JSONArray chain,List<NativeApi.Bar> bars,String imported){
        session(c,bars);
        Feed feed; synchronized(FEEDS){feed=FEEDS.get(index);}
        if(feed==null||System.currentTimeMillis()-feed.at>60000){feed=new Feed();feed.at=System.currentTimeMillis();
        try{
            JSONObject search=api.upstox("/v2/instruments/search?query="+NativeApi.SYMBOLS[index]+"&exchanges="+(index==2?"BSE":"NSE")+"&segments=FO&instrument_types=FUT&page_number=1&records=30");
            JSONArray rows=search.optJSONArray("data");JSONObject best=null;
            if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||!"FUT".equals(r.optString("instrument_type"))||!NativeApi.SYMBOLS[index].equals(r.optString("underlying_symbol"))||r.optString("expiry").compareTo(expiry)<0)continue;
                if(best==null||r.optString("expiry").compareTo(best.optString("expiry"))<0)best=r;}
            if(best!=null){JSONObject quote=api.upstox("/v3/market-quote/quotes?instrument_key="+java.net.URLEncoder.encode(best.getString("instrument_key"),"UTF-8")).optJSONObject("data");
                if(quote!=null&&quote.keys().hasNext()){feed.key=best.optString("instrument_key");JSONObject q=quote.optJSONObject(quote.keys().next()),d=q==null?null:q.optJSONObject("depth");
                    if(q!=null){double future=q.optDouble("last_price",0);if(pos(future))feed.future=future;}
                    if(d!=null){JSONArray bids=d.optJSONArray("buy"),asks=d.optJSONArray("sell");feed.imbalance=depth(bids,asks);
                        if(bids!=null&&asks!=null&&bids.length()>0&&asks.length()>0){JSONObject b=bids.optJSONObject(0),a=asks.optJSONObject(0);if(b!=null&&a!=null){double bp=b.optDouble("price"),ap=a.optDouble("price"),bq=b.optDouble("quantity"),aq=a.optDouble("quantity");if(bp>0&&ap>0&&bq+aq>0)feed.microprice=(ap*bq+bp*aq)/(bq+aq);}}}
                }}
        }catch(Exception ignored){}
        try{JSONObject data=api.upstox("/v3/market-quote/quotes?instrument_key=NSE_INDEX%7CIndia%20VIX").optJSONObject("data");
            if(data!=null&&data.keys().hasNext()){JSONObject q=data.optJSONObject(data.keys().next());if(q!=null)feed.vix=q.optDouble("last_price",0);}}catch(Exception ignored){}
        synchronized(FEEDS){FEEDS.put(index,feed);}}
        c.depthImbalance=feed.imbalance;c.microprice=feed.microprice;c.vix=feed.vix;if(feed.future!=null)c.futureOffset=feed.future-c.spot;
        if(feed.future!=null&&chain!=null&&pos(c.days)){Context f=chain(chain,c.spot,c.days,c.lot,feed.future);c.synthetic=f.synthetic;c.basis=f.basis;}
        try{JSONObject data=new JSONObject(imported);if(data.optBoolean("example")||!"FUT".equals(data.optString("instrumentType"))||data.optString("source").isEmpty()||feed.key.isEmpty()||!feed.key.equals(data.optString("instrumentKey"))||feed.future==null)return c;JSONArray rows=data.optJSONArray("bars");
            List<JSONObject> valid=new ArrayList<>();Map<Double,Double> prices=new HashMap<>();long now=System.currentTimeMillis();
            if(rows!=null)for(int i=0;i<rows.length();i++)try{JSONObject r=rows.getJSONObject(i);if(!NativeApi.SYMBOLS[index].equals(r.optString("symbol")))continue;
                long time=java.time.OffsetDateTime.parse(r.getString("time")).toInstant().toEpochMilli(),age=now-time;
                if(age<0||age>=300000||r.optJSONArray("levels")==null||r.getJSONArray("levels").length()==0)continue;
                if(!pos(r.optDouble("open"))||!pos(r.optDouble("high"))||!pos(r.optDouble("low"))||!pos(r.optDouble("close"))||r.optDouble("high")<r.optDouble("low"))continue;
                r.put("_time",time);valid.add(r);
            }catch(Exception ignored){}
            valid.sort(Comparator.comparingLong(r->r.optLong("_time")));
            if(valid.isEmpty()||bars.isEmpty()||Math.abs(valid.get(valid.size()-1).optLong("_time")/1000-bars.get(bars.size()-1).time)>120)return c;
            List<Double> ds=new ArrayList<>();double high=0,low=Double.MAX_VALUE;JSONObject last=null,prev=null;
            for(JSONObject r:valid){JSONArray levels=r.optJSONArray("levels");double d=0;boolean ok=true;Map<Double,Double> local=new HashMap<>();
                for(int j=0;j<levels.length();j++){JSONObject l=levels.optJSONObject(j);if(l==null){ok=false;break;}double buy=l.optDouble("buy",-1),sell=l.optDouble("sell",-1),price=l.optDouble("price",0);
                    if(buy<0||sell<0||!pos(price)){ok=false;break;}d+=buy-sell;local.put(price,local.getOrDefault(price,0.0)+buy+sell);}
                if(!ok)continue;for(Map.Entry<Double,Double> e:local.entrySet())prices.put(e.getKey(),prices.getOrDefault(e.getKey(),0.0)+e.getValue());
                ds.add(d/c.lot);high=Math.max(high,r.optDouble("high"));low=Math.min(low,r.optDouble("low"));prev=last;last=r;}
            if(last!=null){c.flowBar=new NativeApi.Bar();c.flowBar.time=last.optLong("_time")/1000;c.flowBar.open=last.optDouble("open");c.flowBar.high=last.optDouble("high");c.flowBar.low=last.optDouble("low");c.flowBar.close=last.optDouble("close");
                c.flowLots=ds.get(ds.size()-1);double mean=ds.stream().mapToDouble(x->x).average().orElse(0),sd=Math.sqrt(ds.stream().mapToDouble(x->(x-mean)*(x-mean)).average().orElse(0));c.flowZ=sd>1?(c.flowLots-mean)/sd:0;
                double close=last.optDouble("close"),change=close-last.optDouble("open"),scale=Math.max(.25,close*.0000625),tol=Math.max(1,close*.00035),d=c.flowLots;
                c.flow=last.optDouble("high")>=high-tol&&d>=35&&change<=scale?"Bearish absorption":last.optDouble("low")<=low+tol&&d<=-35&&change>=-scale?"Bullish absorption":
                    prev!=null&&last.optDouble("high")>prev.optDouble("high")&&d<0?"Bearish delta divergence":prev!=null&&last.optDouble("low")<prev.optDouble("low")&&d>0?"Bullish delta divergence":
                    d>=40&&change>scale?"Bullish delta expansion":d<=-40&&change< -scale?"Bearish delta expansion":"Balanced flow";
                c.footprintPoc=prices.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);}
        }catch(Exception ignored){}
        return c;
    }
    public static String assessMemory(Context c,NativeApi.Bar bar,List<String> levels,android.content.Context context,int index){
        if(c.flowLots==null)return "Unavailable · trade-side bars required";
        android.content.SharedPreferences prefs=context.getSharedPreferences("research_memory",0);
        String day=Instant.ofEpochSecond(bar.time).atZone(IST).toLocalDate().toString();
        List<String> events=new ArrayList<>();for(String s:levels)try{double level=Double.parseDouble(s.substring(s.lastIndexOf(' ')+1));String key=index+"|"+day+"|"+level;
            String[] old=prefs.getString(key,"").split("\\|");String kind=old.length>0?old[0]:"";long time=old.length>1?Long.parseLong(old[1]):0;
            NativeApi.Bar observed=c.flowBar==null?bar:c.flowBar;double adjusted=level+(c.futureOffset==null?0:c.futureOffset);
            String event=time==observed.time?kind:memoryEvent(adjusted,observed,c.flowLots,kind);
            if(!event.isEmpty()){events.add(event+" "+level);if(time!=observed.time)prefs.edit().putString(key,event+"|"+observed.time).apply();}
        }catch(Exception ignored){}
        return events.isEmpty()?"None confirmed":String.join(" · ",events);
    }
    public static Double thetaMinutes(double dte,double vix,String archetype){
        if(!pos(vix)||!Double.isFinite(dte))return null;java.time.ZonedDateTime now=java.time.ZonedDateTime.now(IST);
        double md=dte==0&&now.getHour()*60+now.getMinute()>=765?.55:Math.max(.55,Math.min(1.5,.65+.18*Math.sqrt(Math.max(0,dte)))),mv=vix>=16.5?.85:vix<=11.5?1.2:1,ma="breakout".equals(archetype)?.8:"rotation".equals(archetype)?1.2:1;
        return Math.max(5,Math.min(25,14*md*mv*ma));
    }
    public static int tradingDays(LocalDate expiry){int n=0;for(LocalDate d=LocalDate.now(IST).plusDays(1);!d.isAfter(expiry);d=d.plusDays(1))if(d.getDayOfWeek().getValue()<=5)n++;return n;}
    public static List<String> anomalies(Greeks g,double delta,double ltp,double previousLtp,double oi,double previousOi,double volume,int lot){
        List<String> a=new ArrayList<>();if(g==null||!pos(ltp))return a;double d=Math.abs(delta);
        if(d>=.2&&d<=.4&&g.gamma/Math.max(1,ltp)*10000>.05)a.add("Low delta / high gamma");
        if(Double.isFinite(previousOi)&&previousOi-oi>300*lot)a.add("Large OI unwind");
        if(volume>2*oi&&volume>=500*lot)a.add("Volume surge");
        if(Math.abs(g.vanna)>.25)a.add("High vanna");
        if(Double.isFinite(previousOi)&&previousOi-oi>100*lot&&previousLtp>0&&ltp>previousLtp*1.02)a.add("Possible writer unwind");
        return a;
    }
    public static String memoryEvent(double level,NativeApi.Bar b,Double delta,String previous){
        if(!pos(level)||b==null||delta==null)return "";double tol=Math.max(1,b.close*.0003);
        if("break-up".equals(previous)&&b.low<=level+tol&&b.close>=level-tol&&delta>=80)return "retest-up";
        if("break-down".equals(previous)&&b.high>=level-tol&&b.close<=level+tol&&delta<=-80)return "retest-down";
        if(previous!=null&&!previous.isEmpty())return "";
        if(b.open<level-tol&&b.close>level+tol&&delta>=150)return "break-up";if(b.open>level+tol&&b.close<level-tol&&delta<=-150)return "break-down";
        if(b.low<level&&b.close>level&&delta>=50)return "sweep-up";if(b.high>level&&b.close<level&&delta<=-50)return "sweep-down";return "";
    }
    public static Double obas(Greeks g,double delta,double oi,double prev,double ltp,double prevLtp,boolean itm,boolean call,Context c){
        if(g==null||!Double.isFinite(prev)||c.flowLots==null||c.depthImbalance==null||c.intensity==null||!pos(c.vix))return null;
        double d=Math.abs(delta),velocity=ltp>0?g.gamma/Math.max(1,ltp)*10000:0,p1=Math.min(12,velocity*200)+(d>=.25&&d<=.45?8:d>=.15&&d<=.60?4:0);
        double p2=Math.min(7.5,Math.abs(g.vanna)/.25*7.5)+Math.min(7.5,Math.abs(g.volga)/.8*7.5);
        double p3=oi<prev?Math.min(12,(prev-oi)/Math.max(1,20*c.lot))+(itm?8:4):oi>prev&&prevLtp>0&&ltp>prevLtp?10:0,p4=(call?1:-1)*c.flowLots>0?15:2.5;
        double p5=(c.intensity<0?7.5:3)+(c.vix>=11.5&&c.vix<=16.5?7.5:4),p6=Math.max(0,Math.min(15,7.5+7.5*(call?1:-1)*c.depthImbalance));
        return Math.min(100,p1+p2+p3+p4+p5+p6);
    }
}
