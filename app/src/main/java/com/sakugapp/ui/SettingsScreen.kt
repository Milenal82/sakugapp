// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp.ui

import com.sakugapp.R

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.sakugapp.data.*
import coil.Coil
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

fun meteredNetwork(context:Context)=callbackFlow {
    val manager=context.getSystemService(ConnectivityManager::class.java)
    fun update(){trySend(manager.isActiveNetworkMetered)}
    val listener=object:ConnectivityManager.NetworkCallback(){override fun onAvailable(network:Network)=update();override fun onLost(network:Network)=update();override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities)=update()}
    manager.registerDefaultNetworkCallback(listener);update();awaitClose{manager.unregisterNetworkCallback(listener)}
}

@Composable
fun LanguageScreen(current:String,choose:(String)->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
        PageTitle(text(R.string.ui_app_language))
        Text(text(R.string.ui_language_explanation),style=MaterialTheme.typography.bodySmall)
        for((code,label)in listOf("system" to text(R.string.ui_follow_system),"en" to text(R.string.language_english),"zh-CN" to text(R.string.language_simplified),"ja" to text(R.string.language_japanese),"zh-TW" to text(R.string.language_traditional),"fr" to text(R.string.language_french),"es" to text(R.string.language_spanish),"ru" to text(R.string.language_russian),"ko" to text(R.string.language_korean)))Row{
            RadioButton(selected=current==code,onClick={choose(code)})
            TextButton(onClick={choose(code)}){Text(label)}
        }
    }
}

@OptIn(coil.annotation.ExperimentalCoilApi::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(settings:AppSettings,model:AppViewModel,language:()->Unit,about:()->Unit) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var message by remember{mutableStateOf<String?>(null)}
    var clearing by remember{mutableStateOf(false)}
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp).testTag("settings-page"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PageTitle(text(R.string.ui_settings), Modifier.padding(start = 4.dp))
        SettingsGroup(R.drawable.ic_palette,text(R.string.ui_appearance_display)){
            SettingControl {
                Text(text(R.string.ui_color_theme), style = MaterialTheme.typography.bodyLarge)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppTheme.entries.forEach { theme ->
                        ThemeChoice(theme, selected = settings.theme == theme) { model.theme(theme) }
                    }
                }
            }
            val languageLabel=when(settings.language){"en"->R.string.language_english;"zh-CN"->R.string.language_simplified;"zh-TW"->R.string.language_traditional;"ja"->R.string.language_japanese;"fr"->R.string.language_french;"es"->R.string.language_spanish;"ru"->R.string.language_russian;"ko"->R.string.language_korean;else->R.string.ui_follow_system}
            SettingAction(text(R.string.ui_app_language),text(languageLabel),language)
            SettingControl{
                Text(text(R.string.ui_font_size,kotlin.math.round(settings.fontScale*100).toInt()),style=MaterialTheme.typography.bodyLarge)
                Slider(value=settings.fontScale,onValueChange={model.number("fontScale",kotlin.math.round(it*100)/100)},
                    valueRange=0.75f..1.25f,steps=9,modifier=Modifier.testTag("setting-font-scale").semantics{contentDescription=context.getString(R.string.ui_font_size,kotlin.math.round(settings.fontScale*100).toInt())})
            }
            SettingControl{
                Text(text(R.string.ui_tag_vertical_spacing,settings.tagVerticalSpacing.toInt()),style=MaterialTheme.typography.bodyLarge)
                Slider(value=settings.tagVerticalSpacing,onValueChange={model.number("tagVerticalSpacing",kotlin.math.round(it))},
                    valueRange=0f..20f,steps=19,modifier=Modifier.testTag("setting-tag-spacing").semantics{contentDescription=context.getString(R.string.ui_tag_vertical_spacing,settings.tagVerticalSpacing.toInt())})
            }
            SettingControl{
                Text(text(R.string.ui_card_spacing,settings.cardSpacing.toInt().toString()),style=MaterialTheme.typography.bodyLarge)
                var spacing by remember(settings.cardSpacing){mutableFloatStateOf(settings.cardSpacing)}
                Slider(value=spacing,onValueChange={spacing=it},onValueChangeFinished={model.number("cardSpacing",spacing)},valueRange=0f..10f,steps=9)
            }
            SettingSwitch(text(R.string.ui_crop_rectangular_thumbnails),settings.cropThumbnails){model.flag("crop",it)}
            SettingSwitch(text(R.string.ui_wrap_tags),settings.wrapTags){model.flag("wrap",it)}
            SettingSwitch(text(R.string.ui_copyright_tags),settings.showCopyright){model.flag("copyright",it)}
            SettingSwitch(text(R.string.ui_animator_tags),settings.showArtist){model.flag("artist",it)}
            SettingSwitch(text(R.string.ui_show_other_tags),settings.showOtherTags){model.flag("otherTags",it)}
            SettingSwitch(text(R.string.ui_score),settings.showScore){model.flag("score",it)}
            SettingSwitch(text(R.string.ui_chinese_detail_translation),settings.chineseDetailTranslations,
                description=text(R.string.ui_chinese_detail_translation_source),modifier=Modifier.testTag("setting-chinese-detail-translations")){model.chineseDetailTranslations(it)}
        }
        SettingsGroup(R.drawable.ic_tune,text(R.string.ui_browsing_search)){
            SettingControl{
                Text(text(R.string.ui_grid_columns),style=MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){for(columns in GridPolicy.options(LocalConfiguration.current.smallestScreenWidthDp))FilterChip(selected=settings.columns==columns,onClick={model.columns(columns)},modifier=Modifier.testTag("setting-columns-$columns"),label={Text(columns.toString())})}
            }
            SettingAction(text(R.string.ui_clear_search_history), destructive = true, onClick={model.clearHistory();message=context.getString(R.string.ui_search_history_cleared)})
        }
        SettingsGroup(R.drawable.ic_next,text(R.string.ui_video_playback)){
            SettingSwitch(text(R.string.ui_auto_preview_visible_posts),settings.autoPreview){model.flag("auto",it)}
            SettingSwitch(text(R.string.ui_mirror_video),settings.mirror){model.flag("mirror",it)}
            SettingControl{
                Text(text(R.string.ui_default_playback_speed),style=MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){for(speed in PreferenceRules.speeds)FilterChip(selected=settings.speed==speed,onClick={model.number("speed",speed)},label={Text("$speed×")})}
            }
            for((key,value,label)in listOf(Triple("brightness",settings.brightness,text(R.string.ui_brightness)),Triple("contrast",settings.contrast,text(R.string.ui_contrast)),Triple("saturation",settings.saturation,text(R.string.ui_saturation)))){
                SettingControl{
                    Text(text(R.string.ui_label_value,label,"%.2f".format(value)),style=MaterialTheme.typography.bodyLarge)
                    var draft by remember(value){mutableFloatStateOf(value)}
                    Slider(value=draft,onValueChange={draft=it},onValueChangeFinished={model.number(key,draft)},valueRange=if(key=="saturation")0f..2f else 0.5f..1.5f)
                }
            }
            SettingAction(text(R.string.ui_reset_video_effects),onClick={model.number("brightness",1f);model.number("contrast",1f);model.number("saturation",1f);model.flag("mirror",false)})
        }
        SettingsGroup(R.drawable.ic_folder,text(R.string.ui_data_management)){
            DownloadDirectories(model)
            SettingAction(text(R.string.ui_clear_media_cache),enabled=!clearing,onClick={scope.launch{
                clearing=true
                try{withContext(Dispatchers.IO){Coil.imageLoader(context).diskCache?.clear();java.io.File(context.cacheDir,"frames").deleteRecursively();java.io.File(context.cacheDir,"screenshots").deleteRecursively()};Coil.imageLoader(context).memoryCache?.clear();message=context.getString(R.string.ui_cache_cleared)}
                catch(e:CancellationException){throw e}catch(e:Exception){message=context.getString(R.string.ui_unable_to_clear_all_cache_files)}finally{clearing=false}
            }})
            Column(Modifier.padding(vertical=8.dp)){BackupActions(model)}
        }
        SettingsGroup(R.drawable.ic_book,text(R.string.ui_about_and_licenses)){
            SettingAction(text(R.string.ui_about_and_licenses),com.sakugapp.BuildConfig.VERSION_NAME,about)
        }
        message?.let{Text(translateMessage(it),modifier=Modifier.padding(horizontal=4.dp),style=MaterialTheme.typography.bodySmall)}
    }
    }
}

@Composable private fun ThemeChoice(theme: AppTheme, selected: Boolean, choose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = when (theme) {
        AppTheme.FRAME -> R.string.ui_theme_frame
        AppTheme.MIST -> R.string.ui_theme_mist
        AppTheme.CUT -> R.string.ui_theme_cut
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = if (selected) colors.primaryContainer else colors.surface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Row(
            Modifier.selectable(selected, role = Role.RadioButton, onClick = choose)
                .testTag("theme-${theme.id}").heightIn(min = 56.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThemeSwatch(theme)
            Text(text(label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (selected) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(20.dp))
            else Spacer(Modifier.width(20.dp))
        }
    }
}

@Composable private fun ThemeSwatch(theme: AppTheme) {
    val colors = remember(theme) { appColors(theme) }
    val shape = remember(theme) { appShapes(theme).extraSmall }
    Column(
        Modifier.size(width = 62.dp, height = 36.dp).clip(shape).background(colors.background).padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.width(26.dp).height(3.dp).background(colors.onBackground, shape))
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.weight(1.4f).fillMaxHeight().background(colors.surfaceContainerHigh, shape))
            Box(Modifier.weight(1f).fillMaxHeight().background(colors.primaryContainer, shape))
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.secondary, shape))
    }
}

@Composable private fun SettingsGroup(@DrawableRes icon: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    ThemedPanel(Modifier.fillMaxWidth()) {
        val theme = LocalAppTheme.current
        val colors = MaterialTheme.colorScheme
        Column {
            PanelHeading(
                title, Modifier.fillMaxWidth()
                    .background(if (theme == AppTheme.FRAME) colors.surfaceContainerHigh else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = textInset(if (theme == AppTheme.MIST) 16.dp else 12.dp)),
                icon = icon,
            )
            Column(Modifier.padding(horizontal = 12.dp)) {
                HorizontalDivider(color = colors.outlineVariant)
                content()
            }
        }
    }
}

@Composable private fun SettingControl(content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().padding(vertical=textInset(12.dp)),verticalArrangement=Arrangement.spacedBy(4.dp),content=content)
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
}

@Composable private fun SettingAction(label:String,value:String?=null,onClick:()->Unit,enabled:Boolean=true,destructive:Boolean=false){
    val colors = MaterialTheme.colorScheme
    val foreground = when {
        !enabled -> colors.onSurface.copy(alpha = .38f)
        destructive -> colors.error
        else -> colors.onSurface
    }
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(vertical=textInset(14.dp)),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(label,style=MaterialTheme.typography.bodyLarge,color=foreground)
            value?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
}

@Composable private fun SettingSwitch(label:String,value:Boolean,modifier:Modifier=Modifier,description:String?=null,change:(Boolean)->Unit){
    Row(modifier.fillMaxWidth().toggleable(value=value,role=Role.Switch,onValueChange=change).semantics{contentDescription=label}.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Column(Modifier.weight(1f)){
            Text(label,style=MaterialTheme.typography.bodyLarge)
            if(description!=null)Text(description,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked=value,onCheckedChange=null)
    }
    HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.55f))
}
