package eu.clearhabits.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import eu.clearhabits.app.ui.theme.clearColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClearHabitsTheme { Box(Modifier.fillMaxSize().background(clearColors.page)) }
        }
    }
}
