package com.datavance.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.datavance.mobile.ui.DataVanceApp
import com.datavance.mobile.ui.theme.DataVanceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DataVanceTheme {
                DataVanceApp()
            }
        }
    }
}
