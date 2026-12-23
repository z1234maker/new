package tajer

import java.awt.Desktop
import java.io.File

actual fun openPrint(title: String, document: String) {
    val file = File.createTempFile("tajer-", ".html")
    file.writeText(document, Charsets.UTF_8)
    file.deleteOnExit()
    Desktop.getDesktop().browse(file.toURI())
}