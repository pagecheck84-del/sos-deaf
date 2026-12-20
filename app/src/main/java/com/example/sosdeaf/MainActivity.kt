package com.example.sosdeaf

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.telephony.SmsManager
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import com.example.sosdeaf.data.*
import com.example.sosdeaf.sms.*
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    private lateinit var dao: SosDao
    private val friends = mutableStateListOf<Friend>()
    private val messages = mutableStateListOf<AutoMessage>()
    private val addresses = mutableStateListOf<SavedAddress>()
    private var outcome by mutableStateOf<Boolean?>(null)
    private var fallbackRequested by mutableStateOf<Pair<Friend, AutoMessage>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dao = Room.databaseBuilder(applicationContext, SosDatabase::class.java, "sos-deaf.db").build().dao()
        lifecycleScope.launch {
            if (dao.messages().first().isEmpty()) {
                listOf(
                    "My situation is urgent, this is my location",
                    "I had an accident",
                    "I feel sick and need help",
                    "My mother is sick at home, please come"
                ).forEachIndexed { index, text ->
                    dao.addMessage(AutoMessage(text = text, isDefault = index == 0))
                }
            }
        }
        lifecycleScope.launch {
            dao.friends().collectLatest { rows ->
                friends.clear()
                friends.addAll(rows)
                for (slot in 1..3) if (rows.none { it.slot == slot }) dao.putFriend(Friend(slot))
            }
        }
        lifecycleScope.launch { dao.messages().collectLatest { messages.clear(); messages.addAll(it) } }
        lifecycleScope.launch { dao.addresses().collectLatest { addresses.clear(); addresses.addAll(it) } }
        SmsSentReceiver.resultListener = { ok -> runOnUiThread { outcome = ok; vibrate(ok) } }
        setContent { MaterialTheme { MainUi() } }
    }

    private fun vibrate(ok: Boolean) {
        (getSystemService(VIBRATOR_SERVICE) as Vibrator).vibrate(
            VibrationEffect.createWaveform(if (ok) longArrayOf(0, 180, 100, 180) else longArrayOf(0, 500, 150, 500), -1)
        )
    }

    @Composable
    private fun MainUi() {
        val ctx = LocalContext.current
        var selected by remember { mutableStateOf<AutoMessage?>(null) }
        var screen by remember { mutableStateOf("home") }
        var fallbackTarget by remember { mutableStateOf<Friend?>(null) }
        var feedback by remember { mutableStateOf<Boolean?>(null) }
        var editMsg by remember { mutableStateOf<AutoMessage?>(null) }
        var editAddr by remember { mutableStateOf<SavedAddress?>(null) }
        val locationPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        val smsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
        val callPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) friends.firstOrNull()?.let { startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${it.phone}"))) }
        }
        val contactPick = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
            if (uri != null) {
                val cursor = contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.Contacts.DISPLAY_NAME),
                    null,
                    null,
                    null
                )
                cursor?.use {
                    if (it.moveToFirst()) {
                        val number = it.getString(0) ?: ""
                        val name = it.getString(1) ?: "دوست"
                        lifecycleScope.launch { dao.putFriend(Friend(fallbackTarget?.slot ?: 1, name, number)) }
                    }
                }
            }
        }
        LaunchedEffect(messages.size) { if (selected == null) selected = messages.firstOrNull { it.isDefault } ?: messages.firstOrNull() }

        Column(
            Modifier.fillMaxSize().background(Color(0xFFFFF8F4)).verticalScroll(rememberScrollState()).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("SOS Deaf", fontSize = 32.sp, fontWeight = FontWeight.Black, color = Color(0xFF7C1934))
            Text("برای ارسال، دکمه دوست را یک ثانیه نگه دارید", fontSize = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("خانه" to "home", "پیام‌ها" to "messages", "نشانی‌ها" to "addresses", "تنظیمات" to "settings").forEach { (label, key) ->
                    OutlinedButton(onClick = { screen = key }, modifier = Modifier.weight(1f)) { Text(label, fontSize = 12.sp) }
                }
            }
            when (screen) {
                "home" -> {
                    Text("پیام اضطراری", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text(selected?.text ?: "انتخاب پیام", maxLines = 2) }
                        DropdownMenu(expanded, { expanded = false }) {
                            messages.forEach { message -> DropdownMenuItem(text = { Text(message.text) }, onClick = { selected = message; expanded = false }) }
                        }
                    }
                    friends.take(3).forEachIndexed { index, friend ->
                        val colors = listOf(Color(0xFFB4233C), Color(0xFF176B87), Color(0xFF287A53))
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 7.dp).height(108.dp).background(colors[index], RoundedCornerShape(20.dp))
                                .pointerInput(friend, selected) {
                                    detectTapGestures(onLongPress = {
                                        if (friend.phone.isNotBlank() && selected != null) {
                                            requestAndSend(friend, selected!!, { result -> feedback = result; outcome = result }, locationPerm, smsPerm)
                                        }
                                    })
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(friend.name, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                                Text("1 ثانیه نگه دارید", color = Color.White, fontSize = 16.sp)
                            }
                        }
                    }
                    val first = friends.firstOrNull()
                    OutlinedButton(onClick = {
                        if (first?.phone?.isNotBlank() == true) {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                                startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${first.phone}")))
                            } else callPerm.launch(Manifest.permission.CALL_PHONE)
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("تماس با دوست اول") }
                    Text("دوست بدون شماره؟ از تنظیمات، مخاطب را انتخاب کنید.", fontSize = 14.sp)
                }
                "messages" -> {
                    Text("مدیریت پیام‌ها", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Button(onClick = { editMsg = AutoMessage(text = "") }) { Text("افزودن پیام") }
                    messages.forEach { message ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(message.text)
                                Row {
                                    TextButton(onClick = { lifecycleScope.launch { dao.clearDefault(); dao.markDefault(message.id) } }) { Text(if (message.isDefault) "پیش‌فرض ✓" else "انتخاب پیش‌فرض") }
                                    TextButton(onClick = { editMsg = message }) { Text("ویرایش") }
                                    TextButton(onClick = { lifecycleScope.launch { dao.deleteMessage(message) } }) { Text("حذف") }
                                }
                            }
                        }
                    }
                }
                "addresses" -> {
                    Text("نشانی‌های ذخیره‌شده", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Button(onClick = { editAddr = SavedAddress(name = "", address = "", latitude = 0.0, longitude = 0.0) }) { Text("افزودن نشانی") }
                    addresses.forEach { address ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text(address.name, fontWeight = FontWeight.Bold)
                                Text(address.address)
                                Row {
                                    TextButton(onClick = { editAddr = address }) { Text("ویرایش") }
                                    TextButton(onClick = { lifecycleScope.launch { dao.deleteAddress(address) } }) { Text("حذف") }
                                }
                            }
                        }
                    }
                }
                "settings" -> {
                    Text("تنظیم سه دوست", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    friends.forEach { friend ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("دوست ${friend.slot}: ${friend.name} — ${friend.phone}")
                                Button(onClick = { fallbackTarget = friend; contactPick.launch(null) }) { Text("انتخاب از مخاطبان") }
                                var name by remember(friend) { mutableStateOf(friend.name) }
                                var phone by remember(friend) { mutableStateOf(friend.phone) }
                                OutlinedTextField(name, { name = it }, label = { Text("نام") })
                                OutlinedTextField(phone, { phone = it }, label = { Text("شماره تلفن") })
                                TextButton(onClick = { lifecycleScope.launch { dao.putFriend(friend.copy(name = name, phone = phone)) } }) { Text("ذخیره") }
                            }
                        }
                    }
                    Text("مجوزها هنگام نیاز درخواست می‌شوند؛ در صورت رد مجوز، قابلیت مربوطه کار نمی‌کند.", modifier = Modifier.padding(8.dp))
                }
            }
        }

        if (editMsg != null) {
            var text by remember(editMsg) { mutableStateOf(editMsg!!.text) }
            AlertDialog(
                onDismissRequest = { editMsg = null }, title = { Text("پیام") },
                text = { OutlinedTextField(text, { text = it }, label = { Text("متن پیام") }) },
                confirmButton = { TextButton(onClick = { lifecycleScope.launch { val entry = editMsg!!; if (entry.id == 0L) dao.addMessage(entry.copy(text = text)) else dao.updateMessage(entry.copy(text = text)); editMsg = null } }) { Text("ذخیره") } },
                dismissButton = { TextButton(onClick = { editMsg = null }) { Text("انصراف") } }
            )
        }
        if (editAddr != null) {
            var name by remember(editAddr) { mutableStateOf(editAddr!!.name) }
            var address by remember(editAddr) { mutableStateOf(editAddr!!.address) }
            var latitude by remember(editAddr) { mutableStateOf(editAddr!!.latitude.toString()) }
            var longitude by remember(editAddr) { mutableStateOf(editAddr!!.longitude.toString()) }
            AlertDialog(
                onDismissRequest = { editAddr = null }, title = { Text("نشانی") },
                text = {
                    Column {
                        OutlinedTextField(name, { name = it }, label = { Text("نام") })
                        OutlinedTextField(address, { address = it }, label = { Text("متن نشانی") })
                        OutlinedTextField(latitude, { latitude = it }, label = { Text("عرض جغرافیایی") })
                        OutlinedTextField(longitude, { longitude = it }, label = { Text("طول جغرافیایی") })
                        Button(onClick = {
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                LocationServices.getFusedLocationProviderClient(ctx).lastLocation.addOnSuccessListener {
                                    if (it != null) { latitude = it.latitude.toString(); longitude = it.longitude.toString() }
                                }
                            } else locationPerm.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }) { Text("استفاده از GPS فعلی") }
                    }
                },
                confirmButton = { TextButton(onClick = { lifecycleScope.launch { val entry = editAddr!!; val row = entry.copy(name = name, address = address, latitude = latitude.toDoubleOrNull() ?: 0.0, longitude = longitude.toDoubleOrNull() ?: 0.0); if (entry.id == 0L) dao.addAddress(row) else dao.updateAddress(row); editAddr = null } }) { Text("ذخیره") } }
            )
        }
        fallbackRequested?.let { (target, message) ->
            AlertDialog(
                onDismissRequest = { fallbackRequested = null }, title = { Text("موقعیت در دسترس نیست") },
                text = {
                    Column {
                        Text("یک نشانی ذخیره‌شده انتخاب کنید:")
                        addresses.forEach { address ->
                            TextButton(onClick = {
                                send(target.phone, MessageBuilder.buildWithAddress(message.text, address.address, address.latitude, address.longitude)) { feedback = it }
                                fallbackRequested = null
                            }, modifier = Modifier.fillMaxWidth()) { Text("${address.name}: ${address.address}") }
                        }
                        Text("اگر نشانی ندارید، آخرین موقعیت GPS هم ناموفق بود. پیام ارسال نشد.")
                    }
                },
                confirmButton = { TextButton(onClick = { fallbackRequested = null }) { Text("بستن") } }
            )
        }
        val shown = feedback ?: outcome
        if (shown != null) {
            AlertDialog(
                onDismissRequest = { feedback = null; outcome = null },
                title = { Text(if (shown) "✓ ارسال شد" else "✕ ارسال ناموفق", fontSize = 32.sp, color = if (shown) Color(0xFF16813C) else Color.Red) },
                text = { Text(if (shown) "پیامک با موفقیت ارسال شد." else "ارسال پیامک انجام نشد. شماره و مجوز پیامک را بررسی کنید.", fontSize = 21.sp) },
                confirmButton = { Button(onClick = { feedback = null; outcome = null }) { Text("متوجه شدم") } }
            )
        }
    }

    private fun requestAndSend(
        friend: Friend,
        message: AutoMessage,
        done: (Boolean) -> Unit,
        locationLauncher: androidx.activity.result.ActivityResultLauncher<String>,
        smsLauncher: androidx.activity.result.ActivityResultLauncher<String>
    ) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            smsLauncher.launch(Manifest.permission.SEND_SMS)
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }
        lifecycleScope.launch {
            val client = LocationServices.getFusedLocationProviderClient(this@MainActivity)
            val location = withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine<android.location.Location?> { continuation ->
                    client.getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { if (continuation.isActive) continuation.resume(it, null) }
                        .addOnFailureListener { if (continuation.isActive) continuation.resume(null, null) }
                }
            } ?: client.lastLocation.awaitLocation()
            if (location != null) {
                send(friend.phone, MessageBuilder.build(message.text, location.latitude, location.longitude), done)
            } else runOnUiThread { fallbackRequested = friend to message }
        }
    }

    private suspend fun com.google.android.gms.tasks.Task<android.location.Location?>.awaitLocation(): android.location.Location? =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { if (continuation.isActive) continuation.resume(it, null) }
            addOnFailureListener { if (continuation.isActive) continuation.resume(null, null) }
        }

    private fun send(number: String, text: String, done: (Boolean) -> Unit) {
        try {
            val intent = Intent("com.example.sosdeaf.SMS_SENT")
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                System.currentTimeMillis().toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            SmsManager.getDefault().sendTextMessage(number, null, text, pendingIntent, null)
        } catch (exception: Exception) {
            done(false)
        }
    }
}
