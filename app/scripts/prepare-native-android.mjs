import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
const app=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'..');
const root=path.join(app,'android');
const top=path.join(root,'build.gradle');
let s=fs.readFileSync(top,'utf8');
if(!s.includes('compose-compiler-gradle-plugin')) s=s.replace(/(classpath 'com.android.tools.build:gradle:[^']+')/,"$1\n        classpath 'org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.0'\n        classpath 'org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.2.0'");
s=s.replace(/com.android.tools.build:gradle:[^'"]+/, "com.android.tools.build:gradle:8.12.0");
fs.writeFileSync(top,s);
const wrapper=path.join(root,"gradle","wrapper","gradle-wrapper.properties");
fs.writeFileSync(wrapper,fs.readFileSync(wrapper,"utf8").replace(/gradle-[0-9.]+-(?:all|bin)\.zip/,"gradle-8.14.3-bin.zip"));
const gradle=path.join(root,'app','build.gradle');
s=fs.readFileSync(gradle,'utf8');
if(!s.includes("org.jetbrains.kotlin.plugin.compose")) s=s.replace("apply plugin: 'com.android.application'","apply plugin: 'com.android.application'\napply plugin: 'org.jetbrains.kotlin.android'\napply plugin: 'org.jetbrains.kotlin.plugin.compose'");
if(!s.includes('buildFeatures { compose true }')) s=s.replace(/(android\s*\{)/,"$1\n    buildFeatures { compose true }\n    compileOptions { sourceCompatibility JavaVersion.VERSION_21; targetCompatibility JavaVersion.VERSION_21 }\n    kotlinOptions { jvmTarget = \"21\" }");
if(!s.includes('androidx.compose:compose-bom')) s=s.replace(/(dependencies\s*\{)/,`$1
    implementation platform("androidx.compose:compose-bom:2025.07.00")
    implementation "androidx.compose.ui:ui"
    implementation "androidx.compose.foundation:foundation"
    implementation "androidx.compose.material3:material3"
    implementation "androidx.compose.material:material-icons-extended"
    implementation "androidx.compose.animation:animation"
    implementation "androidx.activity:activity-compose:1.10.1"
    implementation "androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1"
    implementation "androidx.lifecycle:lifecycle-runtime-compose:2.9.1"`);
s=s.replace(/kotlinOptions \{ jvmTarget = "[^"]+" \}/,'kotlinOptions { jvmTarget = "21" }');
s=s.replace(/minifyEnabled false/,"minifyEnabled true\n            shrinkResources true");
fs.writeFileSync(gradle,s);
const rules=path.join(root,"app","proguard-rules.pro");
let ruleText=fs.readFileSync(rules,"utf8");
if(!ruleText.includes("NativeStudyPlugin")){ ruleText+="\n-keep class com.diankao.assistant.nativeui.NativeStudyPlugin { *; }\n-keep public class * extends com.getcapacitor.Plugin { *; }\n-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }\n"; fs.writeFileSync(rules,ruleText); }
const dest=path.join(root,'app','src','main');
fs.rmSync(path.join(dest,'java','com','diankao','assistant','MainActivity.java'),{force:true});
fs.cpSync(path.join(app,'native-android','src','main'),dest,{recursive:true});
console.log('Android Compose source synchronized');
