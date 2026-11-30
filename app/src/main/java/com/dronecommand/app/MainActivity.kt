package com.dronecommand.app

import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

private val teal = Color(0xFF38D9BB)
private val panel = Color(0xFF15232E)
private val bg = Color(0xFF0B111A)
private val modules = listOf("Fleet" to "Aircraft profiles", "Batteries" to "Power management", "Inventory" to "Spare components", "Maintenance" to "Service history", "Checklists" to "Flight preparation", "Flight logs" to "Session records", "Engineering" to "Performance calculators", "Analytics" to "Fleet statistics")
class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val prefs = getSharedPreferences("command", MODE_PRIVATE)
  setContent {
   var page by remember { mutableStateOf("Home") }
   var name by remember { mutableStateOf(prefs.getString("operator", "") ?: "") }
   var fleet by remember { mutableStateOf(loadFleet(prefs.getString("fleet", "[]") ?: "[]")) }
   fun saveFleet(items: List<Aircraft>) { fleet=items; prefs.edit().putString("fleet", JSONArray().apply { items.forEach { put(it.json()) } }.toString()).apply() }
   BackHandler(page != "Home") { page="Home" }
   MaterialTheme(colorScheme = darkColorScheme(primary=teal, background=bg, surface=panel)) {
    Scaffold(containerColor=bg, bottomBar={
     NavigationBar(containerColor=panel) {
      listOf("Home","Fleet","Flight logs","Settings").forEach { item ->
       NavigationBarItem(selected=page==item,onClick={page=item},icon={Text(when(item){"Home"->"⌂";"Fleet"->"◇";"Flight logs"->"≡";else->"⚙"},fontSize=22.sp)},label={Text(item)})
      }
     }
    }) { padding ->
     Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
      Text("DRONE COMMAND",color=teal,fontSize=13.sp,fontWeight=FontWeight.Bold,letterSpacing=3.sp)
      Text(if(page=="Home") "Operations center" else page,fontSize=30.sp,fontWeight=FontWeight.Bold)
      if(page=="Home") {
       Text(if(name.isBlank()) "OFFLINE • LOCAL OPERATIONS" else "OPERATOR • "+name,color=teal,fontSize=12.sp)
       Card(colors=CardDefaults.cardColors(containerColor=panel)) {
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
         Text("FLEET OVERVIEW",color=teal,fontSize=12.sp)
         Text(if(fleet.isEmpty()) "No aircraft registered" else fleet.size.toString()+" aircraft registered",fontSize=23.sp)
         Text("Your aircraft and flight statistics will appear here.")
         Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
          listOf("Aircraft","Flights","Hours").forEach { label -> Column { Text(if(label=="Aircraft") fleet.size.toString() else "0",fontSize=28.sp,fontWeight=FontWeight.Bold);Text(label,fontSize=12.sp) } }
         }
        }
       }
       modules.chunked(2).forEach { pair ->
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
         pair.forEach { (title,subtitle) ->
          Card(Modifier.weight(1f).height(108.dp).clickable { page=title },colors=CardDefaults.cardColors(containerColor=panel)) {
           Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("◇",color=teal,fontSize=19.sp)
            Text(title,fontWeight=FontWeight.Bold)
            Text(subtitle,fontSize=11.sp,color=Color(0xFF9CAAB9))
           }
          }
         }
        }
       }
      } else if(page=="Fleet") {
       FleetScreen(fleet, ::saveFleet)
      } else if(page=="Settings") {
       OutlinedTextField(value=name,onValueChange={name=it;prefs.edit().putString("operator",it).apply()},label={Text("Operator name")},modifier=Modifier.fillMaxWidth())
       Text("Stored only on this device. No location or network permissions.")
       Text("Version "+packageManager.getPackageInfo(packageName,0).versionName)
      } else {
       Card(colors=CardDefaults.cardColors(containerColor=panel)) {
        Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
         Text(modules.firstOrNull{it.first==page}?.second ?: page,color=teal)
         Text("Module foundation ready",fontSize=21.sp)
         Text("Functional tools will be added in upcoming milestones.")
        }
       }
       OutlinedButton(onClick={page="Home"}) { Text("Back to dashboard") }
      }
     }
    }
   }
  }
 }
}

private val fields = listOf("Aircraft name","Configuration","Manufacturer / model","Serial number","Takeoff weight (kg)","Wingspan (cm)","Motor model","Motor KV","Propellers","ESC model","Flight controller","Battery configuration","Notes")
private val fieldHelp = listOf("A nickname you can recognize, e.g. Survey drone.","Select the aircraft layout, e.g. Hexacopter.","Brand and model, e.g. DJI Mini 4 Pro or Custom build.","Serial number printed on the aircraft or registration label.","Total ready-to-fly weight including battery and payload, in kilograms, e.g. 6.0.","Overall wingspan or maximum rotor-to-rotor span in centimeters, e.g. 106.","Motor brand and model, e.g. Multistar 5008.","Motor speed rating in RPM per volt, e.g. 330. Not motor RPM.","Propeller diameter × pitch in inches, e.g. 17 × 5.5.","Electronic speed controller brand, model and current rating, e.g. Hobbywing 40A.","Autopilot or flight controller model, e.g. Pixhawk.","Battery cell count and capacity, e.g. 6S 10000 mAh.","Any useful details, modifications or observations.")
private data class Aircraft(val id:String, val values:List<String>) {
 fun json()=JSONObject().put("id",id).put("values",JSONArray(values))
}
private fun loadFleet(raw:String):List<Aircraft> = runCatching {
 val arr=JSONArray(raw)
 List(arr.length()) { i ->
  val obj=arr.getJSONObject(i)
  val v=obj.getJSONArray("values")
  Aircraft(obj.getString("id"),List(fields.size){v.optString(it,"")})
 }
}.getOrDefault(emptyList())

@Composable
private fun FleetScreen(fleet:List<Aircraft>, save:(List<Aircraft>)->Unit) {
 var selected by remember { mutableStateOf<String?>(null) }
 var editing by remember { mutableStateOf(false) }
 var draft by remember { mutableStateOf(List(fields.size){""}) }
 var deleting by remember { mutableStateOf(false) }
 var advanced by remember { mutableStateOf(false) }
 var configMenu by remember { mutableStateOf(false) }
 val aircraft=fleet.firstOrNull{it.id==selected}
 BackHandler(editing || selected!=null) { if(editing) editing=false else selected=null }
 if(editing) {
  Text(if(aircraft==null) "REGISTER AIRCRAFT" else "EDIT AIRCRAFT",color=teal,fontWeight=FontWeight.Bold)
  Text("Only the aircraft name is required. Leave unknown specifications blank.",fontSize=13.sp)
  OutlinedTextField(value=draft[0],onValueChange={v->draft=draft.toMutableList().apply{set(0,v)}},label={Text("Aircraft name *")},placeholder={Text("e.g. Survey drone")},supportingText={Text(fieldHelp[0])},modifier=Modifier.fillMaxWidth(),singleLine=true)
  Text(fieldHelp[1],fontSize=12.sp,color=Color(0xFF9CAAB9))
  Box {
   OutlinedButton(onClick={configMenu=true},modifier=Modifier.fillMaxWidth()) { Text(draft[1].ifBlank{"Choose aircraft type"}+"  ▾") }
   DropdownMenu(expanded=configMenu,onDismissRequest={configMenu=false}) {
    listOf("Quadcopter","Hexacopter","Octocopter","Tricopter","Fixed wing","VTOL","Helicopter","Other").forEach { type ->
     DropdownMenuItem(text={Text(type)},onClick={draft=draft.toMutableList().apply{set(1,type)};configMenu=false})
    }
   }
  }
  listOf(2,4,10,11).forEach { i ->
   OutlinedTextField(value=draft[i],onValueChange={v->draft=draft.toMutableList().apply{set(i,v)}},label={Text(fields[i])},supportingText={Text(fieldHelp[i])},modifier=Modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=if(i==4) KeyboardType.Decimal else KeyboardType.Text))
  }
  OutlinedButton(onClick={advanced=!advanced},modifier=Modifier.fillMaxWidth()) { Text(if(advanced) "Hide advanced specifications" else "+ Advanced specifications (optional)") }
  if(advanced) {
   listOf(3,5,6,7,8,9,12).forEach { i ->
    OutlinedTextField(value=draft[i],onValueChange={v->draft=draft.toMutableList().apply{set(i,v)}},label={Text(fields[i])},supportingText={Text(fieldHelp[i])},modifier=Modifier.fillMaxWidth(),singleLine=i!=12,keyboardOptions=KeyboardOptions(keyboardType=if(i==5||i==7) KeyboardType.Decimal else KeyboardType.Text))
   }
  }
  val valid=draft[0].isNotBlank() && listOf(4,5,7).all { i -> draft[i].isBlank() || draft[i].toDoubleOrNull()?.let{it.isFinite() && it>0}==true }
  Text("Name required. Numeric specifications must be positive numbers.",fontSize=12.sp)
  Button(enabled=valid,modifier=Modifier.fillMaxWidth(),onClick={
   val item=Aircraft(aircraft?.id ?: UUID.randomUUID().toString(),draft.map{it.trim()})
   save(if(aircraft==null) fleet+item else fleet.map{if(it.id==item.id)item else it})
   selected=item.id;editing=false
  }) { Text("Save aircraft") }
  OutlinedButton(onClick={editing=false}) { Text("Cancel") }
 } else if(aircraft!=null) {
  Text(aircraft.values[0],fontSize=26.sp,fontWeight=FontWeight.Bold)
  Text(aircraft.values[1].ifBlank{"Configuration unspecified"},color=teal)
  Card(colors=CardDefaults.cardColors(containerColor=panel)) {
   Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    fields.drop(2).forEachIndexed { i,label ->
     Text(label.uppercase(),fontSize=11.sp,color=teal)
     Text(aircraft.values[i+2].ifBlank{"Not recorded"})
     HorizontalDivider(color=Color(0xFF293844))
    }
   }
  }
  Button(onClick={draft=aircraft.values;advanced=false;editing=true},modifier=Modifier.fillMaxWidth()) { Text("Edit aircraft") }
  OutlinedButton(onClick={deleting=true}) { Text("Delete aircraft",color=MaterialTheme.colorScheme.error) }
  TextButton(onClick={selected=null}) { Text("Back to fleet") }
  if(deleting) AlertDialog(onDismissRequest={deleting=false},title={Text("Delete aircraft?")},text={Text("This removes the saved aircraft profile.")},confirmButton={TextButton(onClick={save(fleet.filter{it.id!=aircraft.id});selected=null;deleting=false}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=false}){Text("Cancel")}})
 } else {
  Text(fleet.size.toString()+" REGISTERED AIRCRAFT",color=teal,fontSize=12.sp)
  Button(onClick={selected=null;draft=List(fields.size){""};advanced=false;editing=true},modifier=Modifier.fillMaxWidth()) { Text("+ Register aircraft") }
  if(fleet.isEmpty()) Text("Your fleet is empty. Register your first aircraft to get started.")
  fleet.forEach { item ->
   Card(Modifier.fillMaxWidth().clickable{selected=item.id},colors=CardDefaults.cardColors(containerColor=panel)) {
    Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
     Text(item.values[0],fontSize=22.sp,fontWeight=FontWeight.Bold)
     Text(item.values[1].ifBlank{"Aircraft"}+"  •  "+item.values[4].let{if(it.isBlank())"Weight not set" else it+" kg"},color=teal)
     Text(item.values[10].ifBlank{"Flight controller not set"},fontSize=13.sp)
     Text("VIEW PROFILE  ›",fontSize=12.sp,color=teal)
    }
   }
  }
 }
}
