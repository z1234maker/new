package tajer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        printContext = this
        setContent { App() }
    }

    override fun onDestroy() {
        printContext = null
        super.onDestroy()
    }
}