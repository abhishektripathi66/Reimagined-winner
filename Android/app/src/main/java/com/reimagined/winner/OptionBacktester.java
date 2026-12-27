package com.reimagined.winner;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Approximate one-month option-candle replay using the same two-closed-bar signal rule as the live scanner. */
public final class OptionBacktester {
    private static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm",Locale.US).withZone(IST);
    private static final int MAX_OPTION_SERIES=28;
    private OptionBacktester(){}

    public static Result run(NativeApi api,int index)throws Exception{
        if(!api.hasUpstox())throw new IllegalStateException("Add an Upstox access or analytics token in Settings before running a backtest.");
        LocalDate today=LocalDate.now(IST),from=today.minusDays(30),to=today.minusDays(1);
        List<NativeApi.Bar> all=api.historicalMinutes(NativeApi.INDEX_KEYS[index],from,to);
        Map<LocalDate,List<NativeApi.Bar>> sessions=new LinkedHashMap<>();
        for(NativeApi.Bar b:all){LocalDate day=Instant.ofEpochSecond(b.time).atZone(IST).toLocalDate();int minute=Instant.ofEpochSecond(b.time).atZone(IST).getHour()*60+Instant.ofEpochSecond(b.time).atZone(IST).getMinute();if(minute<555||minute>=930)continue;sessions.computeIfAbsent(day,k->new ArrayList<>()).add(b);}
        if(all.size()<100||sessions.isEmpty())throw new IllegalStateException("Upstox returned too few one-minute candles for the last 30 calendar days.");

        List<Event> events=new ArrayList<>();
        for(Map.Entry<LocalDate,List<NativeApi.Bar>> session:sessions.entrySet()){
            List<NativeApi.Bar> bars=session.getValue();bars.sort(Comparator.comparingLong(b->b.time));int lastPublishedDirection=0;
            for(int i=22;i<bars.size();i++){
                int prior=SignalScanner.historicalDirection(bars,i-1),direction=SignalScanner.historicalDirection(bars,i);
                if(direction==0){lastPublishedDirection=0;continue;}
                if(prior==direction&&direction!=lastPublishedDirection){Event e=new Event();e.date=session.getKey();e.bar=bars.get(i);e.direction=direction;events.add(e);lastPublishedDirection=direction;}
            }
        }
        if(events.isEmpty())throw new IllegalStateException("No historical signals passed the two-closed-candle, Wyckoff/SMC and Turtle Soup rules in this date range.");

        JSONArray raw=api.optionContracts(NativeApi.INDEX_KEYS[index]);List<Contract> contracts=parseContracts(raw);
        for(Event e:events)e.contract=chooseContract(contracts,e);
        LinkedHashMap<String,Contract> unique=new LinkedHashMap<>();for(Event e:events)if(e.contract!=null)unique.put(e.contract.key,e.contract);
        if(unique.isEmpty())throw new IllegalStateException("Upstox returned no option contracts matching the historical signals.");
        List<Contract> selected=new ArrayList<>(unique.values());if(selected.size()>MAX_OPTION_SERIES)selected=selected.subList(selected.size()-MAX_OPTION_SERIES,selected.size());

        Map<String,List<NativeApi.Bar>> histories=new HashMap<>();Map<String,String> historyErrors=new HashMap<>();
        ExecutorService pool=Executors.newFixedThreadPool(3);Map<Future<List<NativeApi.Bar>>,Contract> pending=new LinkedHashMap<>();
        try{
            for(Contract c:selected)pending.put(pool.submit(()->api.historicalMinutes(c.key,from,to)),c);
            for(Map.Entry<Future<List<NativeApi.Bar>>,Contract> entry:pending.entrySet())try{histories.put(entry.getValue().key,entry.getKey().get());}catch(Exception ex){Throwable cause=ex.getCause()==null?ex:ex.getCause();historyErrors.put(entry.getValue().key,cause.getMessage()==null?"Historical candles unavailable":cause.getMessage());}
        }finally{pool.shutdownNow();}

        List<Trade> trades=new ArrayList<>();Map<LocalDate,Long> lastExit=new HashMap<>();int skipped=0;
        for(Event event:events){Contract contract=event.contract;if(contract==null||!histories.containsKey(contract.key)){skipped++;continue;}List<NativeApi.Bar> bars=histories.get(contract.key);Trade trade=evaluate(event,contract,bars);if(trade==null){skipped++;continue;}long previous=lastExit.getOrDefault(event.date,0L);if(trade.entryTime<previous){skipped++;continue;}lastExit.put(event.date,trade.exitTime);trades.add(trade);}
        Result result=new Result();result.from=from;result.to=to;result.indexLabel=NativeApi.LABELS[index];result.signalCount=events.size();result.contractCount=selected.size();result.skipped=skipped;result.trades=trades;result.historyErrorCount=historyErrors.size();result.historyError=historyErrors.isEmpty()?"":historyErrors.values().iterator().next();
        for(Trade t:trades){result.net+=t.net;if(t.net>0)result.wins++;}
        return result;
    }

    private static List<Contract> parseContracts(JSONArray rows){
        List<Contract> out=new ArrayList<>();for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null)continue;String type=row.optString("instrument_type",row.optString("option_type","")).toUpperCase(Locale.US);if(!type.equals("CE")&&!type.equals("PE"))continue;String key=row.optString("instrument_key","");double strike=row.optDouble("strike_price",0);int lot=row.optInt("lot_size",1);LocalDate expiry=parseDate(row.optString("expiry",""));if(key.isEmpty()||strike<=0||expiry==null)continue;Contract c=new Contract();c.key=key;c.type=type;c.strike=strike;c.lotSize=Math.max(1,lot);c.expiry=expiry;c.name=row.optString("trading_symbol",row.optString("tradingsymbol",row.optString("name",key)));out.add(c);}return out;
    }
    private static Contract chooseContract(List<Contract> contracts,Event event){
        String type=event.direction>0?"CE":"PE";Contract best=null;for(Contract c:contracts){if(!c.type.equals(type)||c.expiry.isBefore(event.date))continue;if(best==null||c.expiry.isBefore(best.expiry)||(c.expiry.equals(best.expiry)&&Math.abs(c.strike-event.bar.close)<Math.abs(best.strike-event.bar.close)))best=c;}return best;
    }
    private static Trade evaluate(Event event,Contract contract,List<NativeApi.Bar> history){
        if(history==null||history.isEmpty())return null;long entryAfter=event.bar.time+60;NativeApi.Bar entryBar=null;int entryIndex=-1;
        for(int i=0;i<history.size();i++){NativeApi.Bar b=history.get(i);if(b.time>=entryAfter&&Instant.ofEpochSecond(b.time).atZone(IST).toLocalDate().equals(event.date)&&b.open>0){entryBar=b;entryIndex=i;break;}}
        if(entryBar==null)return null;double entry=entryBar.open,stop=entry*.85,target=entry*1.20;long endTime=Math.min(entryBar.time+7200,event.date.atTime(15,25).atZone(IST).toEpochSecond());NativeApi.Bar exitBar=entryBar;String reason="Time exit";double exit=entryBar.close;
        for(int i=entryIndex;i<history.size();i++){NativeApi.Bar b=history.get(i);if(!Instant.ofEpochSecond(b.time).atZone(IST).toLocalDate().equals(event.date))break;exitBar=b;
            if(b.low<=stop){exit=stop;reason="Stop loss";break;}if(b.high>=target){exit=target;reason="Target 1";break;}
            if(b.time>=endTime){exit=b.close;reason=b.time>=event.date.atTime(15,25).atZone(IST).toEpochSecond()?"Time exit · close":"Time exit";break;}exit=b.close;
        }
        Trade t=new Trade();t.date=event.date;t.side="BUY "+contract.type;t.contract=contract.name;t.expiry=contract.expiry;t.entry=entry;t.exit=exit;t.net=(exit-entry)*contract.lotSize;t.entryTime=entryBar.time;t.exitTime=exitBar.time;t.signalTime=event.bar.time;t.reason=reason;t.strike=contract.strike;return t;
    }
    private static LocalDate parseDate(String s){try{return LocalDate.parse(s.length()>=10?s.substring(0,10):s);}catch(Exception e){return null;}}

    public static String time(long epoch){return TIME.format(Instant.ofEpochSecond(epoch));}
    public static final class Result{public String indexLabel,historyError="";public LocalDate from,to;public int signalCount,contractCount,skipped,wins,historyErrorCount;public double net;public List<Trade> trades=new ArrayList<>();}
    public static final class Trade{public LocalDate date,expiry;public String side,contract,reason;public double entry,exit,net,strike;public long signalTime,entryTime,exitTime;}
    private static final class Event{LocalDate date;NativeApi.Bar bar;int direction;Contract contract;}
    private static final class Contract{String key,type,name;double strike;int lotSize;LocalDate expiry;}
}
