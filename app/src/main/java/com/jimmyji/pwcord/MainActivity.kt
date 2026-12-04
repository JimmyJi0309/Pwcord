package com.jimmyji.pwcord

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jimmyji.pwcord.ui.nav.PwcordNavHost
import com.jimmyji.pwcord.ui.theme.PwcordTheme

/** 唯一的 Activity；界面全部是 Compose。 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PwcordTheme {
                PwcordNavHost()
            }
        }
    }
}
