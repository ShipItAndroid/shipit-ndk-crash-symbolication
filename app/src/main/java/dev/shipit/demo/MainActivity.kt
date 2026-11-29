package dev.shipit.demo

import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Danger = Color(0xFFFF6B6B)
private val Good = Color(0xFF7BD88F)
private val Muted = Color(0xFFB0B0B0)
private val Panel = Color(0xFF1E1E22)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    DemoScreen()
                }
            }
        }
    }
}

@Composable
private fun DemoScreen() {
    val context = LocalContext.current
    var report by remember {
        mutableStateOf(LastNativeCrash.read(context))
    }
    var checked by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Record parser (${Variant.LABEL})",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
        )
        Button(
            onClick = { RecordParser.parse(SAMPLE_RECORD) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Danger,
            ),
        ) {
            Text("Parse record (native)", fontSize = 20.sp)
        }
        OutlinedButton(
            onClick = {
                report = LastNativeCrash.read(context)
                checked = true
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Show last native crash", fontSize = 20.sp)
        }
        val current = report
        if (current != null) {
            CrashReportView(current)
        } else if (checked) {
            Text("No native crash recorded yet.", fontSize = 18.sp)
        }
        SymbolsCard()
    }
}

@Composable
private fun SymbolsCard() {
    val level = BuildConfig.DEBUG_SYMBOL_LEVEL
    val hasSymbols = level != "NONE"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("ndk.debugSymbolLevel", fontSize = 16.sp, color = Muted)
        Text(
            text = level,
            fontSize = 24.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (hasSymbols) Good else Danger,
        )
        Text(Variant.SYMBOLS_NOTE, fontSize = 17.sp)
    }
}

@Composable
private fun CrashReportView(report: NativeCrashReport) {
    val time = DateFormat.format("HH:mm:ss", report.timestamp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Last native crash at $time",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Danger,
        )
        val tombstone = report.tombstone
        if (tombstone == null) {
            Text(report.description, fontSize = 17.sp)
            Text(
                text = "No tombstone attached (needs API 31+).",
                fontSize = 17.sp,
                color = Muted,
            )
        } else {
            TombstoneView(tombstone)
        }
    }
}

@Composable
private fun TombstoneView(tombstone: Tombstone) {
    val fault = "0x%x".format(tombstone.faultAddress)
    Text(
        text = "${tombstone.signalName} (${tombstone.signalCode})",
        fontSize = 18.sp,
        fontFamily = FontFamily.Monospace,
    )
    Text(
        text = "fault addr $fault",
        fontSize = 18.sp,
        fontFamily = FontFamily.Monospace,
    )
    Text("backtrace:", fontSize = 18.sp, color = Muted)
    tombstone.frames
        .take(MAX_FRAMES)
        .forEachIndexed { index, frame ->
            FrameView(index, frame)
        }
}

@Composable
private fun FrameView(index: Int, frame: Frame) {
    val number = "#%02d".format(index)
    val pc = "%016x".format(frame.relPc)
    val library = frame.fileName.substringAfterLast('/')
    val symbol = if (frame.functionName.isEmpty()) {
        "?? no symbol"
    } else {
        "${frame.functionName}+${frame.functionOffset}"
    }
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "$number pc $pc",
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
        )
        Text(
            text = "    $library",
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
            color = Muted,
        )
        Text(
            text = "    $symbol",
            fontSize = 15.sp,
            fontFamily = FontFamily.Monospace,
            color = if (frame.functionName.isEmpty()) Danger else Good,
        )
        if (frame.buildId.isNotEmpty()) {
            Text(
                text = "    BuildId ${frame.buildId.take(16)}…",
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                color = Muted,
            )
        }
    }
}

private const val MAX_FRAMES = 6

private val SAMPLE_RECORD = byteArrayOf(7, 1, 2, 3, 4)
