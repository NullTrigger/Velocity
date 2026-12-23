/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.screens.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nodes.R
import app.nodes.ui.theme.SpartialDanger
import app.nodes.ui.theme.SpartialSans
import app.nodes.ui.theme.SpartialSpacing
import app.nodes.ui.theme.VelocityBrushFamily
import app.nodes.ui.theme.VelocityLightBars
import app.nodes.ui.theme.VelocityWordmark

/**
 * Screen 2, "Select Avatar": the brush wordmark, one large cutout preview
 * flanked by chevrons, the caption and the 3x3 grid of the nine bundled heads,
 * then the black brush-lettered Continue pill. Tapping a head or a chevron
 * updates the preview; Continue stores the chosen avatar with the profile.
 *
 * The heads are the new 3D cutouts and float on the white page with no ring
 * or tile: the large preview is the selection indicator.
 */
@Composable
fun OnboardingProfileScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ProfileForm(
        state = state,
        title = stringResource(R.string.onb_avatar_title),
        primaryLabel = stringResource(R.string.onb_continue),
        showBack = false,
        showWordmark = true,
        showUsernameField = false,
        onBack = {},
        onSelectAvatar = viewModel::onAvatarSelected,
        onPreviousAvatar = viewModel::onPreviousAvatar,
        onNextAvatar = viewModel::onNextAvatar,
        onUsernameChange = viewModel::onUsernameChange,
        onSubmit = { if (viewModel.commitProfile() != null) onContinue() },
        modifier = modifier,
    )
}

/**
 * The same picker reopened from Settings, where it also edits the display
 * name. The rules and the avatar grid are identical; only the framing (back
 * arrow, no brush wordmark, "Save" instead of "Continue") differs.
 */
@Composable
fun ProfileEditScreen(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ProfileForm(
        state = state,
        title = stringResource(R.string.onb_profile_edit_title),
        primaryLabel = stringResource(R.string.onb_profile_save),
        showBack = true,
        showWordmark = false,
        showUsernameField = true,
        // The floating bar is docked on every screen after the wizard, and
        // this page's Save button used to finish underneath it.
        dockBar = true,
        onBack = onDone,
        onSelectAvatar = viewModel::onAvatarSelected,
        onPreviousAvatar = viewModel::onPreviousAvatar,
        onNextAvatar = viewModel::onNextAvatar,
        onUsernameChange = viewModel::onUsernameChange,
        onSubmit = { if (viewModel.commitProfile() != null) onDone() },
        modifier = modifier,
    )
}

@Composable
private fun ProfileForm(
    state: OnboardingUiState,
    title: String,
    primaryLabel: String,
    showBack: Boolean,
    showWordmark: Boolean,
    showUsernameField: Boolean,
    dockBar: Boolean = false,
    onBack: () -> Unit,
    onSelectAvatar: (Int) -> Unit,
    onPreviousAvatar: () -> Unit,
    onNextAvatar: () -> Unit,
    onUsernameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    VelocityLightBars()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingColors.Background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = if (showWordmark) 20.dp else 8.dp,
                    bottom = 28.dp + if (dockBar) SpartialSpacing.dockSpace else 0.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showBack) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                ) {
                    OnboardingChevronButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.onb_back),
                        onClick = onBack,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            if (showWordmark) {
                VelocityWordmark(
                    size = 26.sp,
                    color = OnboardingColors.Text,
                    brush = true,
                    text = "Velocity.",
                )
                Spacer(Modifier.height(12.dp))
            }

            Text(
                text = title,
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                color = OnboardingColors.Text,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarChevronButton(
                    pointsLeft = true,
                    contentDescription = stringResource(R.string.onb_previous_avatar),
                    onClick = onPreviousAvatar,
                )
                Spacer(Modifier.width(4.dp))
                OnboardingAvatar(
                    id = state.avatarId,
                    diameter = 126.dp,
                    contentDescription = stringResource(R.string.onb_avatar_preview),
                )
                Spacer(Modifier.width(4.dp))
                AvatarChevronButton(
                    pointsLeft = false,
                    contentDescription = stringResource(R.string.onb_next_avatar),
                    onClick = onNextAvatar,
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.onb_avatar_caption),
                fontFamily = SpartialSans,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                color = Color(0xFF111111),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            for (rowIndex in 0 until 3) {
                AvatarGridRow(
                    rowIndex = rowIndex,
                    selectedId = state.avatarId,
                    onSelect = onSelectAvatar,
                )
                if (rowIndex < 2) Spacer(Modifier.height(16.dp))
            }

            if (showUsernameField) {
                Spacer(Modifier.height(22.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                ) {
                    OnboardingUsernameField(
                        value = state.username,
                        helper = stringResource(R.string.onb_username_helper),
                        placeholder = stringResource(R.string.onb_username_placeholder),
                        errorMessage = if (state.usernameError) {
                            stringResource(R.string.onb_username_error)
                        } else {
                            null
                        },
                        onValueChange = onUsernameChange,
                        onSubmit = {
                            focusManager.clearFocus()
                            onSubmit()
                        },
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            OnboardingBrushButton(
                label = primaryLabel,
                onClick = {
                    focusManager.clearFocus()
                    onSubmit()
                },
            )
        }
    }
}

/**
 * One row of three cutout heads. The selected head is shown large in the
 * preview above, so the grid itself carries no ring or tile; selection is
 * announced through semantics for accessibility.
 */
@Composable
private fun AvatarGridRow(
    rowIndex: Int,
    selectedId: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (column in 0 until 3) {
            val id = rowIndex * 3 + column + 1
            val isSelected = id == selectedId
            val label = avatarLabel(id, isSelected)
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clickable(role = Role.Button, onClickLabel = label, onClick = { onSelect(id) })
                    .semantics {
                        this.contentDescription = label
                        this.selected = isSelected
                    },
                contentAlignment = Alignment.Center,
            ) {
                OnboardingAvatar(id = id, diameter = 96.dp, contentDescription = null)
            }
        }
    }
}

/** The black pill with the white brush label at the foot of the picker. */
@Composable
private fun OnboardingBrushButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .height(52.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(Color.Black)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = VelocityBrushFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 29.sp,
            lineHeight = 32.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
    }
}

/** A bold bare chevron beside the preview: no glass disc, 48dp touch target. */
@Composable
private fun AvatarChevronButton(
    pointsLeft: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = contentDescription
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { this.contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(width = 24.dp, height = 40.dp)) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2f
            val tipX = if (pointsLeft) inset else size.width - inset
            val outerX = if (pointsLeft) size.width - inset else inset
            val top = Offset(outerX, inset)
            val tip = Offset(tipX, size.height / 2f)
            val bottom = Offset(outerX, size.height - inset)
            drawLine(
                color = OnboardingColors.Text,
                start = top,
                end = tip,
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = OnboardingColors.Text,
                start = tip,
                end = bottom,
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun OnboardingUsernameField(
    value: String,
    helper: String,
    placeholder: String,
    errorMessage: String?,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .onbGlass(),
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = SpartialSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = OnboardingColors.Text,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(OnboardingColors.Text),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                fontFamily = SpartialSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = OnboardingColors.TextFaint,
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = errorMessage ?: helper,
            fontFamily = SpartialSans,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = if (errorMessage != null) SpartialDanger else OnboardingColors.TextFaint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A 44 dp glass circle that still offers a 48 dp touch target. */
@Composable
private fun OnboardingChevronButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = contentDescription
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { this.contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .onbGlass(fill = OnboardingColors.GlassFillStrong),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OnboardingColors.Text,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun avatarLabel(id: Int, selected: Boolean): String = stringResource(
    if (selected) R.string.onb_avatar_selected else R.string.onb_avatar_option,
    id,
)
