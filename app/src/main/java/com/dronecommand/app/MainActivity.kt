package com.dronecommand.app

import android.os.Bundle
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
         Text("No aircraft registered",fontSize=23.sp)
         Text("Your aircraft and flight statistics will appear here.")
         Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
          listOf("Aircraft","Flights","Hours").forEach { label -> Column { Text("0",fontSize=28.sp,fontWeight=FontWeight.Bold);Text(label,fontSize=12.sp) } }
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
      } else if(page=="Settings") {
       OutlinedTextField(value=name,onValueChange={name=it;prefs.edit().putString("operator",it).apply()},label={Text("Operator name")},modifier=Modifier.fillMaxWidth())
       Text("Stored only on this device. No location or network permissions.")
       Text("Version 0.1.0")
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
