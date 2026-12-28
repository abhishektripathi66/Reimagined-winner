package com.reimagined.winner;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-enabled foreground monitor; checks all three India indices and posts local setup notifications. */
public final class TradeMonitorService extends Service {
    public static final String PREFS="rw_settings";
    private static final String CHANNEL="rw_monitor_status";
    private static final int NOTIFICATION_ID=9021;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private volatile boolean running;
    private EnvStore store;
    private NativeApi api;
    private SignalScanner scanner;
    private VoiceAssistant voice;

    @Override public void onCreate(){super.onCreate();store=new EnvStore(this);voice=new VoiceAssistant(this);}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(running)return START_STICKY;
        if(!getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("trade_monitor_enabled",true)){stopSelf();return START_NOT_STICKY;}
        try{api=new NativeApi(store.load());if(!api.hasUpstox()){stopSelf();return START_NOT_STICKY;}scanner=new SignalScanner(api,this);createChannel();Notification n=monitorNotification();if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION_ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(NOTIFICATION_ID,n);running=true;scanCycle();}
        catch(RuntimeException e){stopSelf();return START_NOT_STICKY;}
        return START_STICKY;
    }
    private void scanCycle(){if(!running)return;if(!marketOpen()){handler.postDelayed(this::scanCycle,300000);return;}if(VoiceAssistant.claimMarketOpen(this)&&voice!=null)voice.speak("The Indian market session is open. Monitoring Nifty, Bank Nifty and Sensex for confirmed setups.");worker.execute(()->{TradeJournal.refresh(this,api);for(int i=0;i<NativeApi.INDEX_KEYS.length&&running;i++){try{SignalScanner.Result result=scanner.scan(i);if(voice!=null&&result.closedAt>0&&VoiceAssistant.claimChartEvent(this,i,result.pattern))voice.speak(NativeApi.LABELS[i]+". New chart event. "+result.pattern);if(result.candidate!=null)publishIfNew(result.candidate,i);else noteMissingSetup(i,result.closedAt);}catch(Exception ignored){}}handler.postDelayed(this::scanCycle,60000);});}
    private boolean marketOpen(){LocalDateTime now=LocalDateTime.now(ZoneId.of("Asia/Kolkata"));int minute=now.getHour()*60+now.getMinute();return now.getDayOfWeek().getValue()<=5&&minute>=555&&minute<930;}
    private void publishIfNew(SignalScanner.Candidate c,int index){
        TradeJournal.displayed(this,c);
        String key="active_setup_"+index,id=c.id();android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);String previous=prefs.getString(key,"");prefs.edit().putString(key,id).putLong("active_valid_until_"+index,c.validUntil).remove("active_missing_count_"+index).remove("active_missing_bar_"+index).apply();if(id.equals(previous)||!TradeNotifications.claim(this,id))return;
        String message=c.side+" · strike "+format(c.strike)+" · strength "+c.strength+"/100 · valid until "+OptionBacktester.time(c.validUntil/1000)+" IST";if(voice!=null)voice.speak("New confirmed setup for "+c.label+". "+c.side+" at strike "+format(c.strike)+". Strength "+c.strength+" out of 100. Valid until "+OptionBacktester.time(c.validUntil/1000)+" India time.");
        Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,100+index,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"rw_mobile_trades"):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("New confirmed setup · "+c.label).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(pi).setAutoCancel(true);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(100+index,b.build());
    }
    private void noteMissingSetup(int index,long closedAt){android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);String key="active_setup_"+index,id=p.getString(key,"");if(id.isEmpty())return;long until=p.getLong("active_valid_until_"+index,0);if(until>0&&System.currentTimeMillis()>=until){clearActive(index,"Setup validity ended",closedAt);return;}if(closedAt<=0)return;String barKey="active_missing_bar_"+index,countKey="active_missing_count_"+index;long previous=p.getLong(barKey,0);if(closedAt<=previous)return;int count=previous>0&&closedAt-previous<=90?p.getInt(countKey,0)+1:1;if(count>=2)clearActive(index,"Setup invalidated after two closed candles failed confirmation",closedAt);else p.edit().putLong(barKey,closedAt).putInt(countKey,count).apply();}
    private void clearActive(int index,String reason,long closedAt){android.content.SharedPreferences p=getSharedPreferences(PREFS,MODE_PRIVATE);String id=p.getString("active_setup_"+index,"");p.edit().remove("active_setup_"+index).remove("active_valid_until_"+index).remove("active_missing_count_"+index).remove("active_missing_bar_"+index).apply();if(id.isEmpty())return;TradeJournal.ended(this,id,reason+" · outcome unknown");String body="The "+NativeApi.LABELS[index]+" setup is no longer active. If you entered, review your exit plan. No order was placed.";String claim="setup-exit-"+id+"-"+closedAt;if(TradeNotifications.claim(this,claim)){if(voice!=null)voice.speak(reason+". "+body);Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,200+index,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"rw_mobile_trades"):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(reason+" · "+NativeApi.LABELS[index]).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pi).setAutoCancel(true);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(200+index,b.build());}}
    private String format(double n){return String.format(java.util.Locale.US,"%.0f",n);}
    private Notification monitorNotification(){Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,9021,open,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);return b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Trade monitor is active").setContentText("Checking NIFTY, BANK NIFTY and SENSEX during market hours").setContentIntent(pi).setOngoing(true).build();}
    @Override public void onTimeout(int startId,int foregroundServiceType){
        running=false;handler.removeCallbacksAndMessages(null);Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Trade monitor paused by Android").setContentText("Reopen Reimagined Winner to resume background checks.").setAutoCancel(true);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(NOTIFICATION_ID+1,b.build());stopSelf(startId);
    }
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationManager m=getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel(CHANNEL,"Background trade monitor",NotificationManager.IMPORTANCE_LOW));m.createNotificationChannel(new NotificationChannel("rw_mobile_trades","Trade setup alerts",NotificationManager.IMPORTANCE_HIGH));}}
    @Override public void onDestroy(){running=false;handler.removeCallbacksAndMessages(null);worker.shutdownNow();if(voice!=null)voice.shutdown();super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
