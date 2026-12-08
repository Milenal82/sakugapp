// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.animation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.text.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.*
import coil.compose.SubcomposeAsyncImage
import com.sakugapp.data.*
import com.sakugapp.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity:AppCompatActivity(),VideoOrientationHost{
    override var hasFullscreenPlayer=false
    override var fullscreenOwner:Any?=null
    override var fullscreenHandoff:FullscreenHandoff?=null
    var detailRotatable=false
    fun browseOrientation(){requestedOrientation=if(detailRotatable || resources.configuration.smallestScreenWidthDp>=600)android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
    override fun onConfigurationChanged(newConfig:android.content.res.Configuration){super.onConfigurationChanged(newConfig);if(!hasFullscreenPlayer)browseOrientation()}

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState);browseOrientation();enableEdgeToEdge();setContent{Sakugapp()}
    }
    override fun onResume(){
        super.onResume()
        (application as SakugappApplication).batchDownloads.foreground()
        lifecycleScope.launch{LocaleCoordinator.reconcile(this@MainActivity)}
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Sakugapp(model:FeedViewModel=viewModel(),app:AppViewModel=viewModel()) {
    val savedSettings by app.settings.collectAsStateWithLifecycle()
    val settings=savedSettings.copy(columns=GridPolicy.effective(savedSettings.columns,LocalConfiguration.current.smallestScreenWidthDp))
    val context=LocalContext.current
    val orientationHost=LocalActivity.current as? VideoOrientationHost
    val metered by remember(context){meteredNetwork(context.applicationContext)}.collectAsStateWithLifecycle(initialValue=true)
    val nav=rememberNavController();val entry by nav.currentBackStackEntryAsState()
    val grid=rememberLazyGridState()
    val mainStates=rememberSaveable(saver=MainPageState.StateSaver){MainPageState()}
    val navigationShift=with(LocalDensity.current){10.dp.roundToPx()}
    val localProfile by app.localProfile.collectAsStateWithLifecycle()
    var bottomVisible by remember{mutableStateOf(true)}
    val systemTag=android.content.res.Resources.getSystem().configuration.locales[0].toLanguageTag()
    val language=PreferenceRules.resolveLanguage(settings.language,systemTag)
    var menu by remember{mutableStateOf(false)};var about by remember{mutableStateOf(false)}
    LaunchedEffect(entry?.destination?.route){bottomVisible=true}
    fun primary(route:String){
        mainStates.capture()
        bottomVisible=true
        if(route=="posts")model.restoreBrowse()
        if(nav.currentDestination?.route==route){if(route=="posts")nav.currentBackStackEntry?.savedStateHandle?.set<String?>("resultToken",null);return}
        navigatePrimary(nav,route)
        if(route=="posts")nav.currentBackStackEntry?.savedStateHandle?.set<String?>("resultToken",null)
    }
    fun go(route:String){mainStates.capture();nav.navigate(route){launchSingleTop=true}}
    fun detail(post:Post,order:List<Post>?=null){
        if(order==null)model.open(post)else model.openLocal(post,order)
        val token=model.captureDetail();go("post/${post.id}")
        nav.currentBackStackEntry?.savedStateHandle?.set("detailContext",token)
    }
    fun showResult(value:String,token:String,sampleOnly:Boolean=false){
        bottomVisible=true
        if(nav.currentDestination?.route!="posts")nav.navigate("posts"){launchSingleTop=true}
        nav.currentBackStackEntry?.savedStateHandle?.apply{set("resultToken",token);set("resultQuery",value);set("sampleOnly",sampleOnly)}
    }
    fun search(value:String){
        if(value.isBlank()){primary("posts");return}
        app.search(value);showResult(value,model.beginSearch(value))
    }
    val runSearch=remember(app,model,nav){{value:String->search(value)}}
    val openPost=remember(model,nav){{post:Post->detail(post)}}
    val browser=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result->
        if(result.resultCode==android.app.Activity.RESULT_OK)app.syncBrowserSession()
        val data=result.data
        if(data?.hasExtra("postId")==true){val id=data.getLongExtra("postId",0);if(id>0){model.openId(id);nav.navigate("post/$id")}}
        else data?.getStringExtra("query")?.let{search(it)}
    }
    val openSite:(String)->Unit={url->browser.launch(Intent(context,BrowserActivity::class.java).putExtra("url",url))}
    SakugappTheme(settings.theme,settings.fontScale){CompositionLocalProvider(LocalLanguage provides language,LocalTagActions provides app,LocalTagSearch provides runSearch,LocalArtistStats provides {artist->go("artist_stats?artist="+android.net.Uri.encode(artist))}){
        if(about)AboutDialog{about=false}
        Scaffold(modifier=Modifier.semantics{testTagsAsResourceId=true},bottomBar={MainNavigationChrome(entry?.destination?.route,entry?.destination?.route!="posts" || bottomVisible,::primary)},topBar={Column(Modifier.statusBarsPadding()){
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically){
                if(entry?.destination?.route !in AppRoutes.main)ActionIcon(R.drawable.ic_back,text(R.string.ui_back_to_app),{nav.popBackStack()},touchSize=40.dp)
                BrandAndProfile(localProfile,entry?.destination?.route!="profile"){go("profile")}
                Box{ActionIcon(R.drawable.ic_more,text(R.string.ui_menu),{menu=true},Modifier.testTag("main-menu"),touchSize=40.dp);MainOverflowMenu(menu,entry?.destination?.route,{menu=false},{route->
                    if(route in AppRoutes.main)primary(route)
                    else if(nav.currentDestination?.route!=route && !nav.popBackStack(route,false))go(route)
                },{about=true})
                }
            }
        }}){insets->NavHost(navController=nav,startDestination="search_home",
            enterTransition={fadeIn(tween(Motion.navigation))+slideInHorizontally(tween(Motion.navigation)){navigationShift}},exitTransition={fadeOut(tween(Motion.navigation))+slideOutHorizontally(tween(Motion.navigation)){-navigationShift}},
            popEnterTransition={fadeIn(tween(Motion.navigation))+slideInHorizontally(tween(Motion.navigation)){-navigationShift}},popExitTransition={fadeOut(tween(Motion.navigation))+slideOutHorizontally(tween(Motion.navigation)){navigationShift}},modifier=Modifier.padding(insets).semantics{testTagsAsResourceId=true}){
            composable("search_home"){back->mainStates.Content("search_home",back.id,entry?.id==back.id){SearchHomeScreen(app,settings,runSearch,::go)}}
            composable("profile"){back->mainStates.Content("profile",back.id,entry?.id==back.id){ProfileHomeScreen(app,::go,openSite)}}
            composable("quiz"){PageMediaScope{
                val quiz:QuizViewModel=viewModel(factory=object:androidx.lifecycle.ViewModelProvider.Factory{override fun <T:androidx.lifecycle.ViewModel> create(cls:Class<T>):T { @Suppress("UNCHECKED_CAST") return QuizViewModel(app.quizRepository) as T }})
                QuizRoute(app,quiz){go("quiz_pool")}
            }}
            composable("quiz_pool"){QuizPoolScreen(app)}
            composable("website_favorites"){PageMediaScope{
                val favorites:WebsiteFavoritesViewModel=viewModel(factory=object:androidx.lifecycle.ViewModelProvider.Factory{override fun <T:androidx.lifecycle.ViewModel> create(cls:Class<T>):T { @Suppress("UNCHECKED_CAST") return WebsiteFavoritesViewModel(app.websiteFavorites,app.account,app.voteRevision) as T }})
                WebsiteFavoritesScreen(favorites,app,settings,{go("account")},runSearch){post,order->detail(post,order)}
            }}
            composable("explore"){ExploreScreen(runSearch,::go)}
            composable("topic_tags/{type}/{order}"){back->TopicTagsScreen(app.topics,if(back.arguments?.getString("type")=="artist")TagCategory.ARTIST else TagCategory.COPYRIGHT,back.arguments?.getString("order") ?: "date",runSearch)}
            composable("search_history"){SearchHistoryScreen(app,runSearch)}
            composable("posts"){postsEntry->PageMediaScope{
                val rawFeed by model.state.collectAsStateWithLifecycle()
                val durations by remember(app){app.library.map{it.durations}.distinctUntilChanged()}.collectAsStateWithLifecycle(initialValue=emptyMap())
                val feed=remember(rawFeed,durations){presentFeed(rawFeed,durations)}
                val history by app.history.collectAsStateWithLifecycle()
                val searchMode by model.searchMode.collectAsStateWithLifecycle()
                val resultSession by model.resultSession.collectAsStateWithLifecycle()
                val token by postsEntry.savedStateHandle.getStateFlow<String?>("resultToken",null).collectAsStateWithLifecycle()
                val editorReset by postsEntry.savedStateHandle.getStateFlow<String?>("editorReset",null).collectAsStateWithLifecycle()
                fun exitResults(){
                    model.returnToDefaultPosts()
                    postsEntry.savedStateHandle["resultToken"]=null
                    postsEntry.savedStateHandle["resultQuery"]=""
                    postsEntry.savedStateHandle["sampleOnly"]=false
                    postsEntry.savedStateHandle["editorReset"]=java.util.UUID.randomUUID().toString()
                    bottomVisible=true
                }
                BackHandler(enabled=entry?.id==postsEntry.id && token!=null){exitResults()}
                val searchGrid=rememberLazyGridState()
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_START){if(entry?.id==postsEntry.id){if(token!=null)model.activateSearch(token!!,postsEntry.savedStateHandle["resultQuery"] ?: "",postsEntry.savedStateHandle["sampleOnly"] ?: false)else model.restoreBrowse()}}
                LaunchedEffect(entry?.id,token){if(entry?.id==postsEntry.id){if(token!=null)model.activateSearch(token!!,postsEntry.savedStateHandle["resultQuery"] ?: "",postsEntry.savedStateHandle["sampleOnly"] ?: false)else model.restoreBrowse()}}
                if(token==resultSession)
                {
                val body:@Composable ()->Unit={Column(Modifier.fillMaxSize()){
                    key(token){PostsScreen(feed,if(searchMode)searchGrid else grid,settings,history,metered,app,runSearch,openPost,model::loadMore,model::refresh,isActive=entry?.id==postsEntry.id,searchResetToken=editorReset,onChromeVisibility={bottomVisible=it},onExitResults=::exitResults)}
                }}
                if(token==null)mainStates.Content("posts",postsEntry.id,entry?.id==postsEntry.id,body)else body()
                }
            }}
            composable("search"){LaunchedEffect(Unit){primary("posts")}}
            composable("artist_stats?artist={artist}",arguments=listOf(androidx.navigation.navArgument("artist"){defaultValue=""})){artistEntry->
                val stats:DiscoveryViewModel=viewModel(factory=object:androidx.lifecycle.ViewModelProvider.Factory{override fun <T:androidx.lifecycle.ViewModel> create(cls:Class<T>):T { @Suppress("UNCHECKED_CAST") return DiscoveryViewModel(app.discovery) as T }})
                ArtistStatsScreen(app.discovery,stats,runSearch,artistEntry.arguments?.getString("artist").orEmpty())
            }
            composable("show_browser"){ShowBrowserScreen(app.discovery){go("show_detail/"+android.net.Uri.encode(it))}}
            composable("show_detail/{showTag}"){back->
                val tag=back.arguments?.getString("showTag").orEmpty()
                val show:DiscoveryViewModel=viewModel(factory=object:androidx.lifecycle.ViewModelProvider.Factory{override fun <T:androidx.lifecycle.ViewModel> create(cls:Class<T>):T { @Suppress("UNCHECKED_CAST") return DiscoveryViewModel(app.discovery) as T }})
                ShowDetailScreen(tag,show,runSearch){ep->go("episode_posts/"+android.net.Uri.encode(tag)+"/"+android.net.Uri.encode(ep.key))}
            }
            composable("episode_posts/{showTag}/{group}"){back->PageMediaScope{
                val tag=back.arguments?.getString("showTag").orEmpty();val raw=back.arguments?.getString("group").orEmpty().split(":")
                val group=EpisodeKey(EpisodeKind.entries.firstOrNull{it.name.equals(raw.firstOrNull(),true)} ?: EpisodeKind.OTHER,raw.getOrNull(1)?.toIntOrNull())
                val episodes:DiscoveryViewModel=viewModel(factory=object:androidx.lifecycle.ViewModelProvider.Factory{override fun <T:androidx.lifecycle.ViewModel> create(cls:Class<T>):T { @Suppress("UNCHECKED_CAST") return DiscoveryViewModel(app.discovery) as T }})
                EpisodePostsScreen(tag,group,episodes,settings,app,runSearch,{artist,posts->val query=ArtistLinks.query(tag,artist);showResult(query,model.beginSampleSearch(query,ArtistLinks.episodePosts(posts,group,artist)),true)},{post,order->detail(post,order)},entry?.destination?.route=="episode_posts/{showTag}/{group}")
            }}
            composable("library"){PageMediaScope{LibraryScreen(app,runSearch,{nav.navigate("tags")}){post,order->detail(post,order)}}}
            composable("tags"){TagFavoritesScreen(app,{nav.popBackStack()}){value->search(value)}}
            composable("history"){PageMediaScope{BrowsingHistoryScreen(app,{nav.popBackStack()}){post,order->detail(post,order)}}}
            composable("account"){AccountScreen(app,openSite)}
            composable("language"){LanguageScreen(settings.language,app::language)}
            composable("settings"){SettingsScreen(settings,app,{go("language")},{about=true})}
            composable("post/{id}"){backStack->PageMediaScope{
                val selected by model.selected.collectAsStateWithLifecycle()
                val detailError by model.detailError.collectAsStateWithLifecycle()
                val id=backStack.arguments?.getString("id")?.toLongOrNull()
                LaunchedEffect(id,entry?.id){if(id!=null && entry?.id==backStack.id)model.restoreDetail(id,backStack.savedStateHandle["detailContext"])}
                val post=selected?.takeIf{it.id==id}
                if(post!=null)key(post.id){
                    LaunchedEffect(post.id){app.visited(post);model.prefetchNeighbors()}
                    val neighboringUrls=listOfNotNull(model.adjacent(-1)?.previewUrl,model.adjacent(1)?.previewUrl).distinct()
                    DisposableEffect(post.id,neighboringUrls,settings.wifiImages,metered){
                        val requests=neighboringUrls.map{url->coil.Coil.imageLoader(context).enqueue(coil.request.ImageRequest.Builder(context.applicationContext).data(url).size(320).build())}
                        onDispose{requests.forEach{it.dispose()}}
                    }
                    PostDetail(post,settings,metered,app,model.usesLocalSnapshot(),runSearch,openSite,{go("account")},{score->model.updateScore(post.id,score);app.score(post.id,score)},{duration->model.updateDuration(post.id,post.fileUrl.orEmpty(),duration);app.duration(post.fileUrl.orEmpty(),duration)},model.adjacent(-1)!=null,model.adjacent(1)!=null,{delta->
                        val next=model.adjacent(delta)
                        if(next==null){model.prefetchNeighbors();false}else{
                            model.selectAdjacent(next)
                            if(!next.isVideo)orientationHost?.fullscreenHandoff=null
                            val detailContext=backStack.savedStateHandle.get<String>("detailContext")
                            nav.navigate("post/${next.id}"){popUpTo(entry!!.destination.id){inclusive=true};launchSingleTop=true}
                            nav.currentBackStackEntry?.savedStateHandle?.set("detailContext",detailContext)
                            true
                        }
                    })}

                else Column(Modifier.padding(16.dp)){if(detailError==null)CircularProgressIndicator()else{Text(translateMessage(detailError.orEmpty()),color=MaterialTheme.colorScheme.error);TextButton(onClick={id?.let(model::openId)}){Text(text(R.string.ui_retry))}}}
            }}
        }}
    }}
}

@OptIn(ExperimentalLayoutApi::class,ExperimentalMaterial3Api::class)
@Composable
internal fun PostsScreen(state:FeedState,grid:LazyGridState,settings:AppSettings,history:List<String>,metered:Boolean,app:AppViewModel,search:(String)->Unit,open:(Post)->Unit,loadMore:()->Unit,refresh:()->Unit,isActive:Boolean=true,searchResetToken:String?=null,onChromeVisibility:(Boolean)->Unit={},onExitResults:()->Unit={search("")}) {
    var query by rememberSaveable(state.query,key="posts-query",stateSaver=TextFieldValue.Saver){mutableStateOf(TextFieldValue(state.query,TextRange(state.query.length)))}
    var preview by remember{mutableStateOf(PreviewSelection())}
    val active=preview.id
    var manualRevision by remember{mutableIntStateOf(0)}
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    var advanced by remember{mutableStateOf(false)}
    var historyOpen by rememberSaveable(key="posts-historyOpen"){mutableStateOf(false)}
    var policy by remember{mutableStateOf(false)}
    var gridMenu by remember{mutableStateOf(false)}
    var searchFocused by remember{mutableStateOf(false)}
    var searchExpanded by rememberSaveable(key="posts-searchExpanded"){mutableStateOf(false)}
    val searchFocus=remember{FocusRequester()}
    var chromeVisible by rememberSaveable(key="posts-chromeVisible"){mutableStateOf(true)}
    var baseHeight by remember{mutableIntStateOf(0)}
    var fullHeight by remember{mutableIntStateOf(0)}
    var average by remember(state.query){mutableStateOf<String?>(null)}
    var averaging by remember{mutableStateOf(false)}
    val context=LocalContext.current;val density=LocalDensity.current
    val scope=rememberCoroutineScope();val focus=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val imeVisible=WindowInsets.isImeVisible
    var handledReset by rememberSaveable(key="posts-editor-reset"){mutableStateOf<String?>(null)}
    LaunchedEffect(searchResetToken){if(searchResetToken!=null && searchResetToken!=handledReset){
        query=TextFieldValue("");searchExpanded=false;historyOpen=false;chromeVisible=true
        keyboard?.hide();focus.clearFocus();handledReset=searchResetToken
    }}
    var scrollQuery by rememberSaveable(key="posts-scrollQuery"){mutableStateOf(state.query)}
    LaunchedEffect(state.query){if(scrollQuery!=state.query){grid.scrollToItem(0);scrollQuery=state.query}}
    val allowedPreview=true
    val suggestions=rememberSuggestions(query,searchFocused,app.suggestions)
    val pinned=searchExpanded || advanced
    val pinnedNow by rememberUpdatedState(pinned)
    val chrome=remember(density){ScrollChrome(with(density){64.dp.toPx()},with(density){28.dp.toPx()})}
    val connection=remember(chrome){object:NestedScrollConnection{
        override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource):Offset {
            if(!pinnedNow && source==NestedScrollSource.UserInput)chromeVisible=chrome.consume(consumed.y,chromeVisible)
            return Offset.Zero
        }
    }}
    LaunchedEffect(chromeVisible,pinned,isActive){if(isActive)onChromeVisibility(chromeVisible || pinned)}
    LaunchedEffect(isActive){if(isActive){chromeVisible=true;chrome.reset();onChromeVisibility(true)}}
    val offset by animateFloatAsState(if(chromeVisible || pinned)0f else -fullHeight.toFloat(),tween(Motion.search,easing=FastOutSlowInEasing),label="search-chrome")
    LaunchedEffect(pinned){if(pinned){chromeVisible=true;chrome.reset()}}
    LaunchedEffect(grid,state.query){snapshotFlow{!grid.canScrollBackward}.collect{if(it){chromeVisible=true;chrome.reset()}}}
    val latestState by rememberUpdatedState(state)
    val translatedNames=previewTranslations(state.posts,grid,settings.chineseDetailTranslations,isActive,app.detailTranslations)
    LaunchedEffect(grid,settings.columns,isActive){
        snapshotFlow {
            val current=latestState
            val last=grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            isActive && current.posts.isNotEmpty() && last>=current.posts.size-12 && !current.loading && !current.refreshing && current.refreshError==null && current.error==null && !current.endReached && !current.autoLoadPaused
        }.distinctUntilChanged().filter{it}.collect{loadMore()}
    }
    LaunchedEffect(grid,settings.autoPreview,allowedPreview,isActive,lifecycleState){
        snapshotFlow{
            val revision=manualRevision
            val automatic=settings.autoPreview && allowedPreview
            val observe=needsPreviewViewport(automatic,isActive,preview)
            PreviewViewport(if(observe)grid.layoutInfo.visibleItemsInfo.mapNotNull{it.key as? Long}else emptyList(),
                observe && grid.isScrollInProgress,isActive,lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED),automatic,revision)
        }
            .collectLatest{view->
                preview=preview.retain(view)
                settledPreview(view,{preview},{latestState.posts})?.let{preview=it}
            }
    }
    fun collapseSearch(){searchExpanded=false;historyOpen=false;keyboard?.hide();focus.clearFocus()}
    fun submit(value:String){collapseSearch();preview=PreviewSelection();chromeVisible=true;search(value)}
    val tagSearch=remember(search,focus,keyboard){{value:String->submit(value)}}
    // The platform IME normally receives back first. If its callback is being handed
    // off during animation, keep the editor as the fallback rather than popping Posts.
    BackHandler(enabled=isActive && searchExpanded && !advanced){
        if(imeVisible){keyboard?.hide();focus.clearFocus()}else collapseSearch()
    }
    LaunchedEffect(searchExpanded){if(searchExpanded){searchFocus.requestFocus()}else focus.clearFocus()}

    fun complete(name:String){
        if(!query.selection.collapsed || query.composition!=null)return
        val edit=SearchEditing.complete(query.text,query.selection.start,name);query=TextFieldValue(edit.text,TextRange(edit.cursor))
    }
    val refreshState=rememberPullToRefreshState()
    var shownRefresh by rememberSaveable(state.query,key="posts-refresh"){mutableIntStateOf(state.refreshRevision)}
    LaunchedEffect(state.refreshRevision){if(shownRefresh!=state.refreshRevision){shownRefresh=state.refreshRevision;grid.requestScrollToItem(0)}}
    PullToRefreshBox(isRefreshing=state.refreshing,onRefresh={if(!grid.canScrollBackward && !searchExpanded)refresh()},state=refreshState,
        modifier=Modifier.fillMaxSize().clipToBounds().testTag("posts-refresh"),
        indicator={PullToRefreshDefaults.Indicator(state=refreshState,isRefreshing=state.refreshing,
            modifier=Modifier.align(Alignment.TopCenter).padding(top=64.dp).testTag("refresh-indicator").semantics{contentDescription=context.getString(R.string.ui_refresh_posts)})}){
        LazyVerticalGrid(columns=GridCells.Fixed(settings.columns),state=grid,
            modifier=Modifier.fillMaxSize().nestedScroll(connection).testTag("post-grid"),
            contentPadding=PaddingValues(start=if(settings.columns>=6)2.dp else 10.dp,end=if(settings.columns>=6)2.dp else 10.dp,top=with(density){baseHeight.toDp()},bottom=if(state.refreshError!=null)120.dp else 16.dp),
            horizontalArrangement=Arrangement.spacedBy(GridSpacingPolicy.spacing(settings.cardSpacing).dp),verticalArrangement=Arrangement.spacedBy(GridSpacingPolicy.spacing(settings.cardSpacing).dp)){
            if(state.sampleOnly)item(span={GridItemSpan(maxLineSpan)}){Text(text(R.string.ui_episode_sample_results),style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("episode-sample-scope"))}
            state.categoryWarning?.let{item(span={GridItemSpan(maxLineSpan)}){Column{
                Text(text(R.string.ui_tag_categories_unavailable_unknown_categories_are_not_guessed),style=MaterialTheme.typography.bodySmall)
                Text(translateMessage(it),style=MaterialTheme.typography.labelSmall)
                TextButton(enabled=!state.loading,onClick={submit(state.query)}){Text(text(R.string.ui_reload_posts_and_tags))}
            }}}
            items(state.posts,key={it.id},contentType={"post"}){post->
                val labels=remember(post.tags){PreviewLabels()}.present(post.tags,settings.chineseDetailTranslations,translatedNames)
                PostCard(post,settings,metered,isActive && active==post.id,{preview=PreviewSelection();collapseSearch();open(post)},tagSearch,{if(!allowedPreview)policy=true else{manualRevision++;preview=preview.manual(post.id)}},{actual->app.duration(post.fileUrl.orEmpty(),actual)},previewPaused=active==post.id && preview.automatic && grid.isScrollInProgress,previewNames=labels)
            }
            if(state.loading && state.posts.isEmpty())items(settings.columns.coerceAtLeast(6),key={"skeleton-$it"}){SkeletonCard()}
            item(span={GridItemSpan(maxLineSpan)}){Column(Modifier.fillMaxWidth().padding(vertical=8.dp)){
                if(state.discardedPosts>0)Text(text(R.string.ui_feed_window_hint,FeedState.MAX_RETAINED_POSTS),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(state.loading){LinearProgressIndicator(Modifier.fillMaxWidth());Text(text(R.string.ui_loading_more_posts),style=MaterialTheme.typography.bodySmall)}
                state.error?.let{Text(translateMessage(it),color=MaterialTheme.colorScheme.error);Button(enabled=!state.refreshing,onClick=loadMore){Text(text(R.string.ui_retry_this_page))}}
                if(!state.loading && state.error==null){if(state.posts.isEmpty())Text(text(R.string.ui_no_posts_found))else if(state.endReached)Text(text(R.string.ui_end_of_results))else Button(enabled=!state.refreshing,onClick=loadMore,modifier=Modifier.fillMaxWidth()){Text(text(R.string.ui_load_more))}}
                if(grid.canScrollBackward)TextButton(onClick={scope.launch{grid.animateScrollToItem(0)}}){Text(text(R.string.ui_back_to_top))}
            }}
        }
        state.refreshError?.let{failure->Snackbar(modifier=Modifier.align(Alignment.BottomCenter).padding(12.dp).zIndex(2f),action={
            TextButton(onClick=refresh,colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.inversePrimary),modifier=Modifier.testTag("retry-refresh")){Text(text(R.string.ui_retry))}
        }){Column{Text(text(R.string.ui_refresh_failed));Text(translateMessage(failure),style=MaterialTheme.typography.bodySmall)}}}
        Surface(Modifier.fillMaxWidth().offset{IntOffset(0,offset.toInt())}.zIndex(1f).onSizeChanged{fullHeight=it.height},tonalElevation=0.dp){
            Column(Modifier.padding(horizontal=10.dp).heightIn(max=with(LocalConfiguration.current){screenHeightDp.dp*0.7f})){
                Row(Modifier.fillMaxWidth().height(64.dp).testTag(if(state.query.isNotBlank())"search-results-toolbar" else "browse-toolbar").onSizeChanged{baseHeight=it.height},verticalAlignment=Alignment.CenterVertically){
                    if(state.query.isNotBlank())ActionIcon(R.drawable.ic_back,text(R.string.ui_back_to_app),{collapseSearch();onExitResults()},Modifier.testTag("exit-search-results"))
                    if(searchExpanded){
                        OutlinedTextField(query,{query=it},modifier=Modifier.weight(1f).focusRequester(searchFocus).onFocusChanged{searchFocused=it.isFocused}.testTag("search-input"),singleLine=true,
                            shape=MaterialTheme.shapes.medium,label={Text(text(R.string.ui_search))},keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                            keyboardActions=KeyboardActions(onSearch={submit(query.text)}),
                            trailingIcon={ActionIcon(R.drawable.ic_close,text(R.string.ui_clear_search),{query=TextFieldValue("")},Modifier.testTag("clear-search"))})
                        // Explicit search accepts the visible draft; only suggestions defer IME composition.
                        ActionIcon(R.drawable.ic_search,text(R.string.ui_search),{submit(query.text)},Modifier.testTag("submit-search"))
                        ActionIcon(R.drawable.ic_close,text(R.string.ui_close),::collapseSearch,Modifier.testTag("collapse-search"))
                    }else{
                        val colors = MaterialTheme.colorScheme
                        val hasQuery = state.query.isNotBlank()
                        val searchTextColor = if (hasQuery) colors.onSecondaryContainer else colors.onSurfaceVariant
                        Row(Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.medium).background(if (hasQuery) colors.secondaryContainer else colors.surface)
                            .clickable(role=Role.Button){chromeVisible=true;historyOpen=false;searchExpanded=true}
                            .testTag("search-entry").semantics(mergeDescendants=true){contentDescription=context.getString(R.string.ui_search)}
                            .padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_search),contentDescription=null,modifier=Modifier.size(20.dp),tint=searchTextColor)
                            Spacer(Modifier.width(8.dp))
                            Text(state.query.ifBlank{text(R.string.ui_search)},maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f),color=searchTextColor)
                        }
                        if(state.query.isNotBlank()){
                            ActionIcon(R.drawable.ic_close,text(R.string.ui_clear_search),{collapseSearch();onExitResults()},Modifier.testTag("clear-search-results"))
                            ActionIcon(R.drawable.ic_search,text(R.string.ui_search),{submit(state.query)},Modifier.testTag("repeat-search"))
                            SearchTagFavorite(state.query,state.posts,app)
                        }else Box{
                            TextButton(onClick={gridMenu=true},modifier=Modifier.testTag("grid-columns").semantics{contentDescription=context.getString(R.string.ui_grid_selection,settings.columns)}){Text("▦ ${settings.columns}")}
                            TileMenu(expanded=gridMenu,onDismissRequest={gridMenu=false}){for(columns in GridPolicy.options(LocalConfiguration.current.smallestScreenWidthDp))AppMenuItem(icon=R.drawable.ic_tune,selected=settings.columns==columns,text={Text(text(R.string.ui_columns_count,columns))},onClick={
                                val index=grid.firstVisibleItemIndex;val scroll=grid.firstVisibleItemScrollOffset
                                app.columns(columns);grid.requestScrollToItem(index,scroll);gridMenu=false
                            })}
                        }
                    }
                }
                AnimatedVisibility(searchExpanded,enter=expandVertically(tween(Motion.search))+fadeIn(tween(Motion.search)),exit=shrinkVertically(tween(Motion.search))+fadeOut(tween(Motion.search))){
                    Column(Modifier.verticalScroll(rememberScrollState()).testTag("search-expanded")){
                        SearchSyntax.warnings(query.text).forEach{Text(translateMessage(it),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.tertiary)}
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.padding(vertical=8.dp)){
                            SearchResultTool(R.drawable.ic_tune,text(R.string.ui_search_tools),onClick={collapseSearch();advanced=true},modifier=Modifier.testTag("open-combined-search"))
                            SearchResultTool(R.drawable.ic_history,text(R.string.ui_search_history),onClick={historyOpen=!historyOpen;focus.clearFocus()},selected=historyOpen,modifier=Modifier.testTag("search-history-toggle"))
                            SearchResultTool(R.drawable.ic_palette,text(R.string.ui_average_color),enabled=!averaging && state.posts.isNotEmpty(),onClick={scope.launch{
                                averaging=true
                                try{val visible=grid.layoutInfo.visibleItemsInfo.mapNotNull{it.key as? Long}.toHashSet();val urls=state.posts.filter{it.id in visible}.mapNotNull{it.previewUrl};val result=averagePreviewColor(context,urls);average="${result.first} (${result.second}/${urls.size})"}
                                catch(e:CancellationException){throw e}catch(e:Exception){average=localizedMessage(context,e.message.orEmpty())}finally{averaging=false}
                            }},modifier=Modifier.testTag("average-color-tool"))
                        }
                        average?.let{Text(it,style=MaterialTheme.typography.labelSmall)}
                        AnimatedVisibility(historyOpen,enter=expandVertically(tween(Motion.history)),exit=shrinkVertically(tween(Motion.history))){Column(Modifier.testTag("search-history")){
                            if(history.isEmpty())Text(text(R.string.ui_no_saved_searches),Modifier.padding(8.dp))
                            history.forEach{item->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                TextButton(onClick={query=TextFieldValue(item,TextRange(item.length));submit(item)},modifier=Modifier.weight(1f)){Text(item,maxLines=2,overflow=TextOverflow.Ellipsis)}
                                ActionIcon(R.drawable.ic_close,context.getString(R.string.ui_delete_search,item),{app.deleteHistory(item)})
                            }}
                            if(history.isNotEmpty())TextButton(onClick=app::clearHistory){Text(text(R.string.ui_clear_search_history))}
                        }}
                        if(!historyOpen)TagSuggestionsMenu(suggestions,settings.lightTheme,::complete)
                    }
                }
                HorizontalDivider(thickness=1.dp,color=MaterialTheme.colorScheme.outlineVariant,modifier=Modifier.testTag("search-divider"))
            }
        }
    }
    if(advanced)SearchDialog(query.text,app.suggestions,settings.lightTheme,{value->query=TextFieldValue(value,TextRange(value.length));submit(value);advanced=false},{advanced=false},history)
    if(policy)AlertDialog(onDismissRequest={policy=false},title={Text(text(R.string.ui_network_policy))},text={Text(text(R.string.ui_previews_on_metered_networks_are_disabled_in_settings))},confirmButton={TextButton(onClick={policy=false}){Text(text(R.string.ui_ok))}})
}

@Composable private fun SkeletonCard(){
    val transition=rememberInfiniteTransition(label="loading")
    val alpha by transition.animateFloat(0.25f,0.65f,infiniteRepeatable(tween(850),RepeatMode.Reverse),label="shimmer")
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.fillMaxWidth().aspectRatio(16f/9f).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=alpha)))
        Box(Modifier.fillMaxWidth(0.8f).height(12.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=alpha)))
        Box(Modifier.fillMaxWidth(0.55f).height(12.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=alpha)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun PostCard(post:Post,settings:AppSettings,metered:Boolean,preview:Boolean,open:()->Unit,search:(String)->Unit,toggle:()->Unit,onDuration:(Long)->Unit,previewPaused:Boolean=false,onClassify:(()->Unit)?=null,previewNames:Map<String,String> = emptyMap()){
    val isVideo=remember(post.fileUrl,post.fileExt){post.isVideo}
    val previewApp=LocalTagActions.current
    val previewUrl=if(preview)produceState<String?>(null,post.id,post.fileUrl){value=withContext(Dispatchers.IO){previewApp?.offlineUri(post)?.toString() ?: post.fileUrl}}.value else null
    val contextDescriptionDurationUnknown=text(R.string.ui_duration_unknown)
    var options by remember(post.id){mutableStateOf(false)}
    val interaction=remember(post.id){MutableInteractionSource()};val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if(pressed && settings.columns<=4)0.985f else 1f,tween(Motion.press,easing=FastOutSlowInEasing),label="card-press")
    val colors = MaterialTheme.colorScheme
    val dense = settings.columns >= 6
    val radius = when (settings.theme) {
        AppTheme.FRAME -> 6.dp
        AppTheme.MIST -> if (dense) 6.dp else 12.dp
        AppTheme.CUT -> 4.dp
    }
    Surface(
        modifier = (if (settings.columns <= 4) Modifier.graphicsLayer { scaleX = pressScale; scaleY = pressScale } else Modifier)
            .testTag("post-card-${post.id}"),
        shape = RoundedCornerShape(radius),
        color = colors.surface,
        border = if (settings.theme == AppTheme.CUT) BorderStroke(1.dp, colors.outlineVariant) else null,
        shadowElevation = if (!dense && settings.theme == AppTheme.MIST) 1.dp else 0.dp,
    ) { Column {

        Box(Modifier.fillMaxWidth().heightIn(min=if(settings.columns>=6)24.dp else 48.dp).aspectRatio(16f/9f).background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag("post-media-${post.id}").combinedClickable(interactionSource=interaction,indication=LocalIndication.current,onClick=open,onLongClick={options=true},onLongClickLabel=text(R.string.ui_preview_options))){
            if(preview && previewUrl!=null)CompositionLocalProvider(LocalSaveableStateRegistry provides null){VideoPanel(previewUrl!!,settings,preview=true,onDurationChanged=onDuration,previewPaused=previewPaused)}
            else PostImage(post,Modifier.fillMaxSize(),settings,metered)
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(2.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.Bottom){
                if(isVideo && settings.columns<6)Surface(color=MaterialTheme.colorScheme.surface.copy(alpha=0.96f),shape=RoundedCornerShape(3.dp)){
                    Text(post.durationMs?.let(::mediaTime) ?: "—",maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=appTextSize(if(settings.columns>=6)9.sp else 11.sp),
                        lineHeight=appTextSize(if(settings.columns>=6)11.sp else 13.sp),
                        modifier=Modifier.padding(horizontal=3.dp,vertical=1.dp).semantics{if(post.durationMs==null)contentDescription=contextDescriptionDurationUnknown})
                }
                Spacer(Modifier.weight(1f))
                if(settings.showScore)Surface(color=MaterialTheme.colorScheme.surface.copy(alpha=0.96f),shape=RoundedCornerShape(3.dp)){
                    Text(if(settings.columns>=4)post.score?.toString() ?: "?" else text(R.string.ui_score_value,post.score?.toString() ?: "?"),
                        maxLines=1,overflow=TextOverflow.Ellipsis,
                        color=scoreColor(settings.lightTheme),fontSize=appTextSize(if(settings.columns>=6)9.sp else 11.sp),lineHeight=appTextSize(if(settings.columns>=6)11.sp else 13.sp),fontWeight=FontWeight.Medium,
                        modifier=Modifier.padding(horizontal=3.dp,vertical=1.dp).testTag("post-score-${post.id}"))
                }
            }
            TileMenu(options,{options=false}){
                AppMenuItem(icon=R.drawable.ic_open,text={Text(text(R.string.ui_open_original_post))},onClick={options=false;open()})
                if(onClassify!=null)AppMenuItem(icon=R.drawable.ic_folder,text={Text(text(R.string.ui_add_to_subfolder))},onClick={options=false;onClassify()})
                if(isVideo)AppMenuItem(icon=R.drawable.ic_next,text={Text(text(if(preview)R.string.ui_stop_preview else R.string.ui_play_preview))},onClick={options=false;toggle()})
            }
        }
        Box(Modifier.padding(horizontal=if(settings.columns>=6)2.dp else 6.dp,vertical=3.dp)){PostCaption(post,settings,search,previewNames)}
    }}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun PostCaption(post:Post,settings:AppSettings,search:(String)->Unit,names:Map<String,String>){
    val size=when(settings.columns){1->14.sp;2->12.sp;else->11.sp}
    fun display(tag:Tag)=names[tag.name]?.takeIf{settings.chineseDetailTranslations && tag.category==TagCategory.COPYRIGHT}
    val tags=remember(post.tags,settings.columns,settings.wrapTags,settings.showCopyright,settings.showArtist,settings.showOtherTags){captionTags(post,settings).let{if(settings.columns>=6)it.take(2)else it}}
    if(!settings.wrapTags || settings.columns>=6){
        Column(Modifier.fillMaxWidth().padding(top=5.dp).testTag("post-caption-${post.id}").semantics(mergeDescendants=true){}){
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                tags.forEach{tag->OriginalTag(tag,search=search,modifier=Modifier.weight(1f),
                    color=when(tag.category){TagCategory.COPYRIGHT->copyrightColor(settings.lightTheme);TagCategory.ARTIST->artistColor(settings.lightTheme);else->MaterialTheme.colorScheme.onSurfaceVariant},fontSize=size,maxLines=1,previewSpacing=0f,displayName=display(tag))}
            }
        }
        return
    }
    FlowRow(Modifier.fillMaxWidth().padding(top=5.dp).testTag("post-caption-${post.id}").semantics(mergeDescendants=true){},horizontalArrangement=Arrangement.spacedBy(4.dp),verticalArrangement=Arrangement.spacedBy(settings.tagVerticalSpacing.dp)){
        for(tag in tags)OriginalTag(tag,search=search,color=when(tag.category){TagCategory.COPYRIGHT->copyrightColor(settings.lightTheme);TagCategory.ARTIST->artistColor(settings.lightTheme);else->MaterialTheme.colorScheme.onSurfaceVariant},fontSize=size,
            maxLines=if(settings.wrapTags && settings.columns<=2)Int.MAX_VALUE else 2,previewSpacing=settings.tagVerticalSpacing,displayName=display(tag))
    }
}

@Composable private fun PostImage(post:Post,modifier:Modifier,settings:AppSettings,metered:Boolean,detail:Boolean=false){
    val compact=!detail && settings.columns>=6
    @Composable fun state(id:Int){Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
        if(compact)Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_close),contentDescription=text(id),modifier=Modifier.size(16.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        else Text(text(id),Modifier.padding(8.dp))
    }}
    val url=if(detail)post.fileUrl ?: post.previewUrl else post.previewUrl
    if(url==null)Box(modifier){state(R.string.ui_image_unavailable)}
    else {
        var failed by remember(url){mutableStateOf(false)}
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)){
            coil.compose.AsyncImage(model=url,contentDescription=text(R.string.ui_post_description,post.id),modifier=Modifier.fillMaxSize(),
                contentScale=if(!detail && settings.cropThumbnails)ContentScale.Crop else ContentScale.Fit,
                onLoading={failed=false},onSuccess={failed=false},onError={failed=true})
            if(failed)state(R.string.ui_image_failed_to_load)
        }
    }
}

@Composable internal fun PostDetail(post:Post,settings:AppSettings,metered:Boolean,app:AppViewModel,localSnapshot:Boolean,search:(String)->Unit,wiki:(String)->Unit,login:()->Unit,onScore:(Int?)->Unit,onDuration:(Long)->Unit,hasPrevious:Boolean,hasNext:Boolean,onNavigate:(Int)->Boolean){
    val context=LocalContext.current
    val names=detailNames(post.id,post.tags,settings.chineseDetailTranslations,app.detailTranslations)
    val translatedTags=remember(names){names.mapValues{it.value.chinese}}
    val sourceName=remember(post.source,names){translatedSource(post.source,names.values)}

    val uri=LocalUriHandler.current;var linkError by remember{mutableStateOf(false)}
    val playback by produceState<Pair<Boolean,String?>>(false to null,post.id,post.fileUrl){value=true to withContext(Dispatchers.IO){app.offlineUri(post)?.toString() ?: post.fileUrl}}
    val playbackUrl=playback.second
    var seek by remember(post.id){mutableStateOf<Pair<Long,Int>?>(null)}
    val activity=androidx.activity.compose.LocalActivity.current as? MainActivity
    DisposableEffect(activity){activity?.detailRotatable=true;activity?.browseOrientation();onDispose{activity?.detailRotatable=false;activity?.browseOrientation()}}
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter){
    val availableVideoHeight=(maxHeight-88.dp).coerceAtLeast(120.dp)
    Column(Modifier.widthIn(max=900.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(localSnapshot)Text(text(R.string.ui_library_snapshot_hint),style=MaterialTheme.typography.bodySmall)
        if(post.isVideo){if(playbackUrl!=null)VideoPanel(playbackUrl,settings,seekRequest=seek,onDurationChanged=onDuration,onNavigate=onNavigate,videoDimensions=if(post.width!=null && post.height!=null)post.width to post.height else null,downloadPost=post,maxInlineHeight=availableVideoHeight)else if(!playback.first)Box(Modifier.fillMaxWidth().aspectRatio(if((post.width ?: 0)>0 && (post.height ?: 0)>0)post.width!!.toFloat()/post.height!! else 16f/9f),contentAlignment=Alignment.Center){CircularProgressIndicator()}else Text(text(R.string.ui_media_unavailable))}
        else PostImage(post,Modifier.fillMaxWidth().height(320.dp),settings,metered,true)
        ThemedPanel {
        Row(Modifier.fillMaxWidth().height(48.dp).testTag("detail-actions"),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){ActionIcon(R.drawable.ic_previous,text(R.string.ui_previous_post),{onNavigate(-1)},Modifier.testTag("previous-post"),enabled=hasPrevious)}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){ActionIcon(R.drawable.ic_next,text(R.string.ui_next_post),{onNavigate(1)},Modifier.testTag("next-post"),enabled=hasNext)}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){VoteControl(post,app,onScore,login)}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){FavoriteControl(post,app)}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){ActionIcon(R.drawable.ic_share,text(R.string.ui_share_post),{
                linkError=runCatching{context.startActivity(postShareIntent(post))}.isFailure
            },Modifier.testTag("share-post"))}
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center){if(post.isVideo)VideoDownloadButton(post)else ActionIcon(R.drawable.ic_download,text(R.string.ui_download_video),{},enabled=false)}
        }
        }
        ThemedPanel(Modifier.fillMaxWidth().testTag("detail-information")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PostMetadata(post,settings.lightTheme,sourceName){url->linkError=runCatching{uri.openUri(url)}.isFailure}
                if (post.tags.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DetailTags(post.tags,settings.lightTheme,search,wiki,translatedTags)
                }
            }
        }
        if(linkError)Text(text(R.string.ui_no_browser_available))
        CommentsPanel(post,app,login){time->seek=time to ((seek?.second ?: 0)+1)}
    }}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun PostMetadata(post:Post,light:Boolean,translatedSource:String?=null,open:(String)->Unit){
    val context=LocalContext.current
    val fields=buildList{
        post.uploader?.let{add(text(R.string.ui_uploader) to it)}
        post.createdAt?.let{time->runCatching{DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.ofEpochSecond(time).atZone(ZoneId.systemDefault()))}.getOrNull()?.let{add(text(R.string.ui_uploaded) to it)}}
        if(post.width!=null && post.height!=null)add(text(R.string.ui_resolution) to "${post.width} × ${post.height}")
        post.fileExt?.let{add(text(R.string.ui_format) to it)}
        post.fileSize?.let{add(text(R.string.ui_file_size) to android.text.format.Formatter.formatFileSize(context,it))}
        post.rating?.let{add(text(R.string.ui_rating) to it)}
        post.status?.let{add(text(R.string.ui_status) to it)}
    }
    FlowRow(Modifier.fillMaxWidth().testTag("post-metadata"),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("${text(R.string.ui_post_id)} #${post.id}",style=MaterialTheme.typography.bodySmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.testTag("detail-post-id").clickable{open(post.pageUrl)})
        post.source?.takeIf{it.isNotBlank()}?.let{source->
            val url=PostParser.safeUrl(source)
            Text("${text(R.string.ui_source)}: ${translatedSource?.let{"$it\n"} ?: ""}$source",style=MaterialTheme.typography.bodySmall,
                color=if(url==null)MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                maxLines=2,overflow=TextOverflow.Ellipsis,
                modifier=Modifier.widthIn(max=280.dp).testTag("post-source").then(if(url==null)Modifier else Modifier.clickable{open(url)}))
        }
        Text(text(R.string.ui_score_value,post.score?.toString() ?: "?"),color=scoreColor(light),style=MaterialTheme.typography.bodySmall,modifier=Modifier.testTag("detail-score"))
        fields.forEach{(label,value)->SelectionContainer{Text("$label: $value",style=MaterialTheme.typography.bodySmall,modifier=Modifier.widthIn(max=280.dp))}}
    }
}
