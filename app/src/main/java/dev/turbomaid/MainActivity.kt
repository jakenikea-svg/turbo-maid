package dev.turbomaid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.turbomaid.di.AppContainer
import dev.turbomaid.ui.AppRoot
import dev.turbomaid.ui.TurboMaidTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container: AppContainer = (application as TurboMaidApp).container
        setContent {
            TurboMaidTheme {
                AppRoot(container)
            }
        }
    }
}
