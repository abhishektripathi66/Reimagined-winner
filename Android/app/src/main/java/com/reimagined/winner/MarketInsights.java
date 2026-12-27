package com.reimagined.winner;

import android.content.Context;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Descriptive option-chain and candle analytics. No inference of trader identity or orders. */
public final class MarketInsights {
    private static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    public static final class Snapshot {
        public String expiry="";
        public double lastSpot;
        public Double oiPcr,volumePcr,maxPain,callWall,putWall,callGammaWall,putGammaWall,skew,atmStraddle,straddleChange,callOiChange,putOiChange;
        public Double initialHigh,initialLow,poc,vah,val;
        public String auctionContext="Unavailable";
        public String pcrContext="Unavailable";
        public final List<String> sessionEvents=new ArrayList<>();
        public final List<String> historicalLevels=new ArrayList<>();
        public Double rollingCallChange,rollingPutChange,straddleMA;
        public String straddleRegime="Building history";
        public final List<String> rollingMovers=new ArrayList<>();
        public final List<String> activityClues=new ArrayList<>();
        public boolean initialComplete;
        public final List<String> movers=new ArrayList<>();
    }
    private static final class Leg {
        double strike,oi,volume,gamma,delta,iv,ltp,prevOi; boolean call,hasPrev;
    }
    private static double number(JSONObject o,String k){return o==null?Double.NaN:o.optDouble(k,Double.NaN);}
    private static boolean positive(double n){return Double.isFinite(n)&&n>0;}
    private static Leg leg(JSONObject row,boolean call){
        JSONObject side=row.optJSONObject(call?"call_options":"put_options");
        if(side==null)return null;JSONObject m=side.optJSONObject("market_data"),g=side.optJSONObject("option_greeks");
        if(m==null)return null;Leg l=new Leg();l.strike=number(row,"strike_price");l.call=call;
        l.oi=number(m,"oi");l.volume=number(m,"volume");l.prevOi=number(m,"prev_oi");l.hasPrev=Double.isFinite(l.prevOi)&&l.prevOi>=0;
        l.ltp=number(m,"ltp");l.gamma=number(g,"gamma");l.delta=number(g,"delta");l.iv=number(g,"iv");
        return positive(l.strike)?l:null;
    }
    public static Snapshot chain(JSONArray rows,double spot,String expiry){
        Snapshot s=new Snapshot();s.expiry=expiry;s.lastSpot=spot;if(rows==null||!positive(spot))return s;
        List<Leg> legs=new ArrayList<>();List<Double> strikes=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;
            double k=number(r,"strike_price");if(positive(k)&&!strikes.contains(k))strikes.add(k);
            for(boolean call:new boolean[]{true,false}){Leg l=leg(r,call);if(l!=null)legs.add(l);}
        }
        if(legs.isEmpty())return s;strikes.sort(Double::compare);
        double co=0,po=0,cv=0,pv=0,cd=0,pd=0,cw=-1,pw=-1,cg=-1,pg=-1;boolean coKnown=false,poKnown=false;
        Leg atmC=null,atmP=null,skewC=null,skewP=null;List<Leg> changes=new ArrayList<>();
        for(Leg l:legs){
            double oi=positive(l.oi)?l.oi:0,vol=positive(l.volume)?l.volume:0;
            if(l.call){co+=oi;cv+=vol;if(oi>cw&&oi>0){cw=oi;s.callWall=l.strike;}}
            else{po+=oi;pv+=vol;if(oi>pw&&oi>0){pw=oi;s.putWall=l.strike;}}
            if(l.hasPrev&&Double.isFinite(l.oi)&&l.oi>=0){double d=l.oi-l.prevOi;changes.add(l);if(l.call){cd+=d;coKnown=true;}else{pd+=d;poKnown=true;}}
            double gamma=positive(l.gamma)?l.gamma*oi:0;
            if(l.call&&gamma>cg&&gamma>0){cg=gamma;s.callGammaWall=l.strike;}
            if(!l.call&&gamma>pg&&gamma>0){pg=gamma;s.putGammaWall=l.strike;}
            if(l.call&&(atmC==null||Math.abs(l.strike-spot)<Math.abs(atmC.strike-spot)))atmC=l;
            if(!l.call&&(atmP==null||Math.abs(l.strike-spot)<Math.abs(atmP.strike-spot)))atmP=l;
            if(positive(l.iv)&&Double.isFinite(l.delta)&&Math.abs(Math.abs(l.delta)-.25)<=.10){
                if(l.call&&(skewC==null||Math.abs(l.delta-.25)<Math.abs(skewC.delta-.25)))skewC=l;
                if(!l.call&&(skewP==null||Math.abs(l.delta+.25)<Math.abs(skewP.delta+.25)))skewP=l;
            }
        }
        if(co>0&&po>0)s.oiPcr=po/co;if(cv>0&&pv>0)s.volumePcr=pv/cv;
        if(s.oiPcr!=null&&s.volumePcr!=null){
            if(s.volumePcr>=1.45&&s.oiPcr<=.95)s.pcrContext="Put volume elevated versus OI";
            else if(s.oiPcr>=1.30&&s.volumePcr<=1.10)s.pcrContext="Put OI elevated versus volume";
            else if(s.volumePcr<=.70&&s.oiPcr>=1.15)s.pcrContext="Call volume elevated versus OI";
            else s.pcrContext="Ratios broadly aligned";
        }
        if(coKnown)s.callOiChange=cd;if(poKnown)s.putOiChange=pd;
        if(atmC!=null&&atmP!=null&&atmC.strike==atmP.strike&&positive(atmC.ltp)&&positive(atmP.ltp))s.atmStraddle=atmC.ltp+atmP.ltp;
        if(skewC!=null&&skewP!=null)s.skew=skewP.iv-skewC.iv;
        double best=Double.POSITIVE_INFINITY;
        if(co+po>0)for(double k:strikes){double pain=0;for(Leg l:legs){if(Double.isFinite(l.oi)&&l.oi>0)pain+=l.oi*(l.call?Math.max(0,k-l.strike):Math.max(0,l.strike-k));}
            if(pain<best){best=pain;s.maxPain=k;}}
        changes.sort((a,b)->Double.compare(Math.abs(b.oi-b.prevOi),Math.abs(a.oi-a.prevOi)));
        for(int i=0;i<Math.min(5,changes.size());i++){Leg l=changes.get(i);double d=l.oi-l.prevOi;if(d!=0)s.movers.add((l.call?"CE ":"PE ")+Math.round(l.strike)+" "+String.format(java.util.Locale.US,"%+.0f",d));}
        return s;
    }
    /** Compare like-for-like strikes against an actually observed intraday snapshot. */
    public static synchronized void rolling(Context ctx,int index,Snapshot s,JSONArray rows){
        if(ctx==null||rows==null||s.expiry.isEmpty())return;
        android.content.SharedPreferences prefs=ctx.getSharedPreferences("rw_market_insights",Context.MODE_PRIVATE);
        String day=LocalDate.now(IST).toString(),key=index+"|"+s.expiry+"|"+day;long now=System.currentTimeMillis();
        try{
            JSONArray history=new JSONArray(prefs.getString(key,"[]"));JSONObject latest=new JSONObject();latest.put("at",now);
            JSONObject oi=new JSONObject(),prices=new JSONObject();
            for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;
                for(boolean call:new boolean[]{true,false}){Leg l=leg(row,call);if(l!=null&&Double.isFinite(l.oi)&&l.oi>=0){String k=(call?"CE":"PE")+" "+Math.round(l.strike);oi.put(k,l.oi);if(positive(l.ltp))prices.put(k,l.ltp);}}}
            latest.put("oi",oi);latest.put("prices",prices);if(s.atmStraddle!=null){latest.put("straddle",s.atmStraddle);
                double closest=Double.MAX_VALUE,atm=0;for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);double k=number(r,"strike_price");if(positive(k)&&Math.abs(k-s.lastSpot)<closest){closest=Math.abs(k-s.lastSpot);atm=k;}}latest.put("atm",atm);}
            JSONObject base=null;for(int i=0;i<history.length();i++){JSONObject h=history.optJSONObject(i);if(h==null)continue;long age=now-h.optLong("at");if(age>=180000&&age<=600000){base=h;break;}}
            double premiumSum=s.atmStraddle==null?0:s.atmStraddle;int premiumCount=s.atmStraddle==null?0:1;
            for(int i=0;i<history.length();i++){JSONObject h=history.optJSONObject(i);if(h!=null&&now-h.optLong("at")<=900000&&h.optDouble("atm")==latest.optDouble("atm")&&h.optDouble("straddle",0)>0){premiumSum+=h.optDouble("straddle");premiumCount++;}}
            if(premiumCount>=3&&s.atmStraddle!=null){s.straddleMA=premiumSum/premiumCount;double ratio=s.atmStraddle/s.straddleMA;
                s.straddleRegime=ratio>=1.25||s.straddleChange!=null&&s.straddleChange>15?"Gamma squeeze proxy":ratio<.9||s.straddleChange!=null&&s.straddleChange< -20?"Aggressive decay":s.straddleChange!=null&&s.straddleChange< -5?"Normal decay":"Balanced premium";}
            if(base!=null){JSONObject old=base.optJSONObject("oi");double ce=0,pe=0;int cn=0,pn=0;List<String> movers=new ArrayList<>();
                List<Map.Entry<String,Double>> diffs=new ArrayList<>();if(old!=null){java.util.Iterator<String> keys=oi.keys();while(keys.hasNext()){String k=keys.next();if(!old.has(k))continue;double d=oi.optDouble(k)-old.optDouble(k);if(k.startsWith("CE")){ce+=d;cn++;}else{pe+=d;pn++;}diffs.add(new java.util.AbstractMap.SimpleEntry<>(k,d));}}
                if(cn>0)s.rollingCallChange=ce;if(pn>0)s.rollingPutChange=pe;
                if(s.atmStraddle!=null&&base.has("straddle")&&latest.optDouble("atm")==base.optDouble("atm"))s.straddleChange=s.atmStraddle-base.optDouble("straddle");
                diffs.sort((a,b)->Double.compare(Math.abs(b.getValue()),Math.abs(a.getValue())));
                for(int i=0;i<Math.min(5,diffs.size());i++){Map.Entry<String,Double> e=diffs.get(i);if(e.getValue()!=0)s.rollingMovers.add(e.getKey()+" "+String.format(java.util.Locale.US,"%+.0f",e.getValue()));}
                JSONObject oldPrices=base.optJSONObject("prices");
                if(oldPrices!=null)for(int i=0;i<Math.min(5,diffs.size());i++){
                    Map.Entry<String,Double> e=diffs.get(i);String k=e.getKey();double deltaOi=e.getValue(),before=oldPrices.optDouble(k,0),after=prices.optDouble(k,0);
                    if(deltaOi==0||before<=0||after<=0||before==after)continue;
                    String clue=deltaOi>0?(after>before?"OI up / premium up":"OI up / premium down"):(after>before?"OI down / premium up":"OI down / premium down");
                    s.activityClues.add(k+" · "+clue);
                }
            }
            long last=history.length()==0?0:history.optJSONObject(history.length()-1).optLong("at");
            if(now-last>=60000){JSONArray next=new JSONArray();for(int i=0;i<history.length();i++){JSONObject h=history.optJSONObject(i);if(h!=null&&now-h.optLong("at")<=1800000)next.put(h);}next.put(latest);prefs.edit().putString(key,next.toString()).apply();}
        }catch(Exception ignored){}
    }
    /** TPO approximation uses one time count per price bin touched by each completed minute. */
    public static void profile(Snapshot s,List<NativeApi.Bar> bars,double spot){
        if(bars.isEmpty()||!positive(spot))return;
        double step=Math.max(1,Math.round(spot/5000));Map<Integer,Integer> counts=new HashMap<>();
        double ibHi=-Double.MAX_VALUE,ibLo=Double.MAX_VALUE;int ibCount=0;
        LocalDate day=Instant.ofEpochSecond(bars.get(bars.size()-1).time).atZone(IST).toLocalDate();
        long start=day.atTime(9,15).atZone(IST).toEpochSecond(),end=start+3600;
        int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;
        for(NativeApi.Bar b:bars){if(b.time<start||b.time>=start+22500||!positive(b.low)||b.high<b.low)continue;
            if(b.time<end){ibHi=Math.max(ibHi,b.high);ibLo=Math.min(ibLo,b.low);ibCount++;}
            int lo=(int)Math.floor(b.low/step),hi=(int)Math.floor(b.high/step);if(hi-lo>500)continue;
            low=Math.min(low,lo);high=Math.max(high,hi);for(int k=lo;k<=hi;k++)counts.put(k,counts.getOrDefault(k,0)+1);
        }
        if(ibCount>0){s.initialHigh=ibHi;s.initialLow=ibLo;s.initialComplete=bars.get(bars.size()-1).time>=end-60&&ibCount>=45;}
        if(s.initialComplete){
            String previous="";for(NativeApi.Bar b:bars){if(b.time<end||b.time>=start+22500)continue;
                String event=b.close>ibHi?"Close above initial balance":b.close<ibLo?"Close below initial balance":"Inside initial balance";
                if(!event.equals(previous)){s.sessionEvents.add(event+" · "+java.time.Instant.ofEpochSecond(b.time).atZone(IST).toLocalTime().withSecond(0).withNano(0));previous=event;}
            }
            while(s.sessionEvents.size()>5)s.sessionEvents.remove(0);
        }
        if(counts.isEmpty()||high-low>2000)return;int poc=low,total=0,max=0;
        for(int k=low;k<=high;k++){int n=counts.getOrDefault(k,0);total+=n;if(n>max){max=n;poc=k;}}
        int lo=poc,hi=poc,acc=max;while(acc<total*.70&&(lo>low||hi<high)){
            int below=lo>low?counts.getOrDefault(lo-1,0):-1,above=hi<high?counts.getOrDefault(hi+1,0):-1;
            if(above>=below){hi++;acc+=above;}else{lo--;acc+=below;}
        }
        s.poc=(poc+.5)*step;s.val=lo*step;s.vah=(hi+1)*step;
        s.auctionContext=spot>s.vah?"Above estimated value area":spot<s.val?"Below estimated value area":"Inside estimated value area";
    }
    /** First-hour levels from completed prior sessions, with later observed touches removed. */
    public static void memory(Snapshot s,List<NativeApi.Bar> history,List<NativeApi.Bar> today,double spot){
        if(!positive(spot)||history.isEmpty())return;
        Map<LocalDate,List<NativeApi.Bar>> days=new java.util.TreeMap<>();
        for(NativeApi.Bar b:history){LocalDate d=Instant.ofEpochSecond(b.time).atZone(IST).toLocalDate();days.computeIfAbsent(d,k->new ArrayList<>()).add(b);}
        LocalDate current=LocalDate.now(IST);days.remove(current);
        List<NativeApi.Bar> all=new ArrayList<>();for(List<NativeApi.Bar> d:days.values())all.addAll(d);
        List<double[]> levels=new ArrayList<>();
        for(Map.Entry<LocalDate,List<NativeApi.Bar>> entry:days.entrySet()){
            long start=entry.getKey().atTime(9,15).atZone(IST).toEpochSecond(),end=start+3600;
            double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;int n=0;
            for(NativeApi.Bar b:entry.getValue())if(b.time>=start&&b.time<end&&positive(b.low)){hi=Math.max(hi,b.high);lo=Math.min(lo,b.low);n++;}
            if(n<10||hi<=lo)continue;
            for(double level:new double[]{hi,lo}){boolean touched=false;
                for(NativeApi.Bar b:all)if(b.time>=end&&b.low<=level&&b.high>=level){touched=true;break;}
                if(!touched)levels.add(new double[]{level,level==hi?1:0,entry.getKey().toEpochDay()});
            }
        }
        levels.sort((a,b)->Double.compare(Math.abs(a[0]-spot),Math.abs(b[0]-spot)));
        if(!days.isEmpty()){
            Map.Entry<LocalDate,List<NativeApi.Bar>> prior=((java.util.TreeMap<LocalDate,List<NativeApi.Bar>>)days).lastEntry();
            if(prior!=null&&!prior.getValue().isEmpty()){double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;
                for(NativeApi.Bar b:prior.getValue()){hi=Math.max(hi,b.high);lo=Math.min(lo,b.low);}
                levels.add(new double[]{hi,2,prior.getKey().toEpochDay()});levels.add(new double[]{lo,3,prior.getKey().toEpochDay()});}
        }
        levels.sort((a,b)->Double.compare(Math.abs(a[0]-spot),Math.abs(b[0]-spot)));
        for(int i=0;i<Math.min(12,levels.size());i++){double[] l=levels.get(i);s.historicalLevels.add(LocalDate.ofEpochDay((long)l[2])+(l[1]>=2?" session ":" first-hour ")+(l[1]==1||l[1]==2?"high ":"low ")+String.format(java.util.Locale.US,"%.2f",l[0]));}
    }
}
