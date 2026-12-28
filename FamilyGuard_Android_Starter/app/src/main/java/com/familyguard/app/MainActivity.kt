package com.familyguard.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FamilyGuardApp() }
    }
}

private enum class Screen { ROLE, PARENT, CHILD, PAIR, PRO }

@Composable
fun FamilyGuardApp() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.ROLE) }
    val backStack = remember { mutableStateListOf<Screen>() }
    var pairingCode by remember { mutableStateOf("") }
    var enteredCode by remember { mutableStateOf("") }
    var childName by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("این نسخه، نمونه اولیه رابط کاربری است؛ اتصال واقعی دو گوشی هنوز راه‌اندازی نشده است.") }

    fun navigate(destination: Screen) {
        if (destination != screen) {
            backStack.add(screen)
            screen = destination
        }
    }

    fun goBack() {
        if (backStack.isNotEmpty()) {
            screen = backStack.removeAt(backStack.lastIndex)
        } else {
            Toast.makeText(
                context,
                "شما در صفحه اصلی هستید؛ برای خروج از دکمه خانه گوشی استفاده کنید.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    BackHandler(enabled = true) {
        goBack()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF8FB6FF),
            secondary = androidx.compose.ui.graphics.Color(0xFF9ADBCB),
            background = androidx.compose.ui.graphics.Color(0xFF0D1424),
            surface = androidx.compose.ui.graphics.Color(0xFF18243A)
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (screen) {
                Screen.ROLE -> RoleScreen(
                    onParent = { navigate(Screen.PARENT) },
                    onChild = { navigate(Screen.CHILD) }
                )
                Screen.PARENT -> ParentScreen(
                    code = pairingCode,
                    notice = notice,
                    onCreateCode = {
                        pairingCode = Random.nextInt(100000, 999999).toString()
                        notice = "کد نمایشی ساخته شد. برای اتصال واقعی باید سرویس امن سمت سرور اضافه شود."
                        navigate(Screen.PAIR)
                    },
                    onOpenPro = { navigate(Screen.PRO) },
                    onBack = { goBack() }
                )
                Screen.CHILD -> ChildScreen(
                    name = childName,
                    onName = { childName = it },
                    code = enteredCode,
                    onCode = { enteredCode = it },
                    onConnect = {
                        notice = "اتصال انجام نشد: اعتبارسنجی کد باید از طریق سرویس امن سرور انجام شود. هیچ دستگاهی متصل نشده است."
                        Toast.makeText(
                            context,
                            "اتصال سرور هنوز پیکربندی نشده است؛ گوشی متصل نشد.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onBack = { goBack() }
                )
                Screen.PAIR -> PairScreen(
                    code = pairingCode,
                    notice = notice,
                    onBack = { goBack() }
                )
                Screen.PRO -> ProScreen(onBack = { screen = Screen.PARENT })
            }
        }
    }
}

@Composable
private fun RoleScreen(onParent: () -> Unit, onChild: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(14.dp))
        Text("FAMILY GUARD", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("مدیریت هوشمند خانواده", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(34.dp))
        Text("نقش این گوشی را انتخاب کنید", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        RoleCard("گوشی والدین", "مدیریت تنظیمات و مشاهده وضعیت اتصال", Icons.Default.FamilyRestroom, onParent)
        Spacer(Modifier.height(12.dp))
        RoleCard("گوشی فرزند", "اتصال شفاف و مشاهده مجوزهای فعال", Icons.Default.ChildCare, onChild)
        Spacer(Modifier.height(24.dp))
        Text("نسخه آزمایشی 0.1.0", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun RoleCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Icon(Icons.Default.ArrowBackIosNew, null)
        }
    }
}

@Composable
private fun ParentScreen(code: String, notice: String, onCreateCode: () -> Unit, onOpenPro: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, contentDescription = "بازگشت") }
            Column(Modifier.weight(1f)) {
                Text("Family Guard", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("پنل والدین", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            FilledTonalButton(onClick = onCreateCode) {
                Icon(Icons.Default.PersonAdd, null)
                Spacer(Modifier.width(5.dp))
                Text("افزودن فرزند")
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("وضعیت خانواده", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        InfoCard("وضعیت اتصال", "هنوز گوشی فرزند متصل نشده", Icons.Default.LinkOff)
        InfoCard("موقعیت مکانی", "پس از اتصال و تأیید مجوز قابل نمایش است", Icons.Default.LocationOn)
        InfoCard("گزارش استفاده", "پس از اتصال و فعال‌سازی مجوز Usage Access", Icons.Default.QueryStats)
        InfoCard("زمان‌بندی", "تنظیم محدودیت زمانی در مرحله بعد", Icons.Default.Schedule)
        Spacer(Modifier.height(14.dp))
        Button(onClick = onCreateCode, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.QrCode, null)
            Spacer(Modifier.width(8.dp))
            Text("ساخت کد اتصال فرزند")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onOpenPro, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.WorkspacePremium, null)
            Spacer(Modifier.width(8.dp))
            Text("مشاهده امکانات Family Guard PRO")
        }
        if (code.isNotBlank()) Text("کد فعلی: $code", modifier = Modifier.align(Alignment.CenterHorizontally).padding(12.dp), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(notice, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun ChildScreen(
    name: String, onName: (String) -> Unit,
    code: String, onCode: (String) -> Unit,
    onConnect: () -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        TopLine("راه‌اندازی گوشی فرزند", onBack)
        Spacer(Modifier.height(18.dp))
        Text("اتصال با اطلاع و تأیید شما انجام می‌شود.", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(value = name, onValueChange = onName, label = { Text("نام نمایشی") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = code, onValueChange = onCode,
            label = { Text("کد اتصال والدین") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(Modifier.height(18.dp))
        Button(onClick = onConnect, enabled = name.isNotBlank() && code.length == 6, modifier = Modifier.fillMaxWidth()) {
            Text("ارسال درخواست اتصال")
        }
        Text("در نسخه نهایی، پیش از فعال‌شدن هر قابلیت، نوع داده و مجوز موردنیاز نمایش داده می‌شود.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun PairScreen(code: String, notice: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        TopLine("کد اتصال", onBack)
        Spacer(Modifier.height(28.dp))
        Icon(Icons.Default.QrCode2, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Text("کد نمایشی اتصال", fontSize = 18.sp)
        Text(code, fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
        Text(notice, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Spacer(Modifier.height(18.dp))
        Text("برای اتصال واقعی، کد باید از طریق سرور امن ایجاد، منقضی و فقط یک‌بار مصرف شود.", textAlign = TextAlign.Center, fontSize = 12.sp)
    }
}


@Composable
private fun ProScreen(onBack: () -> Unit) {
    var selected by remember { mutableStateOf("monthly") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        TopLine("اشتراک Family Guard", onBack)
        Spacer(Modifier.height(16.dp))
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.WorkspacePremium, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Text("۱۰ روز آزمایش رایگان PRO", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("پس از پایان دوره، پیشنهاد خرید نمایش داده می‌شود و نسخه رایگان قابل استفاده می‌ماند.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("امکانات نسخه PRO", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        listOf(
            "گزارش‌های تحلیلی پیشرفته",
            "تاریخچه طولانی‌تر موقعیت مکانی",
            "مدیریت چند فرزند",
            "برنامه‌ریزی پیشرفته زمان استفاده",
            "گزارش‌های هفتگی و ماهانه"
        ).forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(10.dp))
                Text(item)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("انتخاب نوع اشتراک", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = selected == "monthly", onClick = { selected = "monthly" }, label = { Text("ماهانه") })
            FilterChip(selected = selected == "yearly", onClick = { selected = "yearly" }, label = { Text("سالانه با تخفیف") })
        }
        Text(
            if (selected == "monthly") "طرح انتخاب‌شده: اشتراک ماهانه" else "طرح انتخاب‌شده: اشتراک سالانه با تخفیف",
            color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Text("خرید و پرداخت آنلاین در این نسخه فعال نیست؛ برای راه‌اندازی فروش واقعی باید درگاه پرداخت و اعتبارسنجی اشتراک سمت سرور اضافه شود.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

@Composable
private fun InfoCard(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.Bold)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TopLine(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, contentDescription = "بازگشت") }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
