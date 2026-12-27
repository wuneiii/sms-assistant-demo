package com.tiris.apsms.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.tiris.apsms.demo.sms.SmsNotifications
import com.tiris.apsms.demo.ui.SmsInboxRoute
import com.tiris.apsms.demo.ui.theme.DemoAiSmsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SmsNotifications.ensureChannels(applicationContext)
        setContent {
            DemoAiSmsTheme {
                SmsInboxRoute()
            }
        }
    }
}
