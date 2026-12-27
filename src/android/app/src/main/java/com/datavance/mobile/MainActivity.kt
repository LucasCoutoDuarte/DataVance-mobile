package com.datavance.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.datavance.mobile.core.Lang
import com.datavance.mobile.ui.DataVanceApp
import com.datavance.mobile.ui.cleanExports
import com.datavance.mobile.ui.theme.DataVanceTheme
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        thread { cleanExports(applicationContext) }
        Lang.index = getSharedPreferences("app", MODE_PRIVATE).getInt("lang", Lang.fromLocale(Locale.getDefault().language))
        setContent {
            DataVanceTheme {
                DataVanceApp()
            }
        }
    }
}
