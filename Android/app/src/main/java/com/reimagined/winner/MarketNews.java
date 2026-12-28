package com.reimagined.winner;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Google News RSS headlines for fixed market topics. */
public final class MarketNews {
    public static final String[] TOPICS={"Market indices","Stocks","Economic events"};
    public static final class Item {
        public String title="",link="",source="",published="";
    }
    private static final Map<String,Entry> CACHE=new HashMap<>();
    private static final class Entry {long at;List<Item> items;}
    public static synchronized List<Item> fetch(int topic,String symbol) throws Exception {
        if(topic<0||topic>=TOPICS.length)throw new IllegalArgumentException("Unknown topic");
        String clean=symbol==null?"":symbol.trim().toUpperCase(java.util.Locale.US);
        if(!clean.isEmpty()&&!clean.matches("[A-Z0-9.&-]{1,20}"))throw new IllegalArgumentException("Enter a valid stock symbol.");
        String query=topic==0?"Nifty 50 OR Bank Nifty OR Sensex India stock market":topic==1?(clean.isEmpty()?"India NSE stock market earnings":clean+" NSE stock India"):"India financial markets RBI monetary policy earnings economic calendar";
        Entry old=CACHE.get(query);if(old!=null&&System.currentTimeMillis()-old.at<300000)return old.items;
        String address="https://news.google.com/rss/search?q="+URLEncoder.encode(query,"UTF-8")+"&hl=en-IN&gl=IN&ceid=IN:en";
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","ReimaginedWinner/1.9");
        try{
            if(c.getResponseCode()!=200)throw new IllegalStateException("News feed HTTP "+c.getResponseCode());
            List<Item> result=new ArrayList<>();
            try(InputStream in=c.getInputStream()){
                XmlPullParser p=Xml.newPullParser();p.setInput(in,"UTF-8");Item item=null;String field="";
                for(int event=p.getEventType();event!=XmlPullParser.END_DOCUMENT&&result.size()<25;event=p.next()){
                    if(event==XmlPullParser.START_TAG){
                        String name=p.getName();if("item".equals(name))item=new Item();
                        else if(item!=null&&("title".equals(name)||"link".equals(name)||"source".equals(name)||"pubDate".equals(name)))field=name;
                    }else if(event==XmlPullParser.TEXT&&item!=null){
                        String value=p.getText();if("title".equals(field))item.title+=value;else if("link".equals(field))item.link+=value;else if("source".equals(field))item.source+=value;else if("pubDate".equals(field))item.published+=value;
                    }else if(event==XmlPullParser.END_TAG){
                        if("item".equals(p.getName())&&item!=null){
                            if(!item.title.trim().isEmpty()&&item.link.startsWith("https://")){item.title=item.title.trim();result.add(item);}item=null;
                        }field="";
                    }
                }
            }
            Entry entry=new Entry();entry.at=System.currentTimeMillis();entry.items=result;CACHE.put(query,entry);if(CACHE.size()>100)CACHE.clear();return result;
        }finally{c.disconnect();}
    }
}
