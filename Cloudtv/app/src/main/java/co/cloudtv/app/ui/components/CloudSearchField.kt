package co.cloudtv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import co.cloudtv.app.R
import co.cloudtv.app.ui.theme.CloudColors
import co.cloudtv.app.ui.theme.CloudDimensions
import co.cloudtv.app.ui.theme.CloudShapes
import co.cloudtv.app.ui.theme.CloudTypography

/**
 * The rounded translucent search field from the reference: pill shape, thin gray border,
 * a relatively large search icon and an RTL placeholder.
 */
@Composable
fun CloudSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.search_hint_global),
    autoFocus: Boolean = false,
    testTag: String = "search_field",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(CloudDimensions.searchFieldHeight)
            .clip(CloudShapes.pill)
            .background(CloudColors.SearchFieldFill)
            .border(1.dp, CloudColors.BorderSoft, CloudShapes.pill)
            .padding(horizontal = CloudDimensions.spaceL),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.a11y_search),
            tint = CloudColors.TextSecondary,
            modifier = Modifier.size(CloudDimensions.iconMedium),
        )
        Spacer(Modifier.size(CloudDimensions.spaceM))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = CloudTypography.searchPlaceholder,
                    color = CloudColors.TextTertiary,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = CloudTypography.searchPlaceholder.copy(color = CloudColors.TextPrimary),
                cursorBrush = SolidColor(CloudColors.TextPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag),
            )
        }
    }
}
