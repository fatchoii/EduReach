package com.it342g02.vibecoder.edureach.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.it342g02.vibecoder.edureach.AppContainer
import com.it342g02.vibecoder.edureach.EduReachApp
import com.it342g02.vibecoder.edureach.data.Repository
import com.it342g02.vibecoder.edureach.data.remote.ErrorBody
import java.io.IOException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

@Composable
fun EduReachTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF2F6FED),
            secondary = Color(0xFF1B8A5A),
            background = Color(0xFFF7F8FC),
            surface = Color.White,
        ),
        content = content,
    )
}

@Composable
fun rememberContainer(): AppContainer =
    (LocalContext.current.applicationContext as EduReachApp).container

@Composable
fun rememberRepo(): Repository = rememberContainer().repo

/** Turns network and server errors into something a learner can read. The backend sends {"message": ...}. */
fun Throwable.friendly(): String = when (this) {
    is HttpException -> {
        val raw = try { response()?.errorBody()?.string() } catch (_: Exception) { null }
        val message = try {
            raw?.let { Json { ignoreUnknownKeys = true }.decodeFromString<ErrorBody>(it).message }
        } catch (_: Exception) {
            null
        }
        message ?: "Request failed (${code()})"
    }
    is java.net.SocketTimeoutException -> "The server is waking up (this can take about a minute). Please try again."
    is IOException -> "Cannot reach the server. Check your connection."
    else -> message ?: "Something went wrong"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) TextButton(onClick = onBack) { Text("‹ Back") }
                },
                actions = actions,
            )
        },
        content = content,
    )
}

@Composable
fun Banner(text: String, isError: Boolean = false) {
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun CenterMessage(text: String, padding: PaddingValues = PaddingValues(0.dp)) {
    Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
