package com.reimagined.winner;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Insets;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowInsets;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.text.InputType;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONArray;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;

public class MainActivity extends Activity {
    private static final int PICK_ENV=41, REQ_NOTIFICATIONS=42, PICK_PORTFOLIO=43, EXPORT_JOURNAL=44;
    private static final String CHANNEL="rw_mobile_trades";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newFixedThreadPool(4);
    private EnvStore envStore; private Map<String,String> env; private NativeApi api; private SignalScanner scanner;
    private LinearLayout root,toolbar,nav,body; private ScrollView scroll; private TextView topStatus,homeQuoteStatus;private EditText aiInput;private TextView[] homePriceViews,homeChangeViews,validityTexts;
    private final java.util.ArrayList<Double>[] quoteHistory=new java.util.ArrayList[]{new java.util.ArrayList<>(),new java.util.ArrayList<>(),new java.util.ArrayList<>()};
    private final View[] homeSparks=new View[3];private int cardIndex=0;
    private String tab="Home"; private boolean light=false,foreground=false,scanBusy=false,priceBusy=false;
    private static final String[] CONFIG_KEYS={"AI_PROVIDER","GEMINI_API_KEY","GEMINI_MODEL","GEMINI_FALLBACK_MODEL","ANTHROPIC_API_KEY","ANTHROPIC_MODEL","OPENAI_API_KEY","OPENAI_MODEL","GOOGLE_CLIENT_ID","GOOGLE_CLIENT_SECRET","GOOGLE_REDIRECT_URI","UPSTOX_CLIENT_ID","UPSTOX_CLIENT_SECRET","UPSTOX_REDIRECT_URI","UPSTOX_ACCESS_TOKEN","UPSTOX_ANALYTICS_TOKEN","DHAN_CLIENT_ID","DHAN_ACCESS_TOKEN","DHAN_API_KEY","GROWW_CLIENT_ID","GROWW_API_KEY","GROWW_ACCESS_TOKEN","ZERODHA_CLIENT_ID","ZERODHA_API_KEY","ZERODHA_ACCESS_TOKEN","ANGELONE_CLIENT_ID","ANGELONE_API_KEY","ANGELONE_ACCESS_TOKEN","FYERS_CLIENT_ID","FYERS_APP_ID","FYERS_ACCESS_TOKEN","ALICEBLUE_CLIENT_ID","ALICEBLUE_API_KEY","ALICEBLUE_ACCESS_TOKEN","ICICIDIRECT_CLIENT_ID","ICICIDIRECT_API_KEY","ICICIDIRECT_ACCESS_TOKEN","KOTAKNEO_CLIENT_ID","KOTAKNEO_API_KEY","KOTAKNEO_ACCESS_TOKEN"};
    private boolean editingConfig=false,portfolioBusy=false,aiBusy=false,globalBusy=false,stockScanBusy=false;private final Map<String,PortfolioResearch.Result> stockScanResults=new LinkedHashMap<>();private final Map<String,String> stockScanErrors=new LinkedHashMap<>();private final Map<String,EditText> configValueInputs=new LinkedHashMap<>();private final List<Holding> holdings=new ArrayList<>();private final Map<String,PortfolioResearch.Result> portfolioResults=new HashMap<>();private final Map<String,String> portfolioErrors=new HashMap<>();private final List<String> growthCandidates=new ArrayList<>();private final List<GlobalMarketScanner.Result> globalResults=new ArrayList<>();private GlobalMarketScanner globalScanner;private int selectedMarket=0;private String googleUserName="",googleUserEmail="";
    private final List<ChatMessage> chatHistory=new ArrayList<>();private String selectedAiProvider="Gemini";
    private int selectedIndex=0; private boolean scanAllIndices=true; private SignalScanner.Candidate current; private final SignalScanner.Candidate[] activeByIndex=new SignalScanner.Candidate[3],watchByIndex=new SignalScanner.Candidate[3];private final long[] lastScannedClosedBars=new long[3];private final int[] invalidBars=new int[3];private final String[] lastAlertIds={"","",""};
    private final Map<Integer,List<NativeApi.Bar>> chartByIndex=new HashMap<>();
    private boolean chartBusy=false,newsBusy=false;
    private int chartRemaining=0;
    private long chartAttempt=0,newsAttempt=0,lastQuoteAttempt=0;
    private static final long CHART_REFRESH_MS=15000;
    private final CandleChart[] chartViews=new CandleChart[3];
    private final TextView[] chartStatuses=new TextView[3],chartPrices=new TextView[3];
    private final long[] chartChecked=new long[3],quoteChecked=new long[3];
    private final String[] chartErrors={"","",""};
    private final NativeApi.Bar[] formingBars=new NativeApi.Bar[3];
    private int newsTopic=0;
    private String newsSymbol="",newsStatus="Open a topic to load headlines.";
    private final Map<String,List<MarketNews.Item>> newsRows=new HashMap<>();
    private final Map<String,Boolean> newsSeen=new HashMap<>();
    private final String[] lastVoicePattern={"","",""};
    private final Map<Integer,MarketInsights.Snapshot> insightsByIndex=new HashMap<>();
    private boolean backtestBusy=false;private OptionBacktester.Result backtestResult;private String backtestError="";
    private int portfolioAsset=0;
    private static final String[] ASSET_TYPES={"Indian stocks","US stocks","Mutual funds","Bonds"};
    private String lastPortfolioImportSummary="No statement imported yet.";
    private String scannerMessage="No scan has completed yet. Tap Scan now to check the latest closed candles.";
    private String priceRefreshError="";private long lastPriceRefreshAt=0,lastAutomaticScanAt=0;
    private final double[] price={0,0,0},change={0,0,0}; private final boolean[] priceAvailable={false,false,false},changeAvailable={false,false,false};
    private Runnable refreshLoop,clockLoop;
    private VoiceAssistant voiceAssistant;

    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);envStore=new EnvStore(this);env=envStore.load();api=new NativeApi(env);scanner=new SignalScanner(api,this);globalScanner=new GlobalMarketScanner(api);voiceAssistant=new VoiceAssistant(this);light=getPreferences(0).getBoolean("light",true);googleUserName=getPreferences(0).getString("google_name","");googleUserEmail=getPreferences(0).getString("google_email","");loadHoldings();loadAiChatHistory();createNotificationChannel();requestNotificationPermission();getWindow().setStatusBarColor(colorBg());getWindow().setNavigationBarColor(colorBg());render();}
    @Override protected void onResume(){super.onResume();foreground=true;chartAttempt=0;lastQuoteAttempt=0;scheduleRefresh(200);scheduleClock();ensureTradeMonitor();}
    @Override protected void onPause(){foreground=false;handler.removeCallbacks(refreshLoop);handler.removeCallbacks(clockLoop);super.onPause();}
    @Override protected void onDestroy(){if(voiceAssistant!=null)voiceAssistant.shutdown();io.shutdownNow();super.onDestroy();}

    private void render(){
        cardIndex=0;
        java.util.Arrays.fill(chartViews,null);java.util.Arrays.fill(chartStatuses,null);java.util.Arrays.fill(chartPrices,null);
        validityTexts=new TextView[3];homeQuoteStatus=null;homePriceViews=null;homeChangeViews=null;
        aiInput=null;
        configureSystemBars();
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackground(background(new int[]{colorBg(),colorBgEnd()},0));
        root.setOnApplyWindowInsetsListener((view,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());Insets ime=insets.getInsets(WindowInsets.Type.ime());
                view.setPadding(safe.left,safe.top,safe.right,Math.max(safe.bottom,ime.bottom));if(aiInput!=null&&insets.isVisible(WindowInsets.Type.ime()))ensureInputVisible(aiInput);
            }else{
                view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setPadding(dp(16),dp(9),dp(12),dp(9));toolbar.setBackground(background(new int[]{Color.rgb(20,66,86),Color.rgb(48,46,106)},0));toolbar.setElevation(dp(2));
        ImageView brandIcon=new ImageView(this);brandIcon.setImageResource(R.mipmap.ic_launcher);toolbar.addView(brandIcon,new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setOrientation(LinearLayout.VERTICAL);brand.setPadding(dp(10),0,0,0);TextView brandName=text("REIMAGINED WINNER",15,Color.WHITE);brandName.setTypeface(null,Typeface.BOLD);TextView brandSub=text("NSE / BSE  ·  GLOBAL RESEARCH",9,Color.rgb(105,239,207));brandSub.setTypeface(null,Typeface.BOLD);brand.addView(brandName);brand.addView(brandSub);toolbar.addView(brand,new LinearLayout.LayoutParams(0,dp(44),1));
        Button google=button(googleUserName.isEmpty()?"G":"✓",false);google.setTextSize(14);google.setOnClickListener(v->signInGoogle());toolbar.addView(google,new LinearLayout.LayoutParams(dp(42),dp(40)));Button mode=button(light?"☾ Dark":"☼ Light",false);mode.setOnClickListener(v->{light=!light;getPreferences(0).edit().putBoolean("light",light).apply();render();});toolbar.addView(mode);root.addView(toolbar);
        topStatus=text("",11,colorMuted());topStatus.setPadding(dp(16),dp(8),dp(16),dp(8));topStatus.setBackground(background(new int[]{colorPanelTop(),colorPanel()},dp(12)));root.addView(topStatus);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(14),dp(8),dp(14),dp(20));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setPadding(dp(5),dp(5),dp(5),dp(5));nav.setBackground(background(new int[]{colorPanelTop(),colorPanel()},0));nav.setElevation(dp(5));String[] items={"Home","Signals","Screener","Portfolio","AI","Settings"};
        for(String item:items){boolean selected=item.equals(tab)||("Journal".equals(tab)&&item.equals("Signals"))||("News".equals(tab)&&item.equals("Home"));LinearLayout b=new LinearLayout(this);b.setOrientation(LinearLayout.VERTICAL);b.setGravity(Gravity.CENTER);b.setContentDescription(item);b.setSelected(selected);if(selected)b.setBackground(paletteSurface(navAccent(item),dp(10)));b.addView(new NavIcon(item,selected),new LinearLayout.LayoutParams(dp(22),dp(22)));TextView label=text(item,10,selected?navAccent(item):colorMuted());label.setGravity(Gravity.CENTER);if(selected)label.setTypeface(null,Typeface.BOLD);b.addView(label);b.setOnClickListener(v->{tab=item;editingConfig=false;render();if("Home".equals(item))refreshPrices();});nav.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));}root.addView(nav);
        setContentView(root);updateTopStatus();
        if("Home".equals(tab))renderHome();else if("Signals".equals(tab))renderSignals();else if("News".equals(tab))renderNews();else if("Journal".equals(tab))renderJournal();else if("Screener".equals(tab))renderScreener();else if("Portfolio".equals(tab))renderPortfolio();else if("AI".equals(tab))renderAi();else if(editingConfig)renderConfigEditor();else renderSettings();
    }

    private void renderJournal(){
        title("Trade journal","Recent displayed strikes · observed bid prices in IST");
        LinearLayout actions=card();Button back=button("Back to signals",false);back.setOnClickListener(v->{tab="Signals";render();});actions.addView(back);
        Button export=button("Export Excel-compatible CSV",true);export.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/csv");i.putExtra(Intent.EXTRA_TITLE,"Reimagined-Winner-trades.csv");startActivityForResult(i,EXPORT_JOURNAL);});actions.addView(export);
        actions.addView(text("Target and stop observations use sampled bid quotes. Missing quotes or a window ending leave the outcome unknown. Records describe recommendations, with actual fills and costs excluded.",12,colorMuted()));body.addView(actions,spaceBottom());
        JSONArray rows=TradeJournal.entries(this);if(rows.length()==0){LinearLayout empty=card();empty.addView(text("No recorded setups yet",17,colorText()));empty.addView(text("Confirmed setups will appear here when displayed or sent by the background monitor.",13,colorMuted()));body.addView(empty);return;}
        int targets=0,stops=0,unknown=0,monitoring=0;for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;String status=r.optString("status");if(status.equals("Target observed"))targets++;else if(status.equals("Stop observed"))stops++;else if(status.equals("Monitoring"))monitoring++;else unknown++;}
        LinearLayout recap=card();recap.addView(text("Journal recap",16,colorText()));recap.addView(text("Target observed "+targets+" · stop observed "+stops+" · monitoring "+monitoring+" · unknown "+unknown,12,colorMuted()));recap.addView(text("Counts reflect sampled quotes, with gaps possible.",11,colorMuted()));body.addView(recap,spaceBottom());
        for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;LinearLayout c=card();String status=r.optString("status");int color=status.contains("Target")?Color.rgb(0,204,145):status.contains("Stop")?Color.rgb(246,84,103):Color.rgb(245,171,66);
            c.addView(text(r.optString("symbol")+" · "+r.optString("side")+" "+format(r.optDouble("strike")),17,colorText()));c.addView(text(status,13,color));c.addView(text("Expiry "+r.optString("expiry")+" · shown "+TradeJournal.time(r.optLong("shownAt"))+" IST",11,colorMuted()));
            c.addView(text("Signal "+TradeJournal.time(r.optLong("signalAt"))+" · valid until "+TradeJournal.time(r.optLong("validUntil")),11,colorMuted()));
            if(!r.optString("signalState").isEmpty())c.addView(text(r.optString("signalState"),11,colorMuted()));
            c.addView(text("Ask "+rupee(r.optDouble("entry"))+" · stop "+rupee(r.optDouble("stop"))+" · target "+rupee(r.optDouble("target"))+" · last bid "+rupee(r.optDouble("lastBid")),12,colorText()));
            c.addView(text("OI "+format(r.optDouble("oi"))+" · volume "+format(r.optDouble("volume"))+" · delta "+String.format(Locale.US,"%.2f",r.optDouble("delta"))+" · theta "+String.format(Locale.US,"%.3f",r.optDouble("theta")),11,colorMuted()));
            c.addView(text("Chart "+r.optString("chart")+" · score "+r.optInt("strength")+"/100 · last quote "+TradeJournal.time(r.optLong("lastObservedAt")),11,colorMuted()));
            JSONArray points=r.optJSONArray("points");if(points!=null&&points.length()>1)c.addView(new JournalChart(points,r.optDouble("stop"),r.optDouble("target"),color),new LinearLayout.LayoutParams(-1,dp(90)));
            body.addView(c,spaceBottom());
        }
    }
    private final class JournalChart extends View{
        private final JSONArray points;private final double stop,target;private final int color;
        JournalChart(JSONArray p,double s,double t,int c){super(MainActivity.this);points=p;stop=s;target=t;color=c;}
        @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);double lo=stop,hi=target;for(int i=0;i<points.length();i++){JSONArray p=points.optJSONArray(i);if(p!=null){lo=Math.min(lo,p.optDouble(1));hi=Math.max(hi,p.optDouble(1));}}if(hi<=lo)return;float h=getHeight()-dp(12),w=getWidth()-dp(12),pad=dp(6);paint.setColor(colorMuted());paint.setStrokeWidth(dp(1));canvas.drawLine(pad,pad,pad+w,pad,paint);canvas.drawLine(pad,pad+h,pad+w,pad+h,paint);android.graphics.Path path=new android.graphics.Path();long first=points.optJSONArray(0).optLong(0),last=points.optJSONArray(points.length()-1).optLong(0);for(int i=0;i<points.length();i++){JSONArray p=points.optJSONArray(i);if(p==null)continue;float x=pad+w*(p.optLong(0)-first)/Math.max(1,last-first),y=pad+h*(float)((hi-p.optDouble(1))/(hi-lo));if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}paint.setColor(color);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(2));canvas.drawPath(path,paint);}
    }

    private final class NavIcon extends View {
        private final String item;private final boolean selected;
        NavIcon(String item,boolean selected){super(MainActivity.this);this.item=item;this.selected=selected;}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            p.setColor(selected?navAccent(item):colorMuted());p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            canvas.save();canvas.scale(getWidth()/24f,getHeight()/24f);android.graphics.Path path=new android.graphics.Path();
            switch(item){
                case "Home":path.moveTo(3,11);path.lineTo(12,3);path.lineTo(21,11);path.moveTo(6,10);path.lineTo(6,21);path.lineTo(18,21);path.lineTo(18,10);path.moveTo(10,21);path.lineTo(10,15);path.lineTo(14,15);path.lineTo(14,21);break;
                case "Signals":path.moveTo(2,13);path.lineTo(7,13);path.lineTo(10,5);path.lineTo(14,19);path.lineTo(17,11);path.lineTo(22,11);break;
                case "Screener":path.moveTo(3,19);path.lineTo(21,19);path.moveTo(5,16);path.lineTo(5,11);path.moveTo(11,16);path.lineTo(11,7);path.moveTo(17,16);path.lineTo(17,3);break;
                case "Portfolio":canvas.drawRoundRect(3,8,21,20,2,2,p);path.moveTo(8,8);path.lineTo(8,5);path.lineTo(16,5);path.lineTo(16,8);break;
                case "AI":path.moveTo(12,2);path.lineTo(15,9);path.lineTo(22,12);path.lineTo(15,15);path.lineTo(12,22);path.lineTo(9,15);path.lineTo(2,12);path.lineTo(9,9);path.close();break;
                default:canvas.drawCircle(12,12,7,p);canvas.drawCircle(12,12,2.5f,p);for(int i=0;i<8;i++){canvas.drawLine(12,2,12,5,p);canvas.rotate(45,12,12);}break;
            }canvas.drawPath(path,p);canvas.restore();
        }
    }
    private final class Sparkline extends View{
        private final int index;
        Sparkline(int index){super(MainActivity.this);this.index=index;setContentDescription("Recent observed "+NativeApi.LABELS[index]+" prices");}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            java.util.ArrayList<Double> values; synchronized(quoteHistory[index]){values=new java.util.ArrayList<>(quoteHistory[index]);}int n=values.size();if(n<2)return;
            double lo=java.util.Collections.min(values),hi=java.util.Collections.max(values);if(hi<=lo)return;
            float w=getWidth()-dp(8),h=getHeight()-dp(8),pad=dp(4);
            android.graphics.Path line=new android.graphics.Path();
            for(int i=0;i<n;i++){float x=pad+w*i/(n-1),y=pad+h*(float)((hi-values.get(i))/(hi-lo));if(i==0)line.moveTo(x,y);else line.lineTo(x,y);}
            int col=values.get(n-1)>=values.get(0)?Color.rgb(57,203,146):Color.rgb(250,105,111);
            android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);p.setColor(col);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setStrokeJoin(android.graphics.Paint.Join.ROUND);canvas.drawPath(line,p);
        }
    }
    private final class CandleChart extends View {
        private List<NativeApi.Bar> bars;
        CandleChart(List<NativeApi.Bar> bars){super(MainActivity.this);this.bars=bars;setContentDescription("One-minute index candles");}
        void setBars(List<NativeApi.Bar> value){bars=value;invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);if(bars.isEmpty())return;
            double low=Double.MAX_VALUE,high=-Double.MAX_VALUE;for(NativeApi.Bar b:bars){low=Math.min(low,b.low);high=Math.max(high,b.high);}if(high<=low){high+=Math.max(0.05,high*0.00001);low-=Math.max(0.05,low*0.00001);}
            float pad=dp(8),h=getHeight()-2*pad,step=(getWidth()-2*pad)/bars.size();
            android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);p.setColor(colorMuted());p.setAlpha(75);p.setStrokeWidth(1);
            for(int i=0;i<=4;i++){float y=pad+h*i/4;canvas.drawLine(pad,y,getWidth()-pad,y,p);}
            for(int i=0;i<bars.size();i++){NativeApi.Bar b=bars.get(i);float x=pad+step*(i+.5f),o=pad+h*(float)((high-b.open)/(high-low)),c=pad+h*(float)((high-b.close)/(high-low)),top=pad+h*(float)((high-b.high)/(high-low)),bottom=pad+h*(float)((high-b.low)/(high-low));p.setColor(b.close>=b.open?Color.rgb(0,190,137):Color.rgb(243,78,96));p.setStrokeWidth(dp(1));canvas.drawLine(x,top,x,bottom,p);canvas.drawRect(x-step*.29f,Math.min(o,c),x+step*.29f,Math.max(Math.min(o,c)+1,Math.max(o,c)),p);}
        }
    }

    private int navAccent(String item){
        if("Home".equals(item))return light?Color.rgb(0,118,115):Color.rgb(71,225,198);
        if("Signals".equals(item))return light?Color.rgb(35,91,189):Color.rgb(112,176,255);
        if("Screener".equals(item))return light?Color.rgb(113,65,185):Color.rgb(190,151,255);
        if("Portfolio".equals(item))return light?Color.rgb(153,87,15):Color.rgb(255,192,105);
        if("AI".equals(item))return light?Color.rgb(135,57,162):Color.rgb(232,147,255);
        return light?Color.rgb(45,92,147):Color.rgb(126,188,255);
    }
    private int quoteAccent(int i){return navAccent(i==0?"Home":i==1?"Signals":"Screener");}
    private int tintColor(int color,int alpha){return Color.argb(alpha,Color.red(color),Color.green(color),Color.blue(color));}
    private int mixColor(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    private android.graphics.drawable.GradientDrawable paletteSurface(int accent,int radius){
        int start=mixColor(colorPanelTop(),accent,light?.12f:.20f);
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{start,colorPanel()});
        d.setCornerRadius(radius);d.setStroke(dp(1),mixColor(light?Color.rgb(210,224,235):Color.rgb(49,69,82),accent,.32f));return d;
    }
    private void renderMarketHero(){
        LinearLayout hero=new LinearLayout(this);hero.setGravity(Gravity.CENTER_VERTICAL);hero.setPadding(dp(16),dp(16),dp(8),dp(16));
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            light?new int[]{Color.rgb(205,248,236),Color.rgb(207,228,255),Color.rgb(235,219,255)}:new int[]{Color.rgb(15,79,86),Color.rgb(38,73,128),Color.rgb(83,51,121)});
        bg.setCornerRadius(dp(18));bg.setStroke(dp(1),light?Color.rgb(155,205,223):Color.rgb(70,115,155));hero.setBackground(bg);hero.setElevation(dp(3));
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);
        TextView kicker=text("●  MARKET TERMINAL",10,light?Color.rgb(0,102,100):Color.rgb(123,255,218));kicker.setTypeface(null,Typeface.BOLD);kicker.setLetterSpacing(.09f);copy.addView(kicker);
        TextView heading=text("Market overview",24,light?Color.rgb(21,45,73):Color.WHITE);heading.setTypeface(null,Typeface.BOLD);copy.addView(heading);
        copy.addView(text("Live quotes and setup status",12,light?Color.rgb(48,78,105):Color.rgb(216,232,255)));
        hero.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
        android.widget.FrameLayout artwork=new android.widget.FrameLayout(this);
        artwork.addView(new HeroOrbits(),new android.widget.FrameLayout.LayoutParams(-1,-1));
        ImageView bull=new ImageView(this);bull.setImageResource(R.drawable.rw_bull_logo);bull.setScaleType(ImageView.ScaleType.FIT_CENTER);
        android.widget.FrameLayout.LayoutParams artLp=new android.widget.FrameLayout.LayoutParams(dp(62),dp(62),Gravity.CENTER);
        artwork.addView(bull,artLp);artwork.setContentDescription("Reimagined Winner bull and chart");
        hero.addView(artwork,new LinearLayout.LayoutParams(dp(82),dp(82)));
        body.addView(hero,spaceBottom());
    }
    private final class HeroOrbits extends View{
        HeroOrbits(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(android.graphics.Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f,r=Math.min(x,y)*.82f;
            android.graphics.Paint p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(dp(1.5f));p.setColor(tintColor(light?Color.rgb(30,112,178):Color.rgb(158,208,255),130));
            c.drawCircle(x,y,r,p);c.drawCircle(x,y,r*.72f,p);c.drawCircle(x,y,r*.43f,p);
            p.setStrokeWidth(dp(3));p.setColor(light?Color.rgb(0,143,125):Color.rgb(90,239,200));c.drawArc(x-r,y-r,x+r,y+r,195,94,false,p);
            p.setStyle(android.graphics.Paint.Style.FILL);p.setColor(light?Color.rgb(120,75,205):Color.rgb(221,167,255));c.drawCircle(x+r*.7f,y-r*.7f,dp(3),p);
            p.setColor(light?Color.rgb(0,125,118):Color.rgb(90,239,200));c.drawCircle(x,y,dp(3),p);
        }
    }
    private void renderHome(){
        renderMarketHero();
        homePriceViews=new TextView[3];homeChangeViews=new TextView[3];
        LinearLayout quotes=new LinearLayout(this);quotes.setBaselineAligned(false);
        for(int i=0;i<3;i++){
            LinearLayout c=card();c.setElevation(dp(2));c.setPadding(dp(8),dp(10),dp(8),dp(10));c.setBackground(paletteSurface(quoteAccent(i),dp(12)));
            TextView name=text(NativeApi.LABELS[i],10,quoteAccent(i));name.setTypeface(null,Typeface.BOLD);c.addView(name);
            homeSparks[i]=new Sparkline(i);c.addView(homeSparks[i],new LinearLayout.LayoutParams(-1,dp(40)));
            int col=priceAvailable[i]&&changeAvailable[i]?priceColor(change[i]):colorText();
            TextView value=text(priceAvailable[i]?compactRupee(price[i]):"—",15,col);value.setTypeface(null,Typeface.BOLD);
            TextView pct=text(priceAvailable[i]?(changeAvailable[i]?signed(change[i])+"%":"Change unavailable"):"Awaiting quote",10,priceAvailable[i]&&changeAvailable[i]?col:colorMuted());
            homePriceViews[i]=value;homeChangeViews[i]=pct;c.addView(value);c.addView(pct);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(6);quotes.addView(c,lp);
        }body.addView(quotes,spaceBottom());
        homeQuoteStatus=text(homeQuoteStatusText(),10,colorMuted());homeQuoteStatus.setPadding(dp(3),0,dp(3),dp(8));body.addView(homeQuoteStatus);
        LinearLayout summary=card();summary.setBackground(paletteSurface(navAccent("Home"),dp(14)));
        TextView tag=text("SIGNAL STATUS",10,colorAccent());tag.setTypeface(null,Typeface.BOLD);tag.setLetterSpacing(.1f);summary.addView(tag);
        TextView signal=text(current==null?"No active confirmed setup":current.side+" · "+current.label+" "+format(current.strike),18,colorText());signal.setTypeface(null,Typeface.BOLD);summary.addView(signal);
        summary.addView(text(current==null?"Waiting for aligned closed candles and liquidity checks.":"Valid until "+when(current.validUntil),12,colorMuted()));
        Button scan=button("Scan market",true);scan.setOnClickListener(v->{refreshPrices();runScan(true);});summary.addView(scan);body.addView(summary,spaceBottom());
        LinearLayout row=new LinearLayout(this);Button signals=button("Open signals",false);signals.setOnClickListener(v->{tab="Signals";render();});row.addView(signals,new LinearLayout.LayoutParams(0,dp(48),1));
        Button settings=button("Configuration",false);settings.setOnClickListener(v->{tab="Settings";render();});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);lp.leftMargin=dp(8);row.addView(settings,lp);body.addView(row);
        Button news=button("News & market events",false);news.setOnClickListener(v->{tab="News";render();loadNews(true);});body.addView(news,spaceBottom());
    }
    private String compactRupee(double n){return "₹"+NumberFormat.getNumberInstance(new Locale("en","IN")).format(Math.round(n*100)/100.0);}
    private static final int PICK_RESEARCH_FEED=7714;
    private ResearchEngine.Context researchByIndex[]=new ResearchEngine.Context[3];
    private void renderSignals(){
        title(selectedMarket==0?(scanAllIndices?"Best confirmed option setups":"Confirmed option setups"):GlobalMarketScanner.MARKETS[selectedMarket]+" research",selectedMarket==0?"BUY CE / BUY PE · ranked across confirmed index setups · no Android orders":"Completed daily-candle analysis · multi-signal and Turtle Soup review · research only");
        LinearLayout controls=card();controls.addView(text("MARKET",11,colorMuted()));Spinner markets=new Spinner(this);markets.setAdapter(spinnerAdapter(GlobalMarketScanner.MARKETS));markets.setSelection(selectedMarket);markets.setBackground(round(colorPanel(),dp(9)));markets.setPopupBackgroundDrawable(round(colorPanelTop(),dp(9)));markets.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){if(selectedMarket!=position){selectedMarket=position;globalResults.clear();globalBusy=false;render();}}public void onNothingSelected(android.widget.AdapterView<?> p){}});controls.addView(markets);body.addView(controls,spaceBottom());
        if(selectedMarket>0){renderGlobalSignals();return;}
        controls=card();controls.addView(text("FIND BEST ACROSS",11,colorMuted()));Spinner spinner=new Spinner(this);String[] indexChoices={"All 3 indices",NativeApi.LABELS[0],NativeApi.LABELS[1],NativeApi.LABELS[2]};spinner.setAdapter(spinnerAdapter(indexChoices));spinner.setSelection(scanAllIndices?0:selectedIndex+1);spinner.setBackground(round(colorPanel(),dp(9)));spinner.setPopupBackgroundDrawable(round(colorPanelTop(),dp(9)));spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){boolean all=position==0;int index=all?selectedIndex:position-1;if(scanAllIndices!=all||selectedIndex!=index){scanAllIndices=all;selectedIndex=index;backtestResult=null;backtestError="";render();if(selectedMarket==0)runScan(false);}}public void onNothingSelected(android.widget.AdapterView<?> p){}});controls.addView(spinner);LinearLayout scanActions=new LinearLayout(this);Button scan=button(scanBusy?"Scanning…":scanAllIndices?"Scan all 3":"Scan selected",true);scan.setEnabled(!scanBusy);scan.setOnClickListener(v->runScan(true));scanActions.addView(scan,new LinearLayout.LayoutParams(0,dp(48),1));Button backtest=button(backtestBusy?"Loading replay…":"📉 Backtest "+NativeApi.SYMBOLS[selectedIndex]+" 30 days",false);backtest.setEnabled(!backtestBusy);backtest.setOnClickListener(v->runOptionBacktest());LinearLayout.LayoutParams backtestLp=new LinearLayout.LayoutParams(0,dp(48),1);backtestLp.leftMargin=dp(8);scanActions.addView(backtest,backtestLp);controls.addView(scanActions);body.addView(controls,spaceBottom());
        LinearLayout journal=card();journal.addView(text("Recent strikes & trade history",16,colorText()));journal.addView(text("Review displayed setups, observed bid prices and outcomes. Monitoring requires an active app or background monitor.",12,colorMuted()));Button history=button("Open trade journal",true);history.setOnClickListener(v->{tab="Journal";render();});journal.addView(history);body.addView(journal,spaceBottom());
        LinearLayout status=card();status.addView(text("LATEST SCAN",11,colorMuted()));status.addView(text(scanBusy?"Checking completed candles and major constituents…":scannerMessage,14,colorText()));status.addView(text(api.hasUpstox()?"Market-data source: Upstox direct HTTPS · automatic confirmation scan about once a minute":"Waiting for Upstox token in imported environment",12,colorMuted()));body.addView(status,spaceBottom());
        int chartIndex=selectedIndex;if(scanAllIndices&&current!=null)chartIndex=current.index;
        for(int i=0;i<3;i++){
            LinearLayout chart=card();chart.addView(text(NativeApi.LABELS[i]+" · completed 1-minute candles",14,colorText()));
            chartPrices[i]=text("Awaiting quote",16,colorText());chart.addView(chartPrices[i]);
            chartViews[i]=new CandleChart(new ArrayList<>());chart.addView(chartViews[i],new LinearLayout.LayoutParams(-1,dp(150)));
            chartStatuses[i]=text("",11,colorMuted());chart.addView(chartStatuses[i]);paintIndexChart(i);
            body.addView(chart,spaceBottom());
        }
        Button refreshCharts=button("Refresh all index charts",false);refreshCharts.setOnClickListener(v->loadIndexCharts(true));body.addView(refreshCharts,spaceBottom());
        if(api.hasUpstox())loadIndexCharts(false);
        MarketInsights.Snapshot insight=insightsByIndex.get(chartIndex);if(insight!=null)renderInsights(chartIndex,insight);
        ResearchEngine.Context research=researchByIndex[chartIndex];
        LinearLayout extra=card();extra.addView(text("Advanced market research",16,colorText()));
        if(research!=null){
            extra.addView(text("Signed gamma proxy "+metric(research.net)+" · flip "+metric(research.flip)+" · hedge sensitivity ±25 "+metric(research.hedge25),12,colorText()));
            extra.addView(text("Futures basis "+metric(research.basis)+" · synthetic "+metric(research.synthetic)+" · ATM OI concentration "+metric(research.callAtmPct)+"% / "+metric(research.putAtmPct)+"%",12,colorText()));
extra.addView(text("25-delta skew "+metric(research.skew25)+" · OI writer-bias proxy "+metric(research.writerBias)+" · spurts "+research.oiSpurts,12,colorMuted()));
if(research.nearestGreeks!=null){ResearchEngine.Greeks g=research.nearestGreeks;extra.addView(text("Nearest-strike vanna "+metric(g.vanna)+" · charm/day "+metric(g.charm)+" · volga "+metric(g.volga)+" · speed "+metric(g.speed),12,colorMuted()));}
            extra.addView(text("30-minute framing "+research.framing+" · "+research.dayType+" · "+research.acceptance,12,colorMuted()));
            extra.addView(text("Opening type "+research.openType,12,colorMuted()));
            extra.addView(text("Candle VWAP estimate "+metric(research.vwap)+" · volume POC estimate "+metric(research.volumePoc),12,colorMuted()));
            extra.addView(text("Futures depth imbalance "+metric(research.depthImbalance)+" · VIX "+metric(research.vix>0?research.vix:null),12,colorMuted()));
            extra.addView(text("Observed flow "+research.flow+" · footprint POC "+metric(research.footprintPoc)+" · memory "+research.memory,12,colorText()));
            extra.addView(text("Signed gamma and candle profiles are estimates. Full OBAS requires observed flow, depth and VIX.",11,colorMuted()));
        }else extra.addView(text("Waiting for an option chain.",12,colorMuted()));
        Button importFlow=button("Import observed footprint JSON",false);importFlow.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_RESEARCH_FEED);});extra.addView(importFlow);body.addView(extra,spaceBottom());
        int activeCount=0;if(scanAllIndices){for(SignalScanner.Candidate candidate:activeByIndex)if(candidate!=null){if(candidate.validUntil<=System.currentTimeMillis())expireSetup(candidate.index,"Setup validity ended");else{renderCandidate(candidate);activeCount++;}}}else{SignalScanner.Candidate candidate=activeByIndex[selectedIndex];if(candidate!=null){if(candidate.validUntil<=System.currentTimeMillis())expireSetup(candidate.index,"Setup validity ended");else{renderCandidate(candidate);activeCount=1;}}}
        int watchCount=0;for(int i=0;i<watchByIndex.length;i++){if(!scanAllIndices&&i!=selectedIndex)continue;SignalScanner.Candidate watch=watchByIndex[i],active=activeByIndex[i];if(watch==null||watch.validUntil<=System.currentTimeMillis()||System.currentTimeMillis()-watch.closedBarTime>180000||(active!=null&&active.id().equals(watch.id())))continue;renderWatchCandidate(watch);watchCount++;}
        if(activeCount==0&&watchCount==0){LinearLayout empty=card();empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(28),dp(18),dp(28));empty.addView(text("No confirmed trade right now",18,colorText()));empty.addView(text("The scanner still shows near-qualified contracts in the watchlist when chart direction is forming or option-chain metrics need improvement. A watchlist row is not an entry signal; confirmed trades still require aligned completed candles and qualifying OI, delta, theta, volume and spread.",13,colorMuted()));body.addView(empty);}
        LinearLayout note=card();note.addView(text("Confirmation & risk",13,colorText()));note.addView(text("Requires two consecutive completed 1-minute bars with aligned Wyckoff / structure direction. Major-weight patterns can block an opposing setup. Options are filtered by live bid/ask, volume, open interest and delta. Strength is a rule score, not a win probability or backtest result. Verify the live contract and manage risk yourself.",12,colorMuted()));body.addView(note,spaceBottom());renderOptionBacktest();
    }
    private String scoreLabel(int score,boolean confirmed){return !confirmed||score<60?"Not recommended":score>=80?"Highly recommended · rule score":"Moderate · rule score";}
    private String metric(Double n){return n==null?"Unavailable":String.format(Locale.US,"%.2f",n);}
    private void renderInsights(int index,MarketInsights.Snapshot s){
        LinearLayout panel=card();panel.addView(text("Market intelligence · "+NativeApi.LABELS[index],16,colorText()));
        panel.addView(text("Option chain · "+(s.expiry.isEmpty()?"unavailable":s.expiry),11,colorMuted()));
        panel.addView(text("OI PCR "+metric(s.oiPcr)+" · Volume PCR "+metric(s.volumePcr)+" · Max pain "+metric(s.maxPain),13,colorText()));
        panel.addView(text("PCR context · "+s.pcrContext,12,colorMuted()));
        panel.addView(text("Largest call OI "+metric(s.callWall)+" · put OI "+metric(s.putWall),12,colorMuted()));
        panel.addView(text("Gamma × OI peaks · CE "+metric(s.callGammaWall)+" / PE "+metric(s.putGammaWall)+" · 25-delta IV skew "+metric(s.skew),12,colorMuted()));
        panel.addView(text("ATM straddle "+metric(s.atmStraddle)+" · previous OI change CE "+metric(s.callOiChange)+" / PE "+metric(s.putOiChange),12,colorMuted()));
        panel.addView(text("Largest OI changes vs provider previous OI · "+(s.movers.isEmpty()?"Unavailable or unchanged":String.join(" · ",s.movers)),12,colorText()));
        panel.addView(text("Observed 3–10 min OI change · CE "+metric(s.rollingCallChange)+" / PE "+metric(s.rollingPutChange)+" · straddle change "+metric(s.straddleChange),12,colorText()));
panel.addView(text("Observed straddle MA "+metric(s.straddleMA)+" · "+s.straddleRegime,12,colorMuted()));
        panel.addView(text("Intraday OI movers · "+(s.rollingMovers.isEmpty()?"Collecting snapshots or unchanged":String.join(" · ",s.rollingMovers)),12,colorMuted()));
        panel.addView(text("Price / OI activity clues · "+(s.activityClues.isEmpty()?"Collecting comparable prices":String.join(" · ",s.activityClues)),12,colorMuted()));
        panel.addView(text("Session TPO estimate · POC "+metric(s.poc)+" · VAH "+metric(s.vah)+" · VAL "+metric(s.val),12,colorText()));
        panel.addView(text("Initial balance "+(s.initialComplete?"":"(developing) ")+"high "+metric(s.initialHigh)+" / low "+metric(s.initialLow),12,colorMuted()));
        panel.addView(text(s.auctionContext+" · session timeline "+(s.sessionEvents.isEmpty()?"collecting":String.join(" → ",s.sessionEvents)),12,colorText()));
        panel.addView(text("Untouched prior first-hour levels · "+(s.historicalLevels.isEmpty()?"None found or history unavailable":String.join(" · ",s.historicalLevels)),12,colorMuted()));
        panel.addView(text("Descriptive estimates from available chain and 1-minute candles. OI and gamma do not reveal dealer positions. TPO counts price bins touched per minute.",11,colorMuted()));
        Button read=button("Read market summary aloud",false);read.setOnClickListener(v->{
            if(voiceAssistant!=null&&VoiceAssistant.isEnabled(this))voiceAssistant.speak(NativeApi.LABELS[index]+". "+insightNarrative(s));
            else Toast.makeText(this,"Enable voice announcements in Settings first.",Toast.LENGTH_LONG).show();
        });panel.addView(read);
        body.addView(panel,spaceBottom());
    }
    private String insightNarrative(MarketInsights.Snapshot s){
        StringBuilder n=new StringBuilder();
        if(s.oiPcr!=null)n.append("Open interest put call ratio ").append(metric(s.oiPcr)).append(". ");
        if(s.maxPain!=null)n.append("Max pain strike ").append(metric(s.maxPain)).append(". ");
        if(s.callWall!=null&&s.putWall!=null)n.append("Largest call O I at ").append(metric(s.callWall)).append(", largest put O I at ").append(metric(s.putWall)).append(". ");
        if(s.poc!=null)n.append("Time profile point of control ").append(metric(s.poc)).append(". ");
        if(s.rollingCallChange!=null&&s.rollingPutChange!=null)n.append("Observed intraday call O I change ").append(metric(s.rollingCallChange)).append(", put O I change ").append(metric(s.rollingPutChange)).append(". ");
        return n.length()==0?"Market intelligence is currently unavailable.":n.toString()+"These are descriptive estimates.";
    }
    private void renderGlobalSignals(){
        LinearLayout intro=card();intro.addView(text("Cross-market scanner",15,colorText()));intro.addView(text("US shares, crypto spot pairs and commodity futures use public Yahoo Finance daily history. Signals are underlying research only; there are no derivatives chains or orders for these markets in this app.",12,colorMuted()));Button scan=button(globalBusy?"Loading daily candles…":"Scan "+GlobalMarketScanner.MARKETS[selectedMarket],true);scan.setEnabled(!globalBusy);scan.setOnClickListener(v->runGlobalScan());intro.addView(scan);body.addView(intro,spaceBottom());
        if(globalResults.isEmpty()&&!globalBusy){LinearLayout empty=card();empty.addView(text("No cross-market scan yet",15,colorText()));empty.addView(text("Tap Scan to check completed daily candles. No setup is displayed until the two latest completed closes agree.",12,colorMuted()));body.addView(empty,spaceBottom());}
        for(GlobalMarketScanner.Result r:globalResults){LinearLayout c=card();if(r.error!=null){c.addView(text(r.label==null?r.symbol:r.label,15,colorText()));c.addView(text("History unavailable · "+safe(r.error),12,colorMuted()));}else{int color="BUY".equals(r.action)?Color.rgb(0,204,145):"SELL".equals(r.action)?Color.rgb(246,84,103):Color.rgb(245,171,66);TextView head=text(r.label+" · "+r.symbol,15,colorText());head.setTypeface(null,Typeface.BOLD);c.addView(head);TextView act=text(r.action+" · score "+r.score+"/100",14,color);act.setTypeface(null,Typeface.BOLD);c.addView(act);c.addView(text("Last close "+String.format(Locale.US,"%.4f",r.close)+" · "+r.trend+" trend",12,colorText()));c.addView(text("Turtle Soup: "+r.turtle,11,colorMuted()));c.addView(text("Confirmed on "+r.asOf+" daily close · no orders sent",10,colorMuted()));}body.addView(c,spaceBottom());}
    }
    private void runGlobalScan(){if(globalBusy)return;int requestedMarket=selectedMarket;globalBusy=true;render();io.execute(()->{List<GlobalMarketScanner.Result> result=null;String error=null;try{result=globalScanner.scan(requestedMarket);}catch(Exception e){error=e.getMessage();}List<GlobalMarketScanner.Result> finalResult=result;String finalError=error;handler.post(()->{if(selectedMarket!=requestedMarket)return;globalBusy=false;globalResults.clear();if(finalResult!=null)globalResults.addAll(finalResult);else Toast.makeText(this,safe(finalError),Toast.LENGTH_LONG).show();if("Signals".equals(tab)&&selectedMarket>0)render();});});}
    private TextView statusBadge(String label,int color){
        TextView t=text(label,10,color);t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(9),dp(4),dp(9),dp(4));
        int tint=Color.argb(light?30:45,Color.red(color),Color.green(color),Color.blue(color));
        t.setBackground(round(tint,dp(8)));return t;
    }
    private void renderScreener(){
        title("Stock screener","Daily research · completed candles, trend, volume and Turtle Soup");
        LinearLayout controls=card();controls.addView(text("Research universe",13,colorMuted()));
        controls.addView(text("RELIANCE  ·  TCS  ·  HDFCBANK  ·  INFY  ·  WIPRO  ·  SUNPHARMA",14,colorText()));
        Button run=button(stockScanBusy?"Scanning…":"Run scanner",true);run.setEnabled(!stockScanBusy);run.setOnClickListener(v->runStockScreener());controls.addView(run);body.addView(controls,spaceBottom());
        if(stockScanResults.isEmpty()&&stockScanErrors.isEmpty()){
            LinearLayout empty=card();empty.addView(text("No scan results yet",17,colorText()));empty.addView(text("Run the scanner to load completed daily candles from Upstox.",12,colorMuted()));body.addView(empty,spaceBottom());return;
        }
        List<String> symbols=new ArrayList<>(stockScanResults.keySet());symbols.sort((a,b)->Integer.compare(stockScanResults.get(b).score,stockScanResults.get(a).score));
        for(String symbol:symbols){
            PortfolioResearch.Result r=stockScanResults.get(symbol);int col="BUY".equals(r.action)?colorAccent():"SELL".equals(r.action)?priceColor(-1):(light?Color.rgb(145,91,16):Color.rgb(245,184,79));
            LinearLayout c=card();LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
            TextView name=text(symbol,17,colorText());name.setTypeface(null,Typeface.BOLD);header.addView(name,new LinearLayout.LayoutParams(0,-2,1));header.addView(statusBadge(r.action,col));c.addView(header);
            c.addView(text("Last close "+rupee(r.lastClose)+"  ·  Score "+r.score+"/100",14,colorText()));
            c.addView(text(r.trend+" trend  ·  "+r.phase+"  ·  Volume "+String.format(Locale.US,"%.2fx",r.volumeRatio),12,colorMuted()));
            c.addView(text(r.smc+"  ·  "+r.turtleSoup,12,colorMuted()));c.addView(text("Daily close "+r.asOf+" · research only",10,colorMuted()));body.addView(c,spaceBottom());
        }
        for(Map.Entry<String,String> e:stockScanErrors.entrySet()){LinearLayout c=card();c.addView(text(e.getKey()+" · history unavailable",14,colorText()));c.addView(text(e.getValue(),12,colorMuted()));body.addView(c,spaceBottom());}
    }
    private void runStockScreener(){
        if(stockScanBusy)return;if(!api.hasUpstox()){Toast.makeText(this,"Add an Upstox market-data token in Settings.",Toast.LENGTH_LONG).show();return;}
        stockScanBusy=true;render();io.execute(()->{
            Map<String,PortfolioResearch.Result> results=new LinkedHashMap<>();Map<String,String> errors=new LinkedHashMap<>();
            ExecutorService pool=Executors.newFixedThreadPool(3);Map<String,Future<PortfolioResearch.Result>> jobs=new LinkedHashMap<>();
            for(String symbol:new String[]{"RELIANCE","TCS","HDFCBANK","INFY","WIPRO","SUNPHARMA"})jobs.put(symbol,pool.submit(()->{String key=NativeApi.instrumentForSymbol(symbol);if(key==null)throw new IllegalArgumentException("No instrument mapping");return PortfolioResearch.analyze(api.daily(key));}));
            for(Map.Entry<String,Future<PortfolioResearch.Result>> job:jobs.entrySet())try{results.put(job.getKey(),job.getValue().get());}catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();errors.put(job.getKey(),safe(cause.getMessage()));}
            pool.shutdownNow();handler.post(()->{stockScanBusy=false;stockScanResults.clear();stockScanResults.putAll(results);stockScanErrors.clear();stockScanErrors.putAll(errors);if("Screener".equals(tab))render();});
        });
    }
    private void renderCandidate(SignalScanner.Candidate c){
        LinearLayout card=card();card.addView(text(c.label+" · "+c.side,19,colorAccent()));card.addView(statusBadge("CONFIRMED · 2 CLOSED CANDLES",colorAccent()));
        card.addView(text(scoreLabel(c.strength,true)+" · chart score "+c.strength+"/100",13,c.strength>=80?colorAccent():colorMuted()));card.addView(text("Strike "+format(c.strike)+" · expiry "+c.expiry,14,colorText()));card.addView(text("Ask reference "+rupee(c.entry)+" · bid "+rupee(c.bid),14,colorText()));card.addView(text("Stop "+rupee(c.stop)+" · target "+rupee(c.target)+" · chart strength "+c.strength+"/100 · option score "+Math.round(c.optionScore)+"/100",13,colorText()));card.addView(text("Option chain · OI "+NumberFormat.getIntegerInstance(Locale.US).format(c.oi)+" · volume "+NumberFormat.getIntegerInstance(Locale.US).format(c.volume)+" · delta "+String.format(Locale.US,"%+.2f",c.delta)+" · theta "+String.format(Locale.US,"%+.3f",c.theta)+"/day · spread "+String.format(Locale.US,"%.1f",c.spreadPct)+"%",12,colorText()));card.addView(text("Chart: "+(c.chartPattern==null?"OHLC/V structure":c.chartPattern)+" · major-weight coverage "+Math.round(c.majorCoverage*100)+"% · weights "+c.majorAsOf,12,colorMuted()));TextView validity=text("Validity remaining: "+remaining(c.validUntil),13,colorAccent());validityTexts[c.index]=validity;card.addView(validity);card.addView(text(c.majorSummary==null?"Major-weight pattern unavailable.":c.majorSummary,11,colorMuted()));card.addView(text("Turtle Soup: "+(c.turtleSoup==null?"Unavailable":c.turtleSoup)+" · 20-bar intraday failed-breakout proxy",11,colorMuted()));if(c.researchScore!=null)card.addView(text("Six-pillar OBAS "+metric(c.researchScore)+"/100",12,colorMuted()));card.addView(text("Not a backtested win rate. No order was placed.",11,colorMuted()));Button dismiss=button("Dismiss setup",false);dismiss.setOnClickListener(v->{activeByIndex[c.index]=null;invalidBars[c.index]=0;lastAlertIds[c.index]="";refreshCurrent();render();});card.addView(dismiss);body.addView(card,spaceBottom());
    }
    private void renderWatchCandidate(SignalScanner.Candidate c){
        LinearLayout card=card();card.addView(text("NOT RECOMMENDED · WATCHLIST · "+c.label,12,Color.rgb(245,171,66)));card.addView(text("Chart rule score "+c.strength+"/100 · "+scoreLabel(c.strength,false),12,Color.rgb(245,171,66)));card.addView(text(c.side+" · strike "+format(c.strike)+" · expiry "+c.expiry,16,colorText()));card.addView(text(c.watchReason==null?"Waiting on chart or option confirmation.":c.watchReason,12,colorMuted()));card.addView(text("Ask reference "+rupee(c.entry)+" · chart strength "+c.strength+"/100 · option score "+Math.round(c.optionScore)+"/100",12,colorText()));card.addView(text("OI "+NumberFormat.getIntegerInstance(Locale.US).format(c.oi)+" · volume "+NumberFormat.getIntegerInstance(Locale.US).format(c.volume)+" · delta "+String.format(Locale.US,"%+.2f",c.delta)+" · theta "+String.format(Locale.US,"%+.3f",c.theta)+"/day · spread "+String.format(Locale.US,"%.1f",c.spreadPct)+"%",11,colorText()));card.addView(text("Chart: "+(c.chartPattern==null?"OHLC/V structure":c.chartPattern)+" · Turtle Soup: "+(c.turtleSoup==null?"unavailable":c.turtleSoup),11,colorMuted()));card.addView(text("Reference only. No alert or order is sent until all confirmation filters pass.",10,colorMuted()));body.addView(card,spaceBottom());
    }

    private void runOptionBacktest(){
        if(backtestBusy)return;if(!api.hasUpstox()){Toast.makeText(this,"Add an Upstox market-data token in Settings to load historical option candles.",Toast.LENGTH_LONG).show();return;}
        backtestBusy=true;backtestError="";render();final int index=selectedIndex;io.execute(()->{OptionBacktester.Result result=null;String error=null;try{result=OptionBacktester.run(api,index);}catch(Exception e){error=safe(e.getMessage());}OptionBacktester.Result finalResult=result;String finalError=error;handler.post(()->{backtestBusy=false;backtestResult=finalResult;backtestError=finalError==null?"":finalError;if("Signals".equals(tab)&&selectedMarket==0)render();});});
    }
    private void renderOptionBacktest(){
        LinearLayout panel=card();panel.addView(text("30-day option backtest",15,colorText()));
        if(backtestBusy)panel.addView(text("Loading Upstox one-minute index and option candles. This can take a few minutes.",12,colorMuted()));
        else if(!backtestError.isEmpty())panel.addView(text("Backtest unavailable · "+backtestError,12,Color.rgb(246,84,103)));
        else if(backtestResult==null)panel.addView(text("Replay the scanner's two-candle Wyckoff/SMC/Turtle Soup direction against historical Upstox option candles. Tap Backtest 30 days above.",12,colorMuted()));
        else{
            OptionBacktester.Result r=backtestResult;int percent=r.trades.isEmpty()?0:(int)Math.round(100.0*r.wins/r.trades.size());
            panel.addView(text(r.indexLabel+" · "+r.from+" to "+r.to+" · nearest available expiry · one lot",12,colorAccent()));panel.addView(text(r.trades.size()+" trades · "+percent+"% wins ("+r.wins+"/"+r.trades.size()+") · net "+rupee(r.net),14,priceColor(r.net)));panel.addView(text(r.signalCount+" confirmed historical signals · "+r.contractCount+" option series · "+r.skipped+" skipped · charges assumed ₹0",11,colorMuted()));
            for(OptionBacktester.Trade t:r.trades){int bg=t.net>0?Color.rgb(8,67,54):t.net<0?Color.rgb(75,38,48):Color.rgb(33,38,49);LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setBackground(round(bg,dp(12)));TextView headline=text(t.date+" · Signal "+OptionBacktester.time(t.signalTime)+" IST · "+t.side,12,colorText());headline.setTypeface(null,Typeface.BOLD);row.addView(headline);row.addView(text(t.contract+" · strike "+format(t.strike)+" · expiry "+t.expiry,11,colorText()));row.addView(text("Entry "+OptionBacktester.time(t.entryTime)+" "+rupee(t.entry)+" → Exit "+OptionBacktester.time(t.exitTime)+" "+rupee(t.exit),11,colorText()));row.addView(text("Net P&L "+rupee(t.net)+" · "+t.reason,12,priceColor(t.net)));LinearLayout.LayoutParams lp=spaceBottom();lp.bottomMargin=dp(7);panel.addView(row,lp);}
            if(r.trades.isEmpty())panel.addView(text("No option candle entries were available for the qualifying signals. Check that Upstox provides history for the returned contracts.",12,colorMuted()));if(r.historyErrorCount>0)panel.addView(text(r.historyErrorCount+" option series could not be loaded · "+r.historyError,10,colorMuted()));
        }
        panel.addView(text("Approximate historical research, not live fills or a guarantee. Uses the scanner's candle, Wyckoff/SMC and Turtle Soup direction plus actual option OHLC when Upstox retains it. It does not reconstruct historical major-weight patterns, liquidity/Greeks or bid/ask spreads. Stop is −15%, target +20%, one lot, 2-hour cap, ₹0 charges; if both exit levels occur in one candle, stop is assumed first. No orders are placed.",10,colorMuted()));body.addView(panel,spaceBottom());
    }

    private void renderAi(){
        title("AI options analyst","Your transcript is saved encrypted on this device.");
        Spinner providers=new Spinner(this);String[] names={"Gemini","Claude","ChatGPT"};providers.setAdapter(spinnerAdapter(names));providers.setBackground(round(colorPanel(),dp(9)));providers.setPopupBackgroundDrawable(round(colorPanelTop(),dp(9)));providers.setSelection(Math.max(0,java.util.Arrays.asList(names).indexOf(selectedAiProvider)));providers.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){selectedAiProvider=names[position];}public void onNothingSelected(android.widget.AdapterView<?> p){}});body.addView(providers,spaceBottom());
        if(chatHistory.isEmpty()){LinearLayout intro=card();intro.addView(text("Ask about a setup or the market",15,colorText()));intro.addView(text("Questions, answers and errors stay in this chat when you switch screens or reopen the app.",12,colorMuted()));body.addView(intro,spaceBottom());}
        else for(ChatMessage message:chatHistory){LinearLayout bubble=card();bubble.setPadding(dp(13),dp(11),dp(13),dp(11));boolean mine=message.role.equals("user");if(mine)bubble.setBackground(background(new int[]{light?Color.rgb(221,242,232):Color.rgb(31,67,58),light?Color.rgb(232,247,239):Color.rgb(25,54,48)},dp(12)));String label=message.role.equals("user")?"YOU":"ASSISTANT · "+message.provider;TextView who=text(label,10,message.role.equals("user")?colorAccent():colorMuted());who.setTypeface(null,Typeface.BOLD);bubble.addView(who);TextView content=text(message.content,14,colorText());content.setPadding(0,dp(5),0,0);bubble.addView(content);LinearLayout.LayoutParams bubbleLp=spaceBottom();if(mine)bubbleLp.leftMargin=dp(24);else bubbleLp.rightMargin=dp(12);body.addView(bubble,bubbleLp);}
        EditText input=new EditText(this);aiInput=input;input.setSingleLine(false);input.setMinLines(3);input.setMaxLines(6);input.setHint("Type your question here…");input.setTextColor(colorText());input.setHintTextColor(colorMuted());input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.setBackground(round(colorPanel(),dp(12)));input.setPadding(dp(14),dp(12),dp(14),dp(12));input.setImeOptions(EditorInfo.IME_ACTION_SEND);input.setOnFocusChangeListener((v,focused)->{if(focused)ensureInputVisible(input);});input.setOnClickListener(v->ensureInputVisible(input));body.addView(input,spaceBottom());
        Button send=button(aiBusy?"Waiting for provider…":"Ask",true);send.setEnabled(!aiBusy);send.setOnClickListener(v->{String q=input.getText().toString().trim();if(q.isEmpty()||aiBusy)return;String provider=selectedAiProvider;String context=aiContext()+conversationContext();chatHistory.add(new ChatMessage("user",provider,q));chatHistory.add(new ChatMessage("assistant",provider,"Thinking…"));trimChatHistory();int pending=chatHistory.size()-1;aiBusy=true;saveAiChatHistory();render();io.execute(()->{String answer;try{answer=api.ask(provider,q,context);}catch(Exception e){answer="AI error: "+safe(e.getMessage());}final String result=answer;handler.post(()->{aiBusy=false;if(pending>=0&&pending<chatHistory.size())chatHistory.set(pending,new ChatMessage("assistant",provider,result));saveAiChatHistory();if("AI".equals(tab))render();});});});body.addView(send,spaceBottom());
        LinearLayout keys=card();keys.addView(text("Provider status",13,colorText()));keys.addView(text("Gemini: "+(configured("GEMINI_API_KEY")?"ready":"not configured")+" · Claude: "+(configured("ANTHROPIC_API_KEY")?"ready":"not configured")+" · ChatGPT: "+(configured("OPENAI_API_KEY")?"ready":"not configured"),12,colorMuted()));keys.addView(text("Gemini uses Flash-Lite with one automatic retry and a second-model fallback when Google is busy.",11,colorMuted()));body.addView(keys,spaceBottom());
        if(scroll!=null)scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void renderSettings(){
        title("Configuration","Import once or read/edit the saved values inside this app.");
        LinearLayout file=card();file.addView(text("Encrypted app-private config",15,colorText()));file.addView(text(env.isEmpty()?"No configuration loaded.":"Configuration loaded · "+env.size()+" entries · encrypted with Android Keystore",13,colorMuted()));Button pick=button("Import .env / local.env",true);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startActivityForResult(i,PICK_ENV);});file.addView(pick);Button edit=button("Edit configuration values",false);edit.setOnClickListener(v->{editingConfig=true;render();});file.addView(edit);body.addView(file,spaceBottom());
        boolean monitorOn=getSharedPreferences(TradeMonitorService.PREFS,MODE_PRIVATE).getBoolean("trade_monitor_enabled",true);LinearLayout alerts=card();alerts.addView(text("Trade notifications",15,colorText()));alerts.addView(text("When enabled, a foreground monitor checks NIFTY, BANK NIFTY and SENSEX during market hours, even while you are on another screen or another app. Android shows a persistent monitor notification. Requires notification permission, an Upstox token and an internet connection.",12,colorMuted()));Button monitor=button(monitorOn?"🔔 Background monitor: ON":"🔕 Background monitor: OFF",monitorOn);monitor.setOnClickListener(v->{boolean enable=!getSharedPreferences(TradeMonitorService.PREFS,MODE_PRIVATE).getBoolean("trade_monitor_enabled",true);getSharedPreferences(TradeMonitorService.PREFS,MODE_PRIVATE).edit().putBoolean("trade_monitor_enabled",enable).apply();if(enable){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQ_NOTIFICATIONS);else ensureTradeMonitor();}else stopTradeMonitor();render();});alerts.addView(monitor);body.addView(alerts,spaceBottom());
        boolean voiceOn=VoiceAssistant.isEnabled(this);LinearLayout voice=card();voice.addView(text("Voice assistant",15,colorText()));voice.addView(text("Speaks when the Indian market session is open, when a confirmed setup appears, and when a setup expires or loses confirmation. Uses the phone’s installed voice; no microphone or cloud call.",12,colorMuted()));Button voiceToggle=button(voiceOn?"🔊 Voice announcements: ON":"🔇 Voice announcements: OFF",voiceOn);voiceToggle.setOnClickListener(v->{boolean enable=!VoiceAssistant.isEnabled(this);VoiceAssistant.setEnabled(this,enable);if(enable&&voiceAssistant!=null)voiceAssistant.speak("Voice announcements are on. I will announce the market session and confirmed trade updates.");render();});voice.addView(voiceToggle);Button voiceTest=button("Test voice announcement",false);voiceTest.setOnClickListener(v->{if(!VoiceAssistant.isEnabled(this)){Toast.makeText(this,"Turn voice announcements on first.",Toast.LENGTH_SHORT).show();return;}if(voiceAssistant!=null)voiceAssistant.speak("Reimagined Winner voice assistant is ready.");else Toast.makeText(this,"Voice assistant is not ready.",Toast.LENGTH_SHORT).show();});voice.addView(voiceTest);body.addView(voice,spaceBottom());
        section("AI providers");providerRow("Gemini","GEMINI_API_KEY");providerRow("Claude","ANTHROPIC_API_KEY");providerRow("ChatGPT / OpenAI","OPENAI_API_KEY");providerRow("Google sign-in","GOOGLE_CLIENT_ID");LinearLayout googleCard=card();googleCard.addView(text(googleUserName.isEmpty()?"Google account not connected":"Connected as "+googleUserName+" · "+googleUserEmail,13,colorText()));googleCard.addView(text("Sign-in confirms your Google identity on this phone. It does not sync portfolio or chat data.",11,colorMuted()));Button googleAction=button(googleUserName.isEmpty()?"Continue with Google":"Sign out of Google",false);googleAction.setEnabled(configured("GOOGLE_CLIENT_ID"));googleAction.setOnClickListener(v->signInGoogle());googleCard.addView(googleAction);body.addView(googleCard,spaceBottom());
        section("Broker credentials");LinearLayout loginCard=card();loginCard.addView(text("Upstox account",15,colorText()));loginCard.addView(text("Configure your registered app and redirect URI. Complete login with the full callback URL.",12,colorMuted()));Button login=button("Log in with Upstox",true);login.setOnClickListener(v->startUpstoxLogin());loginCard.addView(login);Button finish=button("Complete Upstox login",false);finish.setOnClickListener(v->completeUpstoxLogin());loginCard.addView(finish);body.addView(loginCard,spaceBottom());providerRow("Upstox market data","UPSTOX_ANALYTICS_TOKEN","UPSTOX_ACCESS_TOKEN");providerRow("Dhan","DHAN_CLIENT_ID","DHAN_ACCESS_TOKEN");providerRow("Groww","GROWW_ACCESS_TOKEN");providerRow("Zerodha","ZERODHA_API_KEY","ZERODHA_ACCESS_TOKEN");providerRow("Angel One","ANGELONE_API_KEY","ANGELONE_ACCESS_TOKEN");providerRow("Fyers","FYERS_APP_ID","FYERS_ACCESS_TOKEN");providerRow("Alice Blue","ALICEBLUE_API_KEY","ALICEBLUE_ACCESS_TOKEN");providerRow("ICICI Direct","ICICIDIRECT_API_KEY","ICICIDIRECT_ACCESS_TOKEN");providerRow("Kotak Neo","KOTAKNEO_API_KEY","KOTAKNEO_ACCESS_TOKEN");providerRow("Client ID hint","UPSTOX_CLIENT_ID","DHAN_CLIENT_ID");
        LinearLayout privacy=card();privacy.addView(text("Security & scope",13,colorText()));privacy.addView(text("The imported file is encrypted with an Android Keystore key and stored in this app’s private directory. The Android build does not include your .env file, Node.js, or the Windows HTML. Broker order placement is not enabled in this native build.",12,colorMuted()));body.addView(privacy,spaceBottom());
    }

    private void startUpstoxLogin(){
        try{String state=java.util.UUID.randomUUID().toString();String url=UpstoxLogin.url(api,state);
            getPreferences(0).edit().putString("upstox_login_state",state).putLong("upstox_login_at",System.currentTimeMillis()).apply();
            startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
        }catch(Exception e){Toast.makeText(this,safe(e.getMessage()),Toast.LENGTH_LONG).show();}
    }
    private void completeUpstoxLogin(){
        String state=getPreferences(0).getString("upstox_login_state","");long at=getPreferences(0).getLong("upstox_login_at",0);
        if(state.isEmpty()||System.currentTimeMillis()-at>600000){Toast.makeText(this,"Start a new Upstox login first.",Toast.LENGTH_LONG).show();return;}
        EditText input=new EditText(this);input.setHint("Full callback URL");input.setSingleLine(true);
        new android.app.AlertDialog.Builder(this).setTitle("Complete Upstox login").setMessage("Paste the full URL from the browser after Upstox redirects.").setView(input)
            .setNegativeButton("Cancel",null).setPositiveButton("Connect",(dialog,which)->{
                String redirect=input.getText().toString().trim();io.execute(()->{try{
                    String token=UpstoxLogin.exchange(api,redirect,state);Map<String,String> updated=new LinkedHashMap<>(env);updated.put("UPSTOX_ACCESS_TOKEN",token);
                    StringBuilder out=new StringBuilder();for(Map.Entry<String,String> e:updated.entrySet())out.append(e.getKey()).append('=').append(quoteEnv(e.getValue())).append('\n');
                    envStore.saveText(out.toString());getPreferences(0).edit().remove("upstox_login_state").remove("upstox_login_at").apply();
                    handler.post(()->{env=envStore.load();api=new NativeApi(env);scanner=new SignalScanner(api,this);globalScanner=new GlobalMarketScanner(api);stopTradeMonitor();Toast.makeText(this,"Upstox connected.",Toast.LENGTH_LONG).show();render();refreshPrices();handler.postDelayed(this::ensureTradeMonitor,500);});
                }catch(Exception e){handler.post(()->Toast.makeText(this,"Upstox login failed: "+safe(e.getMessage()),Toast.LENGTH_LONG).show());}});
            }).show();
    }
    private void renderConfigEditor(){
        title("Edit configuration","Keys are locked. Change only the value fields; tap Show to inspect a secret.");
        configValueInputs.clear();Set<String> keys=new LinkedHashSet<>(java.util.Arrays.asList(CONFIG_KEYS));keys.addAll(env.keySet());String lastGroup="";
        for(String key:keys){String group=configGroup(key);if(!group.equals(lastGroup)){section(group);lastGroup=group;}LinearLayout row=card();row.setPadding(dp(12),dp(10),dp(12),dp(10));TextView keyName=text(key,11,colorAccent());keyName.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);row.addView(keyName);LinearLayout valueLine=new LinearLayout(this);valueLine.setGravity(Gravity.CENTER_VERTICAL);EditText value=new EditText(this);value.setSingleLine(true);value.setTextSize(14);value.setTextColor(colorText());value.setHintTextColor(colorMuted());value.setHint("Enter value");value.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);value.setPadding(dp(12),0,dp(10),0);value.setBackground(round(colorBg(),dp(9)));String initial=env.getOrDefault(key,defaultConfigValue(key));if(key.equals("GEMINI_MODEL")&&initial.equals("gemini-2.5-flash"))initial="gemini-3.5-flash-lite";value.setText(initial);value.setSelection(value.length());valueLine.addView(value,new LinearLayout.LayoutParams(0,dp(54),1));configValueInputs.put(key,value);
            if(isSecretConfigKey(key)){value.setTransformationMethod(PasswordTransformationMethod.getInstance());Button show=button("Show",false);show.setTextSize(10);show.setOnClickListener(v->{boolean visible=value.getTransformationMethod() instanceof PasswordTransformationMethod;int cursor=value.getSelectionStart();value.setTransformationMethod(visible?HideReturnsTransformationMethod.getInstance():PasswordTransformationMethod.getInstance());value.setSelection(Math.max(0,Math.min(cursor,value.length())));show.setText(visible?"Hide":"Show");});LinearLayout.LayoutParams eye=new LinearLayout.LayoutParams(dp(65),dp(48));eye.leftMargin=dp(7);valueLine.addView(show,eye);}row.addView(valueLine);body.addView(row,spaceBottom());}
        LinearLayout actions=card();actions.addView(text("All values are saved encrypted on this phone. Keys cannot be changed from this screen.",12,colorMuted()));Button save=button("Save configuration",true);save.setOnClickListener(v->saveConfigText());actions.addView(save);Button cancel=button("Back to settings",false);cancel.setOnClickListener(v->{editingConfig=false;render();});actions.addView(cancel);body.addView(actions,spaceBottom());
    }
    private String configGroup(String key){if(key.startsWith("GEMINI_")||key.startsWith("ANTHROPIC_")||key.startsWith("OPENAI_")||key.equals("AI_PROVIDER"))return"AI PROVIDERS";if(key.startsWith("GOOGLE_"))return"GOOGLE SIGN-IN";if(key.startsWith("UPSTOX_"))return"UPSTOX";if(key.startsWith("DHAN_"))return"DHAN";if(key.startsWith("GROWW_"))return"GROWW";if(key.startsWith("ZERODHA_"))return"ZERODHA";if(key.startsWith("ANGELONE_"))return"ANGEL ONE";if(key.startsWith("FYERS_"))return"FYERS";if(key.startsWith("ALICEBLUE_"))return"ALICE BLUE";if(key.startsWith("ICICIDIRECT_"))return"ICICI DIRECT";if(key.startsWith("KOTAKNEO_"))return"KOTAK NEO";return"OTHER SETTINGS";}
    private String defaultConfigValue(String key){if(key.equals("GEMINI_MODEL"))return"gemini-3.5-flash-lite";if(key.equals("GEMINI_FALLBACK_MODEL"))return"gemini-3.6-flash";return"";}
    private boolean isSecretConfigKey(String key){String k=key.toUpperCase(Locale.US);return k.contains("API_KEY")||k.endsWith("_TOKEN")||k.contains("SECRET");}
    private String quoteEnv(String value){if(value==null)return"\"\"";return"\""+value.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r")+"\"";}
    private void saveConfigText(){StringBuilder value=new StringBuilder();for(Map.Entry<String,EditText> entry:configValueInputs.entrySet())value.append(entry.getKey()).append('=').append(quoteEnv(entry.getValue().getText().toString().trim())).append('\n');try{envStore.saveText(value.toString());env=envStore.load();api=new NativeApi(env);scanner=new SignalScanner(api,this);globalScanner=new GlobalMarketScanner(api);stopTradeMonitor();editingConfig=false;Toast.makeText(this,"Configuration saved encrypted.",Toast.LENGTH_LONG).show();render();if(api.hasUpstox()){refreshPrices();handler.postDelayed(this::ensureTradeMonitor,500);}}catch(Exception e){Toast.makeText(this,"Could not save config: "+safe(e.getMessage()),Toast.LENGTH_LONG).show();}}
    private void loadAiChatHistory(){String saved=envStore.loadChatHistory();if(saved.isEmpty())return;try{JSONArray a=new JSONArray(saved);for(int i=Math.max(0,a.length()-40);i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String role=o.optString("role"),provider=o.optString("provider","Gemini"),content=o.optString("content");if(!role.equals("user")&&!role.equals("assistant"))continue;if(content.equals("Thinking…"))content="The app closed before this response arrived.";chatHistory.add(new ChatMessage(role,provider,content));}}catch(Exception ignored){chatHistory.clear();}}
    private void saveAiChatHistory(){trimChatHistory();JSONArray a=new JSONArray();try{for(ChatMessage message:chatHistory)a.put(new JSONObject().put("role",message.role).put("provider",message.provider).put("content",message.content));envStore.saveChatHistory(a.toString());}catch(Exception e){Toast.makeText(this,"Chat remains visible, but could not be saved: "+safe(e.getMessage()),Toast.LENGTH_LONG).show();}}
    private void trimChatHistory(){while(chatHistory.size()>40)chatHistory.remove(0);}
    private String conversationContext(){StringBuilder s=new StringBuilder("\n\nRecent chat context:\n");int start=Math.max(0,chatHistory.size()-12);for(int i=start;i<chatHistory.size();i++){ChatMessage m=chatHistory.get(i);s.append(m.role.equals("user")?"User: ":m.provider+": ").append(m.content).append('\n');}return s.toString();}
    private String aiContext(){if(current==null)return"No confirmed option setup is active. Index quotes: "+(priceAvailable[0]?rupee(price[0]):"unavailable")+".";return current.label+" "+current.side+" strike "+current.strike+" ask "+current.entry+" stop "+current.stop+" target "+current.target+" strength "+current.strength+"/100, expires "+when(current.validUntil)+". This is a model setup, not a backtested win rate.";}

    private void renderPortfolio(){
        title("Portfolio research","Holdings by asset class");
        LinearLayout categories=card();categories.addView(text("ASSET CLASS",11,colorAccent()));
        Spinner assetPicker=new Spinner(this);assetPicker.setAdapter(spinnerAdapter(ASSET_TYPES));assetPicker.setSelection(portfolioAsset);
        assetPicker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){if(portfolioAsset!=pos){portfolioAsset=pos;render();if(pos==2)refreshMutualNav(false);}}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });categories.addView(assetPicker);body.addView(categories,spaceBottom());
        if(portfolioAsset!=0){renderOtherAssets();return;}
        LinearLayout actions=card();Button importFile=button("📥 Import Groww Excel / CSV",true);importFile.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startActivityForResult(i,PICK_PORTFOLIO);});actions.addView(importFile);Button analyze=button(portfolioBusy?"⏳ Analyzing…":"✨ Analyze holdings + growth candidates",false);analyze.setEnabled(!portfolioBusy);analyze.setOnClickListener(v->runPortfolioResearch());actions.addView(analyze);body.addView(actions,spaceBottom());
        LinearLayout importInfo=card();importInfo.addView(text("STATEMENT IMPORT",10,colorAccent()));importInfo.addView(text(lastPortfolioImportSummary,12,colorMuted()));importInfo.addView(text("Groww buy value, closing price/value, and statement unrealised P&L are shown separately from live research.",11,colorMuted()));body.addView(importInfo,spaceBottom());
        LinearLayout add=card();add.addView(text("Add a holding",14,colorText()));LinearLayout row=new LinearLayout(this);EditText sym=smallInput("Symbol e.g. RELIANCE"),qty=smallInput("Qty"),avg=smallInput("Avg cost ₹");qty.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);avg.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);row.addView(sym,new LinearLayout.LayoutParams(0,dp(52),1.3f));row.addView(qty,new LinearLayout.LayoutParams(0,dp(52),.8f));row.addView(avg,new LinearLayout.LayoutParams(0,dp(52),1));add.addView(row);Button addButton=button("Add holding",false);addButton.setOnClickListener(v->{try{String symbol=normalizeSymbol(sym.getText().toString());double q=Double.parseDouble(qty.getText().toString()),cost=Double.parseDouble(avg.getText().toString());if(symbol.isEmpty()||q<=0||cost<=0)throw new IllegalArgumentException("Enter symbol, quantity and average cost.");if(!NativeApi.STOCK_KEYS.containsKey(symbol))throw new IllegalArgumentException("Daily-history mapping is not available for "+symbol+" yet.");holdings.add(new Holding(symbol,q,cost));saveHoldings();render();}catch(Exception e){Toast.makeText(this,safe(e.getMessage()),Toast.LENGTH_LONG).show();}});add.addView(addButton);body.addView(add,spaceBottom());
        if(holdings.isEmpty()){LinearLayout empty=card();empty.addView(text("No holdings added",15,colorText()));empty.addView(text("Import a broker CSV or add positions above. Nothing is prefilled with demo trades.",12,colorMuted()));body.addView(empty,spaceBottom());}
        else for(Holding h:holdings){LinearLayout c=card();PortfolioResearch.Result r=portfolioResults.get(h.symbol);c.addView(text(h.displayName+" · "+format(h.quantity)+" shares",16,colorText()));if(!h.displayName.equals(h.symbol))c.addView(text(h.symbol+" · "+(h.instrumentKey.isEmpty()?"no mapped instrument":"ISIN history key ready"),10,colorAccent()));c.addView(text(h.averageCost>0?"Average buy price "+rupee(h.averageCost):"Average buy price not present in file",12,colorMuted()));if(h.statementBuyValue>0)c.addView(text("Groww buy value "+rupee(h.statementBuyValue),12,colorMuted()));if(h.statementClosePrice>0)c.addView(text("Groww closing price "+rupee(h.statementClosePrice),12,colorMuted()));if(h.statementCloseValue>0)c.addView(text("Groww closing value "+rupee(h.statementCloseValue),12,colorMuted()));if(h.statementUnrealizedPL!=0)c.addView(text("Groww statement unrealised P&L "+rupee(h.statementUnrealizedPL),12,priceColor(h.statementUnrealizedPL)));if(r==null){String err=portfolioErrors.get(h.symbol);c.addView(text(portfolioBusy?"Loading real daily history…":err==null?"Run analysis to evaluate.":"No recommendation · "+err,12,colorMuted()));}else{double pnl=h.averageCost>0?(r.lastClose-h.averageCost)*h.quantity:0,pct=h.averageCost>0?(r.lastClose/h.averageCost-1)*100:0;c.addView(text("Last completed close "+rupee(r.lastClose)+" · "+r.asOf,13,colorText()));if(h.averageCost>0)c.addView(text("Research unrealized "+rupee(pnl)+" ("+signed(pct)+"%)",12,priceColor(pnl)));TextView action=text(r.action+" · research score "+r.score+"/100 · "+r.trend+" · "+r.phase,13,portfolioActionColor(r.action));action.setTypeface(null,Typeface.BOLD);c.addView(action);c.addView(text("Daily SMC: "+r.smc+" · Turtle Soup: "+r.turtleSoup,11,colorMuted()));c.addView(text("VMA "+String.format(Locale.US,"%.2f×",r.volumeRatio)+" · completed daily candles only",11,colorMuted()));}Button remove=button("Remove holding",false);remove.setOnClickListener(v->{holdings.remove(h);portfolioResults.remove(h.symbol);saveHoldings();render();});c.addView(remove);body.addView(c,spaceBottom());}
        LinearLayout candidates=card();candidates.addView(text("Growth research candidates",15,colorText()));if(portfolioBusy)candidates.addView(text("Scanning available mapped constituents…",12,colorMuted()));else if(growthCandidates.isEmpty())candidates.addView(text("No candidates currently passed the trend and signal rules. Score is not a growth probability.",12,colorMuted()));else for(String candidate:growthCandidates){PortfolioResearch.Result r=portfolioResults.get(candidate);candidates.addView(text(candidate+" · score "+r.score+"/100 · "+r.trend+" · "+r.phase,13,colorText()));candidates.addView(text("SMC "+r.smc+" · Turtle Soup: "+r.turtleSoup+" · candles through "+r.asOf,11,colorMuted()));}body.addView(candidates,spaceBottom());
        LinearLayout note=card();note.addView(text("How the research works",13,colorText()));note.addView(text("The research combines trend, Wyckoff-style phase, daily SMC structure, volume versus median and relative momentum. Investment Turtle Soup is a daily failed breakout: price crosses a prior 20-session extreme that is at least four sessions old, then closes back inside the prior range. This is a simplified research score, not a calibrated probability or a promise of returns. Missing or stale history produces no recommendation.",12,colorMuted()));body.addView(note);
    }
    private EditText smallInput(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(11);e.setHint(hint);e.setTextColor(colorText());e.setHintTextColor(colorMuted());e.setPadding(dp(7),0,dp(7),0);e.setBackground(round(colorBg(),dp(7)));return e;}

    private void runPortfolioResearch(){
        if(portfolioBusy)return;if(!api.hasUpstox()){Toast.makeText(this,"Add an Upstox market-data token in Settings to fetch real daily candles.",Toast.LENGTH_LONG).show();return;}
        portfolioBusy=true;portfolioErrors.clear();render();Set<String> symbols=new HashSet<>();for(Holding h:holdings)symbols.add(h.symbol);for(String s:NativeApi.RESEARCH_SYMBOLS)symbols.add(s);
        io.execute(()->{Map<String,PortfolioResearch.Result> results=new HashMap<>();Map<String,String> errors=new HashMap<>();ExecutorService pool=Executors.newFixedThreadPool(4);List<Future<SymbolResult>> futures=new ArrayList<>();Map<Future<SymbolResult>,String> owners=new HashMap<>();
            for(String symbol:symbols){Future<SymbolResult> f=pool.submit(()->{String key=NativeApi.instrumentForSymbol(symbol);for(Holding h:holdings)if(h.symbol.equals(symbol)&&!h.instrumentKey.isEmpty()){key=h.instrumentKey;break;}if(key==null)throw new IllegalArgumentException("No ISIN or instrument mapping for daily history");return new SymbolResult(symbol,PortfolioResearch.analyze(api.daily(key)));});futures.add(f);owners.put(f,symbol);}
            for(Future<SymbolResult> f:futures){try{SymbolResult r=f.get();results.put(r.symbol,r.result);}catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();errors.put(owners.get(f),safe(cause.getMessage()));}}
            pool.shutdownNow();handler.post(()->{portfolioBusy=false;portfolioResults.clear();portfolioResults.putAll(results);portfolioErrors.clear();portfolioErrors.putAll(errors);growthCandidates.clear();for(Map.Entry<String,PortfolioResearch.Result> e:results.entrySet())if(!containsHolding(e.getKey())&&PortfolioResearch.isGrowthCandidate(e.getValue()))growthCandidates.add(e.getKey());growthCandidates.sort((a,b)->Integer.compare(portfolioResults.get(b).score,portfolioResults.get(a).score));render();Toast.makeText(this,"Daily-candle research complete · "+results.size()+" symbols scored",Toast.LENGTH_LONG).show();});
        });
    }

    private JSONArray otherAssets(){try{return new JSONArray(getPreferences(0).getString("other_assets_v1","[]"));}catch(Exception e){return new JSONArray();}}
    private void saveOtherAssets(JSONArray rows){getPreferences(0).edit().putString("other_assets_v1",rows.toString()).apply();}
    private void renderOtherAssets(){
        LinearLayout form=card();form.addView(text(ASSET_TYPES[portfolioAsset],18,colorText()));
        form.addView(text("Track units and prices in the original currency. Enter the latest price or NAV manually. Live quotes are not connected for this asset class.",12,colorMuted()));
        EditText name=smallInput("Instrument name / symbol"),qty=smallInput("Units / quantity"),cost=smallInput("Average cost"),price=smallInput("Last price / NAV (optional)");
        for(EditText f:new EditText[]{qty,cost,price})f.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(name);form.addView(qty);form.addView(cost);form.addView(price);
        final MutualNav.Fund[] selectedFund={null};
        if(portfolioAsset==2){
            Button find=button("Find AMFI scheme / NAV",false);LinearLayout choices=new LinearLayout(this);choices.setOrientation(LinearLayout.VERTICAL);
            find.setOnClickListener(v->{String q=name.getText().toString().trim();if(q.isEmpty()){name.setError("Enter a fund name or scheme code");return;}
                find.setEnabled(false);io.execute(()->{List<MutualNav.Fund> matches=null;String error="";
                    try{matches=MutualNav.search(q);}catch(Exception e){error=safe(e.getMessage());}
                    List<MutualNav.Fund> result=matches;String err=error;handler.post(()->{find.setEnabled(true);choices.removeAllViews();
                        if(result==null||result.isEmpty()){choices.addView(text(err.isEmpty()?"No matching schemes.":err,12,colorMuted()));return;}
                        choices.addView(text("Select the exact plan and option",12,colorMuted()));
                        for(MutualNav.Fund f:result){Button pick=button(f.name+" · "+f.code+" · ₹"+f.nav+" · "+f.date,false);
                            pick.setOnClickListener(w->{selectedFund[0]=f;name.setText(f.name);price.setText(String.valueOf(f.nav));choices.removeAllViews();choices.addView(text("AMFI NAV date "+f.date,12,colorAccent()));});choices.addView(pick);}
                    });});});
            form.addView(find);form.addView(choices);
            Button refresh=button("Refresh saved AMFI NAVs",false);refresh.setOnClickListener(v->refreshMutualNav());form.addView(refresh);
        }
        Spinner currency=new Spinner(this);currency.setAdapter(spinnerAdapter(new String[]{"INR","USD","EUR","GBP"}));currency.setSelection(portfolioAsset==1?1:0);form.addView(currency);
        Button add=button("Add holding",true);add.setOnClickListener(v->{try{
            String n=name.getText().toString().trim();double q=Double.parseDouble(qty.getText().toString()),c=Double.parseDouble(cost.getText().toString());
            String raw=price.getText().toString().trim();double px=raw.isEmpty()?-1:Double.parseDouble(raw);
            if(n.isEmpty()||q<=0||c<0||px< -1)throw new IllegalArgumentException();
            JSONArray rows=otherAssets();rows.put(new JSONObject().put("asset",portfolioAsset).put("name",n).put("qty",q).put("cost",c).put("price",px).put("currency",selectedFund[0]!=null?"INR":currency.getSelectedItem().toString())
                .put("schemeCode",selectedFund[0]!=null&&selectedFund[0].name.equals(n)?selectedFund[0].code:"")
                .put("navDate",selectedFund[0]!=null&&selectedFund[0].name.equals(n)?selectedFund[0].date:""));
            saveOtherAssets(rows);render();
        }catch(Exception e){Toast.makeText(this,"Enter a name, positive quantity and valid cost.",Toast.LENGTH_LONG).show();}});form.addView(add);body.addView(form,spaceBottom());
        JSONArray rows=otherAssets();boolean found=false;
        for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||r.optInt("asset")!=portfolioAsset)continue;found=true;final int position=i;
            LinearLayout card=card();String cur=r.optString("currency","INR");double q=r.optDouble("qty"),c=r.optDouble("cost"),px=r.optDouble("price",-1);
            card.addView(text(r.optString("name"),16,colorText()));if(!r.optString("navDate").isEmpty())card.addView(text("AMFI NAV date "+r.optString("navDate"),11,colorAccent()));card.addView(text("Units "+format(q)+" · average "+cur+" "+format(c),12,colorMuted()));
            if(px>=0){double pnl=(px-c)*q;card.addView(text("Value "+cur+" "+format(px*q)+" · P&L "+cur+" "+format(pnl),13,priceColor(pnl)));}
            else card.addView(text("Price unavailable",12,colorMuted()));
            Button edit=button("Edit price / holding",false);edit.setOnClickListener(v->{try{
                JSONArray updated=otherAssets();JSONObject current=updated.getJSONObject(position);EditText input=new EditText(this);input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);input.setHint("Latest price / NAV");if(px>=0)input.setText(String.valueOf(px));
                new android.app.AlertDialog.Builder(this).setTitle("Update "+current.optString("name")).setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{double value=Double.parseDouble(input.getText().toString());if(value<0)throw new IllegalArgumentException();current.put("price",value);saveOtherAssets(updated);render();}catch(Exception e){Toast.makeText(this,"Enter a valid price.",Toast.LENGTH_SHORT).show();}}).show();
            }catch(Exception ignored){}});card.addView(edit);
            Button remove=button("Remove holding",false);remove.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setMessage("Remove this holding?").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{JSONArray updated=otherAssets();updated.remove(position);saveOtherAssets(updated);render();}).show());card.addView(remove);body.addView(card,spaceBottom());
        }
        if(!found){LinearLayout empty=card();empty.addView(text("No holdings in this section yet.",14,colorMuted()));body.addView(empty);}
    }

    private void refreshMutualNav(){refreshMutualNav(true);}
    private void refreshMutualNav(boolean announce){
        io.execute(()->{List<MutualNav.Fund> funds=null;String error="";
            try{funds=MutualNav.all();}catch(Exception e){error=safe(e.getMessage());}
            List<MutualNav.Fund> result=funds;String err=error;handler.post(()->{
                if(result==null){if(announce)Toast.makeText(this,"AMFI refresh failed: "+err,Toast.LENGTH_LONG).show();return;}
                Map<String,MutualNav.Fund> byCode=new HashMap<>();for(MutualNav.Fund f:result)byCode.put(f.code,f);
                JSONArray rows=otherAssets();int count=0;
                try{for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null||row.optInt("asset")!=2)continue;
                    MutualNav.Fund f=byCode.get(row.optString("schemeCode"));if(f!=null){row.put("price",f.nav);row.put("navDate",f.date);row.put("currency","INR");count++;}}
                    saveOtherAssets(rows);
                }catch(Exception ignored){}
                if("Portfolio".equals(tab)&&portfolioAsset==2)render();
                if(announce)Toast.makeText(this,"Updated "+count+" AMFI NAV(s).",Toast.LENGTH_SHORT).show();
            });});
    }
    private boolean containsHolding(String symbol){for(Holding h:holdings)if(h.symbol.equals(symbol))return true;return false;}
    private void loadHoldings(){try{lastPortfolioImportSummary=getPreferences(0).getString("portfolio_import_summary",lastPortfolioImportSummary);JSONArray a=new JSONArray(getPreferences(0).getString("portfolio_holdings","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)holdings.add(new Holding(o.optString("symbol"),o.optDouble("quantity"),o.optDouble("averageCost"),o.optString("displayName",o.optString("symbol")),o.optString("instrumentKey"),o.optDouble("statementBuyValue"),o.optDouble("statementClosePrice"),o.optDouble("statementCloseValue"),o.optDouble("statementUnrealizedPL")));}}catch(Exception ignored){}}
    private void saveHoldings(){try{JSONArray a=new JSONArray();for(Holding h:holdings)a.put(new JSONObject().put("symbol",h.symbol).put("quantity",h.quantity).put("averageCost",h.averageCost).put("displayName",h.displayName).put("instrumentKey",h.instrumentKey).put("statementBuyValue",h.statementBuyValue).put("statementClosePrice",h.statementClosePrice).put("statementCloseValue",h.statementCloseValue).put("statementUnrealizedPL",h.statementUnrealizedPL));getPreferences(0).edit().putString("portfolio_holdings",a.toString()).putString("portfolio_import_summary",lastPortfolioImportSummary).apply();}catch(Exception ignored){}}
    private String normalizeSymbol(String value){return value==null?"":value.trim().toUpperCase(Locale.US).replace("NSE:","").replace(".NS","").replace(".BO","").replace("-EQ","").replace(" ","");}
    private String normalizeHeader(String value){return value==null?"":value.toLowerCase(Locale.US).replace("&","and").replaceAll("[^a-z0-9]","");}
    private int findColumn(List<String> headers,String... names){for(int i=0;i<headers.size();i++){String h=normalizeHeader(headers.get(i));for(String n:names)if(h.equals(normalizeHeader(n)))return i;}return-1;}
    private int findHeaderRow(List<List<String>> rows,int[] cols){for(int i=0;i<Math.min(rows.size(),100);i++){List<String> row=rows.get(i);int sym=findColumn(row,"stock name","symbol","ticker","scrip","trading symbol","tradingsymbol","company name","security name","instrument name","name"),qty=findColumn(row,"quantity","qty","net qty","net quantity","quantity held","holding quantity","shares","units"),avg=findColumn(row,"average buy price","average price","avg cost","avg price","average cost","buy avg","buy price","cost price","purchase price"),buy=findColumn(row,"buy value","invested value","cost value");if(sym>=0&&qty>=0&&(avg>=0||buy>=0)){cols[0]=sym;cols[1]=qty;cols[2]=avg;cols[3]=findColumn(row,"isin","security isin");cols[4]=buy;cols[5]=findColumn(row,"closing price","close price","last traded price","last price","ltp","market price");cols[6]=findColumn(row,"closing value","close value","market value","current value");cols[7]=findColumn(row,"unrealised p&l","unrealized p&l","unrealised pnl","unrealized pnl","profit/loss","profit and loss");return i;}}throw new IllegalArgumentException("Could not find the Groww holdings table. Select an Excel/CSV file with Stock Name, Quantity, and Average buy price (or Buy value) columns.");}
    private List<Holding> parsePortfolioRows(List<List<String>> rows){if(rows==null||rows.isEmpty())throw new IllegalArgumentException("The selected workbook or CSV is empty.");int[] c=new int[8];int head=findHeaderRow(rows,c);Map<String,Holding> combined=new java.util.LinkedHashMap<>();int sourceRows=0,skipped=0;
        for(int i=head+1;i<rows.size();i++){List<String> row=rows.get(i);String name=cell(row,c[0]),isin=c[3]>=0?cell(row,c[3]).toUpperCase(Locale.US):"";if(name.isEmpty())continue;sourceRows++;double qty=parseOptionalNumber(cell(row,c[1]));if(!(qty>0)){skipped++;continue;}double buyValue=c[4]>=0?parseOptionalNumber(cell(row,c[4])):0,avg=c[2]>=0?parseOptionalNumber(cell(row,c[2])):0;if(!(avg>0)&&buyValue>0)avg=buyValue/qty;double closePrice=c[5]>=0?parseOptionalNumber(cell(row,c[5])):0,closeValue=c[6]>=0?parseOptionalNumber(cell(row,c[6])):0,statementPnl=c[7]>=0?parseOptionalNumber(cell(row,c[7])):0;
            String symbol=growwSymbol(name);if(symbol.isEmpty())symbol=isin.matches("[A-Z]{2}[A-Z0-9]{10}")?"ISIN_"+isin:normalizeSymbol(name);if(symbol.isEmpty()){skipped++;continue;}String key=isin.matches("[A-Z]{2}[A-Z0-9]{10}")?"NSE_EQ|"+isin:NativeApi.instrumentForSymbol(symbol);Holding h=new Holding(symbol,qty,avg,name,key,buyValue,closePrice,closeValue,statementPnl);Holding old=combined.get(symbol);if(old==null)combined.put(symbol,h);else{double total=old.quantity+qty,cost=old.averageCost>0&&avg>0?(old.averageCost*old.quantity+avg*qty)/total:Math.max(old.averageCost,avg),weightedClose=(old.statementClosePrice*old.quantity+closePrice*qty)/total;combined.put(symbol,new Holding(symbol,total,cost,old.displayName,key==null?old.instrumentKey:key,old.statementBuyValue+buyValue,weightedClose,old.statementCloseValue+closeValue,old.statementUnrealizedPL+statementPnl));}}
        List<Holding> out=new ArrayList<>(combined.values());if(out.isEmpty())throw new IllegalArgumentException("The holdings table was found, but no rows had a usable stock name and positive quantity.");int collapsed=Math.max(0,sourceRows-skipped-out.size());lastPortfolioImportSummary=sourceRows+" statement row(s) found · "+out.size()+" position(s) loaded"+(skipped>0?" · "+skipped+" row(s) skipped":"")+(collapsed>0?" · "+collapsed+" duplicate-symbol row(s) combined":"");return out;}
    private String growwSymbol(String value){String s=normalizeHeader(value);if(s.contains("bharatelectronics"))return"BEL";if(s.equals("bselimited")||s.equals("bse"))return"BSE";if(s.contains("divislaborator"))return"DIVISLAB";if(s.contains("gardenreach"))return"GRSE";if(s.contains("hblengineering"))return"HBLENGINE";if(s.contains("hindustanaeronautics"))return"HAL";if(s.contains("hindustanzinc"))return"HINDZINC";if(s.contains("mazagondock"))return"MAZDOCK";if(s.contains("multicommodityexchange"))return"MCX";if(s.contains("goldbees"))return"GOLDBEES";if(s.contains("netfsilver")||s.contains("silverb ees"))return"SILVERBEES";if(s.contains("oraclefinserv"))return"OFSS";String normalized=normalizeSymbol(value);return NativeApi.STOCK_KEYS.containsKey(normalized)?normalized:"";}
    private List<String> splitCsv(String line){List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();boolean quoted=false;char delimiter=detectDelimiter(line);for(int i=0;i<line.length();i++){char ch=line.charAt(i);if(ch=='"'){if(quoted&&i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}else quoted=!quoted;}else if(ch==delimiter&&!quoted){out.add(b.toString().trim());b.setLength(0);}else b.append(ch);}out.add(b.toString().trim());return out;}
    private char detectDelimiter(String line){int commas=0,tabs=0,semis=0;boolean quoted=false;for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"')quoted=!quoted;else if(!quoted){if(c==',')commas++;else if(c=='\t')tabs++;else if(c==';')semis++;}}return tabs>commas&&tabs>=semis?'\t':semis>commas?';':',';}
    private String cell(List<String> row,int index){return index<0||index>=row.size()?"":String.valueOf(row.get(index)).trim();}
    private double parseOptionalNumber(String value){if(value==null||value.trim().isEmpty()||value.equals("-"))return 0;String s=value.trim().replace(",","").replace("₹","").replace("%","").replaceAll("^[^0-9(+-]+","");boolean negative=s.startsWith("(")&&s.endsWith(")");s=s.replace("(","").replace(")","");try{double n=Double.parseDouble(s);return negative?-n:n;}catch(Exception e){return 0;}}
    private List<Holding> parsePortfolioFile(byte[] bytes){if(bytes==null||bytes.length==0)throw new IllegalArgumentException("The selected file is empty.");if(bytes.length>5*1024*1024)throw new IllegalArgumentException("Select an .xlsx or CSV file smaller than 5 MB.");if(bytes.length>3&&bytes[0]==0x50&&bytes[1]==0x4b)return parsePortfolioRows(readXlsxRows(bytes));String csv=new String(bytes,StandardCharsets.UTF_8).replace("\uFEFF","");String[] lines=csv.split("\\r?\\n");List<List<String>> rows=new ArrayList<>();for(String line:lines)if(!line.trim().isEmpty())rows.add(splitCsv(line));return parsePortfolioRows(rows);}
    private List<List<String>> readXlsxRows(byte[] bytes){
        try{
            Map<String,byte[]> entries=new HashMap<>();
            Map<String,byte[]> sheets=new java.util.TreeMap<>();
            int unpacked=0;
            try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
                ZipEntry e;byte[] buf=new byte[8192];
                while((e=zip.getNextEntry())!=null){
                    String name=e.getName();
                    if(e.isDirectory()||!(name.equals("xl/sharedStrings.xml")||name.matches("xl/worksheets/sheet\\d+\\.xml")))continue;
                    ByteArrayOutputStream out=new ByteArrayOutputStream();int n;
                    while((n=zip.read(buf))!=-1){unpacked+=n;if(unpacked>12*1024*1024)throw new IllegalArgumentException("Workbook contents exceed the safe 12 MB limit.");out.write(buf,0,n);}
                    if(name.equals("xl/sharedStrings.xml"))entries.put(name,out.toByteArray());else sheets.put(name,out.toByteArray());
                }
            }
            if(sheets.isEmpty())throw new IllegalArgumentException("No worksheets were found in this Excel workbook.");
            List<String> shared=new ArrayList<>();byte[] sharedBytes=entries.get("xl/sharedStrings.xml");
            if(sharedBytes!=null){org.w3c.dom.Document strings=parseXml(sharedBytes);NodeList sis=strings.getElementsByTagName("si");for(int i=0;i<sis.getLength();i++)shared.add(sis.item(i).getTextContent());}
            List<List<String>> bestRows=null;int bestCount=-1;
            for(byte[] sheet:sheets.values()){
                org.w3c.dom.Document doc=parseXml(sheet);NodeList rowNodes=doc.getElementsByTagName("row");List<List<String>> rows=new ArrayList<>();
                for(int i=0;i<rowNodes.getLength();i++){
                    Element row=(Element)rowNodes.item(i);NodeList cells=row.getElementsByTagName("c");Map<Integer,String> values=new java.util.TreeMap<>();int max=-1;
                    for(int j=0;j<cells.getLength();j++){
                        Element c=(Element)cells.item(j);int col=excelColumn(c.getAttribute("r"));if(col<0)continue;
                        String type=c.getAttribute("t"),value="";NodeList v=c.getElementsByTagName("v");
                        if(v.getLength()>0)value=v.item(0).getTextContent();else if("inlineStr".equals(type))value=c.getTextContent();
                        if("s".equals(type)&&!value.isEmpty())try{value=shared.get(Integer.parseInt(value));}catch(Exception ignored){}
                        values.put(col,value);max=Math.max(max,col);
                    }
                    List<String> vals=new ArrayList<>();for(int col=0;col<=max;col++)vals.add(values.getOrDefault(col,""));rows.add(vals);
                }
                int[] cols=new int[8];int head;
                try{head=findHeaderRow(rows,cols);}catch(IllegalArgumentException noTable){continue;}
                int count=0;for(int i=head+1;i<rows.size();i++)if(!cell(rows.get(i),cols[0]).isEmpty()&&parseOptionalNumber(cell(rows.get(i),cols[1]))>0)count++;
                if(count>bestCount){bestRows=rows;bestCount=count;}
            }
            if(bestRows==null)throw new IllegalArgumentException("No worksheet contains a Groww holdings table with Stock Name, Quantity, and Average buy price (or Buy value).");
            return bestRows;
        }catch(IllegalArgumentException e){throw e;}catch(Exception e){String detail=e.getMessage()==null?e.getClass().getSimpleName():e.getClass().getSimpleName()+": "+safe(e.getMessage());throw new IllegalArgumentException("Could not read the Groww .xlsx workbook ("+detail+"). Save it again as Excel Workbook (.xlsx) and retry.",e);}
    }
    private org.w3c.dom.Document parseXml(byte[] bytes)throws Exception{DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception ignored){}try{f.setFeature("http://xml.org/sax/features/external-general-entities",false);}catch(Exception ignored){}try{f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);}catch(Exception ignored){}try{f.setXIncludeAware(false);}catch(Exception ignored){}try{f.setExpandEntityReferences(false);}catch(Exception ignored){}return f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));}
    private int excelColumn(String ref){if(ref==null)return-1;int value=0,n=0;for(int i=0;i<ref.length();i++){char ch=ref.charAt(i);if(ch>='A'&&ch<='Z'){value=value*26+(ch-'A'+1);n++;}else if(ch>='a'&&ch<='z'){value=value*26+(ch-'a'+1);n++;}else break;}return n==0?-1:value-1;}
    private static final class ChatMessage{final String role,provider,content;ChatMessage(String r,String p,String c){role=r;provider=p==null?"Gemini":p;content=c==null?"":c;}}
    private static final class Holding{final String symbol;final double quantity,averageCost,statementBuyValue,statementClosePrice,statementCloseValue,statementUnrealizedPL;final String displayName,instrumentKey;Holding(String s,double q,double c){this(s,q,c,s,NativeApi.instrumentForSymbol(s),0,0,0,0);}Holding(String s,double q,double c,String name,String key){this(s,q,c,name,key,0,0,0,0);}Holding(String s,double q,double c,String name,String key,double buyValue,double closePrice,double closeValue,double statementPnl){symbol=s;quantity=q;averageCost=c;displayName=name==null||name.isEmpty()?s:name;instrumentKey=key==null?"":key;statementBuyValue=buyValue;statementClosePrice=closePrice;statementCloseValue=closeValue;statementUnrealizedPL=statementPnl;}}
    private static final class SymbolResult{final String symbol;final PortfolioResearch.Result result;SymbolResult(String s,PortfolioResearch.Result r){symbol=s;result=r;}}

    private void providerRow(String label,String... keys){boolean yes=false;String hint="";for(String key:keys){String value=env.getOrDefault(key,"").trim();if(!value.isEmpty()){yes=true;if(key.endsWith("CLIENT_ID"))hint=" · "+mask(value);}}LinearLayout c=card();c.setOrientation(LinearLayout.HORIZONTAL);TextView l=text(label,13,colorText());c.addView(l,new LinearLayout.LayoutParams(0,dp(38),1));c.addView(text((yes?"● Ready":"○ Not set")+hint,12,yes?colorAccent():colorMuted()));body.addView(c,spaceBottom());}
    private ArrayAdapter<String> spinnerAdapter(String[] options){return new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,options){private TextView row(String value,boolean dropdown){TextView t=text(value,14,colorText());t.setGravity(Gravity.CENTER_VERTICAL);t.setSingleLine(true);t.setPadding(dp(12),dp(4),dp(12),dp(4));t.setMinHeight(dp(46));t.setBackgroundColor(dropdown?colorPanelTop():colorPanel());return t;}@Override public View getView(int position,View convertView,android.view.ViewGroup parent){return row(getItem(position),false);}@Override public View getDropDownView(int position,View convertView,android.view.ViewGroup parent){return row(getItem(position),true);}};}
    private void ensureInputVisible(View target){if(scroll==null||target==null)return;scroll.post(()->{if(scroll==null||target.getParent()==null)return;Rect rect=new Rect();target.getDrawingRect(rect);scroll.offsetDescendantRectToMyCoords(target,rect);int bottom=scroll.getScrollY()+scroll.getHeight();if(rect.bottom+dp(20)>bottom)scroll.smoothScrollTo(0,Math.max(0,rect.bottom-scroll.getHeight()+dp(24)));});}
    private int portfolioActionColor(String action){if("BUY".equals(action))return Color.rgb(0,204,145);if("SELL".equals(action))return Color.rgb(246,84,103);return Color.rgb(245,171,66);}
    private void signInGoogle(){

        if(!googleUserName.isEmpty()){googleUserName="";googleUserEmail="";getPreferences(0).edit().remove("google_name").remove("google_email").apply();Toast.makeText(this,"Signed out on this phone.",Toast.LENGTH_SHORT).show();render();return;}

        String clientId=env==null?"":env.getOrDefault("GOOGLE_CLIENT_ID","").trim();if(clientId.isEmpty()){Toast.makeText(this,"Add your Google Web OAuth client ID in Settings > Edit configuration values first.",Toast.LENGTH_LONG).show();tab="Settings";render();return;}

        requestGoogleAccount(clientId,true);
    }
    private void requestGoogleAccount(String clientId,boolean authorizedOnly){
        try{GetGoogleIdOption option=new GetGoogleIdOption.Builder().setServerClientId(clientId).setFilterByAuthorizedAccounts(authorizedOnly).setAutoSelectEnabled(authorizedOnly).build();GetCredentialRequest request=new GetCredentialRequest.Builder().addCredentialOption(option).build();CredentialManager manager=CredentialManager.create(this);manager.getCredentialAsync(this,request,null,command->handler.post(command),new CredentialManagerCallback<GetCredentialResponse,GetCredentialException>(){

            @Override public void onResult(GetCredentialResponse response){Credential credential=response.getCredential();if(!(credential instanceof CustomCredential)||!GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())){Toast.makeText(MainActivity.this,"Google returned an unsupported credential.",Toast.LENGTH_LONG).show();return;}try{GoogleIdTokenCredential google=GoogleIdTokenCredential.createFrom(((CustomCredential)credential).getData());googleUserName=google.getDisplayName()==null?google.getId():google.getDisplayName();googleUserEmail=google.getId();getPreferences(0).edit().putString("google_name",googleUserName).putString("google_email",googleUserEmail).apply();Toast.makeText(MainActivity.this,"Signed in as "+googleUserEmail,Toast.LENGTH_LONG).show();render();}catch(Exception e){Toast.makeText(MainActivity.this,"Could not read the Google account: "+safe(e.getMessage()),Toast.LENGTH_LONG).show();}}

            @Override public void onError(GetCredentialException e){if(authorizedOnly&&e instanceof androidx.credentials.exceptions.NoCredentialException){requestGoogleAccount(clientId,false);return;}Toast.makeText(MainActivity.this,"Google sign-in failed: "+safe(e.getMessage())+". Check GOOGLE_CLIENT_ID and the Android app SHA-1 in Google Cloud.",Toast.LENGTH_LONG).show();}

        });}catch(Exception e){Toast.makeText(this,"Google sign-in could not start: "+safe(e.getMessage()),Toast.LENGTH_LONG).show();}

    }

    private void section(String name){TextView s=text(name,12,colorAccent());s.setPadding(dp(3),dp(8),dp(3),dp(3));body.addView(s);}

    private void refreshPrices(){long attempt=System.currentTimeMillis();if(priceBusy||!api.hasUpstox()||attempt-lastQuoteAttempt<10000)return;lastQuoteAttempt=attempt;priceBusy=true;io.execute(()->{try{JSONObject quotes=api.indexQuotes();boolean found=false;for(int i=0;i<3;i++){JSONObject q=findQuote(quotes,NativeApi.INDEX_KEYS[i],NativeApi.LABELS[i]);if(q==null)continue;double p=q.optDouble("last_price",0);if(p<=0)continue;double previous=q.optDouble("prev_close_price",0),net=q.optDouble("net_change",Double.NaN);if(previous<=0&&Double.isFinite(net))previous=p-net;JSONObject ohlc=q.optJSONObject("ohlc");double close=ohlc==null?q.optDouble("close_price",0):ohlc.optDouble("close",0);if(previous<=0&&close>0&&Math.abs(close-p)>0.000001)previous=close;price[i]=p;priceAvailable[i]=true;quoteChecked[i]=System.currentTimeMillis(); synchronized(quoteHistory[i]){java.util.ArrayList<Double> hist=quoteHistory[i];if(hist.isEmpty()||hist.get(hist.size()-1)!=p){hist.add(p);if(hist.size()>60)hist.remove(0);}}if(previous>0){change[i]=(p/previous-1)*100;changeAvailable[i]=Double.isFinite(change[i]);}else{changeAvailable[i]=false;}found=true;}if(!found)throw new IllegalStateException("Upstox returned no usable index prices.");lastPriceRefreshAt=System.currentTimeMillis();priceRefreshError="";}catch(Exception e){priceRefreshError=safe(e.getMessage());}finally{priceBusy=false;handler.post(()->{long now=System.currentTimeMillis();if(lastPriceRefreshAt>=attempt){for(int i=0;i<3;i++){if(priceAvailable[i]&&quoteChecked[i]>=attempt)observeChartQuote(i,price[i],now);if("Signals".equals(tab))paintIndexChart(i);}}if("Home".equals(tab))updateHomePrices();updateTopStatus();});}});}
    private JSONObject findQuote(JSONObject data,String key,String label){if(data.has(key))return data.optJSONObject(key);java.util.Iterator<String> it=data.keys();while(it.hasNext()){String k=it.next();JSONObject q=data.optJSONObject(k);if(q==null)continue;String ik=q.optString("instrument_key","");String sym=q.optString("symbol","");if(ik.equals(key)||k.contains(label.replace(" ",""))||sym.equalsIgnoreCase(label)||k.toLowerCase(Locale.US).contains(key.substring(key.indexOf('|')+1).toLowerCase(Locale.US)))return q;}return null;}

    private NativeApi.Bar copyBar(NativeApi.Bar b){
        NativeApi.Bar n=new NativeApi.Bar();n.time=b.time;n.open=b.open;n.high=b.high;n.low=b.low;n.close=b.close;n.volume=b.volume;n.oi=b.oi;return n;
    }
    private void observeChartQuote(int index,double quote,long now){
        if(!VoiceAssistant.isMarketSessionOpen()||quote<=0)return;
        long minute=now/60000*60;NativeApi.Bar b=formingBars[index];
        if(b==null||b.time!=minute){
            b=new NativeApi.Bar();b.time=minute;b.open=b.high=b.low=b.close=quote;formingBars[index]=b;
        }else{b.high=Math.max(b.high,quote);b.low=Math.min(b.low,quote);b.close=quote;}
    }
    private void paintIndexChart(int i){
        if(chartViews[i]==null||chartStatuses[i]==null||chartPrices[i]==null)return;
        List<NativeApi.Bar> bars=new ArrayList<>(),saved=chartByIndex.get(i);
        if(saved!=null)for(NativeApi.Bar b:saved)bars.add(copyBar(b));
        NativeApi.Bar live=formingBars[i];long minute=System.currentTimeMillis()/60000*60;
        if(live!=null&&live.time==minute&&VoiceAssistant.isMarketSessionOpen()){
            if(!bars.isEmpty()&&bars.get(bars.size()-1).time==minute)bars.set(bars.size()-1,copyBar(live));else bars.add(copyBar(live));
        }
        if(bars.size()>31)bars=new ArrayList<>(bars.subList(bars.size()-31,bars.size()));
        chartViews[i].setBars(bars);
        chartPrices[i].setText(priceAvailable[i]?rupee(price[i])+(changeAvailable[i]?" · "+signed(change[i])+"%":""):"Price unavailable");
        chartPrices[i].setTextColor(changeAvailable[i]?priceColor(change[i]):colorText());
        String state=!api.hasUpstox()?"Connect Upstox in Settings":chartChecked[i]==0?"Loading chart…":"Checked "+when(chartChecked[i])+" · auto refresh 15s";
        if(!chartErrors[i].isEmpty())state+=" · "+chartErrors[i];
        if(!bars.isEmpty())state+=" · last candle "+when(bars.get(bars.size()-1).time*1000);
        if(live!=null&&live.time==minute&&VoiceAssistant.isMarketSessionOpen())state+=" · forming candle";
        if(!VoiceAssistant.isMarketSessionOpen())state+=" · market closed";
        chartStatuses[i].setText(state);
    }
    private void loadIndexCharts(boolean force){
        if(chartBusy||!api.hasUpstox()||(!force&&System.currentTimeMillis()-chartAttempt<CHART_REFRESH_MS))return;
        chartBusy=true;chartAttempt=System.currentTimeMillis();
        chartRemaining=3;
        for(int i=0;i<3;i++){final int index=i;io.execute(()->{
            List<NativeApi.Bar> loaded=new ArrayList<>();String error="";
            try{List<NativeApi.Bar> bars=api.intraday(NativeApi.INDEX_KEYS[index]);
                if(bars.isEmpty())error="No candles returned";
                else loaded.addAll(bars.subList(Math.max(0,bars.size()-31),bars.size()));
            }catch(Exception e){error=safe(e.getMessage());}
            final String failure=error;
            handler.post(()->{
                long now=System.currentTimeMillis(),minute=now/60000*60;
                chartErrors[index]=failure;chartChecked[index]=now;
                List<NativeApi.Bar> completed=new ArrayList<>();
                for(NativeApi.Bar b:loaded){
                    if(b.time<minute)completed.add(b);
                    else if(b.time==minute&&VoiceAssistant.isMarketSessionOpen()){
                        NativeApi.Bar live=formingBars[index];
                        if(live!=null&&live.time==minute){
                            NativeApi.Bar merged=copyBar(b);merged.high=Math.max(b.high,live.high);
                            merged.low=Math.min(b.low,live.low);merged.close=live.close;formingBars[index]=merged;
                        }else formingBars[index]=copyBar(b);
                    }
                }
                if(!completed.isEmpty())chartByIndex.put(index,completed);
                if(foreground&&"Signals".equals(tab))paintIndexChart(index);
                if(--chartRemaining==0)chartBusy=false;
            });
        });}
    }
    private String newsKey(int topic,String symbol){return topic+"|"+(topic==1?symbol:"");}
    private void loadNews(boolean force){
        long now=System.currentTimeMillis();if(newsBusy||(!force&&now-newsAttempt<300000))return;
        newsBusy=true;newsAttempt=now;
        int topic=newsTopic;String symbol=newsSymbol;
        if("News".equals(tab)){newsStatus="Loading Google News headlines…"; }
        io.execute(()->{
            Map<String,List<MarketNews.Item>> loaded=new HashMap<>();String error="";
            int[] topics=VoiceAssistant.isEnabled(this)?new int[]{0,1,2}:new int[]{topic};
            for(int k:topics)try{loaded.put(newsKey(k,k==topic?symbol:""),MarketNews.fetch(k,k==topic?symbol:""));}catch(Exception e){error=safe(e.getMessage());}
            String err=error;
            handler.post(()->{
                newsBusy=false;
                for(Map.Entry<String,List<MarketNews.Item>> entry:loaded.entrySet()){
                    boolean initialized=newsSeen.containsKey("baseline:"+entry.getKey());
                    for(MarketNews.Item item:entry.getValue()){
                        String key=entry.getKey()+"|"+item.link;
                        if(initialized&&!newsSeen.containsKey(key)&&VoiceAssistant.isEnabled(this)&&voiceAssistant!=null)
                            voiceAssistant.speak("Market news. "+item.title);
                        newsSeen.put(key,true);
                    }
                    newsSeen.put("baseline:"+entry.getKey(),true);newsRows.put(entry.getKey(),entry.getValue());
                }
                newsStatus=err.isEmpty()?"Google News RSS · updated "+when(System.currentTimeMillis())+" IST":"Feed issue: "+err;
                if("News".equals(tab))render();
            });
        });
    }
    private void renderNews(){
        title("News & events","Google News headlines · indices, stocks and economic events");
        LinearLayout controls=card();Spinner topics=new Spinner(this);topics.setAdapter(spinnerAdapter(MarketNews.TOPICS));topics.setSelection(newsTopic);
        topics.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){if(newsTopic!=position){newsTopic=position;render();loadNews(true);}}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });controls.addView(topics);
        if(newsTopic==1){EditText symbol=new EditText(this);symbol.setSingleLine();symbol.setHint("Stock symbol, e.g. RELIANCE");symbol.setTextColor(colorText());symbol.setHintTextColor(colorMuted());symbol.setText(newsSymbol);controls.addView(symbol);
            Button search=button("Search stock news",false);search.setOnClickListener(v->{newsSymbol=symbol.getText().toString().trim().toUpperCase(Locale.US);loadNews(true);});controls.addView(search);}
        Button refresh=button("Refresh headlines",true);refresh.setOnClickListener(v->loadNews(true));controls.addView(refresh);
        controls.addView(text(newsStatus,12,colorMuted()));body.addView(controls,spaceBottom());
        List<MarketNews.Item> rows=newsRows.get(newsKey(newsTopic,newsSymbol));
        if(rows==null){LinearLayout empty=card();empty.addView(text("No headlines loaded. Tap Refresh headlines.",13,colorMuted()));body.addView(empty);return;}
        for(MarketNews.Item item:rows){LinearLayout card=card();card.addView(text(item.title,16,colorText()));card.addView(text(item.source+" · "+item.published,11,colorMuted()));
            Button open=button("Open article",false);open.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(item.link)));}catch(Exception e){Toast.makeText(this,"No browser available.",Toast.LENGTH_SHORT).show();}});card.addView(open);body.addView(card,spaceBottom());}
    }

    private void renderKeepingScroll(){
        int y=scroll==null?0:scroll.getScrollY();render();ScrollView currentScroll=scroll;
        if(currentScroll!=null)currentScroll.post(()->currentScroll.scrollTo(0,y));
    }
    private void runScan(boolean user){if(scanBusy)return;scanBusy=true;if("Signals".equals(tab))renderKeepingScroll();final boolean all=scanAllIndices;io.execute(()->{TradeJournal.refresh(this,api);List<SignalScanner.Result> results=new ArrayList<>();List<String> failures=new ArrayList<>();int first=all?0:selectedIndex,last=all?NativeApi.INDEX_KEYS.length:first+1;for(int i=first;i<last;i++){try{results.add(scanner.scan(i));}catch(Exception e){failures.add(NativeApi.LABELS[i]+": "+safe(e.getMessage()));}}handler.post(()->{scanBusy=false;if(results.isEmpty()){scannerMessage=failures.isEmpty()?"No scan result returned.":String.join(" · ",failures);if(scannerMessage.contains("market is closed"))expireIfPastClose();}else{for(SignalScanner.Result result:results)applyResult(result);if(all){refreshCurrent();int count=0;for(SignalScanner.Candidate candidate:activeByIndex)if(candidate!=null)count++;if(current!=null)scannerMessage="All 3 indices scanned · "+count+" confirmed setup"+(count==1?"":"s")+" active · highest score is "+current.label+" "+current.side+" at "+current.strength+"/100.";else{StringBuilder details=new StringBuilder("All 3 indices scanned · no confirmed setup. ");for(SignalScanner.Result result:results){if(details.length()>90)break;details.append(result.symbol).append(": ").append(result.message).append(". ");}scannerMessage=details.toString();}}else{SignalScanner.Result result=results.get(0);scannerMessage=result.message+" · "+result.pattern;}if(!failures.isEmpty())scannerMessage+=" · unavailable: "+String.join("; ",failures);}if("Signals".equals(tab))renderKeepingScroll();else if(user)Toast.makeText(this,scannerMessage,Toast.LENGTH_LONG).show();});});}
    private void refreshCurrent(){SignalScanner.Candidate best=null;long now=System.currentTimeMillis();for(SignalScanner.Candidate candidate:activeByIndex)if(candidate!=null&&candidate.validUntil>now&&(best==null||candidate.strength*.70+candidate.optionScore*.30>best.strength*.70+best.optionScore*.30))best=candidate;current=best;}
    private void applyResult(SignalScanner.Result r){
        if(r.closedAt>0&&r.pattern!=null&&voiceAssistant!=null&&VoiceAssistant.claimChartEvent(this,r.index,r.pattern))
            voiceAssistant.speak(NativeApi.LABELS[r.index]+". New chart event. "+r.pattern);
        researchByIndex[r.index]=r.research;if(!chartByIndex.containsKey(r.index))chartByIndex.put(r.index,r.chartBars);if(r.insights!=null)insightsByIndex.put(r.index,r.insights);if(r.candidate!=null)TradeJournal.displayed(this,r.candidate);if(r.closedAt<=0)return;int index=r.index;watchByIndex[index]=r.watchCandidate;SignalScanner.Candidate old=activeByIndex[index];if(old!=null&&old.validUntil<=System.currentTimeMillis()){expireSetup(index,"Setup validity ended");old=null;}if(old!=null){if(r.closedAt<=lastScannedClosedBars[index]){refreshCurrent();return;}lastScannedClosedBars[index]=r.closedAt;if(r.candidate!=null){invalidBars[index]=0;if(old.id().equals(r.candidate.id())){r.candidate.validUntil=old.validUntil;r.candidate.createdAt=old.createdAt;r.candidate.entry=old.entry;r.candidate.stop=old.stop;r.candidate.target=old.target;activeByIndex[index]=r.candidate;}else{TradeJournal.ended(this,old.id(),"Signal changed · outcome unknown");notifyTrade("Setup changed after a new confirmed signal · "+old.label,old.side+" "+format(old.strike)+" is no longer the active setup.","setup-exit-"+old.id()+"-"+r.closedAt);activeByIndex[index]=r.candidate;lastAlertIds[index]=r.candidate.id();notifyTrade("New confirmed setup · "+r.candidate.label,r.candidate.side+" "+format(r.candidate.strike)+" · strength "+r.candidate.strength+"/100 · valid until "+when(r.candidate.validUntil),r.candidate.id());}}else if(++invalidBars[index]>=2)expireSetup(index,"Setup invalidated after two closed candles failed confirmation");}else if(r.candidate!=null){activeByIndex[index]=r.candidate;lastScannedClosedBars[index]=r.closedAt;invalidBars[index]=0;String id=r.candidate.id();if(!id.equals(lastAlertIds[index])){lastAlertIds[index]=id;notifyTrade("Confirmed setup · "+r.candidate.label,r.candidate.side+" "+format(r.candidate.strike)+" · strength "+r.candidate.strength+"/100 · valid until "+when(r.candidate.validUntil),id);}}refreshCurrent();}
    private void scheduleRefresh(long delay){if(refreshLoop!=null)handler.removeCallbacks(refreshLoop);refreshLoop=()->{if(!foreground)return;refreshPrices();long now=System.currentTimeMillis();if("Signals".equals(tab)&&selectedMarket==0)loadIndexCharts(false);if(VoiceAssistant.isEnabled(this)&&now-newsAttempt>=300000)loadNews(false);if((("Signals".equals(tab)&&selectedMarket==0)||current!=null)&&!scanBusy&&now-lastAutomaticScanAt>=60000){lastAutomaticScanAt=now;runScan(false);}handler.postDelayed(refreshLoop,1000);};handler.postDelayed(refreshLoop,delay);}
    private void scheduleClock(){if(clockLoop!=null)handler.removeCallbacks(clockLoop);clockLoop=()->{if(!foreground)return;if(api.hasUpstox()&&VoiceAssistant.isMarketSessionOpen()&&VoiceAssistant.claimMarketOpen(this)&&voiceAssistant!=null)voiceAssistant.speak("The Indian market session is open. Monitoring Nifty, Bank Nifty and Sensex for confirmed setups.");boolean expired=false;for(int i=0;i<activeByIndex.length;i++){SignalScanner.Candidate candidate=activeByIndex[i];if(candidate!=null&&candidate.validUntil<=System.currentTimeMillis()){expireSetup(i,"Setup validity ended");expired=true;}else if(validityTexts!=null&&validityTexts[i]!=null&&candidate!=null)validityTexts[i].setText("Validity remaining: "+remaining(candidate.validUntil));}if(expired&&"Signals".equals(tab))render();handler.postDelayed(clockLoop,1000);};handler.postDelayed(clockLoop,1000);}
    private void expireIfPastClose(){boolean expired=false;for(int i=0;i<activeByIndex.length;i++){SignalScanner.Candidate candidate=activeByIndex[i];if(candidate!=null&&candidate.validUntil<=System.currentTimeMillis()){expireSetup(i,"Setup validity ended");expired=true;}}if(expired&&"Signals".equals(tab))render();}
    private void expireSetup(int index,String reason){SignalScanner.Candidate old=activeByIndex[index];if(old==null)return;TradeJournal.ended(this,old.id(),reason+" · outcome unknown");activeByIndex[index]=null;invalidBars[index]=0;lastAlertIds[index]="";refreshCurrent();notifyTrade(reason+" · "+old.label,old.side+" "+format(old.strike)+" is no longer active. If you entered, review your exit plan. No order was placed.","setup-exit-"+old.id()+"-"+lastScannedClosedBars[index]);}

    private void createNotificationChannel(){if(Build.VERSION.SDK_INT>=26){NotificationManager m=getSystemService(NotificationManager.class);m.createNotificationChannel(new NotificationChannel(CHANNEL,"Trade setup alerts",NotificationManager.IMPORTANCE_HIGH));}}
    private void requestNotificationPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQ_NOTIFICATIONS);}
    private void ensureTradeMonitor(){if(!foreground||!api.hasUpstox()||!getSharedPreferences(TradeMonitorService.PREFS,MODE_PRIVATE).getBoolean("trade_monitor_enabled",true))return;if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;try{Intent service=new Intent(this,TradeMonitorService.class);if(Build.VERSION.SDK_INT>=26)startForegroundService(service);else startService(service);}catch(RuntimeException e){Toast.makeText(this,"Could not start trade alerts: "+safe(e.getMessage()),Toast.LENGTH_LONG).show();}}
    private void stopTradeMonitor(){try{stopService(new Intent(this,TradeMonitorService.class));}catch(Exception ignored){}}
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==REQ_NOTIFICATIONS){if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)ensureTradeMonitor();else Toast.makeText(this,"Allow notifications in Android Settings to receive trade alerts.",Toast.LENGTH_LONG).show();}}
    private void notifyTrade(String title,String message,String id){if(!TradeNotifications.claim(this,id))return;if(voiceAssistant!=null)voiceAssistant.speak(title+". "+message);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;NotificationManager m=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);Intent i=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,1,i,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(pi).setAutoCancel(true);m.notify(id.hashCode(),b.build());}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        if(request==PICK_RESEARCH_FEED){io.execute(()->{String message;try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            if(in==null)throw new IllegalArgumentException("Cannot open file.");byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>5*1024*1024)throw new IllegalArgumentException("File exceeds 5 MB.");out.write(buf,0,n);}
            String json=out.toString("UTF-8");org.json.JSONArray bars=new org.json.JSONObject(json).optJSONArray("bars");if(bars==null||bars.length()==0)throw new IllegalArgumentException("Expected a bars array.");
            getSharedPreferences("research_feed",0).edit().putString("json",json).apply();message="Footprint imported. Refresh the scan.";
        }catch(Exception e){message="Footprint import failed: "+safe(e.getMessage());}String msg=message;handler.post(()->Toast.makeText(this,msg,Toast.LENGTH_LONG).show());});return;}
        if(request==EXPORT_JOURNAL){io.execute(()->{try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IllegalStateException("Could not open the destination.");out.write(("\uFEFF"+TradeJournal.csv(this)).getBytes(StandardCharsets.UTF_8));handler.post(()->Toast.makeText(this,"Trade journal exported.",Toast.LENGTH_LONG).show());}catch(Exception e){handler.post(()->Toast.makeText(this,"Export failed: "+safe(e.getMessage()),Toast.LENGTH_LONG).show());}});return;}if(request==PICK_ENV){io.execute(()->{String message;try{envStore.save(()->getContentResolver().openInputStream(uri));env=envStore.load();api=new NativeApi(env);scanner=new SignalScanner(api,this);globalScanner=new GlobalMarketScanner(api);message="Configuration imported and encrypted. Android settings are ready.";}catch(Exception e){message="Could not import file: "+safe(e.getMessage());}String finalMessage=message;handler.post(()->{stopTradeMonitor();Toast.makeText(this,finalMessage,Toast.LENGTH_LONG).show();render();if(api.hasUpstox()){refreshPrices();handler.postDelayed(this::ensureTradeMonitor,500);}});});}
        else if(request==PICK_PORTFOLIO){io.execute(()->{List<Holding> parsed=null;String message;try(ByteArrayOutputStream out=new ByteArrayOutputStream();InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IllegalArgumentException("Could not open selected file.");byte[] b=new byte[8192];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>5*1024*1024)throw new IllegalArgumentException("Select an .xlsx or CSV file smaller than 5 MB.");out.write(b,0,n);}parsed=parsePortfolioFile(out.toByteArray());message=lastPortfolioImportSummary;}catch(Exception e){message="Portfolio import failed: "+safe(e.getMessage());}List<Holding> finalParsed=parsed;String finalMessage=message;handler.post(()->{if(finalParsed!=null){holdings.clear();holdings.addAll(finalParsed);portfolioResults.clear();portfolioErrors.clear();growthCandidates.clear();saveHoldings();}Toast.makeText(this,finalMessage,Toast.LENGTH_LONG).show();render();});});}
    }

    private void title(String a,String b){String label="Home".equals(tab)?"MARKET TERMINAL":"Signals".equals(tab)?"OPTIONS INTEL":"Screener".equals(tab)?"STOCK RESEARCH":"Portfolio".equals(tab)?"PORTFOLIO":"AI".equals(tab)?"AI ANALYST":"CONFIGURATION";TextView eyebrow=text("●  "+label,10,colorAccent());eyebrow.setTypeface(null,Typeface.BOLD);eyebrow.setLetterSpacing(.12f);body.addView(eyebrow);TextView t=text(a,27,colorText());t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(3),0,0);body.addView(t);TextView sub=text(b,12,colorMuted());sub.setPadding(0,dp(3),0,dp(13));body.addView(sub);
        View rule=new View(this);rule.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{navAccent("Home"),navAccent("Signals"),navAccent("Screener")}));
        LinearLayout.LayoutParams ruleLp=new LinearLayout.LayoutParams(dp(72),dp(3));ruleLp.bottomMargin=dp(12);body.addView(rule,ruleLp);
    }
    private void configureSystemBars(){
        getWindow().setStatusBarColor(colorBg());getWindow().setNavigationBarColor(colorBg());
        int flags=light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR):0;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);c.setPadding(dp(14),dp(12),dp(14),dp(12));int index=cardIndex++;int accent=index%4==0?navAccent(tab):index%4==1?navAccent("Settings"):index%4==2?navAccent("Screener"):navAccent("Portfolio");
        c.setBackground(paletteSurface(accent,dp(14)));c.setElevation(dp(2));return c;}
    private LinearLayout.LayoutParams spaceBottom(){return new LinearLayout.LayoutParams(-1,-2){{bottomMargin=dp(10);}};}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(true);return t;}
    private Button button(String s,boolean primary){Button b=new Button(this);b.setText(s);b.setTextSize(12);b.setAllCaps(false);b.setTextColor(primary?Color.WHITE:colorText());b.setPadding(dp(12),dp(4),dp(12),dp(4));b.setBackground(background(primary?new int[]{Color.rgb(0,137,122),Color.rgb(37,100,200),Color.rgb(106,69,189)}:new int[]{colorPanelTop(),colorPanel()},dp(10)));if(primary)b.setTypeface(null,Typeface.BOLD);b.setElevation(dp(primary?3:1));return b;}
    private android.graphics.drawable.GradientDrawable background(int[] colors,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,colors);d.setCornerRadius(radius);d.setStroke(dp(1),light?Color.rgb(210,224,239):Color.rgb(60,81,112));return d;}
    private android.graphics.drawable.GradientDrawable round(int color,int radius){return background(new int[]{color,color},radius);}
    private int colorBg(){return light?Color.rgb(231,242,255):Color.rgb(23,34,56);}
    private int colorBgEnd(){return light?Color.rgb(246,237,255):Color.rgb(43,43,79);}
    private int colorPanel(){return light?Color.WHITE:Color.rgb(29,42,65);}
    private int colorPanelTop(){return light?Color.rgb(249,252,255):Color.rgb(38,55,81);}
    private int colorText(){return light?Color.rgb(23,43,66):Color.rgb(241,247,255);}
    private int colorMuted(){return light?Color.rgb(73,96,122):Color.rgb(174,193,219);}
    private int colorAccent(){return light?Color.rgb(0,118,105):Color.rgb(85,230,173);}
    private int priceColor(double n){return n>=0?colorAccent():(light?Color.rgb(185,43,66):Color.rgb(255,119,141));}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private boolean configured(String key){return env!=null&&!env.getOrDefault(key,"").trim().isEmpty();}private String mask(String s){return s.length()<5?"••••":s.substring(0,2)+"•••"+s.substring(s.length()-2);}private String safe(String s){if(s==null||s.trim().isEmpty())return"Unexpected error";return s.length()>240?s.substring(0,240):s;}private String format(double n){return NumberFormat.getNumberInstance(new Locale("en","IN")).format(n);}private String rupee(double n){return"₹"+String.format(Locale.US,"%,.2f",n);}private String signed(double n){return(n>=0?"+":"")+String.format(Locale.US,"%.2f",n);}private String when(long t){return java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.of("Asia/Kolkata")).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm 'IST'"));}private String remaining(long t){long s=Math.max(0,(t-System.currentTimeMillis())/1000);return String.format(Locale.US,"%02d:%02d",s/60,s%60);}
    private void updateHomePrices(){if(homePriceViews==null)return;for(int i=0;i<3;i++)if(homePriceViews[i]!=null){homePriceViews[i].setText(priceAvailable[i]?compactRupee(price[i]):"—");homePriceViews[i].setTextColor(priceAvailable[i]&&changeAvailable[i]?priceColor(change[i]):colorText());if(homeSparks[i]!=null)homeSparks[i].invalidate();if(homeChangeViews[i]!=null){homeChangeViews[i].setText(priceAvailable[i]?(changeAvailable[i]?signed(change[i])+"%":"Change unavailable"):"Add an Upstox token in Settings");homeChangeViews[i].setTextColor(priceAvailable[i]&&changeAvailable[i]?priceColor(change[i]):colorMuted());}}if(homeQuoteStatus!=null)homeQuoteStatus.setText(homeQuoteStatusText());}
    private String homeQuoteStatusText(){if(!api.hasUpstox())return"Import an Upstox token in Settings to load live prices.";if(lastPriceRefreshAt==0)return priceRefreshError.isEmpty()?"Waiting for the first Upstox quote update…":"Quote update failed · "+priceRefreshError;long age=Math.max(0,(System.currentTimeMillis()-lastPriceRefreshAt)/1000);return priceRefreshError.isEmpty()?"Upstox quotes · refreshed "+age+"s ago · auto refresh every 1s while app is open":"Quote refresh failed · "+priceRefreshError+" · last good update "+age+"s ago";}
    private void updateTopStatus(){if(topStatus==null)return;String source=api.hasUpstox()?"Upstox market data configured":"Import .env to enable live market data";topStatus.setText(source+(priceAvailable[0]?" · NIFTY "+rupee(price[0])+(changeAvailable[0]?" "+signed(change[0])+"%":" · change unavailable"):"")+(lastPriceRefreshAt>0?" · "+Math.max(0,(System.currentTimeMillis()-lastPriceRefreshAt)/1000)+"s ago":"")+(current!=null?" · Setup valid until "+when(current.validUntil):""));topStatus.setTextColor(current!=null?colorAccent():colorMuted());}
}
