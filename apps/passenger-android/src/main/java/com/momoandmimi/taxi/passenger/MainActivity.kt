package com.momoandmimi.taxi.passenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF20233A)
private val Coral = Color(0xFFFF806E)
private val Cream = Color(0xFFFFF8F1)
private val Muted = Color(0xFF77798A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PassengerHome() }
    }
}

@Composable
private fun PassengerHome() {
    var pickup by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("ခရီးစဉ်စတင်ရန် နေရာများကို ဖြည့်ပါ။") }

    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Cream) {
            Column(
                modifier = Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MOMO & MIMI", color = Coral, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Taxi", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                        Text("သင့်ခရီးလမ်းအတွက် အတူရှိနေမယ်", color = Muted, fontSize = 14.sp)
                    }
                    Text("🐻", fontSize = 42.sp)
                }

                Card(
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE9E6F4))
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📍", fontSize = 38.sp)
                            Text("သင့်မြေပုံနေရာ", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Maps ချိတ်ဆက်ပြီးနောက် မြေပုံနှင့် GPS ပြသပါမည်", color = Muted, fontSize = 12.sp)
                        }
                    }
                }

                Text("ဘယ်ကို သွားမလဲ?", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                PlaceField("လာယူမည့်နေရာ", pickup) { pickup = it }
                PlaceField("သွားမည့်နေရာ", destination) { destination = it }

                Button(
                    onClick = {
                        message = if (pickup.isBlank() || destination.isBlank()) {
                            "လာယူမည့်နေရာနှင့် သွားမည့်နေရာ နှစ်ခုလုံး ဖြည့်ပေးပါ။"
                        } else {
                            "စမ်းသပ် UI သာဖြစ်ပါတယ်။ Booking backend မချိတ်ဆက်ရသေးပါ။"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Coral)
                ) {
                    Text("ကားခေါ်မယ်", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                Text(message, color = Muted, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text("Myanmar • MMK • Passenger App", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PlaceField(label: String, value: String, onValueChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(15.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedIndicatorColor = Coral,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}
