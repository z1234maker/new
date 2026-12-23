@file:OptIn(kotlin.uuid.ExperimentalUuidApi::class)

package tajer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.ktor.http.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import kotlin.uuid.Uuid

fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull ?: ""

private val tabs = listOf("بيع", "شراء", "الأصناف", "العملاء", "الموردون", "قبض", "صرف", "التقارير",
    "مردود بيع", "مردود شراء", "تحويل", "جرد", "مصروف", "المخازن", "المستخدمون", "القوائم المالية")

@Composable
fun Main(api: Api, s: Session, org: String, back: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            tabs.forEachIndexed { i, t -> FilterChip(tab == i, { tab = i }, { Text(t) }, Modifier.padding(end = 6.dp)) }
            TextButton(back) { Text("خروج") }
        }
        key(tab) { if (tab < 8) Page(api, s, org, tab) else Extra(api, s, org, tab) }
    }
}

@Composable
private fun Page(api: Api, s: Session, org: String, tab: Int) {
    val scope = rememberCoroutineScope()
    val f = remember { mutableStateMapOf<String, String>() }
    var rows by remember { mutableStateOf(emptyList<JsonObject>()) }
    var units by remember { mutableStateOf(emptyList<JsonObject>()) }
    var party by remember { mutableStateOf<JsonObject?>(null) }
    var cash by remember { mutableStateOf(tab == 0) }
    var lines by remember { mutableStateOf(emptyList<Triple<JsonObject, String, String>>()) }
    var requestKey by remember { mutableStateOf(Uuid.random().toString()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val mine = "organization_id=eq.$org"
    var unit by remember { mutableStateOf<JsonObject?>(null) }
    var receipt by remember { mutableStateOf("") }

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true; message = ""
        scope.launch {
            try { block() } catch (e: Exception) { message = e.message ?: "تعذر الاتصال" }
            busy = false
        }
    }

    suspend fun load() {
        val customers = tab == 0 || tab == 3 || tab == 5
        when (tab) {
            2 -> rows = api.list(s, "items?select=sku,name&$mine&order=name")
            7 -> rows = api.list(s, "trial_balance?select=name,balance&$mine&order=code") +
                api.list(s, "stock_valuation?select=name,quantity,value&$mine") +
                api.list(s, "customer_balances?select=name,balance&$mine") +
                api.list(s, "supplier_balances?select=name,balance&$mine")
            else -> rows = api.list(s, "${if (customers) "customers" else "suppliers"}?select=id,name,code&$mine&order=name")
        }
        if (tab < 2) units = api.list(s, "item_units?select=id,items(name)&is_base=eq.true&$mine")
    }
    LaunchedEffect(Unit) { run { load() } }

    @Composable
    fun field(name: String, label: String) =
        OutlinedTextField(f[name] ?: "", { f[name] = it; requestKey = Uuid.random().toString() }, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)

    @Composable
    fun pick(label: String, options: List<JsonObject>, text: (JsonObject) -> String, chosen: (JsonObject) -> Unit) {
        var open by remember { mutableStateOf(false) }
        Box {
            OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text(label) }
            DropdownMenu(open, { open = false }) {
                options.forEach { o -> DropdownMenuItem({ Text(text(o)) }, { chosen(o); open = false }) }
            }
        }
    }
    fun unitName(o: JsonObject) = (o["items"] as? JsonObject)?.str("name") ?: ""
    fun value(name: String) = f[name].orEmpty().trim()
    fun positive(name: String) = (value(name).toDoubleOrNull() ?: 0.0) > 0

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotEmpty()) Text(message)
        when (tab) {
            0, 1 -> {
                if (tab == 0) Row { Checkbox(cash, { cash = it; requestKey = Uuid.random().toString() }); Text("بيع نقدي", Modifier.padding(top = 12.dp)) }
                pick(party?.str("name") ?: if (tab == 0) "اختر العميل" else "اختر المورد", rows, { it.str("name") }) { party = it; requestKey = Uuid.random().toString() }
                field("barcode", "الباركود")
                OutlinedButton({
                    run {
                        val found = api.list(s, "item_barcodes?select=item_unit_id&$mine&barcode=eq.${value("barcode").encodeURLParameter()}")
                        unit = units.firstOrNull { it.str("id") == found.firstOrNull()?.str("item_unit_id") }
                        if (unit == null) message = "الباركود غير معروف"
                    }
                }, enabled = value("barcode").isNotEmpty()) { Text("بحث بالباركود") }
                pick(unit?.let(::unitName) ?: "اختر الصنف", units, ::unitName) { unit = it }
                field("qty", "الكمية"); field("price", "سعر الوحدة")
                OutlinedButton({
                    lines = lines + Triple(unit!!, value("qty"), value("price")); unit = null; f.remove("qty"); f.remove("price"); f.remove("barcode"); requestKey = Uuid.random().toString()
                }, enabled = unit != null && positive("qty") && positive("price")) { Text("إضافة سطر") }
                lines.forEach { l ->
                    TextButton({ lines = lines - l; requestKey = Uuid.random().toString() }) { Text("${unitName(l.first)}: ${l.second} × ${l.third} (حذف)") }
                }
                field("discount", "الخصم"); field("tax", "الضريبة (مبلغ)")
                if (receipt.isNotEmpty()) OutlinedButton({ printHtml("فاتورة", receipt) }) { Text("طباعة آخر فاتورة") }
                Button({
                    run {
                        api.post(s, "rpc/quick_invoice", buildJsonObject {
                            put("p_kind", if (tab == 0) "sale" else "purchase")
                            put("p_org", org)
                            put("p_party", party?.str("id"))
                            put("p_discount", value("discount").ifEmpty { "0" })
                            put("p_tax", value("tax").ifEmpty { "0" })
                            put("p_cash", cash)
                            put("p_key", requestKey)
                            putJsonArray("p_lines") { lines.forEach { l -> addJsonObject { put("unit", l.first.str("id")); put("qty", l.second); put("price", l.third) } } }
                        })
                        receipt = table(listOf("الصنف", "الكمية", "السعر"), lines.map { listOf(unitName(it.first), it.second, it.third) }) +
                            "<p>الخصم: ${escape(value("discount").ifEmpty { "0" })}<br>الضريبة: ${escape(value("tax").ifEmpty { "0" })}</p>" +
                            "<h3>الإجمالي: ${lines.sumOf { it.second.toDouble() * it.third.toDouble() } - (value("discount").toDoubleOrNull() ?: 0.0) + (value("tax").toDoubleOrNull() ?: 0.0)}</h3>"
                        f.clear(); lines = emptyList(); requestKey = Uuid.random().toString(); message = "تم ترحيل الفاتورة"
                    }
                }, enabled = !busy && lines.isNotEmpty() && (party != null || (tab == 0 && cash))) { Text("حفظ وترحيل") }
            }
            2, 3, 4 -> {
                field("code", "الرمز"); field("name", "الاسم")
                if (tab == 2) field("barcode", "الباركود (اختياري)")
                Button({
                    run {
                        if (tab == 2) api.post(s, "rpc/create_item_barcode", buildJsonObject { put("p_barcode", value("barcode")); put("p_org", org); put("p_sku", value("code")); put("p_name", value("name")) })
                        else api.post(s, if (tab == 3) "customers" else "suppliers", buildJsonObject { put("organization_id", org); put("code", value("code")); put("name", value("name")) })
                        f.clear(); load()
                    }
                }, enabled = !busy && value("code").isNotEmpty() && value("name").length >= 2) { Text("إضافة") }
                rows.forEach { Text("${it.str("sku").ifEmpty { it.str("code") }}  ${it.str("name")}") }
            }
            5, 6 -> {
                pick(party?.str("name") ?: if (tab == 5) "اختر العميل" else "اختر المورد", rows, { it.str("name") }) { party = it; requestKey = Uuid.random().toString() }
                field("amount", "المبلغ")
                Button({
                    run {
                        api.post(s, "rpc/quick_voucher", buildJsonObject {
                            put("p_org", org); put("p_in", tab == 5); put("p_party", party!!.str("id")); put("p_amount", value("amount")); put("p_key", requestKey)
                        })
                        f.clear(); requestKey = Uuid.random().toString(); message = "تم ترحيل السند"
                    }
                }, enabled = !busy && party != null && positive("amount")) { Text("حفظ وترحيل") }
            }
            else -> {
                OutlinedButton({
                    printHtml("تقرير", table(listOf("البيان", "الكمية", "القيمة / الرصيد"), rows.map { listOf(it.str("name"), it.str("quantity"), it.str("value").ifEmpty { it.str("balance") }) }))
                }) { Text("طباعة التقرير") }
                rows.forEach {
                    val detail = if (it.str("quantity").isEmpty()) it.str("balance") else "الكمية ${it.str("quantity")}، القيمة ${it.str("value")}"
                    Card(Modifier.fillMaxWidth()) { Text("${it.str("name")}: $detail", Modifier.padding(10.dp)) }
                }
            }
        }
    }
}