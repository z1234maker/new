package tajer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*

private const val ORGS = "organizations?select=id,name&order=created_at"

private val colors = lightColorScheme(
    primary = Color(0xFF10243A), secondary = Color(0xFF16B8A6), tertiary = Color(0xFFF59E0B),
    background = Color(0xFFF3F6F8), surface = Color.White, onBackground = Color(0xFF172B3A),
    error = Color(0xFFDC2626),
)

@Composable
fun App() = MaterialTheme(colorScheme = colors) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        val api = remember { Api() }
        val scope = rememberCoroutineScope()
        var session by remember { mutableStateOf<Session?>(null) }
        var orgs by remember { mutableStateOf(emptyList<JsonObject>()) }
        var org by remember { mutableStateOf<JsonObject?>(null) }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var orgName by remember { mutableStateOf("") }
        var message by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }

        fun run(block: suspend () -> Unit) {
            busy = true
            message = null
            scope.launch {
                try { block() } catch (e: Exception) { message = e.message ?: "تعذر الاتصال" }
                busy = false
            }
        }

        val current = org
        val active = session
        if (current != null && active != null) {
            Main(api, active, current.str("id")) { org = null }
            return@CompositionLocalProvider
        }

        Box(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(), Alignment.Center) {
            Column(Modifier.widthIn(max = 420.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("نظام التاجر المطور المتكامل", style = MaterialTheme.typography.headlineSmall)
                val s = session
                if (s == null) {
                    OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("كلمة المرور") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Button(
                        onClick = { run { val n = api.signIn(email.trim(), password); orgs = api.list(n, ORGS); session = n; password = "" } },
                        enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("تسجيل الدخول") }
                } else {
                    if (orgs.isEmpty()) Text("لا توجد مؤسسة بعد. أنشئ مؤسستك الأولى.")
                    orgs.forEach { o -> Button({ org = o }, Modifier.fillMaxWidth()) { Text(o.str("name")) } }
                    OutlinedTextField(orgName, { orgName = it }, Modifier.fillMaxWidth(), label = { Text("اسم المؤسسة") }, singleLine = true)
                    Button(
                        onClick = { run { api.post(s, "rpc/setup_organization", buildJsonObject { put("p_name", orgName.trim()) }); orgName = ""; orgs = api.list(s, ORGS) } },
                        enabled = !busy && orgName.trim().length >= 2,
                    ) { Text("إنشاء مؤسسة") }
                    TextButton(onClick = { session = null; org = null; orgs = emptyList() }) { Text("تسجيل الخروج") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                message?.let { Text(it, color = colors.error) }
            }
        }
    }
}