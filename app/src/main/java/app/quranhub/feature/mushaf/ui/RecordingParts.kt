package app.quranhub.feature.mushaf.ui

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.quranhub.R
import app.quranhub.core.ui.theme.QuranhubColors
import app.quranhub.feature.mushaf.util.Playback
import java.util.Locale

@Composable
internal fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    Image(
        painterResource(if (playing) R.drawable.ic_pause else R.drawable.player_play_white_ic),
        stringResource(if (playing) R.string.pause else R.string.play_recording),
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 10.dp)
            .size(width = 20.dp, height = 24.dp),
    )
}

/** The recording's progress, draggable to seek; the drag holds its value until released. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackBar(playback: Playback, onSeek: (Int) -> Unit, modifier: Modifier = Modifier) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val max = playback.duration.coerceAtLeast(1).toFloat()
    val state = remember(max) { SliderState(trackRange = 0f..max) }
    state.value = dragged ?: playback.position.coerceIn(0, playback.duration).toFloat()
    val description = stringResource(R.string.playback_position)
    Slider(
        state = state,
        onValueChange = { dragged = it },
        onValueChangeFinished = {
            dragged?.let { onSeek(it.toInt()) }
            dragged = null
        },
        modifier = modifier.width(168.dp).height(12.dp).semantics {
            contentDescription = description
            stateDescription = elapsedTime(state.value.toInt() / 1000)
        },
        thumb = {},
        track = {
            val shape = RoundedCornerShape(8.dp)
            Box(Modifier.fillMaxWidth().height(12.dp).background(Color.White, shape)) {
                Box(
                    Modifier
                        .fillMaxWidth(it.value / it.trackRange.endInclusive)
                        .fillMaxHeight()
                        .background(QuranhubColors.Accent, shape)
                )
            }
        },
    )
}

internal fun elapsedTime(seconds: Int) = "%02d:%02d".format(Locale.US, seconds / 60, seconds % 60)

/** Returns a request that runs [onGranted] once the app may record audio, asking for the permission first. */
@Composable
internal fun rememberRecordPermissionRequest(onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnGranted by rememberUpdatedState(onGranted)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) currentOnGranted()
        else Toast.makeText(context, R.string.accept_perm, Toast.LENGTH_LONG).show()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) currentOnGranted()
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}
