package com.hyperliquid.module

import android.os.Bundle
import android.content.Context
import android.graphics.Canvas
import android.view.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.*

class MainActivity:ComponentActivity() {
 private val prefs by lazy {getSharedPreferences("settings",0)}
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  setContent {
   val colors=if(isSystemInDarkTheme())darkColorScheme() else lightColorScheme()
   MiuixTheme(colors=colors) { Screen() }
  }
 }
 @Composable private fun Screen() {
  var page by rememberSaveable {mutableIntStateOf(0)}
  var revision by remember {mutableIntStateOf(0)}
  val tabs=listOf("Home","Physics","Liquid","Gestures","Settings")
  val icons=listOf(Icons.Default.Home,Icons.Default.Build,Icons.Default.Favorite,Icons.Default.Star,Icons.Default.Settings)
  Scaffold(bottomBar={NavigationBar {tabs.forEachIndexed {i,title->NavigationBarItem(selected=page==i,onClick={page=i},icon=icons[i],label=title)}}}) {padding->
   Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
    Text("HyperLiquid",fontSize=32.sp)
    Text(tabs[page],fontSize=22.sp)
    key(revision,page) {
     when(page) {
      0->{
       Text("HyperOS 4 • Android API 37 • Experimental")
       Toggle("enabled","Включить эффекты",false)
       Text("Пресет: "+prefs.getString("preset","Stock"))
       Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Presets.configurations.forEach { (name,c)->Button(onClick={
         prefs.edit().putString("preset",name).putBoolean("enabled",c.enabled).putFloat("stiffness",c.stiffness.toFloat()).putFloat("damping",c.damping.toFloat()).putFloat("mass",c.mass.toFloat()).putFloat("elasticity",c.elasticity.toFloat()).putFloat("velocity",c.velocity.toFloat()).putBoolean("liquid",c.liquid).putFloat("bridge",c.bridge.toFloat()).putBoolean("highlights",c.highlights).apply();revision++
        }) {Text(name)} }
       }
       val d=getSharedPreferences("diagnostics",0)
       Text(d.getString("status",null)?:"Нет отчёта SystemUI. Инъекция не подтверждена.")
       Text("Последний отчёт: "+d.getLong("time",0)+". Это время установки хуков, а не индикатор текущего соединения.")
       Text("Live Preview • перетащите фон пальцем")
       AndroidView(factory={Preview(it){readConfig()}},modifier=Modifier.fillMaxWidth().height(180.dp))
       Text("Проверки на телефоне нет. Настройки SystemUI обновляются при следующем касании острова.")
      }
      1->{Range("stiffness","Жёсткость",50f,800f,250f);Range("damping","Демпфирование",.2f,2f,.72f);Range("mass","Масса",.2f,3f,1f)}
      2->{Toggle("liquid","Жидкий хвост",true);Range("bridge","Толщина перемычки",.1f,1f,.45f);Toggle("highlights","Контурный блик",false);Text("Canvas/Path renderer. Разделение нескольких системных активностей ещё не реализовано.")}
      3->{Range("elasticity","Растяжение",0f,1f,.35f);Range("velocity","Инерция отпускания",0f,1f,.3f);Text("Штатная обработка жеста сохраняется. Текст и иконки не деформируются.")}
      4->{
       Text("Miuix 0.9.5-rc05 • тема следует системной")
       Text("Для восстановления выключите модуль в LSPosed и перезагрузитесь.")
       Button(onClick={prefs.edit().clear().apply();revision++}) {Text("Сбросить в Stock")}
       Button(onClick={
        val text="HyperLiquid experimental\n"+getSharedPreferences("diagnostics",0).getString("status","No SystemUI report")+"\n"+prefs.all
        startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,text),"Диагностика"))
       }) {Text("Экспорт диагностики")}
      }
     }
    }
   }
  }
 }
 @Composable private fun Toggle(key:String,title:String,default:Boolean) {
  var checked by remember {mutableStateOf(prefs.getBoolean(key,default))}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
   Text(title,modifier=Modifier.weight(1f));Switch(checked=checked,onCheckedChange={checked=it;prefs.edit().putBoolean(key,it).putString("preset","Custom").apply()})
  }
 }
 @Composable private fun Range(key:String,title:String,low:Float,high:Float,default:Float) {
  var value by remember {mutableFloatStateOf(prefs.getFloat(key,default).coerceIn(low,high))}
  Text("$title: %.2f".format(value))
  Slider(value=value,onValueChange={value=it;prefs.edit().putFloat(key,it).putString("preset","Custom").apply()},valueRange=low..high)
 }
 private fun readConfig():Config {val b=Bundle();for((k,v) in prefs.all)when(v){is Boolean->b.putBoolean(k,v);is Float->b.putFloat(k,v)};return Config.from(b).copy(enabled=true)}
}
private class Preview(c:Context,val config:()->Config):View(c) {
 private val motion=IslandMotion(this)
 override fun onDraw(canvas:Canvas) {super.onDraw(canvas);motion.config=config();val w=width.toFloat();val h=height.toFloat();val d=resources.displayMetrics.density;motion.draw(canvas,w/2-70*d,h/2-20*d,w/2+70*d,h/2+20*d,1f)}
 override fun onTouchEvent(event:MotionEvent):Boolean {motion.config=config();motion.touch(event);if(event.actionMasked==MotionEvent.ACTION_UP)performClick();return true}
 override fun performClick():Boolean {super.performClick();return true}
}
