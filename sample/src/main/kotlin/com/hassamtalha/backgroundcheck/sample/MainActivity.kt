package com.hassamtalha.backgroundcheck.sample

import android.content.Intent
import android.os.Bundle
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hassamtalha.backgroundcheck.BackgroundCheck
import com.hassamtalha.backgroundcheck.Cause
import com.hassamtalha.backgroundcheck.Effect
import com.hassamtalha.backgroundcheck.Limit
import com.hassamtalha.backgroundcheck.Report
import com.hassamtalha.backgroundcheck.Stop

class MainActivity : ComponentActivity() {
    private var report by mutableStateOf<Report?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(primary = Color(0xFF1D3FBB), background = Color.White, surface = Color.White)) {
                Scaffold { edges -> report?.let { ReportScreen(it, edges) } }
            }
        }
    }

    // People come back from the settings to this screen, so look again each time.
    override fun onResume() {
        super.onResume()
        report = BackgroundCheck.run(this)
    }
}

@Composable
private fun ReportScreen(report: Report, edges: PaddingValues) {
    val context = LocalContext.current
    LazyColumn(Modifier.padding(horizontal = 20.dp), contentPadding = edges) {
        item {
            Text(
                if (report.isBlocked) "This app cannot work in the background" else "This app can work in the background",
                Modifier.padding(top = 28.dp, bottom = 20.dp),
                color = if (report.isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        item { Heading("What holds it back now") }
        items(report.limits) { LimitRow(it) }
        item { Heading("How it ended before") }
        if (report.stops.isEmpty()) item { Text("Nothing yet. Close the app and come back.") }
        items(report.stops) { StopRow(it) }
        item {
            Row(Modifier.padding(vertical = 24.dp), Arrangement.spacedBy(12.dp)) {
                OutlinedButton({
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report.toString())
                    context.startActivity(Intent.createChooser(send, null))
                }) { Text("Share report") }
                OutlinedButton({ error("You pressed Crash") }) { Text("Crash") }
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text,
    Modifier.padding(top = 20.dp, bottom = 8.dp),
    color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.titleMedium,
)

@Composable
private fun LimitRow(limit: Limit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.padding(top = 7.dp).size(10.dp).background(
                when (limit.effect) {
                    Effect.STOPS -> Color(0xFFC62828)
                    Effect.DELAYS -> Color(0xFFE08600)
                    Effect.HIDES, Effect.UNKNOWN -> Color(0xFF8A8F99)
                },
                CircleShape,
            ),
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(limit.title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                stringResource(limit.help),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton({ limit.openSettings(context) }) { Text("Fix") }
    }
    HorizontalDivider()
}

@Composable
private fun StopRow(stop: Stop) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            when (stop.cause) {
                Cause.CRASH -> "It crashed"
                Cause.FROZE -> "It froze"
                Cause.USED_TOO_MUCH -> "It used too much"
                Cause.LOW_MEMORY -> "The phone needed the memory"
                Cause.PERSON -> "Somebody closed it"
                Cause.CHANGED -> "It was updated or changed"
                Cause.ITSELF -> "It ended itself"
                Cause.SYSTEM -> "Android ended it"
                Cause.KILLED_WITHOUT_REASON -> "Killed, and nobody says why"
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Text(
            "${ago(stop)}, ${if (stop.wasOnScreen) "on screen" else "in the background"}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    HorizontalDivider()
}

private fun ago(stop: Stop): CharSequence =
    if (System.currentTimeMillis() - stop.time.time < DateUtils.MINUTE_IN_MILLIS) "Just now"
    else DateUtils.getRelativeTimeSpanString(stop.time.time)
