package com.reimagined.winner;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Latest published Indian mutual fund NAVs from AMFI. */
public final class MutualNav {
    public static final class Fund {
        public String code,name,date;public double nav;
        Fund(String c,String n,double v,String d){code=c;name=n;nav=v;date=d;}
    }
    private static List<Fund> cached;private static long at;
    public static synchronized List<Fund> all()throws Exception{
        if(cached!=null&&System.currentTimeMillis()-at<1800000)return cached;
        HttpURLConnection c=(HttpURLConnection)new URL("https://portal.amfiindia.com/spages/NAVAll.txt").openConnection();
        c.setConnectTimeout(20000);c.setReadTimeout(20000);c.setRequestProperty("User-Agent","ReimaginedWinner/1.9");
        try{
            if(c.getResponseCode()!=200)throw new IllegalStateException("AMFI NAV HTTP "+c.getResponseCode());
            List<Fund> funds=new ArrayList<>();
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8))){
                int navCol=4,dateCol=5;String line;while((line=reader.readLine())!=null){String[] f=line.split(";",-1);
                    if(f[0].trim().equals("Scheme Code")){for(int j=0;j<f.length;j++){if(f[j].trim().equals("Net Asset Value"))navCol=j;if(f[j].trim().equals("Date"))dateCol=j;}continue;}
                    if(f.length<=Math.max(navCol,dateCol)||!f[0].trim().matches("\\d{5,8}"))continue;
                    try{double nav=Double.parseDouble(f[navCol].trim());StringBuilder name=new StringBuilder();for(int j=3;j<navCol;j++){if(!f[j].trim().isEmpty()){if(name.length()>0)name.append(" - ");name.append(f[j].trim());}}
                        if(nav>0)funds.add(new Fund(f[0].trim(),name.toString(),nav,f[dateCol].trim()));}catch(NumberFormatException ignored){}
                }
            }
            if(funds.isEmpty())throw new IllegalStateException("AMFI returned no NAVs.");
            cached=funds;at=System.currentTimeMillis();return funds;
        }finally{c.disconnect();}
    }
    public static List<Fund> search(String query)throws Exception{
        String[] terms=query.toLowerCase(java.util.Locale.US).trim().split("\\s+");List<Fund> found=new ArrayList<>();
        for(Fund f:all()){String text=(f.code+" "+f.name).toLowerCase(java.util.Locale.US);boolean ok=true;for(String t:terms)if(!text.contains(t))ok=false;
            if(ok){found.add(f);if(found.size()>=40)break;}}
        return found;
    }
}
