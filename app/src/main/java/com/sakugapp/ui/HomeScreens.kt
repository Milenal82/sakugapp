// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.sakugapp.R
import com.sakugapp.data.*
import kotlinx.coroutines.*

@Composable internal fun LocalAvatar(profile:LocalProfile,size:Int){
    if(profile.avatar!=null)AsyncImage(profile.avatar,null,Modifier.size(size.dp).clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
    else Surface(Modifier.size(size.dp),shape=CircleShape,color=MaterialTheme.colorScheme.surfaceContainerHigh){Icon(painterResource(R.drawable.ic_profile),null,Modifier.padding((size/5).dp))}
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SearchHomeScreen(app: AppViewModel, settings: AppSettings, search: (String) -> Unit, route: (String) -> Unit) {
    var query by rememberSaveable(key = "home-query", stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var focused by remember { mutableStateOf(false) }
    var combined by rememberSaveable(key = "home-combined") { mutableStateOf(false) }
    val history by app.history.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberSaveable(key = "home-scroll", saver = ScrollState.Saver) { ScrollState(0) }
    val suggestions = rememberSuggestions(query, focused, app.suggestions)
    val theme = settings.theme
    val colors = MaterialTheme.colorScheme
    fun submit(value: String) { keyboard?.hide(); search(value) }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val asymmetric = maxWidth >= 350.dp && settings.fontScale <= 1f && LocalDensity.current.fontScale <= 1f
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(scroll).imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp).testTag("search-home"),
            verticalArrangement = Arrangement.spacedBy(if (theme == AppTheme.MIST) 12.dp else 8.dp),
        ) {
            if (theme == AppTheme.CUT) {
                Text(text(R.string.ui_search), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = colors.secondary, thickness = 2.dp)
            }
            OutlinedTextField(
                query, { query = it },
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("home-search-input"),
                placeholder = { Text(text(R.string.ui_home_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedBorderColor = if (theme == AppTheme.MIST) Color.Transparent else colors.outlineVariant,
                ),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.text.isNotEmpty()) {
                            ActionIcon(R.drawable.ic_close, text(R.string.ui_clear_search), { query = TextFieldValue("") })
                        }
                        if (theme == AppTheme.FRAME) {
                            Surface(
                                onClick = { submit(query.text) },
                                modifier = Modifier.padding(end = 4.dp).size(48.dp).testTag("home-submit"),
                                shape = MaterialTheme.shapes.small, color = colors.primary, contentColor = colors.onPrimary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(painterResource(R.drawable.ic_search), text(R.string.ui_search), Modifier.size(24.dp))
                                }
                            }
                        } else {
                            ActionIcon(R.drawable.ic_search, text(R.string.ui_search), { submit(query.text) }, Modifier.testTag("home-submit"))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit(query.text) }),
            )
            SearchSyntax.warnings(query.text).forEach { Text(translateMessage(it), style = MaterialTheme.typography.labelSmall) }
            TagSuggestionsMenu(suggestions, settings.lightTheme) { tag ->
                if (query.composition == null && query.selection.collapsed) {
                    val edit = SearchEditing.complete(query.text, query.selection.start, tag)
                    query = TextFieldValue(edit.text, TextRange(edit.cursor))
                }
            }
            HomeTools(theme, asymmetric, { combined = true }, route)

            if (history.isNotEmpty() && theme != AppTheme.CUT) {
                Text(text(R.string.ui_recent_searches), style = MaterialTheme.typography.titleSmall)
                if (theme == AppTheme.MIST) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        history.take(4).forEach { value -> TextButton(onClick = { submit(value) }) {
                            Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } }
                    }
                } else {
                    history.take(4).forEach { value -> SearchHistoryRow(value, { submit(value) }) { app.deleteHistory(value) } }
                }
            }
        }
    }
    if (combined) SearchDialog(query.text, app.suggestions, settings.lightTheme,
        { combined = false; query = TextFieldValue(it); submit(it) }, { combined = false }, history)
}

private data class HomeTool(val tag: String, val icon: Int, val label: Int, val destination: String = "")

private val homeTools = listOf(
    HomeTool("home-combined", R.drawable.ic_tune, R.string.ui_home_combined),
    HomeTool("home-history", R.drawable.ic_history, R.string.ui_home_search_history, "search_history"),
    HomeTool("home-browsing", R.drawable.ic_movie, R.string.ui_home_browsing, "history"),
    HomeTool("home-shows", R.drawable.ic_book, R.string.ui_home_shows, "show_browser"),
    HomeTool("home-artists", R.drawable.ic_profile, R.string.ui_home_artists, "artist_stats"),
    HomeTool("home-explore", R.drawable.ic_search, R.string.ui_explore, "explore"),
    HomeTool("home-quiz", R.drawable.ic_star, R.string.ui_quiz, "quiz"),
)

@Composable private fun HomeTools(theme: AppTheme, asymmetric: Boolean, combined: () -> Unit, route: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val gap = if (theme == AppTheme.MIST) 4.dp else 8.dp
    val rows = if (theme == AppTheme.FRAME) listOf(homeTools.take(1)) + homeTools.drop(1).chunked(2) else homeTools.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(if (theme == AppTheme.MIST) 0.dp else gap)) {
        rows.forEachIndexed { index, tools ->
            if (index > 0 && theme == AppTheme.MIST) HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tools.forEachIndexed { column, tool ->
                    val weight = if (theme == AppTheme.CUT && asymmetric && (index + column) % 2 == 0) 1.5f else 1f
                    HomeToolTile(tool, theme, Modifier.weight(weight).fillMaxHeight()) {
                        if (tool.destination.isEmpty()) combined() else route(tool.destination)
                    }
                }
                if (theme == AppTheme.MIST && tools.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable private fun HomeToolTile(tool: HomeTool, theme: AppTheme, modifier: Modifier, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val hero = tool.destination.isEmpty() && theme != AppTheme.MIST
    val blue = theme == AppTheme.CUT && tool.destination in listOf("show_browser", "explore")
    val surface = when {
        hero -> colors.primaryContainer
        theme == AppTheme.MIST -> colors.background
        else -> colors.surface
    }
    val foreground = if (hero) colors.onPrimaryContainer else colors.onSurface
    Surface(
        onClick = click, modifier = modifier.heightIn(min = 52.dp).testTag(tool.tag),
        shape = MaterialTheme.shapes.small, color = surface, contentColor = foreground,
        border = if (theme == AppTheme.CUT && !hero) BorderStroke(1.dp, colors.outlineVariant) else null,
    ) {
        Row(
            Modifier.padding(horizontal = textInset(10.dp), vertical = textInset(8.dp)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(tool.icon), null, Modifier.size(20.dp),
                tint = if (hero) foreground else if (blue) colors.secondary else colors.primary)
            Text(text(tool.label), style = if (hero) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable private fun SearchHistoryRow(value: String, search: () -> Unit, delete: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("saved-search-$value"), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = search, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text(value, Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ActionIcon(R.drawable.ic_close, text(R.string.ui_delete_search, value), delete)
    }
}
@Composable internal fun SearchHistoryScreen(app:AppViewModel,search:(String)->Unit){
    val history by app.history.collectAsStateWithLifecycle();var clear by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("search-history-page")){
        PageTitle(text(R.string.ui_home_search_history))
        if(history.isEmpty())Text(text(R.string.ui_no_saved_searches))
        history.forEach{query->Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("saved-search-"+query),verticalAlignment=Alignment.CenterVertically){Icon(painterResource(R.drawable.ic_search),null,Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant);TextButton(onClick={search(query)},modifier=Modifier.weight(1f)){Text(query)};ActionIcon(R.drawable.ic_close,text(R.string.ui_delete_search,query),{app.deleteHistory(query)})}}
        if(history.isNotEmpty())OutlinedButton(onClick={clear=true}){Text(text(R.string.ui_clear_search_history))}
    }
    if(clear)AlertDialog(onDismissRequest={clear=false},title={Text(text(R.string.ui_clear_search_history))},confirmButton={TextButton(onClick={app.clearHistory();clear=false}){Text(text(R.string.ui_delete))}},dismissButton={TextButton(onClick={clear=false}){Text(text(R.string.ui_cancel))}})
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ProfileHomeScreen(app:AppViewModel,route:(String)->Unit,site:(String)->Unit){
    val profile by app.localProfile.collectAsStateWithLifecycle();val account by app.account.collectAsStateWithLifecycle();val scope=rememberCoroutineScope()
    val displayedName=profile.nickname ?: text(R.string.ui_local_user)
    val scroll=rememberSaveable(key="profile-scroll",saver=ScrollState.Saver){ScrollState(0)}
    var edit by rememberSaveable(key="profile-edit"){mutableStateOf(false)};var name by rememberSaveable(key="profile-name"){mutableStateOf("")};var error by remember{mutableStateOf(false)};var busy by remember{mutableStateOf(false)}
    val choose=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->if(uri!=null)scope.launch{busy=true;error=false;try{app.localProfileStore.avatar(uri)}catch(e:CancellationException){throw e}catch(_:Exception){error=true}finally{busy=false}}}
    val theme = LocalAppTheme.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 600.dp
        val actions: @Composable () -> Unit = {
            FlowRow(maxItemsInEachRow = 4, horizontalArrangement = if (theme == AppTheme.MIST) Arrangement.Center else Arrangement.Start) {
                ActionIcon(R.drawable.ic_profile, text(R.string.ui_change_avatar),
                    { choose.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Modifier.testTag("change-avatar"), enabled = !busy, iconSize = 22.dp)
                ActionIcon(R.drawable.ic_edit, text(R.string.ui_edit_nickname), { name = displayedName; edit = true }, Modifier.testTag("edit-nickname"), iconSize = 22.dp)
                ActionIcon(R.drawable.ic_rotate, text(R.string.ui_default_avatar),
                    { scope.launch { try { app.localProfileStore.resetAvatar(); error = false } catch (e: CancellationException) { throw e } catch (_: Exception) { error = true } } },
                    Modifier.testTag("reset-avatar"), enabled = !busy, iconSize = 20.dp)
                ActionIcon(R.drawable.ic_close, text(R.string.ui_default_nickname),
                    { scope.launch { try { app.localProfileStore.nickname(null); error = false } catch (e: CancellationException) { throw e } catch (_: Exception) { error = true } } },
                    Modifier.testTag("reset-nickname"), iconSize = 20.dp)
            }
        }
        val identity: @Composable () -> Unit = {
            val colors = MaterialTheme.colorScheme
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("profile-card"),
                shape = MaterialTheme.shapes.medium,
                color = if (theme == AppTheme.MIST) colors.background else colors.surface,
                border = if (theme == AppTheme.CUT) BorderStroke(1.dp, colors.outlineVariant) else null,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (theme == AppTheme.MIST) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LocalAvatar(profile, 72)
                            Text(displayedName, style = MaterialTheme.typography.titleLarge)
                            actions()
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            LocalAvatar(profile, 56)
                            Column(Modifier.weight(1f)) {
                                Text(displayedName, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = if (theme == AppTheme.CUT) FontWeight.Bold else FontWeight.Medium)
                                actions()
                            }
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error) Text(text(R.string.ui_profile_error), style = MaterialTheme.typography.bodySmall, color = colors.error)
                }
            }
        }
        Column(
            Modifier.widthIn(max = 960.dp).fillMaxWidth().verticalScroll(scroll).padding(16.dp).testTag("profile-home"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (wide) Row(Modifier.fillMaxWidth().testTag("profile-two-column"), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.weight(.4f)) { identity() }
                Box(Modifier.weight(.6f)) { ProfileLinks(account != null, route, site) }
            } else Column(Modifier.fillMaxWidth().testTag("profile-single-column"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                identity()
                ProfileLinks(account != null, route, site)
            }
        }
    }
    if(edit)AlertDialog(onDismissRequest={edit=false},title={Text(text(R.string.ui_edit_nickname))},text={Column{OutlinedTextField(name,{name=it},singleLine=true,modifier=Modifier.testTag("nickname-input"));if(error)Text(text(R.string.ui_profile_error))}},confirmButton={TextButton(onClick={scope.launch{try{app.localProfileStore.nickname(name);edit=false;error=false}catch(e:CancellationException){throw e}catch(_:Exception){error=true}}},modifier=Modifier.testTag("save-nickname")){Text(text(R.string.ui_save_edit))}},dismissButton={TextButton(onClick={edit=false;error=false}){Text(text(R.string.ui_cancel))}})
}

private data class ProfileLink(val icon: Int, val label: Int, val tag: String, val destination: String, val subtitle: String? = null)

@Composable private fun ProfileLinks(signedIn: Boolean, route: (String) -> Unit, site: (String) -> Unit) {
    val theme = LocalAppTheme.current
    val colors = MaterialTheme.colorScheme
    val folders = ProfileLink(R.drawable.ic_folder, R.string.ui_my_folders, "profile-folders", "library")
    val favorites = ProfileLink(R.drawable.ic_star_outline, R.string.ui_website_favorites, "profile-favorites", "website_favorites")
    val account = ProfileLink(R.drawable.ic_profile, if (signedIn) R.string.ui_website_account else R.string.ui_account_login, "profile-account", "account", "Sakugabooru")
    val blog = ProfileLink(R.drawable.ic_book, R.string.ui_blog, "profile-blog", "https://blog.sakugabooru.com/")
    val forum = ProfileLink(R.drawable.ic_chat, R.string.ui_forum, "profile-forum", "https://www.sakugabooru.com/forum")
    val settings = ProfileLink(R.drawable.ic_settings, R.string.ui_settings, "profile-settings", "settings")
    val rows = when (theme) {
        AppTheme.MIST -> listOf(listOf(folders, favorites), listOf(account), listOf(blog), listOf(forum), listOf(settings))
        AppTheme.FRAME -> listOf(folders, favorites, account, blog, forum, settings).map { listOf(it) }
        AppTheme.CUT -> listOf(listOf(folders), listOf(account, favorites), listOf(blog, forum), listOf(settings))
    }
    Column(Modifier.fillMaxWidth().testTag("profile-functions"), verticalArrangement = Arrangement.spacedBy(if (theme == AppTheme.CUT) 8.dp else 0.dp)) {
        rows.forEachIndexed { index, row ->
            if (index > 0 && theme != AppTheme.CUT) HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { link ->
                    val primary = link == folders && theme != AppTheme.MIST
                    val background = when {
                        theme == AppTheme.FRAME && primary -> colors.primary
                        theme == AppTheme.CUT && primary -> colors.tertiaryContainer
                        theme == AppTheme.MIST && index > 0 -> colors.background
                        else -> colors.surface
                    }
                    val foreground = when {
                        theme == AppTheme.FRAME && primary -> colors.onPrimary
                        theme == AppTheme.CUT && primary -> colors.onTertiaryContainer
                        else -> colors.onSurface
                    }
                    Surface(
                        onClick = { if (link == blog || link == forum) site(link.destination) else route(link.destination) },
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 52.dp).testTag(link.tag),
                        shape = MaterialTheme.shapes.small, color = background, contentColor = foreground,
                        border = if (theme == AppTheme.CUT && !primary) BorderStroke(1.dp, colors.outlineVariant) else null,
                    ) {
                        Row(Modifier.padding(horizontal = textInset(10.dp), vertical = textInset(8.dp)),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val tint = if (primary) foreground else if (theme == AppTheme.CUT) colors.secondary else colors.primary
                            Icon(painterResource(link.icon), null, Modifier.size(20.dp), tint = tint)
                            Column(Modifier.weight(1f)) {
                                Text(text(link.label), style = if (primary) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                                link.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                            }
                            if (row.size == 1) Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp), tint = tint)
                        }
                    }
                }
            }
        }
    }
}
