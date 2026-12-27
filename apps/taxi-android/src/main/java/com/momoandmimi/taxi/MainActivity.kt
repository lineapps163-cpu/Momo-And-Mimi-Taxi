package com.momoandmimi.taxi
import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momoandmimi.taxi.passenger.PassengerRoot
import com.momoandmimi.taxi.driver.DriverRoot

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { TaxiRoot() }
    }
}
@Composable
private fun TaxiRoot() {
    var role by remember { mutableStateOf<String?>(null) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFFFF806E))) {
        when (role) {
            "passenger" -> PassengerRoot()
            "driver" -> DriverRoot()
            else -> Column(
                Modifier.fillMaxSize().background(Color(0xFFFFF9F5)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Text("🐻", fontSize = 64.sp)
                Text("MOMO & MIMI TAXI", color = Color(0xFFFF806E), fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
                Text("ဘယ်လိုအသုံးပြုမလဲ?", color = Color(0xFF20233A), fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("အကောင့်အမျိုးအစားကို ရွေးချယ်ပါ", color = Color(0xFF85879A), fontSize = 13.sp)
                Spacer(Modifier.height(28.dp))
                Button(onClick = { role = "passenger" }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) { Text("ခရီးသည်အဖြစ် အသုံးပြုမယ်") }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { role = "driver" }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) { Text("ယာဉ်မောင်းအဖြစ် အသုံးပြုမယ်") }
            }
        }
    }
}