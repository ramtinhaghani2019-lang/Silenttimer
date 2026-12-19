package com.example.silenttimer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;

public final class AttachmentStore {
    private AttachmentStore(){}

    public static final class ImportResult {
        public String path="";
        public String sha256="";
        public boolean duplicate=false;
    }

    public static File mediaDir(Context c){
        File d=new File(c.getFilesDir(),"nexa_media");
        if(!d.exists())d.mkdirs();
        return d;
    }

    public static ImportResult importImage(Context c, Uri uri) throws Exception { return importImage(c,uri,"general"); }

    public static File moduleDir(Context c,String module){
        String safe=(module==null||module.trim().isEmpty())?"general":module.replaceAll("[^a-zA-Z0-9_-]","_");
        File d=new File(mediaDir(c),safe);if(!d.exists())d.mkdirs();return d;
    }

    public static ImportResult importImage(Context c, Uri uri,String module) throws Exception {
        ImportResult out=new ImportResult();
        File dir=moduleDir(c,module);
        File temp=File.createTempFile("nexa_",".img",dir);
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream fos=new FileOutputStream(temp)){
            if(in==null)throw new IllegalStateException("فایل قابل خواندن نیست");
            byte[] buf=new byte[8192];int n;
            long size=0;while((n=in.read(buf))!=-1){size+=n;if(size>32L*1024*1024)throw new java.io.IOException("Image too large");fos.write(buf,0,n);md.update(buf,0,n);}
        }catch(Exception e){temp.delete();throw e;
        }
        StringBuilder sb=new StringBuilder();for(byte b:md.digest())sb.append(String.format(Locale.US,"%02x",b));
        out.sha256=sb.toString();
        File target=new File(dir,out.sha256+".img");
        if(target.exists()){
            out.duplicate=true;temp.delete();
        }else if(!temp.renameTo(target)){
            try(FileInputStream in=new FileInputStream(temp);FileOutputStream fos=new FileOutputStream(target)){
                byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)fos.write(buf,0,n);
            }
            temp.delete();
        }
        out.path=target.getAbsolutePath();return out;
    }

    public static long totalBytes(Context c){return bytesRecursive(mediaDir(c));}
    private static long bytesRecursive(File d){long n=0;File[]fs=d.listFiles();if(fs!=null)for(File f:fs)n+=f.isDirectory()?bytesRecursive(f):f.length();return n;}
    public static int count(Context c){return countRecursive(mediaDir(c));}
    private static int countRecursive(File d){int n=0;File[]fs=d.listFiles();if(fs!=null)for(File f:fs)n+=f.isDirectory()?countRecursive(f):1;return n;}
    public static int countModule(Context c,String module){return countRecursive(moduleDir(c,module));}
    public static long bytesModule(Context c,String module){return bytesRecursive(moduleDir(c,module));}
    public static String humanSize(long bytes){double mb=bytes/1024.0/1024.0;if(mb>=1)return String.format(Locale.US,"%.1f MB",mb);double kb=bytes/1024.0;return String.format(Locale.US,"%.0f KB",kb);}
    static boolean isOwnedPath(Context c,String path){
        if(c==null||path==null||path.isEmpty())return false;
        try{File root=mediaDir(c).getCanonicalFile(),file=new File(path).getCanonicalFile();
            return file.getPath().startsWith(root.getPath()+File.separator)&&file.isFile()&&file.getName().endsWith(".img");
        }catch(Exception e){return false;}
    }
    public static void deletePath(Context c,String path){if(!isOwnedPath(c,path))return;try{new File(path).delete();}catch(Exception ignored){}}

    public static void deleteAll(Context c){deleteRecursive(mediaDir(c),false);}
    public static void deleteModule(Context c,String module){deleteRecursive(moduleDir(c,module),false);}
    private static void deleteRecursive(File d,boolean deleteSelf){File[]fs=d.listFiles();if(fs!=null)for(File f:fs){if(f.isDirectory())deleteRecursive(f,true);else f.delete();}if(deleteSelf)d.delete();}

    private static File existingModuleDir(Context c,String module){String safe=(module==null||module.trim().isEmpty())?"general":module.replaceAll("[^a-zA-Z0-9_-]","_");return new File(mediaDir(c),safe);}
    public static int countExistingModule(Context c,String module){File d=existingModuleDir(c,module);return d.exists()?countRecursive(d):0;}
    public static long bytesExistingModule(Context c,String module){File d=existingModuleDir(c,module);return d.exists()?bytesRecursive(d):0L;}
    public static void deleteExistingModule(Context c,String module){File d=existingModuleDir(c,module);if(d.exists())deleteRecursive(d,false);}

    public static boolean rotate90(Context c,String path){
        if(!isOwnedPath(c,path))return false;
        try{Bitmap src=BitmapFactory.decodeFile(path);if(src==null)return false;Matrix m=new Matrix();m.postRotate(90f);Bitmap out=Bitmap.createBitmap(src,0,0,src.getWidth(),src.getHeight(),m,true);boolean ok=saveBitmap(path,out);if(out!=src)out.recycle();src.recycle();return ok;}catch(Exception e){return false;}
    }

    /** Simple receipt crop: removes 7% from every edge; intended to trim surrounding table/background. */
    public static boolean cropMargins(Context c,String path){
        if(!isOwnedPath(c,path))return false;
        try{Bitmap src=BitmapFactory.decodeFile(path);if(src==null)return false;int dx=Math.max(1,Math.round(src.getWidth()*0.07f)),dy=Math.max(1,Math.round(src.getHeight()*0.07f));int w=src.getWidth()-2*dx,h=src.getHeight()-2*dy;if(w<100||h<100){src.recycle();return false;}Bitmap out=Bitmap.createBitmap(src,dx,dy,w,h);boolean ok=saveBitmap(path,out);if(out!=src)out.recycle();src.recycle();return ok;}catch(Exception e){return false;}
    }

    private static boolean saveBitmap(String path,Bitmap b)throws Exception{try(FileOutputStream fos=new FileOutputStream(path,false)){return b.compress(Bitmap.CompressFormat.JPEG,94,fos);}}
}
