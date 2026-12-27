package com.momoandmimi.taxi.passenger

import com.momoandmimi.taxi.BuildConfig

import android.os.Bundle
import android.location.Geocoder
import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF20233A)
private val Coral = Color(0xFFFF806E)
private val Cream = Color(0xFFFFF9F5)
private val Muted = Color(0xFF85879A)
private val Line = Color(0xFFF0EDF0)
private val Lilac = Color(0xFFEDEBFA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PassengerRoot() }
    }
}

@Composable
fun PassengerRoot() {
    var session by remember { mutableStateOf<SupabaseClient.Session?>(null) }
    if (session == null) {
        PhoneAuthScreen(onAuthenticated = { session = it })
    } else {
        PassengerApp(session)
    }
}

@Composable
private fun PassengerApp(session: SupabaseClient.Session?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var pickup by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf("momo") }
    var bookingBusy by remember { mutableStateOf(false) }
    var bookingMessage by remember { mutableStateOf<String?>(null) }
    var bookingId by remember { mutableStateOf<String?>(null) }
    var bookingStatus by remember { mutableStateOf<String?>(null) }

    suspend fun geocodeAddress(label: String): Pair<Double, Double>? = withContext(Dispatchers.IO) {
        try {
            if (!Geocoder.isPresent()) return@withContext null
            @Suppress("DEPRECATION")
            val results = Geocoder(context, Locale.getDefault()).getFromLocationName(label, 1)
            val first = results?.firstOrNull() ?: return@withContext null
            Pair(first.latitude, first.longitude)
        } catch (_: Exception) { null }
    }

    fun requestBooking() {
        if (session == null) {
            bookingMessage = "ကားခေါ်ရန် ဖုန်း OTP ဖြင့် အကောင့်ဝင်ပါ။"
            return
        }
        if (pickup.isBlank() || destination.isBlank()) {
            bookingMessage = "လာယူမည့်နေရာနှင့် သွားမည့်နေရာ နှစ်ခုလုံးဖြည့်ပါ။"
            return
        }
        scope.launch {
            bookingBusy = true
            bookingMessage = "နေရာလိပ်စာများကို တည်နေရာအဖြစ် စစ်ဆေးနေသည်…"
            val pickupPoint = geocodeAddress(pickup)
            val destinationPoint = geocodeAddress(destination)
            if (pickupPoint == null || destinationPoint == null) {
                bookingMessage = "လိပ်စာတည်နေရာ မတွေ့ပါ။ ရပ်ကွက်၊ လမ်းအမည်နှင့် မြို့အမည်ပါအောင် ပြန်ဖြည့်ပါ။"
                bookingBusy = false
                return@launch
            }
            val payload = JSONObject()
                .put("pickup_label", pickup.trim())
                .put("pickup_lat", pickupPoint.first)
                .put("pickup_lng", pickupPoint.second)
                .put("destination_label", destination.trim())
                .put("destination_lat", destinationPoint.first)
                .put("destination_lng", destinationPoint.second)
            when (val result = SupabaseClient.invokeFunction("create-booking", session.accessToken, payload)) {
                is SupabaseClient.Result.Success -> {
                    val booking = result.value.optJSONObject("booking")
                    bookingId = booking?.optString("id")?.takeIf { !it.isNullOrBlank() }
                    bookingStatus = booking?.optString("status") ?: "SEARCHING"
                    bookingMessage = if (bookingId != null) "ကားခေါ်ဆိုမှု ပို့ပြီးပါပြီ။ အနီးအနား ယာဉ်မောင်းတစ်ဦးက လက်ခံရန် စောင့်နေပါသည်။"
                        else "Booking ပို့ပြီးပါပြီ။ ခရီးစဉ်အခြေအနေကို ပြန်စစ်ပါ။"
                }
                is SupabaseClient.Result.Failure -> bookingMessage = "Booking မအောင်မြင်ပါ: " + result.message
            }
            bookingBusy = false
        }
    }

    fun cancelBooking() {
        val activeId = bookingId ?: return
        val activeSession = session ?: return
        scope.launch {
            bookingBusy = true
            when (val result = SupabaseClient.invokeFunction("cancel-booking", activeSession.accessToken, JSONObject().put("booking_id", activeId))) {
                is SupabaseClient.Result.Success -> {
                    bookingStatus = result.value.optJSONObject("booking")?.optString("status") ?: "CANCELLED"
                    bookingMessage = "Booking ကို ပယ်ဖျက်ပြီးပါပြီ။"
                    bookingId = null
                }
                is SupabaseClient.Result.Failure -> bookingMessage = "ပယ်ဖျက်၍မရပါ: " + result.message
            }
            bookingBusy = false
        }
    }

    LaunchedEffect(bookingId, session?.accessToken) {
        val activeId = bookingId
        val activeSession = session
        if (activeId != null && activeSession != null) {
            while (true) {
                when (val result = SupabaseClient.invokeFunction(
                    "get-passenger-booking", activeSession.accessToken,
                    JSONObject().put("booking_id", activeId)
                )) {
                    is SupabaseClient.Result.Success -> {
                        val booking = result.value.optJSONObject("booking")
                        val latestStatus = booking?.optString("status")
                        if (!latestStatus.isNullOrBlank() && latestStatus != bookingStatus) {
                            bookingStatus = latestStatus
                            bookingMessage = when (latestStatus) {
                                "DRIVER_ASSIGNED" -> "ယာဉ်မောင်းတစ်ဦးက ခရီးစဉ်ကို လက်ခံပြီးပါပြီ။"
                                "DRIVER_ARRIVING" -> "ယာဉ်မောင်း သင့်ထံ လာနေပါပြီ။"
                                "DRIVER_ARRIVED" -> "ယာဉ်မောင်း လာယူမည့်နေရာသို့ ရောက်ရှိပါပြီ။"
                                "TRIP_STARTED" -> "ခရီးစဉ် စတင်နေပါပြီ။"
                                "TRIP_COMPLETED" -> "ခရီးစဉ် ပြီးဆုံးပါပြီ။"
                                "NO_DRIVER_FOUND" -> "လက်ရှိတွင် အနီးအနား ယာဉ်မောင်း မတွေ့ပါ။"
                                "CANCELLED" -> "Booking ကို ပယ်ဖျက်ပြီးပါပြီ။"
                                else -> "ယာဉ်မောင်းတစ်ဦး လက်ခံရန် စောင့်နေပါသည်။"
                            }
                        }
                        if (latestStatus == "TRIP_COMPLETED" || latestStatus == "NO_DRIVER_FOUND" || latestStatus == "CANCELLED") {
                            bookingId = null
                            break
                        }
                    }
                    is SupabaseClient.Result.Failure -> bookingMessage = "ခရီးစဉ်အခြေအနေ ပြန်စစ်မရပါ: " + result.message
                }
                delay(8_000)
            }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Coral, background = Cream, surface = Color.White)) {
        Scaffold(
            containerColor = Cream,
            bottomBar = {
                NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                    listOf("ပင်မ", "ခရီးစဉ်", "အကောင့်").forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Text(listOf("⌂", "↗", "♙")[index], fontSize = 20.sp) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Coral, selectedTextColor = Coral, indicatorColor = Color(0xFFFFEEE9))
                        )
                    }
                }
            }
        ) { padding ->
            when (tab) {
                0 -> PassengerHome(
                    modifier = Modifier.padding(padding),
                    pickup = pickup, onPickup = { pickup = it },
                    destination = destination, onDestination = { destination = it },
                    vehicle = vehicle, onVehicle = { vehicle = it },
                    onRequest = { requestBooking() },
                    bookingBusy = bookingBusy, bookingMessage = bookingMessage,
                    bookingId = bookingId, bookingStatus = bookingStatus,
                    onCancelBooking = { cancelBooking() }
                )
                1 -> PassengerActivity(Modifier.padding(padding))
                else -> PassengerProfile(Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun PassengerHome(
    modifier: Modifier,
    pickup: String,
    onPickup: (String) -> Unit,
    destination: String,
    onDestination: (String) -> Unit,
    vehicle: String,
    onVehicle: (String) -> Unit,
    onRequest: () -> Unit,
    bookingBusy: Boolean,
    bookingMessage: String?,
    bookingId: String?,
    bookingStatus: String?,
    onCancelBooking: () -> Unit
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MOMO & MIMI TAXI", color = Coral, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                Text("မင်္ဂလာပါ 👋", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("ဒီနေ့ ဘယ်ကို သွားကြမလဲ?", color = Muted, fontSize = 13.sp)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text("🐻", fontSize = 28.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        MapPreview()
        Spacer(Modifier.height(22.dp))
        Text("သင့်ခရီးစဉ်", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("လာယူမည့်နေရာနှင့် သွားမည့်နေရာကို ရွေးပါ", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(13.dp))
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(1.dp)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PlaceInput("●", "လာယူမည့်နေရာ", pickup, onPickup)
                Box(Modifier.padding(start = 11.dp).width(1.dp).height(13.dp).background(Line))
                PlaceInput("◎", "သွားမည့်နေရာ", destination, onDestination)
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ယာဉ်အမျိုးအစား", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("ရွေးချယ်ပါ", color = Muted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VehicleChoice("momo", "🚕", "Momo Car", "ပုံမှန်ကား", "3,000+", vehicle == "momo", Modifier.weight(1f), onVehicle)
            VehicleChoice("mimi", "🚙", "Mimi Plus", "ပိုကျယ်ဝန်း", "4,500+", vehicle == "mimi", Modifier.weight(1f), onVehicle)
        }
        Spacer(Modifier.height(20.dp))
        Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF0EC))) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Coral, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("စိတ်ချရတဲ့ ခရီးစဉ်တစ်ခု", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("ယာဉ်မောင်းအတည်ပြုမှုနှင့် လုံခြုံရေးစနစ်များ", color = Muted, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(17.dp))
        Button(
            onClick = onRequest,
            enabled = !bookingBusy && bookingId == null,
            modifier = Modifier.fillMaxWidth().height(55.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Coral)
        ) {
            if (bookingBusy) CircularProgressIndicator(Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("ကားခေါ်မယ်  →", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        if (bookingMessage != null) {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.fillMaxWidth().padding(13.dp)) {
                    Text(bookingMessage, color = Ink, fontSize = 11.sp, lineHeight = 17.sp)
                    if (bookingId != null) {
                        Text("Booking: " + bookingId, color = Muted, fontSize = 9.sp)
                        Text("အခြေအနေ: " + (bookingStatus ?: "SEARCHING"), color = Coral, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = onCancelBooking, enabled = !bookingBusy) { Text("Booking ပယ်ဖျက်ရန်", color = Coral) }
                    }
                }
            }
        }
        Text("လိပ်စာများကို တည်နေရာအဖြစ် စစ်ဆေးပြီး အနီးအနား Online ယာဉ်မောင်းများထံ ပို့ပါမည်။", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 9.dp, bottom = 22.dp))
    }
}

@Composable
private fun MapPreview() {
    if (BuildConfig.MAPS_API_KEY.isBlank()) {
        MapPreviewPlaceholder()
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapView = remember(context) {
        MapView(context).apply {
            onCreate(Bundle())
            getMapAsync { googleMap ->
                googleMap.uiSettings.isZoomControlsEnabled = false
                googleMap.uiSettings.isCompassEnabled = true
                googleMap.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(16.8661, 96.1951), 13f)
                )
            }
        }
    }

    DisposableEffect(mapView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (lifecycleOwner.lifecycle.currentState != Lifecycle.State.DESTROYED) {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().height(166.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Lilac)
    ) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun MapPreviewPlaceholder() {
    Card(modifier = Modifier.fillMaxWidth().height(166.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Lilac)) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                val road = Color(0xFFD8D5E9)
                for (i in 1..5) {
                    val y = size.height * i / 6f
                    drawLine(road, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 13f)
                }
                for (i in 1..7) {
                    val x = size.width * i / 8f
                    drawLine(road, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 9f)
                }
                val path = Path().apply {
                    moveTo(size.width * .2f, size.height * .72f)
                    lineTo(size.width * .38f, size.height * .72f)
                    lineTo(size.width * .52f, size.height * .42f)
                    lineTo(size.width * .76f, size.height * .42f)
                }
                drawPath(path, Coral, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 7f))
                drawCircle(Color.White, 12f, androidx.compose.ui.geometry.Offset(size.width * .2f, size.height * .72f))
                drawCircle(Coral, 7f, androidx.compose.ui.geometry.Offset(size.width * .2f, size.height * .72f))
                drawCircle(Color.White, 12f, androidx.compose.ui.geometry.Offset(size.width * .76f, size.height * .42f))
                drawCircle(Ink, 7f, androidx.compose.ui.geometry.Offset(size.width * .76f, size.height * .42f))
            }
            Row(Modifier.align(Alignment.TopStart).padding(13.dp).clip(RoundedCornerShape(99.dp)).background(Color.White.copy(alpha = .92f)).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF42A987)))
                Spacer(Modifier.width(6.dp))
                Text("Google Maps API Key လိုအပ်သည်", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text("API Key ထည့်ပြီးပါက Yangon Map ပြသမည်", Modifier.align(Alignment.BottomEnd).padding(12.dp), color = Color(0xFF66677D), fontSize = 9.sp)
        }
    }
}

@Composable
private fun PlaceInput(icon: String, label: String, value: String, onValue: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, color = Coral, fontSize = 18.sp, modifier = Modifier.width(28.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Muted, fontSize = 9.sp)
            TextField(
                value = value, onValueChange = onValue,
                placeholder = { Text("နေရာအမည် ရိုက်ထည့်ပါ", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, color = Ink),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent, focusedIndicatorColor = Coral,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
        }
    }
}

@Composable
private fun VehicleChoice(id: String, emoji: String, title: String, detail: String, price: String, selected: Boolean, modifier: Modifier, onClick: (String) -> Unit) {
    Card(
        modifier = modifier,
        onClick = { onClick(id) },
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) Coral else Line),
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFFFFF4F0) else Color.White)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(emoji, fontSize = 26.sp)
                Spacer(Modifier.weight(1f))
                if (selected) Text("✓", color = Coral, fontWeight = FontWeight.Bold)
            }
            Text(title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = 9.sp)
            Text("MMK $price", color = Coral, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun PassengerActivity(modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ခရီးစဉ်မှတ်တမ်း", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Text("သင်သွားခဲ့သော ခရီးစဉ်များကို ဒီမှာကြည့်နိုင်ပါမယ်။", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        EmptyCard("🧾", "ခရီးစဉ် မရှိသေးပါ", "အတည်ပြုထားသော booking များကို ဒီနေရာတွင် ပြသပါမည်။")
    }
}

@Composable
private fun PassengerProfile(modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("ကျွန်ုပ်၏အကောင့်", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🐻", fontSize = 34.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Momo & Mimi Member", color = Ink, fontWeight = FontWeight.Bold)
                    Text("ဖုန်းအကောင့် ချိတ်ဆက်ရန်လိုအပ်သည်", color = Muted, fontSize = 10.sp)
                }
            }
        }
        listOf("ကိုယ်ရေးအချက်အလက်", "ဘာသာစကား", "အကူအညီနှင့် ပံ့ပိုးမှု", "ကိုယ်ရေးလုံခြုံမှု").forEach {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("›", color = Muted, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun EmptyCard(icon: String, title: String, detail: String) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 35.sp)
            Spacer(Modifier.height(10.dp))
            Text(title, color = Ink, fontWeight = FontWeight.Bold)
            Text(detail, color = Muted, fontSize = 10.sp)
        }
    }
}
