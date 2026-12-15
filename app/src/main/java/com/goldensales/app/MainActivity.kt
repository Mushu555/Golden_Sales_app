package com.goldensales.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.goldensales.app.data.AppContainer
import com.goldensales.app.ui.GoldenSalesApp
import com.goldensales.app.ui.theme.GoldenSalesTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GoldenSalesTheme {
                GoldenSalesApp(container)
            }
        }
    }
}
