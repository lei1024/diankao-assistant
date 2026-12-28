package com.diankao.assistant.nativeui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import android.view.HapticFeedbackConstants

// Alma's grouped canvas, graphite controls and hairline dividers, with quiet Dali lake green.
private val Light = lightColorScheme(
    primary=Color(0xFF45474E),onPrimary=Color.White,background=Color(0xFFF4F4F6),
    surface=Color.White,onSurface=Color(0xFF1C1C21),onBackground=Color(0xFF1C1C21),
    surfaceVariant=Color(0xFFF1F1F4),onSurfaceVariant=Color(0xFF63636B),
    outline=Color(0xFFE3E3E8),outlineVariant=Color(0xFFECECF0),
    surfaceContainer=Color(0xFFF4F4F6),surfaceContainerLow=Color.White,surfaceContainerHigh=Color(0xFFECECF0),surfaceContainerHighest=Color(0xFFE3E3E8),surfaceContainerLowest=Color.White,
    secondary=Color(0xFF39796D),error=Color(0xFFA9605A))
private val Dark = darkColorScheme(
    primary=Color(0xFFC6C8CE),onPrimary=Color(0xFF17181B),background=Color(0xFF1A1A1E),
    surface=Color(0xFF232327),onSurface=Color(0xFFEDEDF1),onBackground=Color(0xFFEDEDF1),
    surfaceVariant=Color(0xFF2D2D33),onSurfaceVariant=Color(0xFFB9B9C1),
    outline=Color(0xFF333339),outlineVariant=Color(0xFF2C2C32),
    surfaceContainer=Color(0xFF232327),surfaceContainerLow=Color(0xFF1F1F23),surfaceContainerHigh=Color(0xFF2D2D33),surfaceContainerHighest=Color(0xFF333339),surfaceContainerLowest=Color(0xFF19191D),
    secondary=Color(0xFF8BB6A7),error=Color(0xFFC98A84))
@Composable fun DianKaoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme=if(isSystemInDarkTheme()) Dark else Light, content=content)
}
@Composable internal fun CardGroup(modifier: Modifier=Modifier, content: @Composable ColumnScope.()->Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(0.75.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(18.dp)),content=content)
}
@Composable internal fun SectionLabel(s: String, modifier: Modifier=Modifier) {
    Text(s,modifier.padding(start=2.dp,bottom=7.dp),fontSize=13.sp,
        fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable internal fun Hairline() = HorizontalDivider(Modifier.padding(horizontal=16.dp),
    thickness=0.75.dp,color=MaterialTheme.colorScheme.outlineVariant)
@Composable internal fun InkButton(label: String, modifier: Modifier=Modifier, enabled:Boolean=true, action:()->Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = studyMotionEnabled()
    val scale by animateFloatAsState(if (pressed && motion) .975f else 1f,
        animationSpec = if (motion) spring(dampingRatio=Spring.DampingRatioNoBouncy, stiffness=Spring.StiffnessHigh) else snap(),
        label="button press")
    val view = LocalView.current
    Button(onClick={ view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); action() },
        modifier=modifier.heightIn(min=48.dp).graphicsLayer { scaleX=scale; scaleY=scale },enabled=enabled,
        shape=RoundedCornerShape(15.dp),interactionSource=source,
        elevation=ButtonDefaults.buttonElevation(defaultElevation=1.dp,pressedElevation=0.dp),
        contentPadding=PaddingValues(horizontal=18.dp,vertical=11.dp)) { Text(label,fontWeight=FontWeight.SemiBold,fontSize=15.sp) }
}
@Composable internal fun Pill(label:String, selected:Boolean, onClick:()->Unit, modifier:Modifier=Modifier) {
    val haptic=LocalView.current
    val motion=studyMotionEnabled()
    val scheme=MaterialTheme.colorScheme
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && motion) .98f else 1f,
        animationSpec=if(motion)tween(110) else snap(),label="pill pressure")
    val bg by animateColorAsState(if(selected)scheme.primary else scheme.surfaceVariant,
        animationSpec=if(motion)tween(170) else snap(),label="pill background")
    val fg by animateColorAsState(if(selected)scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec=if(motion)tween(170) else snap(),label="pill text")
    val shape=RoundedCornerShape(12.dp)
    Surface(modifier.graphicsLayer {scaleX=scale;scaleY=scale}.clip(shape).selectable(selected=selected,
        interactionSource=source,indication=LocalIndication.current,role=Role.RadioButton) {
        if(!selected)haptic.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onClick()
    },color=bg,shape=shape) {
        Box(Modifier.heightIn(min=44.dp).padding(horizontal=15.dp,vertical=10.dp),contentAlignment=Alignment.Center) {
            Text(label,color=fg,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Medium,fontSize=13.sp)
        }
    }
}
@Composable internal fun StudyProgress(value:Float, modifier:Modifier=Modifier) {
    val progress=if(value.isFinite())value.coerceIn(0f,1f) else 0f
    val motion=studyMotionEnabled()
    val animated by animateFloatAsState(progress,
        animationSpec=if(motion)tween(260,easing=FastOutSlowInEasing) else snap(),label="progress")
    val scheme=MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().progressSemantics(progress).height(5.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(animated.coerceIn(0f,1f)).fillMaxHeight()
            .background(Brush.horizontalGradient(listOf(scheme.secondary.copy(alpha=.65f),scheme.secondary)),CircleShape))
    }
}
