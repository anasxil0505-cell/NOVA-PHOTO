package com.novaphoto.editor

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.graphics.ColorMatrix as NativeColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Build
import android.provider.MediaStore
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaPhotoApp() }
    }
}

private val ink = Color(0xFF090A10)
private val red = Color(0xFFFF3155)
private val blue = Color(0xFF287BFF)

@Composable
private fun NovaPhotoApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("nova_photo", 0) }
    var signedIn by remember { mutableStateOf(true) }
    var userLabel by remember { mutableStateOf("ضيف") }
    var blueTheme by remember { mutableStateOf(prefs.getBoolean("blue_theme", false)) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var filter by remember { mutableStateOf("Original") }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var prompt by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("مرحبا! أنا NOVA AI. اختار صورة وقل لي شنو بغيتي نبدل.") }
    var saving by remember { mutableStateOf(false) }
    val accent = if (blueTheme) blue else red
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->\n        if (uri != null) {\n            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }\n            photo = uri; filter = "Original"; brightness = 0f; contrast = 1f\n            message = "تم اختيار الصورة. دابا تقدر تعدلها."\n        }\n    }

    fun presetFor(text: String): String {
        val q = text.lowercase()
        return when {
            q.contains("cinema") || q.contains("سينما") || q.contains("سينمائي") -> "Cinematic"
            q.contains("warm") || q.contains("دافئ") || q.contains("غروب") -> "Warm"
            q.contains("mono") || q.contains("أبيض") || q.contains("أسود") -> "Mono"
            q.contains("portrait") || q.contains("بورتريه") || q.contains("وجه") -> "Portrait"
            q.contains("cool") || q.contains("بارد") || q.contains("أزرق") -> "Cool"
            else -> "Vivid"
        }
    }
    fun matrixValues(): FloatArray {
        val c = contrast.coerceIn(0.5f, 2f)
        val b = brightness.coerceIn(-0.35f, 0.35f) * 255f
        val base = when (filter) {
            "Mono" -> floatArrayOf(.30f,.59f,.11f,0f,0f, .30f,.59f,.11f,0f,0f, .30f,.59f,.11f,0f,0f, 0f,0f,0f,1f,0f)
            "Warm" -> floatArrayOf(1.08f,0f,0f,0f,8f, 0f,1.01f,0f,0f,2f, 0f,0f,.88f,0f,-4f, 0f,0f,0f,1f,0f)
            "Cool" -> floatArrayOf(.90f,0f,0f,0f,-2f, 0f,1.00f,0f,0f,1f, 0f,0f,1.12f,0f,8f, 0f,0f,0f,1f,0f)
            "Vivid", "Portrait" -> floatArrayOf(1.16f,0f,0f,0f,3f, 0f,1.16f,0f,0f,3f, 0f,0f,1.16f,0f,3f, 0f,0f,0f,1f,0f)
            "Cinematic" -> floatArrayOf(1.12f,0f,0f,0f,4f, 0f,1.02f,0f,0f,0f, 0f,0f,.92f,0f,-3f, 0f,0f,0f,1f,0f)
            else -> floatArrayOf(1f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f)
        }
        for (row in 0..2) {
            for (col in 0..2) base[row * 5 + col] *= c
            base[row * 5 + 4] = base[row * 5 + 4] * c + b
        }
        return base
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = ink, surface = Color(0xFF171923))) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(ink, Color(0xFF21101C), Color(0xFF08172D))))) {
            if (!signedIn) {
                Column(Modifier.fillMaxSize().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth().height(210.dp).background(Brush.linearGradient(listOf(Color(0xFF250C1A), Color(0xFF101A35))), RoundedCornerShape(28.dp)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PhotoCamera, null, tint = red, modifier = Modifier.size(58.dp))
                            Text("NOVA PHOTO", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                            Text("CREATE • EDIT • INSPIRE", color = Color.LightGray, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                    Text("مرحبا بك في NOVA PHOTO", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("سجل الدخول بحساب Google للبدء", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
                    Button(onClick = {
                        scope.launch {
                            try {
                                val option = GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false)
                                    .setServerClientId(context.getString(com.novaphoto.editor.R.string.google_web_client_id))
                                    .setAutoSelectEnabled(false).build()
                                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                                val result = CredentialManager.create(context).getCredential(context, request)
                                val credential = result.credential
                                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                                    val google = GoogleIdTokenCredential.createFrom(credential.data)
                                    userLabel = google.displayName ?: google.id
                                    prefs.edit().putBoolean("signed_in", true).putString("user_label", userLabel).apply()
                                    signedIn = true
                                } else message = "تعذر قراءة حساب Google. حاول مرة أخرى."
                            } catch (_: Exception) {
                                message = "تعذر تسجيل الدخول. أضف Google Web Client ID في إعدادات المشروع."
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Default.AccountCircle, null); Spacer(Modifier.width(10.dp)); Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                    Text(message, color = Color.LightGray, modifier = Modifier.padding(top = 16.dp))
                    Text("يلزم إعداد Google OAuth Web Client ID لتفعيل الدخول.", color = Color.Gray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("NOVA PHOTO", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                            Text("أهلاً، $userLabel", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { blueTheme = !blueTheme; prefs.edit().putBoolean("blue_theme", blueTheme).apply() }) { Icon(Icons.Default.Palette, "تغيير الألوان", tint = accent) }

                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                            Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("إضافة صورة")
                        }
                        OutlinedButton(onClick = { blueTheme = !blueTheme; prefs.edit().putBoolean("blue_theme", blueTheme).apply() }, modifier = Modifier.weight(1f)) { Text(if (blueTheme) "أحمر + أزرق" else "أحمر + أسود") }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (photo != null) {
                        AsyncImage(model = photo, contentDescription = "الصورة المختارة", modifier = Modifier.fillMaxWidth().height(300.dp).background(Color(0xFF161821), RoundedCornerShape(20.dp)), contentScale = ContentScale.Fit, colorFilter = ColorFilter.colorMatrix(ColorMatrix(matrixValues())))
                    } else {
                        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.linearGradient(listOf(Color(0xFF21101C), Color(0xFF101A35))), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.AddAPhoto, null, tint = accent, modifier = Modifier.size(54.dp))
                                Text("صورتك غادي تبان هنا", color = Color.White, modifier = Modifier.padding(top = 12.dp))
                                Text("اضغط على إضافة صورة من هاتفك", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("الفلاتر الاحترافية", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("Original", "Vivid", "Cinematic").forEach { name -> FilterChip(selected = filter == name, onClick = { filter = name }, label = { Text(when(name) { "Original" -> "أصلي"; "Vivid" -> "حيوي"; else -> "سينمائي" }) }) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("Warm", "Cool", "Mono", "Portrait").forEach { name -> FilterChip(selected = filter == name, onClick = { filter = name }, label = { Text(when(name) { "Warm" -> "دافئ"; "Cool" -> "بارد"; "Mono" -> "أبيض/أسود"; else -> "بورتريه" }) }) }
                    }
                    Text("السطوع", color = Color.White)
                    Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -0.3f..0.3f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Text("التباين", color = Color.White)
                    Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 0.6f..1.8f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    Spacer(Modifier.height(8.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171923)), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AutoAwesome, null, tint = accent); Text("  NOVA AI BOT", color = Color.White, fontWeight = FontWeight.Bold) }
                            Text(message, color = Color.LightGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
                            OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("مثلاً: خلي الصورة سينمائية") }, singleLine = true)
                            Button(onClick = {
                                if (photo == null) message = "اختار صورة أولا، ثم نقدر نقترح عليك الفلتر."
                                else { filter = presetFor(prompt); message = "طبقت اقتراح NOVA AI: $filter. تقدر تبدل السطوع والتباين قبل الحفظ." }
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                                Icon(Icons.Default.AutoFixHigh, null); Spacer(Modifier.width(8.dp)); Text("طبق اقتراح AI")
                            }
                            Text("المساعد الحالي يقترح فلاتر محلية حسب وصفك، ولا يرسل صورك لخادم خارجي.", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(enabled = photo != null && !saving, onClick = {
                        val uri = photo ?: return@Button
                        saving = true
                        val valuesToApply = matrixValues()
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                try {
                                    val original = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return@withContext false
                                    val output = Bitmap.createBitmap(original.width, original.height, Bitmap.Config.ARGB_8888)
                                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(NativeColorMatrix(valuesToApply)) }
                                    NativeCanvas(output).drawBitmap(original, 0f, 0f, paint)
                                    val meta = ContentValues().apply {
                                        put(MediaStore.Images.Media.DISPLAY_NAME, "NOVA_" + System.currentTimeMillis() + ".jpg")
                                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NOVA PHOTO")
                                    }
                                    val target = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, meta) ?: return@withContext false
                                    val written = context.contentResolver.openOutputStream(target)?.use { output.compress(Bitmap.CompressFormat.JPEG, 95, it) } ?: false
                                    original.recycle(); output.recycle(); written
                                } catch (_: Exception) { false }
                            }
                            saving = false
                            message = if (result) "تم حفظ الصورة المعدلة في Pictures/NOVA PHOTO" else "لم نتمكن من حفظ الصورة. حاول مرة أخرى."
                        }
                    }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                        Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text(if (saving) "جاري الحفظ..." else "حفظ الصورة المعدلة")
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}
