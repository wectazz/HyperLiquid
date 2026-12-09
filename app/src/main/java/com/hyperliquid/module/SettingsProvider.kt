package com.hyperliquid.module
import android.content.*
import android.database.Cursor
import android.net.Uri
import android.os.*
class SettingsProvider:ContentProvider() {
 override fun onCreate()=true
 override fun call(method:String,arg:String?,extras:Bundle?):Bundle {
  val c=requireNotNull(context)
  val uid=Binder.getCallingUid()
  val own=uid==android.os.Process.myUid()
  val system=runCatching { c.packageManager.getApplicationInfo("com.android.systemui",0).uid==uid }.getOrDefault(false)
  require(own || system) { "Caller not allowed" }
  val p=c.getSharedPreferences("settings",0)
  if(method=="report") {
   require(system)
   c.getSharedPreferences("diagnostics",0).edit().putString("status",extras?.getString("status")?.take(2000)).putLong("time",System.currentTimeMillis()).apply()
   return Bundle.EMPTY
  }
  require(method=="read")
  return Bundle().apply { for((k,v) in p.all) when(v) { is Boolean->putBoolean(k,v);is Float->putFloat(k,v) } }
 }
 override fun query(u:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,o:String?):Cursor?=null
 override fun getType(u:Uri):String?=null
 override fun insert(u:Uri,v:ContentValues?):Uri?=null
 override fun delete(u:Uri,s:String?,a:Array<out String>?)=0
 override fun update(u:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
}
