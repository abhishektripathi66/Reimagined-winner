package com.reimagined.winner;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Local record of confirmed recommendations and observed bid prices. */
public final class TradeJournal {
    private static final String KEY="trade_journal_v1";
    private static final int LIMIT=500, POINT_LIMIT=90;
    private static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss",Locale.US).withZone(IST);
    private TradeJournal(){}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(TradeMonitorService.PREFS,Context.MODE_PRIVATE);}
    private static JSONArray read(Context c){try{return new JSONArray(prefs(c).getString(KEY,"[]"));}catch(Exception e){return new JSONArray();}}
    private static void save(Context c,JSONArray rows){prefs(c).edit().putString(KEY,rows.toString()).apply();}
    public static synchronized JSONArray entries(Context c){
        JSONArray rows=read(c);long now=System.currentTimeMillis();boolean changed=false;
        for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||!"Monitoring".equals(r.optString("status"))||now<r.optLong("validUntil"))continue;
            try{r.put("status",r.optBoolean("t1Seen")?"T1 observed · later outcome unknown":"Window ended · outcome unknown");r.put("endedAt",r.optLong("validUntil"));changed=true;}catch(Exception ignored){}
        }
        if(changed)save(c,rows);return rows;
    }
    public static synchronized void displayed(Context ctx,SignalScanner.Candidate c){
        if(c==null||!c.confirmed)return;
        JSONArray rows=read(ctx);long now=System.currentTimeMillis();
        for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r!=null&&c.id().equals(r.optString("contractId"))&&now<r.optLong("validUntil"))return;}
        JSONObject r=new JSONObject();try{r.put("id",c.id()+"|"+now);r.put("contractId",c.id());r.put("index",c.index);r.put("symbol",c.label);r.put("side",c.side);r.put("strike",c.strike);r.put("expiry",c.expiry);r.put("shownAt",now);r.put("signalAt",c.closedBarTime);r.put("validUntil",c.validUntil);r.put("entry",c.entry);r.put("stop",c.stop);r.put("target",c.target);r.put("target2",c.entry*1.5);r.put("deadline",c.thetaMinutes==null?Long.MAX_VALUE:Math.min(c.validUntil,now+(long)(c.thetaMinutes*60000)));r.put("delta",c.delta);r.put("theta",c.theta);r.put("oi",c.oi);r.put("volume",c.volume);r.put("spreadPct",c.spreadPct);r.put("chart",c.chartPattern);r.put("strength",c.strength);r.put("optionScore",c.optionScore);r.put("status","Monitoring");r.put("lastBid",c.bid);r.put("lastObservedAt",now);r.put("peak",c.entry);r.put("trough",c.entry);r.put("points",new JSONArray().put(new JSONArray().put(now).put(c.bid)));
            JSONArray next=new JSONArray().put(r);for(int i=0;i<rows.length()&&next.length()<LIMIT;i++)next.put(rows.get(i));save(ctx,next);
        }catch(Exception ignored){}
    }
    public static synchronized void ended(Context ctx,String id,String reason){JSONArray rows=read(ctx);boolean changed=false;for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||!id.equals(r.optString("contractId"))||!"Monitoring".equals(r.optString("status")))continue;try{r.put("signalState",reason);changed=true;}catch(Exception ignored){}}if(changed)save(ctx,rows);}
    /** Fetches only recorded contracts. Missing quotes leave their outcome unknown. */
    public static void refresh(Context ctx,NativeApi api){
        JSONArray snapshot=entries(ctx);if(!api.hasUpstox())return;java.util.Map<String,JSONArray> chains=new java.util.HashMap<>();long now=System.currentTimeMillis();
        for(int i=0;i<snapshot.length();i++){JSONObject r=snapshot.optJSONObject(i);if(r==null||!"Monitoring".equals(r.optString("status")))continue;String id=r.optString("contractId");if(now>=r.optLong("validUntil")){ended(ctx,id,"Window ended · outcome unknown");continue;}int index=r.optInt("index",-1);String expiry=r.optString("expiry");if(index<0||index>=NativeApi.INDEX_KEYS.length||expiry.isEmpty())continue;
            String key=index+"|"+expiry;try{if(!chains.containsKey(key))chains.put(key,api.optionChain(NativeApi.INDEX_KEYS[index],expiry));JSONArray chain=chains.get(key);for(int j=0;j<chain.length();j++){JSONObject row=chain.optJSONObject(j);if(row==null||Math.abs(row.optDouble("strike_price",0)-r.optDouble("strike"))>.001)continue;JSONObject leg=row.optJSONObject(r.optString("side").endsWith("CE")?"call_options":"put_options");JSONObject md=leg==null?null:leg.optJSONObject("market_data");double bid=md==null?0:md.optDouble("bid_price",0);if(bid>0)observe(ctx,id,bid,System.currentTimeMillis());break;}}catch(Exception ignored){}
        }
    }
    private static synchronized void observe(Context ctx,String id,double bid,long now){JSONArray rows=read(ctx);for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||!id.equals(r.optString("contractId"))||!"Monitoring".equals(r.optString("status"))||now>r.optLong("validUntil"))continue;try{if(now-r.optLong("lastObservedAt")<15000)return;r.put("lastBid",bid);r.put("lastObservedAt",now);JSONArray points=r.optJSONArray("points");if(points==null)points=new JSONArray();JSONArray next=new JSONArray();for(int j=Math.max(0,points.length()-POINT_LIMIT+1);j<points.length();j++)next.put(points.get(j));next.put(new JSONArray().put(now).put(bid));r.put("points",next);double entry=r.optDouble("entry"),peak=Math.max(r.optDouble("peak",entry),bid),trough=Math.min(r.optDouble("trough",entry),bid);
                boolean t1=r.optBoolean("t1Seen")||bid>=r.optDouble("target");r.put("peak",peak);r.put("trough",trough);r.put("t1Seen",t1);
                String status=bid>=r.optDouble("target2",r.optDouble("target"))?"Target 2 observed":bid<=r.optDouble("stop")?"Stop observed":r.optBoolean("wasT1")&&bid<=entry?"Breakeven after T1":now>=r.optLong("deadline",Long.MAX_VALUE)&&peak<=entry*1.02?"Theta time limit observed":"Monitoring";r.put("wasT1",t1);r.put("status",status);if(!"Monitoring".equals(status))r.put("endedAt",now);save(ctx,rows);}catch(Exception ignored){}return;}}
    public static String time(long ms){return ms>0?TIME.format(Instant.ofEpochMilli(ms)):"";}
    private static String cell(Object value){String s=value==null?"":String.valueOf(value);if(s.matches("^[=+@\\-].*"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    public static String csv(Context ctx){JSONArray rows=entries(ctx);StringBuilder out=new StringBuilder("Record ID,Index,Side,Strike,Expiry,Displayed IST,Signal candle IST,Valid until IST,Reference ask,Stop,Target,Status,Signal state,Last bid,Last observed IST,Ended IST,Delta,Theta,OI,Volume,Spread percent,Chart,Chart score,Option score\r\n");for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;Object[] values={r.optString("id"),r.optString("symbol"),r.optString("side"),r.optDouble("strike"),r.optString("expiry"),time(r.optLong("shownAt")),time(r.optLong("signalAt")),time(r.optLong("validUntil")),r.optDouble("entry"),r.optDouble("stop"),r.optDouble("target"),r.optString("status"),r.optString("signalState"),r.optDouble("lastBid"),time(r.optLong("lastObservedAt")),time(r.optLong("endedAt")),r.optDouble("delta"),r.optDouble("theta"),r.optDouble("oi"),r.optDouble("volume"),r.optDouble("spreadPct"),r.optString("chart"),r.optInt("strength"),r.optDouble("optionScore")};for(int j=0;j<values.length;j++){if(j>0)out.append(',');out.append(cell(values[j]));}out.append("\r\n");}return out.toString();}
}
