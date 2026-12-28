package com.reimagined.winner;

import android.content.Context;
import android.content.SharedPreferences;
import android.speech.tts.TextToSpeech;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Locale;

/** Local Android speech for market-session and confirmed-setup events. */
public final class VoiceAssistant implements TextToSpeech.OnInitListener {
    private static final String PREFS = TradeMonitorService.PREFS;
    private static final String ENABLED = "voice_assistant_enabled";
    private static final String MARKET_DAY = "voice_market_open_day";
    private final Context context;
    private final ArrayDeque<String> queued = new ArrayDeque<>();
    private TextToSpeech engine;
    private boolean ready;

    public VoiceAssistant(Context context) {
        this.context = context.getApplicationContext();
        engine = new TextToSpeech(this.context, this);
    }

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ENABLED, true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ENABLED, enabled).apply();
    }

    public static boolean isMarketSessionOpen() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        int minute = now.getHour() * 60 + now.getMinute();
        return now.getDayOfWeek().getValue() <= 5 && minute >= 555 && minute < 930;
    }

    /** Claims one market-open announcement across the activity and foreground service. */
    public static synchronized boolean claimMarketOpen(Context context) {
        if (!isEnabled(context) || !isMarketSessionOpen()) return false;
        String today = LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (today.equals(prefs.getString(MARKET_DAY, ""))) return false;
        return prefs.edit().putString(MARKET_DAY, today).commit();
    }

    public static synchronized boolean claimChartEvent(Context context,int index,String pattern) {
        if(!isEnabled(context)||pattern==null||index<0||index>2)return false;
        SharedPreferences prefs=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        String key="voice_chart_pattern_"+index,previous=prefs.getString(key,"");
        if(previous.equals(pattern))return false;
        prefs.edit().putString(key,pattern).apply();
        return !previous.isEmpty()&&pattern.toLowerCase(Locale.US).matches(".*(spring|upthrust|break|sweep|bullish|bearish|sos|sow).*");
    }

    public void speak(String message) {
        if (!isEnabled(context) || message == null || message.trim().isEmpty()) return;
        synchronized (this) {
            if (engine == null) return;
            if (ready) speakNow(message.trim());
            else {
                if (queued.size() >= 5) queued.removeFirst();
                queued.addLast(message.trim());
            }
        }
    }

    @Override public synchronized void onInit(int status) {
        if (engine == null || status != TextToSpeech.SUCCESS) return;
        int result = engine.setLanguage(new Locale("en", "IN"));
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) engine.setLanguage(Locale.US);
        engine.setSpeechRate(1.04f);
        engine.setPitch(0.82f);
        ready = true;
        while (!queued.isEmpty()) speakNow(queued.removeFirst());
    }

    private void speakNow(String message) {
        if (engine != null) engine.speak(message, TextToSpeech.QUEUE_ADD, null, "rw-voice-" + System.nanoTime());
    }

    public synchronized void shutdown() {
        queued.clear();
        if (engine != null) {
            engine.stop();
            engine.shutdown();
            engine = null;
        }
    }
}
