package com.diankao.assistant.nativeui

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Only the interaction ideas are inspired by LeiBox; all visuals and Compose code are original.
@Composable
internal fun studyMotionEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        runCatching {
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }
}

@Composable
private fun PressScale(pressed: Boolean): Float {
    val motion = studyMotionEnabled()
    val scale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.975f else 1f,
        animationSpec = if (motion) spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh) else snap(),
        label = "tactile scale"
    )
    return scale
}

/** A single sliding selection, not four independent backgrounds. No blur/shader or web view. */
@Composable
internal fun MotionNavigationBar(
    items: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val view = LocalView.current
    val motion = studyMotionEnabled()
    Surface(modifier = modifier.fillMaxWidth(), color = scheme.surface) {
        Column {
            HorizontalDivider(thickness = 0.75.dp, color = scheme.outline)
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)) {
                val cell = maxWidth / items.size
                val capsule = minOf(62.dp, cell - 8.dp).coerceAtLeast(0.dp)
                val x by animateDpAsState(
                    cell * selectedIndex.coerceIn(items.indices) + (cell - capsule) / 2,
                    animationSpec = if (motion) spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow) else snap(),
                    label = "navigation selection"
                )
                Box(
                    Modifier.offset(x = x, y = 3.dp).size(width = capsule, height = 31.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.verticalGradient(listOf(scheme.surface, scheme.secondary.copy(alpha = 0.17f))))
                        .border(0.75.dp, scheme.secondary.copy(alpha = 0.20f), RoundedCornerShape(13.dp))
                )
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    items.forEachIndexed { i, (title, image) ->
                        val selected = i == selectedIndex
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val scale = PressScale(pressed)
                        val tint by animateColorAsState(
                            if (selected) scheme.secondary else scheme.onSurfaceVariant,
                            animationSpec = if (motion) tween(160) else snap(),
                            label = "tab color"
                        )
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(13.dp))
                                .selectable(selected, interactionSource = interaction, indication = LocalIndication.current, role = Role.Tab) {
                                    if (!selected) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onSelected(i) }
                                }.heightIn(min = 48.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .padding(top = 6.dp, bottom = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(image, contentDescription = null, Modifier.size(22.dp), tint = tint)
                            Spacer(Modifier.height(7.dp))
                            Text(title, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = tint)
                        }
                    }
                }
            }
        }
    }
}

/** A lightweight translucent-look segmented control with native selectable roles and a moving capsule. */
@Composable
internal fun GlassSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (labels.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    val view = LocalView.current
    val shape = RoundedCornerShape(15.dp)
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(shape).background(scheme.surfaceVariant)
            .border(0.75.dp, scheme.outline, shape).padding(4.dp)
    ) {
        val cell = maxWidth / labels.size
        val position by animateDpAsState(
            cell * selectedIndex.coerceIn(labels.indices),
            animationSpec = if (motion) spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow) else snap(),
            label = "segmented selection"
        )
        Box(
            Modifier.offset(x = position).width(cell).height(42.dp).padding(horizontal = 1.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(scheme.surface, scheme.surfaceContainerLow)))
                .border(0.75.dp, scheme.secondary.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
        )
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            labels.forEachIndexed { index, text ->
                val selected = index == selectedIndex
                val fg by animateColorAsState(
                    if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                    animationSpec = if (motion) tween(150) else snap(),
                    label = "segmented text"
                )
                Box(Modifier.weight(1f).heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(12.dp)).selectable(selected, role = Role.Tab) {
                        if (!selected) { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onSelected(index) }
                    }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(text, color = fg, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A question option owns only press/selection feedback; the caller owns answers and grading. */
@Composable
internal fun AnswerChoiceCard(
    letter: String,
    selected: Boolean,
    correct: Boolean,
    incorrect: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = PressScale(pressed && enabled)
    val emphasis = selected || correct || incorrect
    val targetAccent = when {
        correct -> scheme.secondary
        incorrect -> scheme.error
        else -> scheme.primary
    }
    val targetFill = if (emphasis) targetAccent.copy(alpha = .11f).compositeOver(scheme.surface) else scheme.surface
    val fill by animateColorAsState(targetFill, animationSpec = if (motion) tween(170) else snap(), label = "choice fill")
    val accent by animateColorAsState(targetAccent, animationSpec = if (motion) tween(170) else snap(), label = "choice accent")
    val border by animateColorAsState(
        if (emphasis) targetAccent.copy(alpha = .72f).compositeOver(scheme.surface) else scheme.outline,
        animationSpec = if (motion) tween(170) else snap(), label = "choice border"
    )
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape).background(fill).border(if (emphasis) 1.25.dp else .75.dp, border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton,
                interactionSource = interaction, indication = LocalIndication.current) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); onClick()
            }.semantics {
                if (correct || incorrect) stateDescription = if (correct) "参考答案" else "你的选择，错误"
            }.heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape)
                .background(if (emphasis) accent else scheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            // A theme-scheme onPrimary is not guaranteed to contrast against secondary/error.
            val letterColor = if (!emphasis) scheme.onSurface else if (accent.luminance() > .38f) Color(0xFF16191A) else Color.White
            Text(letter, color = letterColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Column(Modifier.weight(1f), content = content)
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = emphasis,
                enter = fadeIn(if (motion) tween(150) else snap()),
                exit = fadeOut(if (motion) tween(95) else snap())
            ) {
                Icon(if (incorrect) Icons.Outlined.Cancel else Icons.Outlined.CheckCircle,
                    contentDescription = null, modifier = Modifier.size(20.dp), tint = accent)
            }
        }
    }
}

/** Soft gradient hero only for the study landing page. Existing original Yunnan illustration stays. */
@Composable
internal fun StudyCoverCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(19.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(scheme.surface).border(.75.dp, scheme.outline, shape)) {
        Row(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(scheme.surface, scheme.secondary.copy(alpha = 0.10f).compositeOver(scheme.surface)))
            ).padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                Spacer(Modifier.height(7.dp))
                Text(subtitle, fontSize = 13.sp, lineHeight = 19.sp, color = scheme.onSurfaceVariant)
            }
            LakeIllustration(Modifier.width(120.dp).height(84.dp).clip(RoundedCornerShape(13.dp)))
        }
        content()
    }
}

/** Three breathing native dots while a real operation is active. It is static when motion is disabled. */
@Composable
internal fun StatusDots(text: String, active: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    val phase: Float
    if (active && motion) {
        val transition = rememberInfiniteTransition(label = "busy capsule")
        val animated by transition.animateFloat(
            initialValue = 0f, targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
            label = "busy dots"
        )
        phase = animated
    } else phase = 0f
    Row(modifier.clip(RoundedCornerShape(50))
        .background(scheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 27.dp, height = 12.dp)) {
            repeat(3) { i ->
                val wave = if (active && motion) ((sin(phase - i * 1.12f) + 1f) / 2f) else .75f
                drawCircle(scheme.secondary.copy(alpha = .42f + wave * .50f),
                    radius = size.height * (.16f + wave * .09f),
                    center = Offset(size.width * (.17f + .33f * i), size.height * .5f))
            }
        }
        Text(text, color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun MotionSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索年份、试卷或类型",
    enabled: Boolean = true
) {
    val motion = studyMotionEnabled()
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier.fillMaxWidth(),
        enabled = enabled, singleLine = true, shape = RoundedCornerShape(15.dp),
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            AnimatedVisibility(
                visible = value.isNotEmpty(),
                enter = fadeIn(if (motion) tween(140) else snap()),
                exit = fadeOut(if (motion) tween(100) else snap())
            ) {
                IconButton(onClick = { onValueChange("") }, enabled = enabled) {
                    Icon(Icons.Outlined.Close, contentDescription = "清除搜索")
                }
            }
        },
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    )
}

/** Compact layered folder glyph with the opening represented by a small fan, no downloaded artwork. */
@Composable
private fun FolderGlyph(expanded: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    val open by animateFloatAsState(if (expanded) 1f else 0f,
        animationSpec = if (motion) spring(dampingRatio = 1f, stiffness = Spring.StiffnessMedium) else snap(),
        label = "paper layers")
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val round = CornerRadius(w * .11f)
        val ink = scheme.secondary
        drawRoundRect(ink.copy(alpha = .21f), Offset(w*.05f,h*.24f), Size(w*.90f,h*.64f), round)
        drawRoundRect(ink.copy(alpha = .23f), Offset(w*.09f,h*.12f), Size(w*.42f,h*.27f), round)
        drawRoundRect(scheme.surface, Offset(w*.22f-open*w*.06f, h*.34f-open*h*.20f),
            Size(w*.53f,h*.41f), CornerRadius(w*.07f))
        drawRoundRect(scheme.surface, Offset(w*.32f+open*w*.05f,h*.37f-open*h*.26f),
            Size(w*.49f,h*.39f), CornerRadius(w*.07f))
        drawRoundRect(ink.copy(alpha = .40f).compositeOver(scheme.surface),
            Offset(w*.05f,h*.43f), Size(w*.9f,h*.47f), round)
    }
}

@Composable
internal fun FoldPanel(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    val rotation by animateFloatAsState(if (expanded) 180f else 0f,
        animationSpec = if (motion) tween(190) else snap(), label = "folder arrow")
    CardGroup(modifier) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onExpandedChange(!expanded) }
            .semantics { stateDescription = if (expanded) "已展开" else "已折叠" }
            .heightIn(min = 64.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FolderGlyph(expanded, Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null,
                Modifier.size(22.dp).graphicsLayer { rotationZ = rotation }, tint = scheme.onSurfaceVariant)
        }
        AnimatedVisibility(visible = expanded,
            enter = expandVertically(if (motion) tween(220) else snap()) + fadeIn(if (motion) tween(120) else snap()),
            exit = shrinkVertically(if (motion) tween(160) else snap()) + fadeOut(if (motion) tween(90) else snap())) {
            Column { Hairline(); content() }
        }
    }
}

/** A one-shot ripple/dot reveal on the completion surface, never an endless celebration. */
@Composable
internal fun CompletionBadge(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val motion = studyMotionEnabled()
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val reveal by animateFloatAsState(if (appeared || !motion) 1f else 0f,
        animationSpec = if (motion) tween(480, easing = FastOutSlowInEasing) else snap(),
        label = "completion reveal")
    Row(modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(scheme.secondary.copy(alpha = .10f), radius = r * .96f)
                for (i in 0 until 12) {
                    val angle = (i * 2 * PI / 12).toFloat()
                    val distance = r * (.50f + reveal * .38f)
                    val alpha = .55f * reveal
                    drawCircle(scheme.secondary.copy(alpha = alpha), radius = r * .040f,
                        center = center + Offset(cos(angle) * distance, sin(angle) * distance))
                }
                drawCircle(scheme.secondary.copy(alpha = .28f), radius = r * (.62f + reveal * .10f),
                    style = Stroke(width = r * .035f))
            }
            Box(Modifier.size(36.dp).clip(CircleShape)
                .background(scheme.secondary.copy(alpha = .18f).compositeOver(scheme.surface)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.secondary,
                    modifier = Modifier.size(22.dp).graphicsLayer { scaleX = .85f + reveal * .15f; scaleY = scaleX })
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = scheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

/** Native SnackbarHost retains Material accessibility timeouts/actions and its own transition. */
@Composable
internal fun GlassSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    SnackbarHost(hostState, modifier) { data ->
        Snackbar(snackbarData = data, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = scheme.inverseSurface,
            contentColor = scheme.inverseOnSurface,
            actionColor = scheme.inversePrimary,
            actionContentColor = scheme.inversePrimary,
            dismissActionContentColor = scheme.inverseOnSurface)
    }
}
