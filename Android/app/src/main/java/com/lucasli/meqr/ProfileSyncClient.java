package com.lucasli.meqr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Private sync credentials never enter exports, exchange codes, or Android backups. */
final class ProfileSyncClient {
    static final String ENDPOINT = "https://profile.meqrcode.cn/sync-v1/";
    private final Context context;
    private final I18n i18n;
    private final File secrets;
    ProfileSyncClient(Context c) { context=c.getApplicationContext(); i18n=new I18n(context); secrets=new File(context.getNoBackupFilesDir(),"profile-sync"); secrets.mkdirs(); }
    static final class Failure extends IOException {
        final int status;
        /** 服务端 403 {"error":"revoked"}：本机已被引继下线，界面只提示、不删本地卡。 */
        final boolean revoked;
        Failure(int status,String message) { this(status,message,false); }
        Failure(int status,String message,boolean revoked) { super(message);this.status=status;this.revoked=revoked; }
    }
    private static final String REVOKED_KEY="sync_revoked_banner";
    static void markRevoked(Context context) {context.getSharedPreferences("settings",Context.MODE_PRIVATE).edit().putBoolean(REVOKED_KEY,true).apply();}
    static boolean hasRevokedBanner(Context context) {return context.getSharedPreferences("settings",Context.MODE_PRIVATE).getBoolean(REVOKED_KEY,false);}
    static void clearRevoked(Context context) {context.getSharedPreferences("settings",Context.MODE_PRIVATE).edit().remove(REVOKED_KEY).apply();}
    private SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        String alias="meqr.profile-sync.v1";
        if (!ks.containsAlias(alias)) {
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());g.generateKey();
        }
        return (SecretKey)ks.getKey(alias,null);
    }
    synchronized JSONObject secret(String id) throws Exception {
        AtomicFile file=new AtomicFile(new File(secrets,id));
        if (!file.getBaseFile().exists() && !new File(file.getBaseFile()+".bak").exists()) return null;
        byte[] bytes=file.readFully(); if(bytes.length<28) throw new IOException(i18n.t("syncErrCredentialCorrupt"));
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));
        c.updateAAD(id.getBytes(StandardCharsets.UTF_8));
        return new JSONObject(new String(c.doFinal(Arrays.copyOfRange(bytes,12,bytes.length)),StandardCharsets.UTF_8));
    }
    synchronized void saveSecret(String id,JSONObject value) throws Exception {
        AtomicFile file=new AtomicFile(new File(secrets,id));
        if (value==null) { file.delete();return; }
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());c.updateAAD(id.getBytes(StandardCharsets.UTF_8));
        byte[] encrypted=c.doFinal(value.toString().getBytes(StandardCharsets.UTF_8));
        FileOutputStream out=null;
        try { out=file.startWrite();out.write(c.getIV());out.write(encrypted);file.finishWrite(out); }
        catch(Exception e) {if(out!=null)file.failWrite(out);throw e;}
    }
    static String token() {byte[] b=new byte[32];new SecureRandom().nextBytes(b);return hex(b);}
    static String hex(byte[] bytes) {StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
    static String hash(byte[] bytes) throws Exception {return hex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    static JSONObject json(Object... pairs) throws Exception {JSONObject o=new JSONObject();for(int i=0;i<pairs.length;i+=2)o.put((String)pairs[i],pairs[i+1]);return o;}
    byte[] request(String path,String method,String token,byte[] body,boolean binary) throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(ENDPOINT+path).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setRequestMethod(method);
        if(token!=null)conn.setRequestProperty("Authorization","Bearer "+token);conn.setRequestProperty("Cache-Control","no-store");
        conn.setRequestProperty("Content-Type",binary?"application/octet-stream":"application/json");
        try {
            if(body!=null){conn.setDoOutput(true);conn.setFixedLengthStreamingMode(body.length);try(OutputStream out=conn.getOutputStream()){out.write(body);}}
            int status=conn.getResponseCode();
            // 引继码签发返回 201；现有 200/204 也统一按 2xx 处理，错误体留给下面的 revoked 判定。
            boolean ok=status>=200&&status<300;
            byte[] data;
            try(InputStream in=ok?conn.getInputStream():conn.getErrorStream()) {data=read(in,6*1024*1024);}
            if(!ok){
                String errorBody=new String(data,StandardCharsets.UTF_8);
                // 只认 403 + revoked；任何同步端点命中都记录主页持久提示，绝不自动删卡或重建。
                boolean revoked=status==403&&errorBody.toLowerCase(Locale.ROOT).contains("revoked");
                if(revoked)markRevoked(context);
                throw new Failure(status,statusError(path,status,errorBody,revoked),revoked);
            }
            return data;
        } finally {conn.disconnect();}
    }
    private String statusError(String path,int status,String body,boolean revoked) {
        if(revoked)return i18n.t("recoveryRevokedBanner");
        if(path.contains("recovery")){
            if(status==404)return i18n.t("recoveryErrNotFound");
            if(status==429)return i18n.t("recoveryErrTooFrequent");
        }
        switch(status) {
            case 401: case 403: return i18n.t("syncErrAuthorization");
            case 404: return i18n.t("syncErrNotFound");
            case 429: return i18n.t("syncErrTooFrequent");
            default: return i18n.tf("syncErrUnavailable",status);
        }
    }
    byte[] read(InputStream in,int limit) throws IOException {
        if(in==null)return new byte[0];ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[16384];int n;
        while((n=in.read(buffer))!=-1){if(out.size()+n>limit)throw new IOException(i18n.t("syncErrResponseLarge"));out.write(buffer,0,n);}return out.toByteArray();
    }
    JSONObject api(String path,String method,String token,JSONObject body) throws Exception {
        return new JSONObject(new String(request(path,method,token,body==null?null:body.toString().getBytes(StandardCharsets.UTF_8),false),StandardCharsets.UTF_8));
    }
    static String path(JSONObject b) throws Exception {return "profiles/"+b.getString("profileId");}
    static String deviceName() {return Build.MANUFACTURER+" "+Build.MODEL;}
    Map<String,byte[]> images(MeQrProfile p) throws Exception {
        Map<String,byte[]> result=new TreeMap<>();
        List<String> kinds=new ArrayList<>(Arrays.asList("avatar","background","banner"));
        List<String> paths=new ArrayList<>(Arrays.asList(p.avatarPath,p.backgroundPath,p.bannerPath));
        for(CardDecoration decoration:p.cardDecorations) {
            if(decoration==null||decoration.slot<0||decoration.slot>=3||decoration.imagePath==null||decoration.imagePath.isEmpty())continue;
            String kind="decoration"+decoration.slot;if(kinds.contains(kind))continue;
            kinds.add(kind);paths.add(decoration.imagePath);
        }
        for(int i=0;i<kinds.size();i++) {
            if(paths.get(i)==null||paths.get(i).isEmpty())continue;
            File f=new File(paths.get(i));int limit=(i==0?1:5)*1024*1024;boolean decoration=i>=3;
            byte[] data=null;
            if(f.length()<=limit) {try(InputStream in=new FileInputStream(f)){data=read(in,limit);}}
            boolean supported=data!=null&&data.length>4&&((data[0]==(byte)0xff&&data[1]==(byte)0xd8)||(data[0]==(byte)0x89&&data[1]==0x50&&data[2]==0x4e&&data[3]==0x47));
            if(!supported) {
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(paths.get(i),opts);
                opts.inJustDecodeBounds=false;opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>2560)opts.inSampleSize*=2;
                Bitmap bitmap=BitmapFactory.decodeFile(paths.get(i),opts);if(bitmap==null)throw new IOException(i18n.t("syncErrImageRead"));
                try{ByteArrayOutputStream out=new ByteArrayOutputStream();
                    // Stickers keep alpha; re-encoding them as JPEG would fill the
                    // transparent background with black.
                    bitmap.compress(decoration?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,decoration?100:85,out);
                    data=out.toByteArray();}finally{bitmap.recycle();}
            }
            if(data.length>limit)throw new IOException(i18n.t("syncErrImageLarge"));result.put(kinds.get(i),data);
        }
        return result;
    }
    static JSONObject document(MeQrProfile p,Map<String,byte[]> images) throws Exception {
        JSONArray items=new JSONArray(),tags=new JSONArray();
        for(MeQrItem item:p.qrItems) items.put(json("platform",item.platform,"customPlatformName",item.customPlatformName,"qrContent",item.qrContent));
        for(String name:p.tags) {
            TagReference ref=p.referenceFor(name);if(ref==null)ref=new TagReference(name);
            JSONArray colors=new JSONArray(),palette=new JSONArray();for(int color:p.tagColors(name))colors.put(CardTagColorPalette.hex(color));for(int color:ref.colors)palette.put(CardTagColorPalette.hex(color));
            JSONObject tag = json("name",ref.fallbackName,"catalogID",ref.catalogID,"mode",ref.modeFor(p.tagColorOverrides.get(name)),"colors",colors,"presetColors",palette,"solidColor",CardTagColorPalette.hex(ref.solid),"weight",p.tagTextWeight(name));
            if (ref.pairing != null) tag.put("pairing", ref.pairing.toJson());
            if (ref.appearance != null) tag.put("appearance", ref.appearance);
            if (ref.catalogKind != null) tag.put("catalogKind", ref.catalogKind);
            tags.put(tag);
        }
        JSONObject assets=new JSONObject();for(Map.Entry<String,byte[]> e:images.entrySet())assets.put(e.getKey(),hash(e.getValue()));
        JSONArray decorations=new JSONArray();
        for(CardDecoration decoration:p.cardDecorations) {
            if(decoration==null||decoration.slot<0||decoration.slot>=3||!images.containsKey("decoration"+decoration.slot))continue;
            JSONObject value=json("slot",decoration.slot,"rotation",(double)decoration.rotation,"scale",(double)decoration.scale);
            if(decoration.hasPosition()){value.put("x",decoration.x.doubleValue());value.put("y",decoration.y.doubleValue());}
            decorations.put(value);
        }
        return json("schemaVersion",1,"name",p.name,"subtitle",p.subtitle,
            // 富文本 runs 与纯文本字段并存：旧客户端仍能读 name/subtitle，
            // 新客户端可完整还原颜色/字号/粗斜体/下划线。
            "nameRuns",p.richName().toJsonArray(),"subtitleRuns",p.richSubtitle().toJsonArray(),
            "passSubtitle",p.passSubtitle,"template","rhodes".equals(p.template)?"rhodesPass":p.template,
            "backgroundColor",p.backgroundColor,"borderColor",p.borderColor,"textColor",p.textColor,"qrColor",p.qrColor,"cornerRadius",p.cornerRadius,
            "cardOpacity",Double.parseDouble(Float.toString(p.cardOpacity)),"qrItems",items,"tags",tags,"decorations",decorations,"assets",assets);
    }
    static boolean same(Object a,Object b) throws Exception {
        if(a==null||b==null)return a==b;
        if(a instanceof JSONObject && b instanceof JSONObject){JSONObject x=(JSONObject)a,y=(JSONObject)b;if(x.length()!=y.length())return false;Iterator<String> keys=x.keys();while(keys.hasNext()){String k=keys.next();if(!y.has(k)||!same(x.get(k),y.get(k)))return false;}return true;}
        if(a instanceof JSONArray && b instanceof JSONArray){JSONArray x=(JSONArray)a,y=(JSONArray)b;if(x.length()!=y.length())return false;for(int i=0;i<x.length();i++)if(!same(x.get(i),y.get(i)))return false;return true;}
        if(a instanceof Number && b instanceof Number)return Double.compare(((Number)a).doubleValue(),((Number)b).doubleValue())==0;
        return a.equals(b);
    }
    void upload(Map<String,byte[]> images,JSONObject b) throws Exception {
        for(byte[] data:images.values()) {
            JSONObject response=new JSONObject(new String(request(path(b)+"/assets","POST",b.getString("token"),data,true),StandardCharsets.UTF_8));
            if(!hash(data).equals(response.getString("hash")))throw new IOException(i18n.t("syncErrUploadVerify"));
        }
    }
    /** 有新 runs 就用富文本；旧版 document 没有 runs 时，文字相同则保留本机样式。 */
    private static void applyRichField(MeQrProfile profile, JSONObject doc, String textKey,
                                       String runsKey, boolean defaultBold) throws Exception {
        JSONArray runs = doc.optJSONArray(runsKey);
        if (runs != null) {
            RichText value = RichText.fromStored(runs, defaultBold);
            if (defaultBold) profile.setRichName(value);
            else profile.setRichSubtitle(value);
            return;
        }
        String text = doc.optString(textKey, "");
        RichText existing = defaultBold ? profile.richName() : profile.richSubtitle();
        // 没有 runs 的旧快照：文字未变时保留本机富文本，避免同步把样式清空。
        if (text.equals(existing.plainText())) return;
        if (defaultBold) profile.setPlainName(text);
        else profile.setPlainSubtitle(text);
    }

    /** Download and validate everything before handing a new model to the caller for atomic persistence. */
    MeQrProfile apply(JSONObject snapshot,MeQrProfile original,String token) throws Exception {
        JSONObject doc=snapshot.getJSONObject("document");
        if(doc.getInt("schemaVersion")!=1||doc.getJSONArray("qrItems").length()==0)throw new IOException(i18n.t("syncErrFormatUnsupported"));
        MeQrProfile p=MeQrProfile.fromJson(original.toJson());
        JSONObject assets=doc.getJSONObject("assets");Map<String,String> paths=new HashMap<>();
        Iterator<String> keys=assets.keys();
        while(keys.hasNext()) {
            String kind=keys.next(),digest=assets.getString(kind);if(!digest.matches("[a-f0-9]{64}"))throw new IOException(i18n.t("syncErrImageIdInvalid"));
            byte[] bytes=request("profiles/"+snapshot.getString("profileId")+"/assets/"+digest,"GET",token,null,true);
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
            if(!hash(bytes).equals(digest)||opts.outWidth<=0||opts.outHeight<=0||(long)opts.outWidth*opts.outHeight>25000000)throw new IOException(i18n.t("syncErrImageVerify"));
            File dir=new File(context.getFilesDir(),"images");dir.mkdirs();File f=new File(dir,"sync_"+digest);
            AtomicFile file=new AtomicFile(f);FileOutputStream out=null;
            try{out=file.startWrite();out.write(bytes);file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);throw e;}
            paths.put(kind,f.getAbsolutePath());
        }
        applyRichField(p, doc, "name", "nameRuns", true);
        applyRichField(p, doc, "subtitle", "subtitleRuns", false);
        p.passSubtitle=doc.getString("passSubtitle");String template=doc.getString("template"); p.template=("rhodesPass".equals(template)||"rhodes".equals(template))?"rhodes":"standard";
        p.backgroundColor=doc.getString("backgroundColor");p.borderColor=doc.getString("borderColor");p.textColor=doc.getString("textColor");p.qrColor=doc.getString("qrColor");
        p.cornerRadius=doc.getInt("cornerRadius");p.cardOpacity=(float)doc.getDouble("cardOpacity");
        p.avatarPath=paths.getOrDefault("avatar","");p.backgroundPath=paths.getOrDefault("background","");p.bannerPath=paths.getOrDefault("banner","");
        // Sticker layout is one whole-field unit, like tags/colors. Slots without
        // a referenced asset cannot be rendered and are dropped.
        p.cardDecorations.clear();
        JSONArray decorations=doc.optJSONArray("decorations");
        if(decorations!=null)for(int i=0;i<decorations.length();i++) {
            JSONObject value=decorations.optJSONObject(i);if(value==null)continue;
            int slot=value.optInt("slot",-1);if(slot<0||slot>=3)continue;
            String path=paths.get("decoration"+slot);if(path==null||p.decoration(slot)!=null)continue;
            CardDecoration decoration=new CardDecoration(slot,path,(float)value.optDouble("rotation",0),(float)value.optDouble("scale",1));
            if(value.has("x")&&!value.isNull("x")&&value.has("y")&&!value.isNull("y"))decoration.setPosition((float)value.optDouble("x",0.5),(float)value.optDouble("y",0.5));
            p.cardDecorations.add(decoration);
            if(p.cardDecorations.size()==3)break;
        }
        List<MeQrItem> previous=new ArrayList<>(p.qrItems);p.qrItems.clear();JSONArray items=doc.getJSONArray("qrItems");
        for(int i=0;i<items.length();i++){MeQrItem item=MeQrItem.fromJson(items.getJSONObject(i));if(i<previous.size())item.id=previous.get(i).id;p.qrItems.add(item);}p.syncLegacyFields();
        p.tags.clear();p.tagColorOverrides.clear();p.tagTextWeights.clear();p.tagReferences.clear();JSONArray tags=doc.getJSONArray("tags");
        for(int i=0;i<tags.length();i++) {
            JSONObject tag=tags.getJSONObject(i);String name=tag.optString("name","");if(name.isEmpty())continue;p.tags.add(name);TagReference ref=new TagReference(name);ref.catalogID=tag.optString("catalogID","");
            JSONArray palette=tag.optJSONArray("presetColors");
            if(palette!=null&&palette.length()>0){ref.colors=new int[Math.min(6,palette.length())];for(int j=0;j<ref.colors.length;j++)ref.colors[j]=CardTagColorPalette.parseHex(palette.optString(j),0xff6f7582);}
            ref.solid=CardTagColorPalette.parseHex(tag.optString("solidColor",""),ref.colors[0]);String mode=tag.optString("mode","preset");
            if("custom".equals(mode)){JSONArray colors=tag.optJSONArray("colors");List<String> values=new ArrayList<>();if(colors!=null)for(int j=0;j<colors.length();j++)values.add(colors.optString(j));ref.override=values.isEmpty()?null:String.join("|",values);}
            else ref.override="solid".equals(mode)?"@solid":"@preset";
            ref.pairing = TagPair.fromJson(tag.optJSONObject("pairing"));
            ref.appearance = tag.isNull("appearance") ? null : tag.optString("appearance", null);
            ref.catalogKind = tag.isNull("catalogKind") ? ref.catalogKind : tag.optString("catalogKind", ref.catalogKind);
            ref.textWeight=TagTextWeight.normalize(tag.optInt("weight",TagTextWeight.REGULAR));p.tagReferences.add(ref);p.tagColorOverrides.put(name,ref.override);p.setTagTextWeight(name,ref.textWeight);
        }
        return p;
    }
    JSONObject create(MeQrProfile p) throws Exception {
        JSONObject pending=secret("create-"+p.id);if(pending==null){pending=json("token",token());saveSecret("create-"+p.id,pending);}
        String token=pending.getString("token");JSONObject doc=document(p,images(p));doc.put("assets",new JSONObject());doc.put("decorations",new JSONArray());
        JSONObject snapshot=api("profiles","POST",token,json("document",doc,"deviceName",deviceName()));
        JSONObject b=binding(snapshot,token);saveSecret(p.id,b);saveSecret("create-"+p.id,null);return b;
    }

    // ---- 引继码：签发 / 状态 / 核销（1.10.0） ----
    private static final String RECOVERY_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static String normalizeRecoveryCode(String value) {
        return value == null ? "" : value.replace("-", "").replaceAll("\\s", "").toUpperCase(Locale.ROOT);
    }
    /** 展示用：20 位按 4 位一组，XXXX-XXXX-XXXX-XXXX-XXXX。 */
    static String formatRecoveryCode(String value) {
        String code = normalizeRecoveryCode(value);StringBuilder out = new StringBuilder();
        for (int i = 0; i < code.length(); i++) {if (i > 0 && i % 4 == 0) out.append('-');out.append(code.charAt(i));}
        return out.toString();
    }
    static boolean isRecoveryCode(String value) {
        String code = normalizeRecoveryCode(value);
        if (code.length() != 20) return false;
        for (int i = 0; i < code.length(); i++) if (RECOVERY_ALPHABET.indexOf(code.charAt(i)) < 0) return false;
        return true;
    }
    JSONObject issueRecoveryCode(JSONObject b) throws Exception {
        return api(path(b) + "/recovery-code", "POST", b.getString("token"), new JSONObject());
    }
    JSONObject recoveryStatus(JSONObject b) throws Exception {
        return api(path(b) + "/recovery-code/status", "GET", b.getString("token"), null);
    }
    /** 无鉴权核销；token 由客户端本地生成，核销成功后成为新设备凭证。 */
    JSONObject redeem(String code, String deviceName, String token) throws Exception {
        return api("recovery/redeem", "POST", null,
                json("code", formatRecoveryCode(code), "deviceName", deviceName, "token", token));
    }
    static JSONObject binding(JSONObject s,String token) throws Exception {return json("profileId",s.getString("profileId"),"deviceId",s.getString("deviceId"),"role",s.getString("role"),"revision",s.getInt("revision"),"token",token);}
    static final class Result {final MeQrProfile profile;final JSONObject binding;Result(MeQrProfile p,JSONObject b){profile=p;binding=b;}}
    Result sync(MeQrProfile p,String resolution) throws Exception {
        AppLog.event(context,"sync_attempt");
        try {
        JSONObject b=secret(p.id);if(b==null)throw new IOException(i18n.t("syncErrNotEnabled"));
        JSONObject baseline=b.optJSONObject("baseline");
        if(baseline!=null&&"rhodes".equals(baseline.optString("template")))baseline.put("template","rhodesPass");
        // Pre-upgrade baselines have no decorations key; normalize it so an empty
        // sticker set does not look like a local edit after the app updates.
        if(baseline!=null&&!baseline.has("decorations"))baseline.put("decorations",new JSONArray());
        Map<String,byte[]> images=images(p);JSONObject local=document(p,images),remote=api(path(b),"GET",b.getString("token"),null),remoteDoc=remote.getJSONObject("document");
        int revision=remote.getInt("revision");MeQrProfile updated=p;
        if("remote".equals(resolution)||(same(local,b.optJSONObject("baseline"))&&revision!=b.getInt("revision"))) {
            updated=apply(remote,p,b.getString("token"));b.put("baseline",document(updated,images(updated)));b.put("revision",revision);
        } else if(same(local,remoteDoc)) {b.put("baseline",local);b.put("revision",revision);}
        else if(!same(local,b.optJSONObject("baseline"))) {
            if(revision!=b.getInt("revision")&&!"local".equals(resolution))throw new Failure(409,i18n.t("syncConflictTitle"));
            upload(images,b);JSONObject saved=api(path(b),"PUT",b.getString("token"),json("document",local,"revision",revision));b.put("revision",saved.getInt("revision"));b.put("baseline",local);
        }
        AppLog.event(context,"sync_ok","ok");
        return new Result(updated,b);
        } catch (Failure failure) {
            AppLog.event(context,"sync_fail",String.valueOf(failure.status));
            throw failure;
        } catch (Exception error) {
            AppLog.event(context,"sync_fail","network");
            throw error;
        }
    }
}
