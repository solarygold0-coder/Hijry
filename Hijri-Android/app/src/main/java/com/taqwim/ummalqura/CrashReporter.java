package com.taqwim.ummalqura;
import android.content.Context;import android.os.Build;import java.io.*;
public final class CrashReporter {
 private static boolean installed;
 private static String version(Context context){try{return context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName;}catch(Exception ignored){return "unknown";}}
 public static synchronized void install(Context context){if(installed)return;installed=true;final Context app=context.getApplicationContext();final Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){public void uncaughtException(Thread t,Throwable error){try{PrintWriter writer=new PrintWriter(new OutputStreamWriter(new FileOutputStream(new File(app.getFilesDir(),"last_crash.txt")),"UTF-8"));writer.println("Hijri "+version(app)+" / "+Build.MANUFACTURER+" "+Build.MODEL+" / Android "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")");error.printStackTrace(writer);writer.close();}catch(Exception ignored){}if(previous!=null)previous.uncaughtException(t,error);else android.os.Process.killProcess(android.os.Process.myPid());}});}
 public static String read(Context context){try{File f=new File(context.getFilesDir(),"last_crash.txt");if(!f.exists())return null;BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8"));StringBuilder text=new StringBuilder();String line;while((line=reader.readLine())!=null&&text.length()<20000)text.append(line).append('\n');reader.close();return text.toString();}catch(Exception ignored){return null;}}
 public static void clear(Context context){new File(context.getFilesDir(),"last_crash.txt").delete();}
}
