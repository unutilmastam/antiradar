package uz.itcode.ogoh

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dagger.hilt.android.AndroidEntryPoint
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OgohTheme {
                EmptyScreen()
            }
        }
    }
}

/** Placeholder until the Drive screen (Phase 4). */
@Composable
private fun EmptyScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(OgohTheme.colors.bgBase),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = stringResource(R.string.app_name),
            style = OgohTheme.type.title.copy(color = OgohTheme.colors.textPrimary),
        )
    }
}
