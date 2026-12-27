package com.momoandmimi.taxi.driver

import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF20233A)
private val Coral = Color(0xFFFF806E)
private val Background = Color(0xFFF8F7FB)
private val Muted = Color(0xFF85879A)
private val Line = Color(0xFFF0EDF0)

private data class DriverBooking(
    val id: String,
    val status: String,
    val pickup: String,
    val destination: String,
    val distanceKm: Double? = null
)

private fun parseDriverBooking(json: JSONObject?): DriverBooking? {
    if (json == null) return null
    val id = json.optString("id")
    if (id.isBlank() || id == "null") return null
    return DriverBooking(
        id = id,
        status = json.optString("status", "SEARCHING"),
        pickup = json.optString("pickup_label", "လာယူမည့်နေရာ"),
        destination = json.optString("destination_label", "သွားမည့်နေရာ"),
        distanceKm = if (json.has("distance_km")) json.optDouble("distance_km") else null
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DriverRoot() }
    }
}

@Composable
fun DriverRoot() {
    var session by remember { mutableStateOf<SupabaseClient.Session?>(null) }
    var demoMode by remember { mutableStateOf(false) }
    if (session == null && !demoMode) {
        PhoneAuthScreen(onAuthenticated = { session = it }, onDemo = { demoMode = true })
    } else {
        DriverApp(session)
    }
}

@Composable
private fun DriverApp(session: SupabaseClient.Session?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var driverOnline by remember { mutableStateOf(false) }
    var availabilityBusy by remember { mutableStateOf(false) }
    var availabilityMessage by remember { mutableStateOf<String?>(null) }
    var driverRequests by remember { mutableStateOf<List<DriverBooking>>(emptyList()) }
    var activeBooking by remember { mutableStateOf<DriverBooking?>(null) }
    var requestMessage by remember { mutableStateOf<String?>(null) }
    var tripBusy by remember { mutableStateOf(false) }

    fun startLocationService() {
        val intent = Intent(context, DriverLocationService::class.java)
            .putExtra(DriverLocationService.EXTRA_ACCESS_TOKEN, session?.accessToken)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
        else context.startService(intent)
    }
    suspend fun updateAvailability(online: Boolean) {
        val activeSession = session
        if (activeSession == null) {
            availabilityMessage = "Demo mode တွင် Online လုပ်၍မရပါ။ အကောင့်အစစ်ဖြင့် ဝင်ပါ။"
            return
        }
        availabilityBusy = true
        when (val result = SupabaseClient.invokeFunction(
            "set-driver-availability", activeSession.accessToken,
            JSONObject().put("is_online", online)
        )) {
            is SupabaseClient.Result.Success -> {
                driverOnline = online
                availabilityMessage = if (online) "Online ဖြစ်ပါပြီ။ GPS မျှဝေမှု စတင်ပါမည်။" else "Offline ဖြစ်ပါပြီ။ GPS မျှဝေမှု ရပ်လိုက်ပါပြီ။"
                if (online) startLocationService()
                else context.stopService(Intent(context, DriverLocationService::class.java))
            }
            is SupabaseClient.Result.Failure -> availabilityMessage = result.message
        }
        availabilityBusy = false
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            scope.launch { updateAvailability(true) }
        } else {
            availabilityMessage = "GPS အသုံးပြုခွင့် မပေးထားပါ။ Online မလုပ်နိုင်ပါ။"
        }
    }


    LaunchedEffect(session?.userId) {
        val activeSession = session
        if (activeSession != null) {
            when (val result = SupabaseClient.invokeFunction("apply-driver", activeSession.accessToken, JSONObject())) {
                is SupabaseClient.Result.Success -> {
                    val status = result.value.optJSONObject("driver")?.optString("review_status")
                    availabilityMessage = when (status) {
                        "APPROVED" -> "ယာဉ်မောင်းအကောင့် အတည်ပြုပြီးပါပြီ။ GPS ခွင့်ပြုချက်ပေးပြီး Online ဝင်နိုင်ပါသည်။"
                        "REJECTED" -> "ယာဉ်မောင်းလျှောက်လွှာကို ငြင်းပယ်ထားပါသည်။ Admin ကို ဆက်သွယ်ပါ။"
                        "SUSPENDED" -> "ယာဉ်မောင်းအကောင့်ကို ယာယီရပ်ဆိုင်းထားပါသည်။"
                        else -> "ယာဉ်မောင်းလျှောက်လွှာကို လက်ခံရရှိပါပြီ။ Admin အတည်ပြုချက် စောင့်ဆိုင်းပါ။"
                    }
                }
                is SupabaseClient.Result.Failure -> availabilityMessage = "ယာဉ်မောင်းလျှောက်လွှာ: " + result.message
            }
        }
    }

    LaunchedEffect(driverOnline, session?.accessToken) {
        val activeSession = session
        if (driverOnline && activeSession != null) {
            while (true) {
                when (val result = SupabaseClient.invokeFunction("get-driver-requests", activeSession.accessToken, JSONObject())) {
                    is SupabaseClient.Result.Success -> {
                        val array = result.value.optJSONArray("requests")
                        driverRequests = buildList {
                            if (array != null) for (index in 0 until array.length()) {
                                parseDriverBooking(array.optJSONObject(index))?.let { add(it) }
                            }
                        }
                        activeBooking = parseDriverBooking(result.value.optJSONObject("active_booking"))
                        requestMessage = result.value.optString("message").takeIf { it.isNotBlank() && it != "null" }
                    }
                    is SupabaseClient.Result.Failure -> requestMessage = "Request စစ်ဆေးမှု: " + result.message
                }
                delay(8_000)
            }
        } else {
            driverRequests = emptyList()
        }
    }

    fun acceptBooking(bookingId: String) {
        val activeSession = session ?: return
        scope.launch {
            tripBusy = true
            when (val result = SupabaseClient.invokeFunction("accept-driver-booking", activeSession.accessToken, JSONObject().put("booking_id", bookingId))) {
                is SupabaseClient.Result.Success -> {
                    activeBooking = parseDriverBooking(result.value.optJSONObject("booking"))
                    driverRequests = driverRequests.filterNot { it.id == bookingId }
                    requestMessage = "ခရီးစဉ်ကို လက်ခံပြီးပါပြီ။"
                }
                is SupabaseClient.Result.Failure -> requestMessage = "လက်ခံ၍မရပါ: " + result.message
            }
            tripBusy = false
        }
    }

    fun advanceTrip(nextStatus: String) {
        val activeSession = session ?: return
        val booking = activeBooking ?: return
        scope.launch {
            tripBusy = true
            when (val result = SupabaseClient.invokeFunction("driver-transition", activeSession.accessToken, JSONObject().put("booking_id", booking.id).put("next_status", nextStatus))) {
                is SupabaseClient.Result.Success -> {
                    activeBooking = parseDriverBooking(result.value.optJSONObject("booking"))
                    if (nextStatus == "TRIP_COMPLETED") requestMessage = "ခရီးစဉ် ပြီးဆုံးပါပြီ။"
                }
                is SupabaseClient.Result.Failure -> requestMessage = "အခြေအနေပြောင်း၍မရပါ: " + result.message
            }
            tripBusy = false
        }
    }

    var tab by remember { mutableIntStateOf(0) }
    var showSetup by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Coral, background = Background, surface = Color.White)) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                    listOf("ပင်မ", "ခရီးစဉ်", "ဝင်ငွေ", "အကောင့်").forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index, onClick = { tab = index },
                            icon = { Text(listOf("⌂", "↗", "◈", "♙")[index], fontSize = 19.sp) },
                            label = { Text(label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Coral, selectedTextColor = Coral, indicatorColor = Color(0xFFFFEEE9))
                        )
                    }
                }
            }
        ) { padding ->
            when (tab) {
                0 -> DriverHome(
                    Modifier.padding(padding), onSetup = { showSetup = true },
                    isOnline = driverOnline, busy = availabilityBusy,
                    statusMessage = availabilityMessage,
                    requests = driverRequests, activeBooking = activeBooking,
                    requestMessage = requestMessage, tripBusy = tripBusy,
                    onAcceptBooking = { acceptBooking(it) },
                    onAdvanceTrip = { advanceTrip(it) },
                    onToggleOnline = {
                        if (driverOnline) scope.launch { updateAvailability(false) }
                        else if (session == null) availabilityMessage = "Demo mode တွင် Online လုပ်၍မရပါ။"
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                )
                1 -> DriverEmpty(Modifier.padding(padding), "ခရီးစဉ်များ", "လက်ခံထားသောနှင့် ပြီးဆုံးခဲ့သော ခရီးစဉ်များ ဒီမှာပေါ်လာပါမည်။")
                2 -> DriverEmpty(Modifier.padding(padding), "ဝင်ငွေစာရင်း", "ခရီးစဉ်ပြီးဆုံးပြီးနောက် ဝင်ငွေနှင့် ရှင်းတမ်းကို ပြသပါမည်။")
                else -> DriverProfile(Modifier.padding(padding), onSetup = { showSetup = true })
            }
        }
        if (showSetup) {
            AlertDialog(
                onDismissRequest = { showSetup = false },
                title = { Text("ယာဉ်မောင်းအကောင့် ချိတ်ဆက်ရန်", fontWeight = FontWeight.Bold) },
                text = { Text("Driver verification၊ ဖုန်းအကောင့်ဝင်ခြင်းနှင့် Backend ချိတ်ဆက်မှု ပြီးစီးမှ Online လုပ်ပြီး ခရီးစဉ်လက်ခံနိုင်ပါမည်။") },
                confirmButton = { TextButton(onClick = { showSetup = false }) { Text("နားလည်ပါပြီ") } }
            )
        }
    }
}

@Composable
private fun DriverHome(
    modifier: Modifier, onSetup: () -> Unit,
    isOnline: Boolean, busy: Boolean, statusMessage: String?,
    requests: List<DriverBooking>, activeBooking: DriverBooking?,
    requestMessage: String?, tripBusy: Boolean,
    onAcceptBooking: (String) -> Unit, onAdvanceTrip: (String) -> Unit,
    onToggleOnline: () -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MOMO & MIMI DRIVER", color = Coral, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Text("မင်္ဂလာပါ၊ ယာဉ်မောင်း", color = Navy, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("သင့်ရဲ့ နေ့စဉ်ခရီးစဉ်များကို စီမံပါ", color = Muted, fontSize = 11.sp)
            }
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text("🚕", fontSize = 27.sp) }
        }
        Spacer(Modifier.height(20.dp))
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Navy)) {
            Column(Modifier.fillMaxWidth().padding(19.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DRIVER STATUS", color = Color(0xFFFFB2A5), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text(if (isOnline) "Online · ခရီးစဉ်လက်ခံနိုင်ရန် အသင့်" else "Offline · ခရီးစဉ် မလက်ခံသေးပါ", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
                    }
                    Box(Modifier.clip(CircleShape).background(Color(0xFF484A63)).padding(horizontal = 11.dp, vertical = 7.dp)) {
                        Text(if (isOnline) "ONLINE" else "OFFLINE", color = Color(0xFFE4E4ED), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Online လုပ်ရန် GPS ခွင့်ပြုချက်လိုအပ်သည်။ Server က အတည်ပြုပြီးမှသာ Online ပြောင်းလဲမည်။", color = Color(0xFFBFC0CF), fontSize = 10.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(15.dp))
                Button(onClick = onToggleOnline, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = if (isOnline) Color(0xFFB7473E) else Coral)) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (isOnline) "Offline ပြောင်းမယ်" else "Online စတင်မယ်  →", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                if (statusMessage != null) Text(statusMessage, color = Color(0xFFFFD7CE), fontSize = 10.sp, lineHeight = 15.sp)
                TextButton(onClick = onSetup) { Text("အကောင့်အကူအညီ", color = Color.White) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("ယနေ့ အကျဉ်းချုပ်", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("ပြီးဆုံးခရီးစဉ်", "—", "Live data ချိတ်ဆက်ရန်", Modifier.weight(1f))
            MetricCard("ယနေ့ဝင်ငွေ", "— MMK", "ငွေစာရင်း မချိတ်ဆက်ရသေး", Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        if (activeBooking != null) {
            Text("လက်ခံထားသော ခရီးစဉ်", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("အခြေအနေ: " + activeBooking.status, color = Coral, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("လာယူရန်: " + activeBooking.pickup, color = Navy, fontSize = 12.sp)
                    Text("သွားရန်: " + activeBooking.destination, color = Navy, fontSize = 12.sp)
                    val next = when (activeBooking.status) {
                        "DRIVER_ASSIGNED" -> "DRIVER_ARRIVING"
                        "DRIVER_ARRIVING" -> "DRIVER_ARRIVED"
                        "DRIVER_ARRIVED" -> "TRIP_STARTED"
                        "TRIP_STARTED" -> "TRIP_COMPLETED"
                        else -> null
                    }
                    val label = when (next) {
                        "DRIVER_ARRIVING" -> "ခရီးသည်ထံ ထွက်ခွာမည်"
                        "DRIVER_ARRIVED" -> "လာယူမည့်နေရာ ရောက်ပါပြီ"
                        "TRIP_STARTED" -> "ခရီးစဉ် စတင်မည်"
                        "TRIP_COMPLETED" -> "ခရီးစဉ် ပြီးဆုံးပြီ"
                        else -> "ပြီးဆုံး"
                    }
                    if (next != null) Button(onClick = { onAdvanceTrip(next) }, enabled = !tripBusy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
                        if (tripBusy) CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text(label, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Text("အနီးအနား ခရီးစဉ်တောင်းဆိုမှုများ", color = Navy, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (requests.isEmpty()) {
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📍", fontSize = 34.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (isOnline) "ခရီးစဉ်အသစ် မရှိသေးပါ" else "Online ပြောင်းပြီး Request လက်ခံပါ", color = Navy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(requestMessage ?: "အနီးအနားရှိ ခရီးစဉ်အသစ်များကို ဒီမှာ ပြသပါမည်။", color = Muted, fontSize = 10.sp)
                    }
                }
            } else {
                requests.forEach { booking ->
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("ခရီးစဉ်အသစ်", color = Coral, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Spacer(Modifier.weight(1f))
                                Text(String.format("%.1f km", booking.distanceKm ?: 0.0), color = Muted, fontSize = 10.sp)
                            }
                            Text("လာယူရန်: " + booking.pickup, color = Navy, fontSize = 12.sp)
                            Text("သွားရန်: " + booking.destination, color = Navy, fontSize = 12.sp)
                            Button(onClick = { onAcceptBooking(booking.id) }, enabled = !tripBusy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
                                if (tripBusy) CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text("ဒီခရီးစဉ်ကို လက်ခံမယ်", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                }
            }
        }
        if (requestMessage != null) Text(requestMessage, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(22.dp))
        Text("လုံခြုံစိတ်ချရသော ခရီးစဉ်ဝန်ဆောင်မှု", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(bottom = 20.dp))
    }
}

@Composable
private fun MetricCard(title: String, value: String, detail: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(15.dp)) {
            Text(title, color = Muted, fontSize = 10.sp)
            Text(value, color = Navy, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 8.dp))
            Text(detail, color = Muted, fontSize = 8.sp)
        }
    }
}

@Composable
private fun DriverEmpty(modifier: Modifier, title: String, detail: String) {
    Column(modifier.fillMaxSize().padding(22.dp)) {
        Text(title, color = Navy, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(7.dp))
        Text(detail, color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(25.dp))
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🚕", fontSize = 34.sp)
                Spacer(Modifier.height(10.dp))
                Text("Backend ချိတ်ဆက်ရန် လိုအပ်သည်", color = Navy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("တကယ့်ခရီးစဉ်နှင့် ဝင်ငွေအချက်အလက်များကို ချိတ်ဆက်ပြီးနောက် ပြသပါမည်။", color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun DriverProfile(modifier: Modifier, onSetup: () -> Unit) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ယာဉ်မောင်းအကောင့်", color = Navy, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("👤", fontSize = 33.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Driver Profile", color = Navy, fontWeight = FontWeight.Bold)
                    Text("အကောင့်အတည်ပြုမှု မစတင်ရသေးပါ", color = Muted, fontSize = 10.sp)
                }
            }
        }
        listOf("ကိုယ်ရေးအချက်အလက်", "ယာဉ်အချက်အလက်", "စာရွက်စာတမ်းများ", "အကူအညီနှင့် ပံ့ပိုးမှု").forEach {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, color = Navy, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("›", color = Muted, fontSize = 20.sp)
                }
            }
        }
        OutlinedButton(onClick = onSetup, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) { Text("အကောင့်စတင်ချိတ်ဆက်ရန်", color = Coral) }
    }
}
