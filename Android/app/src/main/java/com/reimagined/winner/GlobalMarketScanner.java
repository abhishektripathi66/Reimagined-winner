package com.reimagined.winner;

import org.json.JSONArray;
import org.json.JSONObject;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Daily-candle research for markets that do not have an order adapter in this app. */
public final class GlobalMarketScanner {
    public static final String[] MARKETS={"India F&O","US stocks","Crypto","Commodities"};
    private static final String[][] TICKERS={
        {},
        {"AAPL","MSFT","NVDA","AMZN","SPY"},
        {"BTC-USD","ETH-USD","SOL-USD","XRP-USD"},
        {"GC=F","SI=F","CL=F","NG=F","ZC=F"}
    };
    private static final String[][] LABELS={
        {},
        {"Apple","Microsoft","NVIDIA","Amazon","S&P 500 ETF"},
        {"Bitcoin","Ethereum","Solana","XRP"},
        {"Gold futures","Silver futures","WTI crude","Natural gas","Corn futures"}
    };
    private final NativeApi api;
    public GlobalMarketScanner(NativeApi api){this.api=api;}

    public List<Result> scan(int market)throws Exception{
        if(market<1||market>=TICKERS.length)throw new IllegalArgumentException("Choose US stocks, Crypto, or Commodities.");
        ExecutorService pool=Executors.newFixedThreadPool(Math.min(4,TICKERS[market].length));
        try{
            List<Future<Result>> futures=new ArrayList<>();
            for(int i=0;i<TICKERS[market].length;i++){final String ticker=TICKERS[market][i],label=LABELS[market][i];futures.add(pool.submit(()->scanOne(ticker,label)));}
            List<Result> result=new ArrayList<>();for(Future<Result> f:futures)try{result.add(f.get());}catch(Exception e){Result bad=new Result();bad.error="Could not load this symbol.";result.add(bad);}
            result.sort((a,b)->Integer.compare(b.score,a.score));return result;
        }finally{pool.shutdownNow();}
    }

    private Result scanOne(String ticker,String label){
        Result r=new Result();r.symbol=ticker;r.label=label;
        try{
            String encoded=URLEncoder.encode(ticker,"UTF-8").replace("+","%20");
            JSONObject root=api.publicGet("https://query1.finance.yahoo.com/v8/finance/chart/"+encoded+"?range=6mo&interval=1d");
            JSONObject chart=root.optJSONObject("chart"),data=chart==null?null:chart.optJSONArray("result")==null?null:chart.optJSONArray("result").optJSONObject(0);
            if(data==null)throw new IllegalStateException("No daily candles returned.");
            JSONArray timestamps=data.optJSONArray("timestamp");JSONObject indicators=data.optJSONObject("indicators"),quote=indicators==null?null:indicators.optJSONArray("quote")==null?null:indicators.optJSONArray("quote").optJSONObject(0);
            JSONArray opens=quote==null?null:quote.optJSONArray("open"),highs=quote==null?null:quote.optJSONArray("high"),lows=quote==null?null:quote.optJSONArray("low"),closes=quote==null?null:quote.optJSONArray("close");
            if(timestamps==null||closes==null)throw new IllegalStateException("Daily history is unavailable.");
            JSONObject meta=data.optJSONObject("meta");String zone=meta==null?"UTC":meta.optString("exchangeTimezoneName","UTC");ZoneId zoneId;try{zoneId=ZoneId.of(zone);}catch(Exception e){zoneId=ZoneId.of("UTC");}
            LocalDate today=LocalDate.now(zoneId);List<Bar> bars=new ArrayList<>();
            for(int i=0;i<timestamps.length();i++){
                long time=timestamps.optLong(i,0);double close=closes.optDouble(i,0);if(time<=0||close<=0)continue;
                if(!Instant.ofEpochSecond(time).atZone(zoneId).toLocalDate().isBefore(today))continue;
                Bar b=new Bar();b.time=time;b.close=close;b.open=opens==null?close:opens.optDouble(i,close);b.high=highs==null?close:highs.optDouble(i,close);b.low=lows==null?close:lows.optDouble(i,close);bars.add(b);
            }
            if(bars.size()<57)throw new IllegalStateException("Need 57 completed daily candles; received "+bars.size()+".");
            int end=bars.size()-1;Score latest=scoreAt(bars,end),previous=scoreAt(bars,end-1);r.score=latest.value;r.close=latest.close;r.trend=latest.trend;r.turtle=latest.turtle;r.asOf=Instant.ofEpochSecond(bars.get(end).time).atZone(zoneId).toLocalDate().toString();
            if(latest.value>=50&&previous.value>=35)r.action="BUY";else if(latest.value<=-50&&previous.value<=-35)r.action="SELL";else if(Math.abs(latest.value)>=20)r.action="HOLD";else r.action="REVIEW";
        }catch(Exception e){r.error=e.getMessage()==null?"Market history unavailable.":e.getMessage();}
        return r;
    }
    private Score scoreAt(List<Bar> bars,int i){
        double close=bars.get(i).close,s20=0,s50=0;for(int k=i-19;k<=i;k++)s20+=bars.get(k).close;for(int k=i-49;k<=i;k++)s50+=bars.get(k).close;s20/=20;s50/=50;
        double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;for(int k=i-20;k<i;k++){hi=Math.max(hi,bars.get(k).high);lo=Math.min(lo,bars.get(k).low);}
        double ret5=close/bars.get(i-5).close-1,ret20=close/bars.get(i-20).close-1;
        boolean soupLow=bars.get(i).low<lo&&close>lo,soupHigh=bars.get(i).high>hi&&close<hi;
        int trend=close>s20&&s20>s50?1:close<s20&&s20<s50?-1:0,breakout=close>hi?1:close<lo?-1:0,momentum=ret5+ret20>.025?1:ret5+ret20<-.025?-1:0;
        Score s=new Score();s.value=(int)Math.round(100*(.38*trend+.27*momentum+.20*breakout+.15*(soupLow?1:soupHigh?-1:0)));s.close=close;s.trend=trend>0?"Bullish":trend<0?"Bearish":"Neutral";s.turtle=soupLow?"Bullish failed breakdown":soupHigh?"Bearish failed breakout":"No confirmed daily Turtle Soup";return s;
    }
    private static final class Bar{long time;double open,high,low,close;}
    private static final class Score{int value;double close;String trend,turtle;}
    public static final class Result{public String symbol,label,action,trend,turtle,asOf,error;public int score;public double close;}
}
