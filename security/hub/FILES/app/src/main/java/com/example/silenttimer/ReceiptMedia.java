package com.example.silenttimer;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Local receipt photos only. Never accept a destination path from a backup. */
final class ReceiptMedia {
    static final int LIMIT=32*1024*1024, CHUNK=1024*1024, MAX=200;
    private static final String KEY="shopping_receipts";
    private static void require(boolean ok)throws IOException{if(!ok)throw new IOException("Invalid media transfer");}
    private static void active(long token)throws IOException{require(SecurityGate.matches(token));}
    static String digest(File f)throws Exception{
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[32768];int n,total=0;
            while((n=in.read(buf))!=-1){total+=n;require(total<=LIMIT);d.update(buf,0,n);}
            require(total>0);
        }
        StringBuilder s=new StringBuilder();
        for(byte b:d.digest())s.append(String.format(Locale.US,"%02x",b&255));
        return s.toString();
    }
    private static String records(Context c){return NexaStore.portableStore(c,0).getString(KEY,"[]");}
    private static void write(DataOutputStream out,String value,String pass)throws Exception{
        byte[] bytes=PortableBackupUtil.seal(value,pass).getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);out.write(bytes);
    }
    private static String read(DataInputStream in,String pass)throws Exception{
        int size=in.readInt();require(size>0&&size<=3*CHUNK);
        byte[] data=new byte[size];in.readFully(data);
        return PortableBackupUtil.open(new String(data,StandardCharsets.UTF_8),pass);
    }
    static int exportPhotos(Context c,OutputStream stream,String pass,long token)throws Exception{
        active(token);
        String before=records(c);
        JSONArray rows=new JSONArray(before),meta=new JSONArray();
        List<File> files=new ArrayList<>();long total=0;
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);
            String path=r.optString("localPath","");
            if(path.isEmpty())continue;
            active(token);require(AttachmentStore.isOwnedPath(c,path));
            File f=new File(path);total+=f.length();
            require(total<=256L*CHUNK&&files.size()<MAX);
            meta.put(new JSONObject().put("id",r.getString("id")).put("link",r.getString("sha256"))
                .put("hash",digest(f)).put("size",f.length()));
            files.add(f);
        }
        require(!files.isEmpty());
        DataOutputStream out=new DataOutputStream(stream);
        write(out,new JSONObject().put("kind","nexa-receipts-v1").put("photos",meta).toString(),pass);
        for(int i=0;i<files.size();i++){
            try(DataInputStream in=new DataInputStream(new FileInputStream(files.get(i)))){
                for(int left=meta.getJSONObject(i).getInt("size");left>0;left-=CHUNK){
                    active(token);byte[] b=new byte[Math.min(left,CHUNK)];in.readFully(b);
                    write(out,Base64.encodeToString(b,Base64.NO_WRAP),pass);
                }
                require(in.read()==-1);
            }
            require(digest(files.get(i)).equals(meta.getJSONObject(i).getString("hash")));
        }
        active(token);require(before.equals(records(c)));out.flush();return files.size();
    }
    private static void image(File f)throws Exception{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(f.getPath(),o);
        require(o.outWidth>0&&o.outHeight>0&&(long)o.outWidth*o.outHeight<=32000000L);
        o.inJustDecodeBounds=false;o.inSampleSize=Math.max(1,Math.max(o.outWidth,o.outHeight)/256);
        android.graphics.Bitmap b=BitmapFactory.decodeFile(f.getPath(),o);require(b!=null);b.recycle();
    }
    static int original(Context c,InputStream in,long token)throws Exception{
        active(token);String before=records(c);
        File f=File.createTempFile("receipt_",".tmp",c.getCacheDir());
        try{
            try(FileOutputStream out=new FileOutputStream(f)){
                byte[] buf=new byte[32768];int n,total=0;
                while((n=in.read(buf))!=-1){active(token);total+=n;require(total<=LIMIT);out.write(buf,0,n);}
                out.getFD().sync();
            }
            String hash=digest(f);
            JSONArray meta=new JSONArray().put(new JSONObject().put("id","").put("link",hash).put("hash",hash));
            return install(c,before,meta,Collections.singletonList(f),token);
        }finally{f.delete();}
    }
    static int restore(Context c,InputStream stream,String pass,long token)throws Exception{
        return process(c,stream,pass,token,false);
    }
    static int inspect(Context c,InputStream stream,String pass,long token)throws Exception{
        return process(c,stream,pass,token,true);
    }
    private static int process(Context c,InputStream stream,String pass,long token,boolean checkOnly)throws Exception{
        active(token);String before=checkOnly?null:records(c);
        DataInputStream in=new DataInputStream(stream);
        JSONObject manifest=new JSONObject(read(in,pass));
        require("nexa-receipts-v1".equals(manifest.getString("kind")));
        JSONArray meta=manifest.getJSONArray("photos");require(meta.length()>0&&meta.length()<=MAX);
        List<File> staged=new ArrayList<>();long total=0;
        try{
            for(int i=0;i<meta.length();i++){
                JSONObject row=meta.getJSONObject(i);int size=row.getInt("size");
                total+=size;require(size>0&&size<=LIMIT&&total<=256L*CHUNK&&!row.getString("id").isEmpty());
                File f=File.createTempFile("receipt_",".tmp",c.getCacheDir());staged.add(f);
                try(FileOutputStream out=new FileOutputStream(f)){
                    for(int left=size;left>0;left-=CHUNK){
                        active(token);byte[] b=Base64.decode(read(in,pass),Base64.NO_WRAP);
                        require(b.length==Math.min(left,CHUNK));out.write(b);
                    }
                    out.getFD().sync();
                }
                require(digest(f).equals(row.getString("hash")));
                if(checkOnly){
                    require(row.get("link") instanceof String&&row.get("id") instanceof String);
                    image(f);f.delete();
                }
            }
            require(in.read()==-1);active(token);
            if(checkOnly)return meta.length();
            return install(c,before,meta,staged,token);
        }finally{for(File f:staged)f.delete();}
    }
    private static int install(Context c,String before,JSONArray meta,List<File> files,long token)throws Exception{
        JSONArray rows=new JSONArray(before);
        Map<String,File> targets=new LinkedHashMap<>();
        int count=0;
        for(int i=0;i<meta.length();i++){
            active(token);JSONObject m=meta.getJSONObject(i);
            String hash=m.getString("hash"),id=m.getString("id");
            require(hash.matches("[a-f0-9]{64}"));
            File target=new File(AttachmentStore.moduleDir(c,"shopping"),hash+".img");
            boolean matched=false;
            for(int j=0;j<rows.length();j++){
                JSONObject r=rows.getJSONObject(j);
                if(!id.isEmpty()&&!id.equals(r.optString("id")))continue;
                if(!m.getString("link").equals(r.optString("sha256"))&&!hash.equals(r.optString("sha256")))continue;
                matched=true;
                String old=r.optString("localPath","");
                if(AttachmentStore.isOwnedPath(c,old)){
                    require(digest(new File(old)).equals(hash));continue;
                }
                r.put("localPath",target.getAbsolutePath());r.put("sha256",hash);
                targets.put(hash,files.get(i));count++;
            }
            require(matched||id.isEmpty());
        }
        if(count==0)return 0;
        for(File f:targets.values())image(f);
        synchronized(NexaStore.class){
            active(token);require(before.equals(records(c)));
            List<File> created=new ArrayList<>();boolean committed=false;
            try{
                for(Map.Entry<String,File> e:targets.entrySet()){
                    File dest=new File(AttachmentStore.moduleDir(c,"shopping"),e.getKey()+".img");
                    require(dest.getCanonicalFile().getParentFile().equals(AttachmentStore.moduleDir(c,"shopping").getCanonicalFile()));
                    if(!dest.exists()){
                        java.nio.file.Files.move(e.getValue().toPath(),dest.toPath());created.add(dest);
                    }
                    require(AttachmentStore.isOwnedPath(c,dest.getPath())&&digest(dest).equals(e.getKey()));
                }
                active(token);require(before.equals(records(c)));
                SharedPreferences prefs=NexaStore.portableStore(c,0);
                String next=rows.toString();
                committed=NexaStore.commitChanges(prefs,Collections.singletonMap(KEY,next));
                require(committed&&next.equals(records(c)));
                return count;
            }finally{if(!committed)for(File f:created)f.delete();}
        }
    }
}
