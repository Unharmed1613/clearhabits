package eu.clearhabits.app.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.clearhabits.app.ui.SectionHeading
import eu.clearhabits.app.ui.theme.clearColors

/** What belongs together, under its heading. */
@Composable
fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    SectionHeading(title, Modifier.padding(top = 4.dp, bottom = 4.dp))
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = clearColors.card,
    ) {
        Column(Modifier.padding(vertical = 4.dp), content = content)
    }
}

/** Between two rows of a card; starts where their text does. */
@Composable
fun CardDivider() = HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), color = clearColors.soft)

/** A row that does something, or only tells something without [onClick]. */
@Composable
fun CardRow(
    @DrawableRes icon: Int,
    title: String,
    hint: String? = null,
    onClick: (() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit = {},
) = CardLine(
    icon, title, hint, if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick), end,
)

@Composable
fun CardSwitch(@DrawableRes icon: Int, title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    CardLine(icon, title, hint, Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        Switch(checked, onCheckedChange = null)
    }

@Composable
private fun CardLine(
    @DrawableRes icon: Int,
    title: String,
    hint: String?,
    modifier: Modifier,
    end: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), clearColors.body)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = clearColors.heading)
            hint?.let {
                Text(
                    text = it,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = clearColors.body,
                )
            }
        }
        end()
    }
}
