package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.itcode.ogoh.core.designsystem.R
import uz.itcode.ogoh.core.designsystem.icon.CameraTypeIcon
import uz.itcode.ogoh.core.designsystem.icon.labelRes
import uz.itcode.ogoh.core.designsystem.theme.OgohIconSize
import uz.itcode.ogoh.core.designsystem.theme.OgohTheme
import uz.itcode.ogoh.core.model.CameraType

private val HeadUnitAnswerWidth = 160.dp

/**
 * "Was there a camera here?" panel above the action bar (07 §6). 8 s countdown line on top;
 * no answer = closed, nothing sent (handled by the caller).
 *
 * Head unit: text left, "Yo'q" / "Ha" (160 dp each) right. Phone: two 160 dp buttons do not
 * fit next to the text in 411 dp, so the buttons go below the text at equal width.
 *
 * @param remaining countdown fraction, 1 → 0.
 */
@Composable
fun VerifyPrompt(
    type: CameraType,
    remaining: Float,
    onYes: () -> Unit,
    onNo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OgohTheme.colors
    val dimens = OgohTheme.dimens
    val headUnit = OgohTheme.profile.isHeadUnit
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = dimens.verifyHeight)
            .background(colors.bgOverlay),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.borderStrong))
        OgohProgressLine(remaining, colors.textTertiary, height = 2.dp)
        val content: @Composable () -> Unit = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CameraTypeIcon(type, size = OgohIconSize.xl)
                Spacer(Modifier.width(12.dp))
                Column {
                    BasicText(
                        stringResource(R.string.ds_verify_question),
                        style = OgohTheme.type.bodyStrong.copy(color = colors.textPrimary),
                    )
                    BasicText(
                        stringResource(type.labelRes),
                        style = OgohTheme.type.caption.copy(color = colors.textSecondary),
                    )
                }
            }
        }
        val no = stringResource(R.string.ds_no)
        val yes = stringResource(R.string.ds_yes)
        if (headUnit) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = dimens.screenEdge, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f)) { content() }
                AnswerButtons(no, yes, onNo, onYes, Modifier.width(HeadUnitAnswerWidth))
            }
        } else {
            Column(
                Modifier.fillMaxWidth().padding(dimens.screenEdge),
                verticalArrangement = Arrangement.spacedBy(dimens.itemGap),
            ) {
                content()
                Row { AnswerButtons(no, yes, onNo, onYes, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AnswerButtons(no: String, yes: String, onNo: () -> Unit, onYes: () -> Unit, buttonModifier: Modifier) {
    OgohButton(no, onNo, buttonModifier, OgohButtonVariant.Secondary, OgohButtonSize.Driver)
    Spacer(Modifier.width(16.dp))
    OgohButton(yes, onYes, buttonModifier, OgohButtonVariant.Primary, OgohButtonSize.Driver)
}
