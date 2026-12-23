package tajer

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient

var printContext: Context? = null

actual fun openPrint(title: String, document: String) {
    val context = printContext ?: return
    val view = WebView(context)
    view.webViewClient = object : WebViewClient() {
        override fun onPageFinished(v: WebView, url: String?) {
            val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(title, v.createPrintDocumentAdapter(title), PrintAttributes.Builder().build())
        }
    }
    view.loadDataWithBaseURL(null, document, "text/html", "UTF-8", null)
}