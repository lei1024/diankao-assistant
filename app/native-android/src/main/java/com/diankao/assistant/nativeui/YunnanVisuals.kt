package com.diankao.assistant.nativeui

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diankao.assistant.R
import kotlinx.coroutines.launch

/** Four locally packaged, AI-created editorial images inspired by representative Yunnan scenery.
 * No online asset request, no autoplay and no decoration over questions. */
internal enum class YunnanScene(
    @DrawableRes val artwork:Int,
    val shortName:String,
    val caption:String,
    val accessibleName:String,
) {
    DIANCHI(R.drawable.yunnan_dianchi,"滇池","昆明 · 滇池红嘴鸥","滇池湖面与飞翔的红嘴鸥"),
    BANNA(R.drawable.yunnan_banna,"版纳","西双版纳 · 亚洲象","西双版纳雨林里的亚洲象母子"),
    YUANYANG(R.drawable.yunnan_yuanyang,"元阳","红河 · 哈尼梯田","元阳哈尼梯田层叠山水"),
    MILE(R.drawable.yunnan_mile,"弥勒","弥勒 · 红砖艺术","弥勒东风韵风格的红砖建筑"),
}

@Composable internal fun YunnanPhoto(scene:YunnanScene,modifier:Modifier=Modifier,description:String?=null){
    Image(painter=painterResource(scene.artwork),contentDescription=description,
        modifier=modifier,contentScale=ContentScale.Crop)
}

@Composable internal fun YunnanEditorialCover(
    title:String,subtitle:String,modifier:Modifier=Modifier,
    content:@Composable ColumnScope.()->Unit={}
) {
    val scenes=YunnanScene.entries
    val pager=rememberPagerState(pageCount={scenes.size})
    val scope=rememberCoroutineScope()
    val motion=studyMotionEnabled()
    val view=LocalView.current
    val colors=MaterialTheme.colorScheme
    val shape=RoundedCornerShape(21.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(colors.surface)
        .border(.75.dp,colors.outline,shape)){
        HorizontalPager(state=pager,modifier=Modifier.fillMaxWidth().aspectRatio(1.93f),
            userScrollEnabled=true,key={scenes[it].name}){i->
            val scene=scenes[i]
            Box(Modifier.fillMaxSize()){
                YunnanPhoto(scene,Modifier.fillMaxSize(),scene.accessibleName)
                // Reserve a calm lower-left reading area; the scene remains fully visible above it.
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to Color.Black.copy(alpha=.33f),
                    .24f to Color.Transparent,
                    .48f to Color.Transparent,
                    1f to Color(0xFF111F20).copy(alpha=.92f))))
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=13.dp),
                    horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Text("云南风物",fontSize=12.sp,fontWeight=FontWeight.Medium,letterSpacing=.9.sp,
                        color=Color.White,modifier=Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha=.35f)).padding(horizontal=10.dp,vertical=5.dp))
                    Text("0${i+1} / 04",fontSize=12.sp,fontWeight=FontWeight.Medium,color=Color.White,
                        modifier=Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha=.35f)).padding(horizontal=10.dp,vertical=5.dp))
                }
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal=17.dp,vertical=15.dp)){
                    Text(scene.caption,fontSize=12.sp,fontWeight=FontWeight.Medium,color=Color(0xFFE5F0E8))
                    Spacer(Modifier.height(3.dp))
                    Text(title,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Bold,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(subtitle,fontSize=13.sp,color=Color.White.copy(alpha=.92f),maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        // All four scenes are present as native, accessible thumbnail tabs; switch by tapping or swiping the photo.
        Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal=10.dp,vertical=10.dp),
            horizontalArrangement=Arrangement.spacedBy(7.dp)){
            scenes.forEachIndexed{index,scene->
                val selected=pager.currentPage==index
                val tile=RoundedCornerShape(11.dp)
                Column(Modifier.weight(1f).clip(tile).background(if(selected)colors.secondary.copy(alpha=.11f) else colors.surfaceVariant)
                    .border(if(selected)1.2.dp else .6.dp,if(selected)colors.secondary else colors.outlineVariant,tile)
                    .selectable(selected,role=Role.Tab,onClick={
                        if(index!=pager.currentPage){view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            scope.launch{if(motion)pager.animateScrollToPage(index) else pager.scrollToPage(index)}}
                    }).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    YunnanPhoto(scene,Modifier.fillMaxWidth().height(43.dp).clip(RoundedCornerShape(8.dp)))
                    Text(scene.shortName,fontSize=11.sp,fontWeight=if(selected)FontWeight.SemiBold else FontWeight.Medium,
                        color=if(selected)colors.onSurface else colors.onSurfaceVariant,modifier=Modifier.padding(top=3.dp,bottom=1.dp),
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        content()
    }
}

/** A single quiet scenic card, secondary to lists and learning controls. */
@Composable internal fun YunnanSceneStrip(scene:YunnanScene,title:String,subtitle:String,modifier:Modifier=Modifier){
    val scheme=MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(scheme.surface)
        .border(.75.dp,scheme.outline,RoundedCornerShape(16.dp)),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(horizontal=15.dp,vertical=12.dp)){
            Text(title,fontSize=16.sp,fontWeight=FontWeight.SemiBold,color=scheme.onSurface,maxLines=1,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text(subtitle,fontSize=11.sp,lineHeight=16.sp,color=scheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        YunnanPhoto(scene,Modifier.width(124.dp).height(80.dp),scene.accessibleName)
    }
}
