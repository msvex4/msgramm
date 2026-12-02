package app.msgramm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.Color
import app.msgramm.settings.Prefs
import app.msgramm.ui.MsgrammTheme
import app.msgramm.ui.Root

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as MsgrammApp).repo
        val prefs = Prefs(this)
        setContent {
            MsgrammTheme(accent = Color(prefs.accent)) {
                Root(repo)
            }
        }
    }
}
