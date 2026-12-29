/*
 * Copyright (C) 2026 RunnerUp contributors
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.runnerup.view

import android.graphics.Rect
import android.os.Build
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.runnerup.R
import org.runnerup.common.R as CommonR

private val PlainButtonShape = RoundedCornerShape(2.dp)

/** Upper case in the language of the app, as Android views show the text of buttons and tabs. */
@Composable
internal fun String.allCaps(): String = uppercase(LocalConfiguration.current.locales[0])

/**
 * The app bar of a screen, with the look of the action bar of the AppCompat theme.
 *
 * It also fills the space behind the status bar.
 */
@Composable
internal fun RunnerUpAppBar(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateUp: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(
        color = RunnerUpTheme.colors.appBar,
        contentColor = RunnerUpTheme.colors.onAppBar,
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .windowInsetsPadding(
                    WindowInsets.systemBars.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                )
                .heightIn(min = 56.dp),
        ) {
            if (onNavigateUp != null) {
                IconButton(onClick = onNavigateUp, modifier = Modifier.padding(start = 4.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back_white_24dp),
                        contentDescription = stringResource(CommonR.string.Navigate_back),
                    )
                }
            }
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onNavigateUp != null) 20.dp else 16.dp, end = 16.dp),
            )
            actions()
        }
    }
}

internal class MenuEntry(
    val text: String,
    val enabled: Boolean = true,
    /** Null if the entry has no check box. */
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

/** The three-dot menu at the end of an app bar. */
@Composable
internal fun OverflowMenu(entries: List<MenuEntry>, tint: Color = LocalContentColor.current) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.width(40.dp)) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert_white_24dp),
                contentDescription = stringResource(CommonR.string.More_options),
                tint = tint,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset((-8).dp, (-48).dp),
        ) {
            entries.forEach { entry ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = entry.text,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                        )
                    },
                    enabled = entry.enabled,
                    trailingIcon = entry.checked?.let { checked ->
                        {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkmarkColor = MaterialTheme.colorScheme.surfaceContainer,
                                ),
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        entry.onClick()
                    },
                )
            }
        }
    }
}

@Composable
internal fun RunnerUpTabRow(
    titles: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    SecondaryTabRow(
        selectedTabIndex = selectedIndex,
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        indicator = {
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selectedIndex),
                height = 2.dp,
                color = MaterialTheme.colorScheme.secondary,
            )
        },
        divider = {},
    ) {
        titles.forEachIndexed { index, title ->
            // The padding of the default text tab is too wide for five tabs
            Tab(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                selectedContentColor = MaterialTheme.colorScheme.onSurface,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = title.allCaps(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

/** A box that opens a dialog, with the look of a spinner. */
@Composable
internal fun SpinnerRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val background = remember(context) {
        AppCompatResources.getDrawable(context, R.drawable.title_spinner)?.mutate()
    }
    // The drawable has an arrow at the right, also in right-to-left languages, and its padding
    // keeps the content clear of it
    val padding = remember(background) { Rect().also { background?.getPadding(it) } }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .heightIn(min = 48.dp)
            .drawBehind {
                background?.let {
                    it.state = buildList {
                        add(android.R.attr.state_window_focused)
                        if (enabled) add(android.R.attr.state_enabled)
                        if (pressed) add(android.R.attr.state_pressed)
                    }.toIntArray()
                    it.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                    drawIntoCanvas { canvas -> it.draw(canvas.nativeCanvas) }
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .absolutePadding(
                left = with(density) { padding.left.toDp() },
                right = with(density) { padding.right.toDp() },
            )
            .padding(vertical = 12.dp),
        content = content,
    )
}

/** A setting with its value. */
@Composable
internal fun SettingRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SpinnerRow(onClick = onClick, modifier = modifier, enabled = enabled) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, end = 4.dp),
        )
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier
                .padding(start = 4.dp, end = 22.dp)
                .widthIn(max = 200.dp),
        )
    }
}

@Composable
internal fun DialogButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(
            text = text.allCaps(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** A grey button, with the look of a Button without a style. */
@Composable
internal fun PlainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .shadow(2.dp, PlainButtonShape)
            .background(RunnerUpTheme.colors.plainButton, PlainButtonShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 36.dp)
            .padding(horizontal = 8.dp),
    ) {
        Text(
            text = text.allCaps(),
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun NotesField(
    notes: String,
    hint: String,
    onNotesChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    editable: Boolean = true,
) {
    UnderlinedTextField(
        value = notes,
        onValueChange = onNotesChanged,
        hint = hint,
        readOnly = !editable,
        minLines = 4,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = modifier,
    )
}

/** The icon of a service in its own size, as Compose does not scale images of other densities. */
@Composable
internal fun ServiceIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val size = remember(context, density, icon) {
        val drawable = AppCompatResources.getDrawable(context, icon)
        with(density) {
            DpSize(
                (drawable?.intrinsicWidth ?: 0).toDp(),
                (drawable?.intrinsicHeight ?: 0).toDp(),
            )
        }
    }
    Image(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
    )
}

/** A text field with the look of an EditText. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnderlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = false,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = LocalTextStyle.current.copy(
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
            fontSize = 18.sp,
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        interactionSource = interactionSource,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        modifier = modifier,
    ) { innerTextField ->
        TextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = innerTextField,
            enabled = enabled,
            singleLine = singleLine,
            visualTransformation = VisualTransformation.None,
            interactionSource = interactionSource,
            placeholder = { Text(text = hint, fontSize = 18.sp) },
            colors = colors,
            // The padding of an EditText
            contentPadding = PaddingValues(start = 4.dp, top = 10.dp, end = 4.dp, bottom = 11.dp),
        )
    }
}

/**
 * Before Android 9, a new window focuses its first text field, which opens the keyboard.
 * Lets this view take that focus instead.
 */
internal fun ComposeView.keepKeyboardClosedAtStart() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
        isFocusableInTouchMode = true
        descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
    }
}
