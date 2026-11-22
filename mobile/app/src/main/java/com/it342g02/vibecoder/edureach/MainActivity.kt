package com.it342g02.vibecoder.edureach

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.it342g02.vibecoder.edureach.ui.AppRoot
import com.it342g02.vibecoder.edureach.ui.EduReachTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EduReachTheme { AppRoot() } }
    }
}
