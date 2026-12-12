package dev.hermes.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.ui.HermesApp

class MainActivity : ComponentActivity() {
    private lateinit var repository: HermesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#0E1117")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#0E1117")),
        )
        repository = HermesRepository(applicationContext)
        setContent {
            HermesApp(repository = repository)
        }
    }
}
