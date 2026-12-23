@file:OptIn(kotlin.uuid.ExperimentalUuidApi::class)

package tajer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import kotlin.uuid.Uuid

private fun JsonObject.itemName(): String =
    ((this["items"] ?: (this["item_units"] as? JsonObject)?.get("items")) as? JsonObject)?.str("name") ?: ""

@Composable
private fun Pick(label: String, options: List<JsonObject>, text: (JsonObject) -> String, chosen: (JsonObject) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<String?>(null) }
    Box {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(shown ?: label) }
        DropdownMenu(open, { open = false }) {
            options.forEach { o -> DropdownMenuItem({ Text(text(o)) }, { shown = text(o); chosen(o); open = false }) }
        }
    }
}

@Composable
fun Extra(api: Api, s: Session, org: String, tab: Int) {
    val scope = rememberCoroutineScope()
    val f = remember { mutableStateMapOf<String, String>() }
    val chosen = remember { mutableStateMapOf<String, String>() }
    var first by remember { mutableStateOf(emptyList<JsonObject>()) }
    var second by remember { mutableStateOf(emptyList<JsonObject>()) }
    var requestKey by remember { mutableStateOf(Uuid.random().toString()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val mine = "organization_id=eq.$org"
    val sale = tab == 8

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try { block() } catch (e: Exception) { message = e.message ?: "تعذر الاتصال" }
            busy = false
        }
    }
    suspend fun load() {
        first = when (tab) {
            8, 9 -> api.list(s, "${if (sale) "sales" else "purchase"}_invoices?select=id,invoice_date,total&status=eq.posted&$mine&order=created_at.desc&limit=50")
            10, 11, 13 -> api.list(s, "warehouses?select=id,name,code,branch_id&$mine&order=code")
            14 -> api.list(s, "organization_members?select=user_id,role_code&$mine")
            15 -> api.list(s, "financial_summary?select=*&$mine")
            else -> emptyList()
        }
        if (tab == 10 || tab == 11) second = api.list(s, "item_units?select=id,items(name)&is_base=eq.true&$mine")
    }
    LaunchedEffect(Unit) { run { load() } }

    fun value(n: String) = f[n].orEmpty().trim()
    fun number(n: String) = value(n).toDoubleOrNull()
    fun changed() { requestKey = Uuid.random().toString() }

    @Composable
    fun field(n: String, label: String) =
        OutlinedTextField(f[n] ?: "", { f[n] = it; changed() }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)

    @Composable
    fun save(enabled: Boolean, block: suspend () -> Unit) =
        Button({ run { block(); f.clear(); changed(); load(); message = "تم الحفظ" } }, enabled = enabled && !busy) { Text("حفظ") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
        when (tab) {
            8, 9, 10, 11 -> {
                if (tab < 10) Pick("اختر الفاتورة", first, { "${it.str("invoice_date")}  ${it.str("total")}  #${it.str("id").take(6)}" }) { inv ->
                    chosen["ref"] = inv.str("id"); chosen.remove("unit"); changed()
                    run { second = api.list(s, "${if (sale) "sales" else "purchase"}_invoice_lines?select=item_unit_id,quantity,item_units(items(name))&invoice_id=eq.${inv.str("id")}") }
                } else {
                    Pick(if (tab == 10) "من مخزن" else "المخزن", first, { it.str("name") }) { chosen["from"] = it.str("id"); changed() }
                    if (tab == 10) Pick("إلى مخزن", first, { it.str("name") }) { chosen["to"] = it.str("id"); changed() }
                }
                key(chosen["ref"]) {
                    Pick("اختر الصنف", second, { it.itemName() + if (tab < 10) " (${it.str("quantity")})" else "" }) {
                        chosen["unit"] = it.str(if (tab < 10) "item_unit_id" else "id"); changed()
                    }
                }
                field("qty", if (tab == 11) "الكمية الفعلية بعد العد" else "الكمية")
                if (tab == 11) field("cost", "تكلفة الوحدة (للصنف بدون رصيد)")
                val qty = number("qty")
                val ready = chosen["unit"] != null && qty != null && (qty > 0 || tab == 11) &&
                    (if (tab < 10) chosen["ref"] != null else chosen["from"] != null) && (tab != 10 || chosen["to"] != null)
                save(ready) {
                    api.post(s, "rpc/quick_stock", buildJsonObject {
                        put("p_kind", listOf("sales_return", "purchase_return", "transfer", "count")[tab - 8])
                        put("p_ref", chosen["ref"]); put("p_wh", chosen["from"]); put("p_to", chosen["to"])
                        put("p_unit", chosen["unit"]); put("p_qty", value("qty")); put("p_cost", value("cost").ifEmpty { null }); put("p_key", requestKey)
                    })
                }
            }
            12 -> {
                field("memo", "البيان"); field("amount", "المبلغ")
                save(value("memo").isNotEmpty() && (number("amount") ?: 0.0) > 0) {
                    api.post(s, "rpc/quick_expense", buildJsonObject { put("p_org", org); put("p_memo", value("memo")); put("p_amount", value("amount")); put("p_key", requestKey) })
                }
            }
            13 -> {
                field("code", "الرمز"); field("name", "اسم المخزن")
                save(value("code").isNotEmpty() && value("name").isNotEmpty() && first.isNotEmpty()) {
                    api.post(s, "warehouses", buildJsonObject { put("organization_id", org); put("branch_id", first[0].str("branch_id")); put("code", value("code")); put("name", value("name")) })
                }
                first.forEach { Text("${it.str("code")}  ${it.str("name")}") }
            }
            14 -> {
                val roles = mapOf("admin" to "مدير النظام", "manager" to "مدير", "accountant" to "محاسب", "sales" to "مبيعات", "warehouse" to "أمين مخزن", "viewer" to "مشاهد")
                field("email", "بريد مستخدم مسجل في Supabase")
                Pick("الدور", roles.keys.map { buildJsonObject { put("code", it) } }, { roles.getValue(it.str("code")) }) { chosen["role"] = it.str("code") }
                save(value("email").isNotEmpty() && chosen["role"] != null) {
                    api.post(s, "rpc/add_member", buildJsonObject { put("p_org", org); put("p_email", value("email")); put("p_role", chosen["role"]) })
                }
                first.forEach { Text("${roles[it.str("role_code")] ?: "المالك"}: ${it.str("user_id").take(8)}") }
            }
            else -> first.forEach { r ->
                listOf("income" to "الإيرادات", "expenses" to "المصروفات والتكلفة", "profit" to "صافي الربح", "assets" to "الأصول", "liabilities" to "الخصوم", "equity" to "رأس المال").forEach { (k, label) ->
                    Card(Modifier.fillMaxWidth()) { Text("$label: ${r.str(k)}", Modifier.padding(10.dp)) }
                }
            }
        }
    }
}