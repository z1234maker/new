package tajer

expect fun openPrint(title: String, document: String)

fun escape(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

fun table(head: List<String>, rows: List<List<String>>): String =
    "<table><tr>" + head.joinToString("") { "<th>$it</th>" } + "</tr>" +
        rows.joinToString("") { r -> "<tr>" + r.joinToString("") { "<td>${escape(it)}</td>" } + "</tr>" } + "</table>"

fun printHtml(title: String, body: String) = openPrint(
    title,
    "<!doctype html><html dir='rtl' lang='ar'><head><meta charset='utf-8'><title>$title</title>" +
        "<style>body{font-family:sans-serif}table{width:100%;border-collapse:collapse}td,th{border:1px solid #999;padding:4px}</style>" +
        "</head><body><h2>$title</h2>$body</body></html>",
)