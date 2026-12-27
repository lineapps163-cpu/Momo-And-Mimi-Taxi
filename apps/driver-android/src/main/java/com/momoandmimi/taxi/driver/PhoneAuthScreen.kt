package com.momoandmimi.taxi.driver

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun PhoneAuthScreen(onAuthenticated: (SupabaseClient.Session) -> Unit, onDemo: () -> Unit) {
    var phone by remember { mutableStateOf("+95") }
    var otp by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val coral = Color(0xFFFF806E)
    val ink = Color(0xFF20233A)
    val muted = Color(0xFF85879A)

    Column(
        Modifier.fillMaxSize().background(Color(0xFFFFF9F5)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(82.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Text("🐻", fontSize = 43.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text("MOMO & MIMI DRIVER", color = coral, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
        Text("ယာဉ်မောင်းအကောင့် ဝင်ရောက်ပါ", color = ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 9.dp))
        Text("သင့်အကောင့်ကို လုံခြုံစွာ အတည်ပြုရန် OTP အသုံးပြုပါမည်", color = muted, fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
        Spacer(Modifier.height(26.dp))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ဖုန်းနံပါတ်", color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it; message = null },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("+959xxxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(13.dp)
                )
                if (otpSent) {
                    Text("SMS မှရရှိသော OTP ကုဒ်", color = ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    OutlinedTextField(
                        value = otp, onValueChange = { otp = it.filter(Char::isDigit).take(8); message = null },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { Text("OTP ကုဒ်") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(13.dp)
                    )
                }
                if (message != null) Text(message!!, color = Color(0xFFB7473E), fontSize = 11.sp)
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            val result = if (otpSent) SupabaseClient.verifyPhoneOtp(phone.trim(), otp.trim())
                                else SupabaseClient.sendPhoneOtp(phone.trim()).let { sent ->
                                    when (sent) {
                                        is SupabaseClient.Result.Success -> SupabaseClient.Result.Success(null)
                                        is SupabaseClient.Result.Failure -> sent
                                    }
                                }
                            busy = false
                            when (result) {
                                is SupabaseClient.Result.Success -> {
                                    if (otpSent) result.value?.let(onAuthenticated)
                                    else { otpSent = true; message = "OTP ပို့ပြီးပါပြီ။ SMS ကို စစ်ဆေးပါ။" }
                                }
                                is SupabaseClient.Result.Failure -> message = result.message
                            }
                        }
                    },
                    enabled = !busy && (if (otpSent) otp.length >= 4 else phone.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = coral)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (otpSent) "OTP အတည်ပြုမယ်" else "OTP ပို့မယ်", fontWeight = FontWeight.Bold)
                }
                if (otpSent) TextButton(onClick = { otpSent = false; otp = ""; message = null }) {
                    Text("ဖုန်းနံပါတ် ပြန်ပြင်မယ်", color = muted)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!SupabaseClient.isConfigured) {
            Text("Supabase မသတ်မှတ်ရသေးပါ · UI Preview သာ အသုံးပြုနိုင်သည်", color = muted, fontSize = 10.sp)
            TextButton(onClick = onDemo) { Text("Demo UI ကို ကြည့်မယ်", color = coral, fontWeight = FontWeight.Bold) }
        }
        Text("ဆက်လက်ဝင်ရောက်ခြင်းဖြင့် ဝန်ဆောင်မှုစည်းမျဉ်းများကို လက်ခံသည်ဟု သတ်မှတ်ပါသည်။", color = muted, fontSize = 9.sp)
    }
}
