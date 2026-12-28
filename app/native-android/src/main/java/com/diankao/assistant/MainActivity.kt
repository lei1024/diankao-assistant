package com.diankao.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.diankao.assistant.nativeui.*

class MainActivity:ComponentActivity(){
    private lateinit var repo:StudyRepository
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repo=StudyRepository(this)
        setContent{
            val dark=isSystemInDarkTheme()
            SideEffect {WindowCompat.getInsetsController(window,window.decorView).apply{
                isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark
            }}
            DianKaoTheme{
                var loaded by remember{mutableStateOf(false)}
                var error by remember{mutableStateOf("")}
                var retry by remember{mutableIntStateOf(0)}
                LaunchedEffect(retry){
                    try{
                        repo.migrateSnapshots()
                        if(repo.migrationNeeded())repo.importBackup(LegacyMigration.read(this@MainActivity))
                        repo.migrationDone();loaded=true
                    }catch(e:Exception){error=e.message?:"历史记录迁移失败"}
                }
                if(loaded)StudyApp(repo)
                else Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
                    Column(Modifier.safeDrawingPadding().padding(32.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                        YunnanPhoto(YunnanScene.DIANCHI,Modifier.size(210.dp,120.dp).clip(RoundedCornerShape(18.dp)))
                        Spacer(Modifier.height(24.dp));Text("滇考小助手",style=MaterialTheme.typography.headlineMedium)
                        if(error.isBlank()){Spacer(Modifier.height(14.dp));CircularProgressIndicator();Text("正在准备本地学习数据",Modifier.padding(10.dp))}
                        else{Text("旧版学习记录暂未迁移：$error",Modifier.padding(10.dp));InkButton("重试"){error="";retry++};TextButton({loaded=true}){Text("先使用新版（旧数据仍保留）")}}
                    }
                }
            }
        }
    }
}
