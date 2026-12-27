package com.reimagined.winner;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.json.JSONObject;

public final class UpstoxLogin {
    private UpstoxLogin() {}
    private static String encode(String s) throws Exception {return URLEncoder.encode(s,"UTF-8");}
    public static String url(NativeApi api,String state) throws Exception {
        if(api.value("UPSTOX_CLIENT_ID").isEmpty()||api.value("UPSTOX_CLIENT_SECRET").isEmpty()||api.value("UPSTOX_REDIRECT_URI").isEmpty())
            throw new IllegalStateException("Configure the Upstox client ID, secret and redirect URI in Settings first.");
        return "https://api.upstox.com/v2/login/authorization/dialog?response_type=code&client_id="+encode(api.value("UPSTOX_CLIENT_ID"))+"&redirect_uri="+encode(api.value("UPSTOX_REDIRECT_URI"))+"&state="+encode(state);
    }
    public static String exchange(NativeApi api,String callback,String state) throws Exception {
        URI uri=new URI(callback.trim()),expected=new URI(api.value("UPSTOX_REDIRECT_URI"));
        if(!Objects.equals(uri.getScheme(),expected.getScheme())||!Objects.equals(uri.getAuthority(),expected.getAuthority())||!Objects.equals(uri.getPath(),expected.getPath()))
            throw new IllegalArgumentException("The callback URL must match UPSTOX_REDIRECT_URI.");
        Map<String,String> query=new HashMap<>();if(uri.getRawQuery()!=null)for(String part:uri.getRawQuery().split("&")){String[] p=part.split("=",2);if(p.length==2)query.put(URLDecoder.decode(p[0],"UTF-8"),URLDecoder.decode(p[1],"UTF-8"));}
        if(state.isEmpty()||!MessageDigest.isEqual(state.getBytes(StandardCharsets.UTF_8),query.getOrDefault("state","").getBytes(StandardCharsets.UTF_8)))
            throw new IllegalArgumentException("Login state did not match. Start again.");
        String code=query.getOrDefault("code","");if(code.isEmpty())throw new IllegalArgumentException("The callback contains no authorization code.");
        String body="code="+encode(code)+"&client_id="+encode(api.value("UPSTOX_CLIENT_ID"))+"&client_secret="+encode(api.value("UPSTOX_CLIENT_SECRET"))+"&redirect_uri="+encode(api.value("UPSTOX_REDIRECT_URI"))+"&grant_type=authorization_code";
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.upstox.com/v2/login/authorization/token").openConnection();
        c.setRequestMethod("POST");c.setConnectTimeout(12000);c.setReadTimeout(16000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");c.setInstanceFollowRedirects(false);
        try {
            try(OutputStream out=c.getOutputStream()){out.write(body.getBytes(StandardCharsets.UTF_8));}
            int status=c.getResponseCode();if(status!=200)throw new IllegalStateException("Upstox returned HTTP "+status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IllegalStateException("Unexpected token response.");out.write(buf,0,n);}
                String token=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)).optString("access_token","");
                if(token.isEmpty())throw new IllegalStateException("Upstox returned no access token.");return token;
            }
        } finally {c.disconnect();}
    }
}
