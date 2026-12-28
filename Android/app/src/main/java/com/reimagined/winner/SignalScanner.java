package com.reimagined.winner;

import org.json.JSONArray;
import org.json.JSONObject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Conservative native scanner: only completed candles, alignment, weighted constituents, and option liquidity. */
public final class SignalScanner {
    private static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    private final NativeApi api;
    private final android.content.Context context;
    private final ExecutorService componentPool=Executors.newFixedThreadPool(4);
    private final Map<String,CachedComponent> componentCache=new HashMap<>();
    private final Map<Integer,HistoryCache> historyCache=new HashMap<>();
    private static final class HistoryCache {long at;List<NativeApi.Bar> bars;}
    private List<NativeApi.Bar> sessionHistory(int index)throws Exception{
        HistoryCache c=historyCache.get(index);if(c!=null&&System.currentTimeMillis()-c.at<1800000)return c.bars;
        LocalDate today=LocalDate.now(IST);List<NativeApi.Bar> bars;
        try{bars=api.historicalFiveMinutes(NativeApi.INDEX_KEYS[index],today.minusDays(14),today.minusDays(1));}
        catch(Exception e){c=new HistoryCache();c.at=System.currentTimeMillis()-1500000;c.bars=new ArrayList<>();historyCache.put(index,c);throw e;}
        c=new HistoryCache();c.at=System.currentTimeMillis();c.bars=bars;historyCache.put(index,c);return bars;
    }
    public SignalScanner(NativeApi api,android.content.Context context){this.api=api;this.context=context.getApplicationContext();}

    public Result scan(int index) throws Exception {
        Result result=new Result();result.index=index;result.symbol=NativeApi.SYMBOLS[index];
        if(!api.hasUpstox())throw new IllegalStateException("Add UPSTOX_ACCESS_TOKEN or UPSTOX_ANALYTICS_TOKEN to your imported environment file to run the native scanner.");
        if(!marketOpen())throw new IllegalStateException("The Indian market is closed. Live recommendations pause outside 09:15–15:30 IST on trading days.");
        List<NativeApi.Bar> bars=api.intraday(NativeApi.INDEX_KEYS[index]);
        long thisMinute=Instant.now().getEpochSecond()/60*60;
        List<NativeApi.Bar> closed=new ArrayList<>();for(NativeApi.Bar b:bars)if(b.time<thisMinute)closed.add(b);
        if(closed.size()<24)throw new IllegalStateException("Waiting for at least 24 completed one-minute candles from Upstox. Available: "+closed.size()+".");
        NativeApi.Bar last=closed.get(closed.size()-1),prior=closed.get(closed.size()-2);
        Signal a=signal(closed,closed.size()-2),b=signal(closed,closed.size()-1);
        result.closedAt=last.time;result.spot=last.close;result.pattern=a.label+" → "+b.label+" · "+b.turtleSoupLabel;result.bias=b.bias;
        result.chartBars=new ArrayList<>(closed.subList(Math.max(0,closed.size()-30),closed.size()));
        Chain chain=null;try{chain=loadChain(index);}catch(Exception e){result.insightError="Option chain unavailable: "+e.getMessage();}
        result.insights=MarketInsights.chain(chain==null?null:chain.rows,last.close,chain==null?"":chain.expiry);
        if(chain!=null)MarketInsights.rolling(context,index,result.insights,chain.rows);
        MarketInsights.profile(result.insights,closed,last.close);
        List<NativeApi.Bar> history=new ArrayList<>();
        try{history=sessionHistory(index);MarketInsights.memory(result.insights,history,closed,last.close);}catch(Exception ignored){}
        if(chain!=null){
            double days=Math.max(.02,java.time.Duration.between(java.time.Instant.now(),LocalDate.parse(chain.expiry).atTime(15,30).atZone(IST).toInstant()).toSeconds()/86400.0);
            int lot=chain.lot;
            result.research=ResearchEngine.chain(chain.rows,last.close,days,lot,null);
            String imported=context.getSharedPreferences("research_feed",0).getString("json","{}");
            ResearchEngine.enrich(result.research,api,index,chain.expiry,chain.rows,closed,imported);
            ResearchEngine.priorSession(result.research,history,closed);
            result.research.memory=ResearchEngine.assessMemory(result.research,last,result.insights.historicalLevels,context,index);
        }
        if(a.direction==0||b.direction==0||a.direction!=b.direction){
            String previous=directionText(a.direction),latest=directionText(b.direction);
            if(a.direction==0&&b.direction==0)result.message="No directional setup on the last two closed 1-minute candles (both neutral).";
            else if(a.direction==0)result.message="New "+latest+" pattern; only 1 of 2 confirming closed candles so far.";
            else if(b.direction==0)result.message="Latest closed candle is neutral after a "+previous+" pattern; confirmation reset.";
            else result.message="Last two closed candles disagree ("+previous+" then "+latest+"); waiting for two aligned closes.";
            result.pending=true;
            int watchDir=b.direction!=0?b.direction:(Math.abs(b.bias)>=.05?(b.bias>0?1:-1):0);
            if(watchDir!=0){Major watchMajor=major(index);result.majorScore=watchMajor.score;result.majorCoverage=watchMajor.coverage;result.majorAsOf=watchMajor.asOf;result.majorSummary=watchMajor.summary;double comp=watchMajor.coverage>=.50?Math.max(0,Math.min(1,(1+watchDir*watchMajor.score)/2)):0.5,ts=b.turtleSoupDirection==watchDir?1:b.turtleSoupDirection==0?.5:0;int watchStrength=(int)Math.round(100*(.60*Math.abs(b.bias)+.30*comp+.10*ts));Candidate watch=buildCandidate(index,watchDir,last.close,watchStrength,watchMajor,last.time,b.turtleSoupLabel,b.label,chain,result.research);if(watch!=null){watch.confirmed=false;watch.watchReason="Waiting for two aligned completed candles."+(watch.contractQualified?"":" "+watch.watchReason);result.watchCandidate=watch;}}
            return result;
        }
        Major major=major(index);
        result.majorScore=major.score;result.majorCoverage=major.coverage;result.majorAsOf=major.asOf;result.majorSummary=major.summary;
        int dir=b.direction;
        double alignment=Math.max(0,Math.min(1,Math.abs(b.bias)));
        double component=major.coverage>=0.50?Math.max(0,Math.min(1,(1+dir*major.score)/2)):0.5,tsSupport=b.turtleSoupDirection==dir?1:b.turtleSoupDirection==0?.5:0;
        result.strength=(int)Math.round(100*(0.60*alignment+0.30*component+0.10*tsSupport));
        Candidate option=buildCandidate(index,dir,last.close,result.strength,major,last.time,b.turtleSoupLabel,b.label,chain,result.research);
        if(b.direction*major.score < -0.18 && major.coverage>=0.60){result.message="Major constituent pattern opposes the index signal; watch only, not confirmed.";result.filtered=true;if(option!=null){option.confirmed=false;option.watchReason="Major constituent chart pattern opposes the index setup."+(option.contractQualified?"":" "+option.watchReason);result.watchCandidate=option;}return result;}
        if(result.strength<62){result.message="Confirmed direction, but signal strength is below 62/100; showing any option as watch-only.";result.filtered=true;if(option!=null){option.confirmed=false;option.watchReason="Chart strength is below the 62/100 confirmation threshold."+(option.contractQualified?"":" "+option.watchReason);result.watchCandidate=option;}return result;}
        if(option==null){result.message="The index signal is confirmed, but Upstox returned no usable option quotes in the near-the-money range.";return result;}
        if(!option.contractQualified){option.confirmed=false;option.watchReason="Option metrics need improvement before a trade can qualify: "+option.watchReason;result.watchCandidate=option;result.message="Chart confirmation passed, but the best contract is watch-only because its option-chain checks did not pass.";result.filtered=true;return result;}
        option.confirmed=true;result.candidate=option;result.message="Confirmed on two closed one-minute candles; chart and option-chain checks passed.";
        return result;
    }

    public static int historicalDirection(List<NativeApi.Bar> bars,int idx){return signal(bars,idx).direction;}
    private static Signal signal(List<NativeApi.Bar> bars,int idx){
        Signal s=new Signal();NativeApi.Bar bar=bars.get(idx);int lo=Math.max(0,idx-12),refLo=Math.max(0,idx-22);
        if(idx-lo<8){s.label="Insufficient history";return s;}
        double high=-Double.MAX_VALUE,low=Double.MAX_VALUE,vsum=0;int vn=0;
        for(int i=refLo;i<idx;i++){NativeApi.Bar x=bars.get(i);if(x.volume>0){vsum+=x.volume;vn++;}}
        for(int i=lo;i<idx;i++){NativeApi.Bar x=bars.get(i);high=Math.max(high,x.high);low=Math.min(low,x.low);}
        double vma=vn>0?vsum/vn:0,vr=vma>0?bar.volume/vma:0;
        boolean spring=bar.low<low&&bar.close>low,upthrust=bar.high>high&&bar.close<high;
        boolean sos=bar.close>high&&vr>=1.15,sow=bar.close<low&&vr>=1.15;
        int wy=spring||sos?1:upthrust||sow?-1:0;
        boolean sweepUp=spring,sweepDown=upthrust,bosUp=bar.close>high,bosDown=bar.close<low;
        int smc=sweepUp||bosUp?1:sweepDown||bosDown?-1:0;
        int from=Math.max(0,idx-15);double sumSq=0;int n=0;
        for(int i=from+1;i<=idx;i++){double r=Math.log(bars.get(i).close/bars.get(i-1).close);sumSq+=r*r;n++;}
        double sd=n>0?Math.sqrt(sumSq/n):0;int k=Math.min(15,idx-from);double z=sd>0?Math.log(bar.close/bars.get(idx-k).close)/(sd*Math.sqrt(k)):0;
        int vmaDir=vr>=1.15?(bar.close>bar.open?1:bar.close<bar.open?-1:0):0;
        double bias=clamp(.25*clamp(z/2,-1,1)+.30*wy+.30*smc+.15*vmaDir,-1,1);
        int dir=bias>=.30?1:bias<=-.30?-1:0;
        if(dir*wy<0||dir*smc<0)dir=0;
        int refStart=Math.max(0,idx-20);double high20=-Double.MAX_VALUE,low20=Double.MAX_VALUE;for(int i=refStart;i<idx;i++){high20=Math.max(high20,bars.get(i).high);low20=Math.min(low20,bars.get(i).low);}
        int turtleDirection=idx-refStart>=20?(bar.low<low20&&bar.close>low20?1:bar.high>high20&&bar.close<high20?-1:0):0;
        String turtleLabel=idx-refStart<20?"Turtle Soup unavailable · needs 20 bars":turtleDirection>0?"Bullish 20-bar failed-low sweep":turtleDirection<0?"Bearish 20-bar failed-high sweep":"No 20-bar Turtle Soup proxy";
        if(turtleDirection!=0&&dir*turtleDirection<0)dir=0;
        String event=spring?"Spring":upthrust?"Upthrust":sos?"SOS breakout":sow?"SOW breakdown":bosUp?"Bullish BOS":bosDown?"Bearish BOS":"No structure break";
        s.direction=dir;s.bias=bias;s.label=event;s.time=bar.time;s.turtleSoupDirection=turtleDirection;s.turtleSoupLabel=turtleLabel;return s;
    }
    private static String directionText(int direction){return direction>0?"bullish BUY CE":direction<0?"bearish BUY PE":"neutral/no qualifying direction";}

    private static final class Chain {String expiry;JSONArray rows;int lot=1;}
    private Chain loadChain(int index)throws Exception{
        JSONArray contracts=api.optionContracts(NativeApi.INDEX_KEYS[index]);String expiry=null;LocalDate today=LocalDate.now(IST);
        for(int i=0;i<contracts.length();i++){JSONObject c=contracts.optJSONObject(i);if(c==null)continue;String e=c.optString("expiry","");if(e.length()>=10)e=e.substring(0,10);try{LocalDate d=LocalDate.parse(e);if(!d.isBefore(today)&& (expiry==null||d.isBefore(LocalDate.parse(expiry))))expiry=e;}catch(Exception ignored){}}
        if(expiry==null)throw new IllegalStateException("Upstox returned no unexpired options for this index.");
        Chain chain=new Chain();chain.expiry=expiry;for(int i=0;i<contracts.length();i++){JSONObject c=contracts.optJSONObject(i);if(c!=null&&c.optString("expiry").startsWith(expiry))chain.lot=Math.max(1,c.optInt("lot_size",1));}
        chain.rows=api.optionChain(NativeApi.INDEX_KEYS[index],expiry);return chain;
    }
    private Candidate buildCandidate(int index,int dir,double spot,int strength,Major major,long closedBarTime,String turtleSoup,String chartPattern,Chain chain)throws Exception{
        return buildCandidate(index,dir,spot,strength,major,closedBarTime,turtleSoup,chartPattern,chain,null);
    }
    private Candidate buildCandidate(int index,int dir,double spot,int strength,Major major,long closedBarTime,String turtleSoup,String chartPattern,Chain chain,ResearchEngine.Context research)throws Exception{
        if(chain==null)return null;String expiry=chain.expiry;JSONArray rows=chain.rows;Candidate bestQualified=null,bestWatch=null;double bestQualifiedScore=-1,bestWatchScore=-1;String type=dir>0?"CE":"PE";
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);if(row==null)continue;double strike=row.optDouble("strike_price",0);if(strike<=0)continue;
            JSONObject options=row.optJSONObject(type.equals("CE")?"call_options":"put_options");if(options==null)continue;
            JSONObject md=options.optJSONObject("market_data"),greeks=options.optJSONObject("option_greeks");if(md==null)continue;
            double ask=md.optDouble("ask_price",0),bid=md.optDouble("bid_price",0),oi=md.optDouble("oi",0),volume=md.optDouble("volume",0),delta=greeks==null?0:greeks.optDouble("delta",0),theta=greeks==null?0:greeks.optDouble("theta",0),absDelta=Math.abs(delta);
            if(ask<=0||bid<=0||bid>ask||oi<100||volume<20||absDelta<.15||absDelta>.85)continue;
            double spread=(ask-bid)/ask,dist=Math.abs(strike-spot)/spot;
            if(spread>.25||dist>.05)continue;
            boolean qualified=oi>=1000&&volume>=100&&absDelta>=.20&&absDelta<=.75&&spread<=.12&&dist<=.035;
            List<String> misses=new ArrayList<>();if(oi<1000)misses.add("OI below 1,000");if(volume<100)misses.add("volume below 100");if(absDelta<.20||absDelta>.75)misses.add("delta outside 0.20–0.75");if(spread>.12)misses.add("spread above 12%");if(dist>.035)misses.add("strike more than 3.5% from index");
            double distanceScore=clamp(1-dist/.05,0,1),spreadScore=clamp(1-spread/.25,0,1),deltaScore=clamp(1-Math.abs(absDelta-.45)/.40,0,1),oiScore=clamp(Math.log1p(oi)/Math.log1p(100000),0,1),volumeScore=clamp(Math.log1p(volume)/Math.log1p(50000),0,1),thetaScore=Math.abs(theta)<1e-9?.5:clamp(1-Math.abs(theta)/Math.max(.01,ask*.10),0,1);
            double optionScore=100*(.20*distanceScore+.15*spreadScore+.18*deltaScore+.15*oiScore+.15*volumeScore+.17*thetaScore);
            Double researchScore=null;List<String> anomalies=new ArrayList<>();
            if(research!=null){double iv=greeks==null?0:greeks.optDouble("iv",0),prev=md.optDouble("prev_oi",md.optDouble("previous_oi",Double.NaN));
                ResearchEngine.Greeks g=ResearchEngine.greeks(spot,strike,research.days/365,iv,type.equals("CE"));
                anomalies=ResearchEngine.anomalies(g,delta,md.optDouble("ltp",0),md.optDouble("previous_close_price",md.optDouble("close_price",0)),oi,prev,volume,research.lot);
                researchScore=ResearchEngine.obas(g,delta,oi,prev,md.optDouble("ltp",0),md.optDouble("previous_close_price",md.optDouble("close_price",0)),type.equals("CE")?spot>=strike:spot<=strike,type.equals("CE"),research);
                if(researchScore!=null&&researchScore<45)continue;
                if(("Up framing".equals(research.framing)&&dir<0)||("Down framing".equals(research.framing)&&dir>0))continue;
            }
            Candidate c=new Candidate();c.index=index;c.symbol=NativeApi.SYMBOLS[index];c.label=NativeApi.LABELS[index];c.side="BUY "+type;c.expiry=expiry;c.strike=strike;c.entry=ask;c.bid=bid;c.delta=delta;c.theta=theta;c.oi=oi;c.volume=volume;c.spreadPct=spread*100;c.optionScore=optionScore;c.strength=strength;c.spot=spot;c.majorScore=major.score;c.majorCoverage=major.coverage;c.majorAsOf=major.asOf;c.majorSummary=major.summary;c.turtleSoup=turtleSoup;c.chartPattern=chartPattern;
            c.contractQualified=qualified;c.researchScore=researchScore;c.anomalies=anomalies;c.watchReason=qualified?"":String.join(", ",misses);c.stop=Math.max(.05,Math.round(ask*.85*20)/20.0);c.target=Math.max(.05,Math.round(ask*1.20*20)/20.0);
            if(research!=null)c.thetaMinutes=ResearchEngine.thetaMinutes(ResearchEngine.tradingDays(LocalDate.parse(expiry)),research.vix,"breakout");
            ZonedDateTime now=ZonedDateTime.now(IST),close=now.withHour(15).withMinute(30).withSecond(0).withNano(0);long twoHours=now.plusHours(2).toInstant().toEpochMilli();long closeMs=close.toInstant().toEpochMilli();long expiryMs=LocalDate.parse(expiry).atTime(15,30).atZone(IST).toInstant().toEpochMilli();c.validUntil=Math.min(twoHours,Math.min(closeMs,expiryMs));c.createdAt=System.currentTimeMillis();c.closedBarTime=closedBarTime*1000;
            if(qualified&&optionScore>bestQualifiedScore){bestQualifiedScore=optionScore;bestQualified=c;}else if(!qualified&&optionScore>bestWatchScore){bestWatchScore=optionScore;bestWatch=c;}
        }
        return bestQualified!=null?bestQualified:bestWatch;
    }

    private Major major(int index){
        // Index factsheet weights are dated; their influence fades after 30 days. Unmapped weights do not count as covered.
        String[] names;double[] weights;String asOf;
        if(index==0){names=new String[]{"HDFCBANK","ICICIBANK","RELIANCE","BHARTIARTL","LT","INFY","SBIN"};weights=new double[]{9.95,9.39,7.30,5.63,4.25,3.92,3.73};asOf="2026-10-30";}
        else if(index==1){names=new String[]{"HDFCBANK","ICICIBANK","AXISBANK","SBIN","KOTAKBANK","FEDERALBNK","INDUSINDBK","AUBANK","BANKBARODA","IDFCFIRSTB"};weights=new double[]{18.37,13.55,10.02,9.93,9.67,6.27,5.35,4.97,4.34,4.12};asOf="2026-04-30";}
        else {names=new String[]{"HDFCBANK","ICICIBANK","RELIANCE","BHARTIARTL","LT","INFY","SBIN","ITC"};weights=new double[]{9.97,9.44,7.28,5.80,4.26,3.94,3.77,2.42};asOf="2026-10-30";}
        Map<String,String> keys=new HashMap<>();keys.put("RELIANCE","NSE_EQ|INE002A01018");keys.put("HDFCBANK","NSE_EQ|INE040A01034");keys.put("ICICIBANK","NSE_EQ|INE090A01021");keys.put("SBIN","NSE_EQ|INE062A01020");keys.put("INFY","NSE_EQ|INE009A01021");keys.put("LT","NSE_EQ|INE018A01030");keys.put("BHARTIARTL","NSE_EQ|INE397D01024");keys.put("AXISBANK","NSE_EQ|INE238A01034");keys.put("KOTAKBANK","NSE_EQ|INE237A01028");keys.put("FEDERALBNK","NSE_EQ|INE171A01029");keys.put("INDUSINDBK","NSE_EQ|INE095A01012");keys.put("AUBANK","NSE_EQ|INE949L01017");keys.put("BANKBARODA","NSE_EQ|INE028A01039");keys.put("IDFCFIRSTB","NSE_EQ|INE092T01019");keys.put("ITC","NSE_EQ|INE154A01025");
        double total=0,covered=0,weighted=0;int count=0;List<String> tags=new ArrayList<>();List<Future<CachedComponent>> futures=new ArrayList<>();List<String> symbols=new ArrayList<>();
        for(int i=0;i<names.length;i++){total+=weights[i];String key=keys.get(names[i]);if(key==null)continue;symbols.add(names[i]);final String symbol=names[i],instrument=key;futures.add(componentPool.submit(()->componentPattern(symbol,instrument)));}
        for(int i=0;i<futures.size();i++){
            try{CachedComponent c=futures.get(i).get(20,TimeUnit.SECONDS);if(c==null)continue;double weight=weights[Arrays.asList(names).indexOf(symbols.get(i))];covered+=weight;weighted+=weight*c.score;count++;tags.add(symbols.get(i)+(c.score>=0?" +":" ")+String.format(Locale.US,"%.1f",c.score));}
            catch(Exception ignored){futures.get(i).cancel(true);}
        }
        double coverage=total>0?covered/total:0,raw=covered>0?weighted/covered:0;long age=Math.max(0,java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(asOf),LocalDate.now(IST)));double freshness=Math.exp(-Math.max(0,age-30)/120.0);
        Major m=new Major();m.score=raw*freshness;m.coverage=coverage;m.asOf=asOf;m.summary=count+"/"+names.length+" mapped constituents · "+Math.round(coverage*100)+"% weight coverage · "+String.join(", ",tags.subList(0,Math.min(4,tags.size())));return m;
    }
    private CachedComponent componentPattern(String symbol,String key)throws Exception{
        synchronized(componentCache){CachedComponent cached=componentCache.get(symbol);if(cached!=null&&System.currentTimeMillis()-cached.at<300000)return cached;}
        List<NativeApi.Bar>b=api.daily(key);if(b.size()>0&&Instant.ofEpochSecond(b.get(b.size()-1).time).atZone(IST).toLocalDate().equals(LocalDate.now(IST)))b.remove(b.size()-1);if(b.size()<25)return null;
        NativeApi.Bar last=b.get(b.size()-1);List<NativeApi.Bar> prev=b.subList(Math.max(0,b.size()-21),b.size()-1);if(prev.size()<15)return null;
        double hi=-1e99,lo=1e99,sma=0,retSum=0,sq=0;for(NativeApi.Bar x:prev){hi=Math.max(hi,x.high);lo=Math.min(lo,x.low);sma+=x.close;}sma/=prev.size();
        int base=Math.max(0,b.size()-21);double ret20=last.close/b.get(base).close-1;for(int j=Math.max(1,b.size()-20);j<b.size();j++){double r=Math.log(b.get(j).close/b.get(j-1).close);retSum+=r;sq+=r*r;}int n=Math.max(1,Math.min(20,b.size()-1));double vol=Math.sqrt(Math.max(0,sq/n-(retSum/n)*(retSum/n)));
        double trend=clamp(ret20/Math.max(.012,vol*Math.sqrt(20)*1.5),-1,1),position=clamp((last.close/sma-1)/.025,-1,1);int structure=last.close>hi?1:last.close<lo?-1:last.low<lo&&last.close>lo?1:last.high>hi&&last.close<hi?-1:0;double score=clamp(.58*trend+.27*structure+.15*position,-1,1);
        CachedComponent result=new CachedComponent();result.at=System.currentTimeMillis();result.score=score;synchronized(componentCache){componentCache.put(symbol,result);}return result;
    }
    private boolean marketOpen(){ZonedDateTime n=ZonedDateTime.now(IST);int day=n.getDayOfWeek().getValue();int minute=n.getHour()*60+n.getMinute();return day<=5&&minute>=555&&minute<930;}
    private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}

    private static final class Signal {int direction,turtleSoupDirection;double bias;String label,turtleSoupLabel;long time;}
    private static final class Major {double score,coverage;String asOf,summary;}
    private static final class CachedComponent {long at;double score;}
    public static final class Result {public int index,strength;public String symbol,pattern,message,majorSummary,majorAsOf,insightError;public boolean pending,filtered;public double spot,bias,majorScore,majorCoverage;public long closedAt;public Candidate candidate,watchCandidate;public MarketInsights.Snapshot insights;public ResearchEngine.Context research;public List<NativeApi.Bar> chartBars=new ArrayList<>();}
    public static final class Candidate {public int index,strength;public String symbol,label,side,expiry,majorAsOf,majorSummary,turtleSoup,watchReason,chartPattern;public boolean confirmed,contractQualified;public Double researchScore,thetaMinutes;public List<String> anomalies=new ArrayList<>();public double strike,entry,bid,delta,theta,oi,volume,spreadPct,optionScore,stop,target,spot,majorScore,majorCoverage;public long validUntil,createdAt,closedBarTime;public String id(){return symbol+"|"+side+"|"+strike+"|"+expiry;}}
}
