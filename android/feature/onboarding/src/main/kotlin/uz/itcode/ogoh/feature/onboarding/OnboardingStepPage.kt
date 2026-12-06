package uz.itcode.ogoh.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import uz.itcode.ogoh.core.designsystem.component.OgohButton
import uz.itcode.ogoh.core.designsystem.component.OgohButtonSize
import uz.itcode.ogoh.core.designsystem.component.OgohButtonVariant
import uz.itcode.ogoh.core.designsystem.component.OgohSwitch
import uz.itcode.ogoh.core.designsystem.icon.OgohIconImage
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohSpace
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme

/** One onboarding step (07 §10 layout). Stateless. [telemetry] is shown only when not null. */
@Composable
internal fun OnboardingStepPage(
    step: OnboardingStep,
    position: Int,
    total: Int,
    granted: Boolean,
    telemetry: Boolean?,
    onTelemetryChange: (Boolean) -> Unit,
    onAllow: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OgohTheme.colors
    val type = OgohTheme.type
    val dimens = OgohTheme.dimens
    val content = step.content
    val buttonSize = if (OgohTheme.profile.isHeadUnit) OgohButtonSize.Driver else OgohButtonSize.Standard
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgBase)
            .safeDrawingPadding()
            .padding(dimens.screenEdge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            BasicText(
                text = stringResource(R.string.onb_counter, position, total),
                style = type.caption.copy(color = colors.textTertiary),
            )
            Spacer(Modifier.height(OgohSpace.s8))
            OgohIconImage(content.icon, contentDescription = null, size = OgohIconSize.xl)
            Spacer(Modifier.height(OgohSpace.s4))
            BasicText(stringResource(content.title), style = type.title.copy(color = colors.textPrimary))
            Spacer(Modifier.height(OgohSpace.s2))
            BasicText(
                text = stringResource(content.body),
                style = type.body.copy(color = colors.textSecondary),
                maxLines = BODY_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            if (telemetry != null) {
                Spacer(Modifier.height(OgohSpace.s6))
                TelemetryRow(telemetry, onTelemetryChange)
            }
        }
        Column(
            modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(dimens.touchGap),
        ) {
            OgohButton(
                text = stringResource(if (granted) R.string.onb_done else R.string.onb_allow),
                onClick = onAllow,
                size = buttonSize,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!granted) {
                OgohButton(
                    text = stringResource(R.string.onb_later),
                    onClick = onLater,
                    variant = OgohButtonVariant.Ghost,
                    size = buttonSize,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TelemetryRow(checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = OgohTheme.colors
    val type = OgohTheme.type
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = OgohSpace.s4)) {
            BasicText(
                stringResource(R.string.onb_telemetry_title),
                style = type.bodyStrong.copy(color = colors.textPrimary),
            )
            Spacer(Modifier.height(OgohSpace.s1))
            BasicText(
                stringResource(R.string.onb_telemetry_body),
                style = type.caption.copy(color = colors.textSecondary),
            )
        }
        OgohSwitch(checked = checked, onCheckedChange = onChange)
    }
}

private const val BODY_MAX_LINES = 3

// Readable line length on wide head-unit screens: 8 × 64 dp.
private const val CONTENT_WIDTH_STEPS = 8
private val MaxContentWidth = OgohSpace.s16 * CONTENT_WIDTH_STEPS
