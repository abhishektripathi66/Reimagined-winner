package com.reimagined.winner;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;

/** Deduplicates the same trade alert when both the foreground screen and monitor service see it. */
public final class TradeNotifications {
    private TradeNotifications(){}
    public static synchronized boolean claim(Context context,String id){
        SharedPreferences p=context.getSharedPreferences(TradeMonitorService.PREFS,Context.MODE_PRIVATE);String key="alert_claim_"+Base64.encodeToString(id.getBytes(StandardCharsets.UTF_8),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);
        long now=System.currentTimeMillis(),previous=p.getLong(key,0);if(now-previous<24L*60*60*1000)return false;p.edit().putLong(key,now).apply();return true;
    }
}
