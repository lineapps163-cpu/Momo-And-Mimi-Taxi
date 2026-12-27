package com.momoandmimi.taxi.driver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF20233A)
private val Coral = Color(0xFFFF806E)
private val Background = Color(0xFFF7F5FB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DriverHome() }
    }
}

@Composable
private fun DriverHome() {
    var online by remember { mutableStateOf(false) }
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text("MOMO & MIMI", color = Coral, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Driver Center", color = Navy, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (online) "အလုပ်လုပ်ရန် အသင့်" else "အော့ဖ်လိုင်းဖြစ်နေသည်", color = Navy, fontWeight = FontWeight.Bold)
                            Text("ခရီးစဉ်တောင်းဆိုမှု လက်ခံနိုင်မှု", color = Color.Gray, fontSize = 12.sp)
                        }
                        Switch(checked = online, onCheckedChange = { online = it })
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE9E6F4))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("🚕", fontSize = 38.sp)
                        Text("ခရီးစဉ်တောင်းဆိုမှုများ", color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Backend ချိတ်ဆက်ပြီးမှ တကယ့် request များ ပေါ်လာပါမည်", color = Color.Gray, fontSize = 12.sp)
                    }
                }
                Text("ယနေ့ အကျဉ်းချုပ်", color = Navy, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryTile("ခရီးစဉ်", "0", Modifier.weight(1f))
                    SummaryTile("ဝင်ငွေ", "0 MMK", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.weight(1f))
                Text("ဤ build သည် UI prototype ဖြစ်ပြီး driver verification/GPS မချိတ်ဆက်ရသေးပါ။", color = Color.Gray, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SummaryTile(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(value, color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}
