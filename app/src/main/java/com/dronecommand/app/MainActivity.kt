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
         val due=readService(prefs).count{serviceStatus(it) in listOf("OVERDUE","DUE TODAY","DUE SOON")}
         if(due>0) TextButton(onClick={page="Maintenance"}){Text("$due maintenance reminders",color=teal)}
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
      } else if(page=="Maintenance") {
       MaintenanceScreen(prefs,fleet)
      } else if(page=="Batteries" || page=="Inventory") {
       key(page) { StockScreen(page,prefs,fleet) }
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

@Composable
private fun StockScreen(page:String,prefs:android.content.SharedPreferences,fleet:List<Aircraft>) {
 val battery=page=="Batteries"
 val labels=if(battery) listOf("Battery name","Chemistry","Cells","Capacity (mAh)","C-rating","Charge cycles","Condition","Aircraft","Notes") else listOf("Part name","Category","Quantity","Low stock threshold","Notes")
 val help=if(battery) listOf("Unique label on your pack, e.g. Pack 01.","Choose the chemistry printed on the pack.","Number of cells in series, e.g. 6 for 6S.","Rated capacity printed on the label, e.g. 10000.","Discharge rating printed on the pack, e.g. 25.","Number of completed charge cycles.","Your own visual and performance assessment.","Optional aircraft assignment.","Record damage, measurements or other observations.") else listOf("Name of the spare component.","Choose the component type.","Number of usable spares currently available.","Warn when quantity is at or below this number.","Model, dimensions or compatibility details.")
 val storageKey=if(battery)"batteries_v1" else "inventory_v1"
 var records by remember { mutableStateOf(runCatching { val arr=JSONArray(prefs.getString(storageKey,"[]") ?: "[]"); List(arr.length()){i-> val row=arr.getJSONArray(i); List(labels.size){row.optString(it,"")} } }.getOrDefault(emptyList())) }
 fun persist(items:List<List<String>>) { records=items; prefs.edit().putString(storageKey,JSONArray().apply{items.forEach{put(JSONArray(it))}}.toString()).apply() }
 var edit by remember { mutableStateOf<Int?>(null) }
 var draft by remember { mutableStateOf(List(labels.size){""}) }
 var remove by remember { mutableStateOf<Int?>(null) }
 var menu by remember { mutableStateOf(-1) }
 BackHandler(edit!=null){edit=null}
 if(edit!=null) {
  Text(if(edit==-1)"ADD RECORD" else "EDIT RECORD",color=teal)
  labels.forEachIndexed { i,label ->
   val options=when {
    battery && i==1 -> listOf("LiPo","LiHV","Li-ion","LiFePO4","Other")
    battery && i==6 -> listOf("Not assessed","Good","Monitor","Retire")
    battery && i==7 -> listOf("Unassigned")+fleet.map{it.id}
    !battery && i==1 -> listOf("Propeller","Motor","ESC","Frame","Electronics","Connector","Fastener","Other")
    else -> emptyList()
   }
   if(options.isNotEmpty()) {
    Text(label,color=teal,fontSize=12.sp)
    fun display(v:String)=if(battery&&i==7) fleet.firstOrNull{it.id==v}?.values?.get(0) ?: if(v=="Unassigned"||v.isBlank())"Unassigned" else "Aircraft removed" else v
    Box {
     OutlinedButton(onClick={menu=i},modifier=Modifier.fillMaxWidth()){Text(display(draft[i]).ifBlank{"Choose "+label}+" ▾")}
     DropdownMenu(expanded=menu==i,onDismissRequest={menu=-1}){options.forEach{v->DropdownMenuItem(text={Text(display(v))},onClick={draft=draft.toMutableList().apply{set(i,v)};menu=-1})}}
    }
    Text(help[i],fontSize=12.sp)
   } else {
    val numeric=if(battery)i in 2..5 else i in 2..3
    OutlinedTextField(value=draft[i],onValueChange={v->draft=draft.toMutableList().apply{set(i,v)}},label={Text(label)},supportingText={Text(help[i])},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Number else KeyboardType.Text))
   }
  }
  val numericValid=if(battery) (2..5).all{i->draft[i].isBlank() || draft[i].toIntOrNull()?.let{if(i==5)it>=0 else it>0}==true} else (2..3).all{i->draft[i].toIntOrNull()?.let{it>=0}==true}
  Button(enabled=draft[0].isNotBlank()&&numericValid,onClick={val index=edit ?: -1; val item=draft.map{it.trim()};persist(if(index<0)records+listOf(item) else records.mapIndexed{i,v->if(i==index)item else v});edit=null},modifier=Modifier.fillMaxWidth()){Text("Save")}
  OutlinedButton(onClick={edit=null}){Text("Cancel")}
 } else {
  Text(records.size.toString()+" SAVED RECORDS",color=teal)
  Button(onClick={draft=List(labels.size){i->if(!battery&&i in 2..3 || battery&&i==5)"0" else ""};edit=-1},modifier=Modifier.fillMaxWidth()){Text(if(battery)"+ Add battery" else "+ Add spare part")}
  if(records.isEmpty()) Text("No records yet.")
  records.forEachIndexed { index,item ->
   Card(colors=CardDefaults.cardColors(containerColor=panel)){
    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text(item[0],fontSize=22.sp,fontWeight=FontWeight.Bold)
     if(battery){
      Text(listOf(item[1],item[2].takeIf{it.isNotBlank()}?.plus("S") ?: "",item[3].takeIf{it.isNotBlank()}?.plus(" mAh") ?: "").filter{it.isNotBlank()}.joinToString(" • "),color=teal)
      Text("Cycles: "+item[5].ifBlank{"0"}+" • "+item[6].ifBlank{"Not assessed"})
      Text("Aircraft: "+(fleet.firstOrNull{it.id==item[7]}?.values?.get(0) ?: "Unassigned"))
      if(item[1] in listOf("LiPo","LiHV")) item[2].toIntOrNull()?.let{cells->Text("Typical storage target: "+String.format(java.util.Locale.US,"%.2f",cells*3.8)+" V (3.8 V/cell). Follow pack manufacturer guidance.",fontSize=12.sp)}
      OutlinedButton(onClick={val n=item[5].toIntOrNull()?:0;if(n<Int.MAX_VALUE)persist(records.mapIndexed{i,v->if(i==index)v.toMutableList().apply{set(5,(n+1).toString())} else v})}){Text("+ Log charge cycle")}
     } else {
      val qty=item[2].toIntOrNull()?:0
      val low=item[3].toIntOrNull()?:0
      Text(item[1]+" • Quantity: "+qty,color=teal)
      if(qty<=low)Text("LOW STOCK",color=MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)
      Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
       OutlinedButton(enabled=qty>0,onClick={persist(records.mapIndexed{i,v->if(i==index)v.toMutableList().apply{set(2,(qty-1).toString())} else v})}){Text("− 1")}
       OutlinedButton(enabled=qty<Int.MAX_VALUE,onClick={persist(records.mapIndexed{i,v->if(i==index)v.toMutableList().apply{set(2,(qty+1).toString())} else v})}){Text("+ 1")}
      }
     }
     Row { TextButton(onClick={draft=item;edit=index}){Text("View / edit")};TextButton(onClick={remove=index}){Text("Delete",color=MaterialTheme.colorScheme.error)} }
    }
   }
  }
 }
 if(remove!=null) AlertDialog(onDismissRequest={remove=null},title={Text("Delete record?")},text={Text("This permanently removes this record.")},confirmButton={TextButton(onClick={persist(records.filterIndexed{i,_->i!=remove});remove=null}){Text("Delete")}},dismissButton={TextButton(onClick={remove=null}){Text("Cancel")}})
}

private fun readService(prefs:android.content.SharedPreferences):List<List<String>> = runCatching {
 val arr=JSONArray(prefs.getString("service_v1","[]") ?: "[]")
 List(arr.length()){i->val row=arr.getJSONArray(i);List(8){row.optString(it,"")}}
}.getOrDefault(emptyList())
private fun serviceStatus(row:List<String>):String {
 val due=runCatching{java.time.LocalDate.parse(row[4])}.getOrNull() ?: return "NO REMINDER"
 val days=java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(),due)
 return when {days<0->"OVERDUE";days==0L->"DUE TODAY";days<=7->"DUE SOON";else->"SCHEDULED"}
}
@Composable
private fun MaintenanceScreen(prefs:android.content.SharedPreferences,fleet:List<Aircraft>) {
 var records by remember {mutableStateOf(readService(prefs))}
 fun save(items:List<List<String>>){records=items;prefs.edit().putString("service_v1",JSONArray().apply{items.forEach{put(JSONArray(it))}}.toString()).apply()}
 var edit by remember {mutableStateOf<Int?>(null)}
 var draft by remember {mutableStateOf(List(8){""})}
 var menu by remember {mutableStateOf(-1)}
 var deleting by remember {mutableStateOf<Int?>(null)}
 var filter by remember {mutableStateOf("All")}
 val today=java.time.LocalDate.now().toString()
 fun aircraftName(id:String)=fleet.firstOrNull{it.id==id}?.values?.get(0) ?: if(id.isBlank())"Unassigned" else "Removed aircraft"
 BackHandler(edit!=null){edit=null}
 if(edit!=null){
  Text("SERVICE RECORD",color=teal)
  val labels=listOf("Aircraft","Service task","Category","Last completed","Next due date","Interval (days)","Notes","ID")
  val help=listOf("Choose the aircraft this service applies to.","Describe the task, e.g. inspect propellers.","Choose the type of maintenance.","Date work was completed, YYYY-MM-DD. Leave blank if not done.","Optional reminder date, YYYY-MM-DD.","Optional repeat interval in days. Used when marking work complete.","Record findings, repairs, parts replaced or other details.","")
  (0..6).forEach{i->
   if(i==0||i==2){
    Text(labels[i],color=teal)
    val options=if(i==0)listOf("")+fleet.map{it.id} else listOf("Inspection","Repair","Replacement","Cleaning","Firmware","Other")
    Box{
     OutlinedButton(onClick={menu=i},modifier=Modifier.fillMaxWidth()){Text((if(i==0)aircraftName(draft[i]) else draft[i].ifBlank{"Choose category"})+" ▾")}
     DropdownMenu(expanded=menu==i,onDismissRequest={menu=-1}){options.forEach{v->DropdownMenuItem(text={Text(if(i==0)aircraftName(v) else v)},onClick={draft=draft.toMutableList().apply{set(i,v)};menu=-1})}}
    }
    Text(help[i],fontSize=12.sp)
   }else{
    OutlinedTextField(value=draft[i],onValueChange={v->draft=draft.toMutableList().apply{set(i,v)}},label={Text(labels[i])},supportingText={Text(help[i])},modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=if(i==5)KeyboardType.Number else KeyboardType.Text))
   }
  }
  val valid=draft[1].isNotBlank() && listOf(3,4).all{i->draft[i].isBlank()||runCatching{java.time.LocalDate.parse(draft[i])}.isSuccess} && (draft[5].isBlank()||draft[5].toIntOrNull()?.let{it in 1..36500}==true)
  Button(enabled=valid,modifier=Modifier.fillMaxWidth(),onClick={
   val index=edit ?: -1
   val item=draft.map{it.trim()}.toMutableList()
   if(item[7].isBlank())item[7]=UUID.randomUUID().toString()
   save(if(index<0)records+listOf(item) else records.mapIndexed{i,v->if(i==index)item else v});edit=null
  }){Text("Save service record")}
  OutlinedButton(onClick={edit=null}){Text("Cancel")}
 }else{
  val due=records.count{serviceStatus(it) in listOf("OVERDUE","DUE TODAY","DUE SOON")}
  Text("$due UPCOMING OR OVERDUE • ${records.size} RECORDS",color=teal)
  Text("Reminders appear here and on the home dashboard. Follow your aircraft manufacturer's maintenance schedule.",fontSize=12.sp)
  Button(onClick={draft=List(8){""};edit=-1},modifier=Modifier.fillMaxWidth()){Text("+ Add maintenance task")}
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("All","Due","History").forEach{v->FilterChip(selected=filter==v,onClick={filter=v},label={Text(v)})}}
  val history=runCatching{val arr=JSONArray(prefs.getString("service_history","[]") ?: "[]");List(arr.length()){arr.getJSONArray(it)}}.getOrDefault(emptyList())
  if(filter=="History"){
   if(history.isEmpty())Text("No completed service yet.")
   history.asReversed().forEach{h->Card(colors=CardDefaults.cardColors(containerColor=panel)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text(h.optString(0),fontWeight=FontWeight.Bold);Text(h.optString(1)+" • "+h.optString(2));Text(h.optString(3))}}}
  }else{
   val visible=records.withIndex().filter{filter=="All"||serviceStatus(it.value) in listOf("OVERDUE","DUE TODAY","DUE SOON")}
   if(visible.isEmpty())Text("No maintenance tasks to display.")
   visible.forEach{(index,item)->
    val status=serviceStatus(item)
    Card(colors=CardDefaults.cardColors(containerColor=panel)){Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text(item[1],fontSize=22.sp,fontWeight=FontWeight.Bold)
     Text(aircraftName(item[0])+" • "+item[2].ifBlank{"General"})
     Text(status,color=if(status=="OVERDUE"||status=="DUE TODAY")MaterialTheme.colorScheme.error else teal)
     Text("Last completed: "+item[3].ifBlank{"Not recorded"})
     Text("Next due: "+item[4].ifBlank{"Not scheduled"})
     if(item[5].isNotBlank())Text("Repeat every "+item[5]+" days")
     if(item[6].isNotBlank())Text(item[6])
     Button(onClick={
      val arr=runCatching{JSONArray(prefs.getString("service_history","[]") ?: "[]")}.getOrDefault(JSONArray())
      arr.put(JSONArray(listOf(item[1],aircraftName(item[0]),today,item[6])))
      prefs.edit().putString("service_history",arr.toString()).apply()
      val next=item[5].toLongOrNull()?.let{java.time.LocalDate.now().plusDays(it).toString()} ?: ""
      save(records.mapIndexed{i,v->if(i==index)v.toMutableList().apply{set(3,today);set(4,next)} else v})
     },modifier=Modifier.fillMaxWidth()){Text("Mark completed")}
     Row{TextButton(onClick={draft=item;edit=index}){Text("Edit")};TextButton(onClick={deleting=index}){Text("Delete",color=MaterialTheme.colorScheme.error)}}
    }}
   }
  }
 }
 if(deleting!=null)AlertDialog(onDismissRequest={deleting=null},title={Text("Delete maintenance task?")},text={Text("Completed service history will be retained.")},confirmButton={TextButton(onClick={save(records.filterIndexed{i,_->i!=deleting});deleting=null}){Text("Delete")}},dismissButton={TextButton(onClick={deleting=null}){Text("Cancel")}})
}
