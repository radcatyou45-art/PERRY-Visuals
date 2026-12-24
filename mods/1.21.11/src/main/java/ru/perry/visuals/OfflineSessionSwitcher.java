package ru.perry.visuals;

import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Updates the local offline session only; servers still control authentication and access. */
public final class OfflineSessionSwitcher {
 private OfflineSessionSwitcher(){}
 public static boolean apply(String nickname){
  if(nickname==null||!nickname.matches("[A-Za-z0-9_]{3,16}"))return false;
  try {
   Class<?> mcClass=Class.forName("net.minecraft.client.MinecraftClient"); Object mc=mcClass.getMethod("getInstance").invoke(null);
   Class<?> sessionClass; try{sessionClass=Class.forName("net.minecraft.client.session.Session");}catch(ClassNotFoundException e){sessionClass=Class.forName("net.minecraft.client.util.Session");}
   String uuid=UUID.nameUUIDFromBytes(("OfflinePlayer:"+nickname).getBytes(StandardCharsets.UTF_8)).toString().replace("-","");
   Object session=null;
   for(Constructor<?> c:sessionClass.getDeclaredConstructors()){Class<?>[] p=c.getParameterTypes();Object[] a=new Object[p.length];int strings=0;boolean valid=true;for(int i=0;i<p.length;i++){if(p[i]==String.class){a[i]=strings==0?nickname:(strings==1?uuid:"");strings++;}else if(p[i]==Optional.class)a[i]=Optional.empty();else if(p[i].isEnum()){Object found=null;for(Object e:p[i].getEnumConstants())if(e.toString().equalsIgnoreCase("OFFLINE")||e.toString().equalsIgnoreCase("LEGACY")){found=e;break;}if(found==null&&p[i].getEnumConstants().length>0)found=p[i].getEnumConstants()[0];a[i]=found;}else if(p[i]==boolean.class)a[i]=false;else if(p[i]==int.class)a[i]=0;else {valid=false;break;}}if(valid&&strings>=3){c.setAccessible(true);session=c.newInstance(a);break;}}
   if(session==null)return false;Field f=mcClass.getDeclaredField("session");f.setAccessible(true);f.set(mc,session);return true;
  }catch(Throwable t){t.printStackTrace();return false;}
 }
}
