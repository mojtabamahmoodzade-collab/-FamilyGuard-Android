package com.familyguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.familyguard.app.data.FamilyGuardApi

private enum class AppScreen { ROLE, AUTH, PARENT, CHILD }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FamilyGuardApp() }
    }
}

@Composable
private fun FamilyGuardApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(AppScreen.ROLE) }
    var role by remember { mutableStateOf("parent") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var familyName by remember { mutableStateOf("خانواده من") }
    var code by remember { mutableStateOf("") }
    var childName by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(false) }
    var dashboard by remember { mutableStateOf<JSONObject?>(null) }
    var pairingCode by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("اطلاعات خانواده فقط پس از ورود و اتصال امن دریافت می‌شود.") }
    var busy by remember { mutableStateOf(false) }
    var registerMode by remember { mutableStateOf(false) }

    fun runTask(task: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            try { task() } catch (e: Exception) {
                message = e.message ?: "خطای نامشخص در ارتباط با سرور"
            } finally { busy = false }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF8FB6FF),
        secondary = androidx.compose.ui.graphics.Color(0xFF9ADBCB),
        background = androidx.compose.ui.graphics.Color(0xFF0D1424),
        surface = androidx.compose.ui.graphics.Color(0xFF18243A)
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text("FAMILY GUARD", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("مدیریت امن خانواده با اتصال واقعی به سرور", color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(20.dp))

                when (screen) {
                    AppScreen.ROLE -> {
                        Text("نقش این گوشی را انتخاب کنید", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { role = "parent"; screen = AppScreen.AUTH }, modifier = Modifier.fillMaxWidth()) { Text("گوشی والدین") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { role = "child"; screen = AppScreen.AUTH }, modifier = Modifier.fillMaxWidth()) { Text("گوشی فرزند") }
                        Text("برای هر گوشی یک حساب جداگانه بسازید. اتصال فرزند فقط با تأیید صریح او انجام می‌شود.", modifier = Modifier.padding(top = 16.dp))
                    }
                    AppScreen.AUTH -> {
                        Text(if (role == "parent") "ورود والدین" else "ورود فرزند", style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(email, { email = it }, label = { Text("ایمیل") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(password, { password = it }, label = { Text("رمز عبور") }, modifier = Modifier.fillMaxWidth())
                        if (registerMode) OutlinedTextField(displayName, { displayName = it }, label = { Text("نام نمایشی") }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(10.dp))
                        Button(enabled = !busy && email.contains("@") && password.length >= 6, onClick = {
                            runTask {
                                if (registerMode) message = FamilyGuardApi.signUp(context, email.trim(), password, displayName.ifBlank { if (role == "parent") "والد" else "فرزند" })
                                else FamilyGuardApi.signIn(context, email.trim(), password)
                                if (FamilyGuardApi.accessToken(context) != null) {
                                    if (role == "parent") {
                                        dashboard = FamilyGuardApi.dashboard(context)
                                        screen = AppScreen.PARENT
                                    } else screen = AppScreen.CHILD
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "در حال ارتباط..." else if (registerMode) "ثبت‌نام" else "ورود") }
                        TextButton(onClick = { registerMode = !registerMode }) { Text(if (registerMode) "قبلاً حساب ساخته‌اید؟ ورود" else "حساب ندارید؟ ثبت‌نام") }
                        TextButton(onClick = { screen = AppScreen.ROLE }) { Text("بازگشت") }
                    }
                    AppScreen.PARENT -> {
                        Text("پنل والدین", style = MaterialTheme.typography.titleLarge)
                        val families = dashboard?.optJSONArray("families")
                        val devices = dashboard?.optJSONArray("devices")
                        if (families == null || families.length() == 0) {
                            Text("برای شروع، خانواده خود را ایجاد کنید.")
                            OutlinedTextField(familyName, { familyName = it }, label = { Text("نام خانواده") }, modifier = Modifier.fillMaxWidth())
                            Button(enabled = !busy, onClick = {
                                runTask {
                                    FamilyGuardApi.createFamily(context, familyName, displayName.ifBlank { "والد" })
                                    dashboard = FamilyGuardApi.dashboard(context)
                                    message = "خانواده با موفقیت روی سرور ساخته شد."
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("ایجاد خانواده در سرور") }
                        } else {
                            val family = families.getJSONObject(0)
                            val familyId = family.optString("id")
                            Text("خانواده: ${family.optString("name")}", fontWeight = FontWeight.Bold)
                            Text("اشتراک: ${family.optString("subscription_status")} | طرح: ${family.optString("plan")}")
                            Button(enabled = !busy, onClick = {
                                runTask {
                                    val result = FamilyGuardApi.createPairingCode(context, familyId)
                                    pairingCode = result.optString("code")
                                    message = "کد اتصال ۱۰ دقیقه اعتبار دارد و فقط یک بار قابل استفاده است."
                                }
                            }, modifier = Modifier.fillMaxWidth()) { Text("ساخت کد اتصال فرزند") }
                            if (pairingCode.isNotBlank()) {
                                Text("کد اتصال: $pairingCode", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("این کد را فقط در گوشی فرزند وارد کنید.")
                            }
                            Text("دستگاه‌های متصل", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 18.dp))
                            if (devices == null || devices.length() == 0) Text("هنوز دستگاهی متصل نشده است.")
                            else for (i in 0 until devices.length()) {
                                val device = devices.getJSONObject(i)
                                if (device.isNull("revoked_at")) {
                                    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                        Column(Modifier.padding(12.dp)) {
                                            Text(device.optString("device_name"), fontWeight = FontWeight.Bold)
                                            Text("مکان: ${if (device.optBoolean("location_sharing_enabled")) "فعال" else "غیرفعال"} | گزارش استفاده: ${if (device.optBoolean("usage_sharing_enabled")) "فعال" else "غیرفعال"}")
                                            TextButton(onClick = { runTask { FamilyGuardApi.revokeDevice(context, device.optString("id")); dashboard = FamilyGuardApi.dashboard(context); message = "اتصال دستگاه لغو شد." } }) { Text("لغو اتصال") }
                                        }
                                    }
                                }
                            }
                            Button(enabled = !busy, onClick = { runTask { dashboard = FamilyGuardApi.dashboard(context); message = "اطلاعات از سرور به‌روزرسانی شد." } }, modifier = Modifier.fillMaxWidth()) { Text("به‌روزرسانی اطلاعات") }
                        }
                        TextButton(onClick = { FamilyGuardApi.signOut(context); dashboard = null; pairingCode = ""; screen = AppScreen.ROLE }) { Text("خروج از حساب") }
                    }
                    AppScreen.CHILD -> {
                        Text("اتصال گوشی فرزند", style = MaterialTheme.typography.titleLarge)
                        Text("برای اتصال باید حساب فرزند وارد شده باشد و خود کاربر رضایت دهد.")
                        OutlinedTextField(childName, { childName = it }, label = { Text("نام نمایشی فرزند") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text("کد ۶ رقمی والدین") }, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = consent, onCheckedChange = { consent = it })
                            Text("اطلاع دارم و با اتصال این دستگاه موافقم.")
                        }
                        Button(enabled = !busy && code.length == 6 && childName.isNotBlank() && consent, onClick = {
                            runTask {
                                FamilyGuardApi.redeemPairingCode(context, code, childName, consent)
                                message = "گوشی با موفقیت به خانواده متصل شد."
                                screen = AppScreen.ROLE
                                FamilyGuardApi.signOut(context)
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("تأیید و اتصال به خانواده") }
                        TextButton(onClick = { FamilyGuardApi.signOut(context); screen = AppScreen.ROLE }) { Text("خروج") }
                    }
                }
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 18.dp))
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                Spacer(Modifier.height(20.dp))
                Text("نسخه توسعه‌ای متصل به Supabase", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
