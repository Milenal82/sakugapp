// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.gson.Gson
import com.sakugapp.data.*
import com.sakugapp.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/** Real native screens/Media3 over legal local fixtures; never a live-account or network assertion. */
class ReleaseUiDeviceTest {
 @get:Rule val ui=createAndroidComposeRule<MainActivity>()
 private fun scene(postCount: Int = 8, requests: AtomicInteger = AtomicInteger()):Pair<FeedViewModel,AppViewModel>{
  val context=InstrumentationRegistry.getInstrumentation().context
  val video=File(ui.activity.cacheDir,"v130-quiz.mp4");context.assets.open("clip-gop.mp4").use{input->video.outputStream().use{input.copyTo(it)}}
  val base=PostParser.posts(context.assets.open("library-real-posts.json").bufferedReader().use{it.readText()}).first()
  val artists=listOf("artist_with_a_long_original_tag","artist_b","artist_c","artist_d")
  val posts=(1L..postCount.toLong()).map{base.copy(id=it,previewUrl=null,fileUrl=video.toURI().toString(),fileExt="mp4",tags=listOf(Tag(artists.first(),TagCategory.ARTIST),Tag("test_show",TagCategory.COPYRIGHT)))}
  val repo=object:PostRepository{
   override suspend fun page(query:String,page:Int): PostPage {
    requests.incrementAndGet()
    return PostPage(posts,posts.size)
   }
  }
  val types=artists.associateWith{TagCategory.ARTIST}+mapOf("test_show" to TagCategory.COPYRIGHT)
  lateinit var feed:FeedViewModel;lateinit var app:AppViewModel
  ui.runOnUiThread{feed=FeedViewModel(SavedStateHandle(),repo);app=AppViewModel(ui.activity.application,DiscoveryRepository(repo,{types}),QuizRepository(repo,{types},Random(3)),suggestionsOverride=object:SuggestionSource{override suspend fun suggestions(prefix:String)=emptyList<TagSuggestion>()});ui.activity.setContent{Sakugapp(feed,app)}}
  return feed to app
 }
 private fun bounded(tag:String){
  val root=ui.onRoot().fetchSemanticsNode().boundsInRoot
  val node=ui.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().fetchSemanticsNode().boundsInRoot
  assertTrue("$tag fits width",node.left>=root.left-1 && node.right<=root.right+1)
 }
 @Test fun threeThemesAndThreeFontSizesFitHomeAndProfile() = runBlocking<Unit> {
  val (_, app) = scene()
  val previous = app.settings.value
  val matrix = mutableListOf<Map<String, Any>>()
  try {
   for (theme in AppTheme.entries) for (scale in listOf(.75f, 1f, 1.25f)) {
    app.preferences.theme(theme)
    app.preferences.number("fontScale", scale)
    ui.waitUntil(10000) { app.settings.value.theme == theme && app.settings.value.fontScale == scale }
    ui.onNodeWithTag("nav-search_home").performClick()
    bounded("home-search-input")
    listOf("home-combined", "home-history", "home-browsing", "home-shows", "home-artists", "home-explore", "home-quiz").forEach(::bounded)
    if (scale == 1f) {
     ui.onNodeWithTag("home-search-input").performScrollTo()
     UiEvidence.capture("theme-home-${theme.id}.png")
    }
    ui.onNodeWithTag("nav-profile").performClick()
    bounded("profile-card")
    for (tag in listOf("change-avatar", "edit-nickname", "reset-avatar", "reset-nickname")) ui.onNodeWithTag(tag).assertExists()
    for (tag in listOf("profile-folders", "profile-favorites", "profile-account", "profile-blog", "profile-forum", "profile-settings")) bounded(tag)
    if (scale == 1f) {
     ui.onNodeWithTag("profile-card").performScrollTo()
     UiEvidence.capture("theme-profile-${theme.id}.png")
    }
    matrix += mapOf("theme" to theme.id, "font" to scale, "home_and_profile" to "passed")
   }
   val file = File(ui.activity.getExternalFilesDir(null), "ui-evidence/theme-layout-matrix.json")
   file.parentFile!!.mkdirs()
   file.writeText(Gson().toJson(matrix))
   val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
   device.executeShellCommand("cp ${file.path} /sdcard/Download/sakugapp-ui-evidence/theme-layout-matrix.json")
  } finally {
   app.preferences.number("fontScale", previous.fontScale)
   app.preferences.theme(previous.theme)
  }
 }
 @Test fun switchingThemeKeepsPostsQueryScrollAndRequests() {
  val requests = AtomicInteger()
  val (feed, app) = scene(postCount = 30, requests = requests)
  val previous = app.settings.value.theme
  val query = "test_show"
  val history = runBlocking { app.preferences.history.first() }
  val grid = ui.onNodeWithTag("post-grid")
  fun position() = grid.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
  try {
   ui.onNodeWithTag("home-search-input").performTextInput(query)
   ui.onNodeWithTag("home-submit").performClick()
   ui.waitUntil(15000) { feed.state.value.query == query && feed.state.value.posts.size == 30 && !feed.state.value.loading }
   grid.performScrollToIndex(12)
   val beforePosition = position()
   val beforeRequests = requests.get()
   val beforeFeed = feed.state.value
   for (theme in AppTheme.entries) {
    runBlocking { app.preferences.theme(theme) }
    ui.waitUntil(10000) { app.settings.value.theme == theme }
    ui.waitForIdle()
    assertEquals(beforeFeed, feed.state.value)
    assertEquals(beforePosition, position(), .01f)
    assertEquals(beforeRequests, requests.get())
   }
  } finally {
   runBlocking {
    app.preferences.theme(previous)
    if (query !in history) app.preferences.deleteHistory(query)
   }
  }
 }
 @Test fun groupedSearchKeepsDraftAndDatesWhileApplyRemainsVisible(){
  val(feed,_)=scene();ui.onNodeWithTag("home-combined").performScrollTo().performClick()
  val query="~tag1 ~tag2 -excluded score:>=3 date:2024-02-29...2024-03-01 order:score rating:safe"
  ui.onNodeWithTag("query-expression").performTextReplacement(query)
  ui.waitUntil(15000){dialogImeHeight()>0};ui.waitForIdle()
  ui.onNodeWithTag("sort-rating-toggle").performScrollTo().performClick().assertIsSelected()
  ui.onNodeWithTag("query-order-score").performScrollTo().assertIsSelected()
  ui.onNodeWithTag("query-rating-safe").performScrollTo().assertIsSelected()
  ui.onNodeWithTag("apply-combined-search").assertIsDisplayed();assertEquals("",feed.state.value.query)
  ui.onNodeWithTag("clear-date").performScrollTo().performClick()
  ui.onNodeWithTag("query-expression").performScrollTo().assertTextContains("~tag1 ~tag2 -excluded score:>=3 order:score rating:safe")
  ui.onNodeWithTag("query-expression").performClick()
  ui.waitUntil(15000){dialogImeHeight()>0};ui.waitForIdle()
  ui.onNodeWithTag("apply-combined-search").assertIsDisplayed()
  val native=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
  val button=native.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(ui.activity.getString(R.string.ui_apply_search))),10000)
  assertNotNull(button);assertTrue("Apply stays above the real IME",button!!.visibleBounds.bottom<=native.displayHeight-dialogImeHeight()+2)
  UiEvidence.capture("v130-search-groups.png")
  ui.onNodeWithTag("apply-combined-search").performClick()
  ui.waitUntil(10000){feed.searchMode.value && !feed.state.value.loading}
  assertEquals("~tag1 ~tag2 -excluded score:>=3 order:score rating:safe",feed.state.value.query)
  ui.onNodeWithTag("nav-posts").assertIsSelected()
 }
 @Test fun quizFourEqualAnswersPlayPauseAndReachRealComputedResults()=runBlocking<Unit>{
  val(_,app)=scene();app.preferences.quiz(QuizSettings(5));ui.waitUntil(10000){app.quizSettings.value.count==5}
  ui.onNodeWithTag("home-quiz").performScrollTo().performClick();ui.onNodeWithTag("start-quiz").performScrollTo().performClick()
  repeat(5){index->
   ui.waitUntil(30000){runCatching{ui.onNodeWithTag("quiz-option-0").assertIsEnabled()}.isSuccess}
   ui.onNodeWithTag("quiz-answers").performScrollTo()
   val cells=(0..3).map{ui.onNodeWithTag("quiz-option-$it").fetchSemanticsNode().boundsInRoot}
   assertEquals(cells[0].top,cells[1].top,1f);assertEquals(cells[2].top,cells[3].top,1f);assertTrue(cells[2].top>cells[0].top)
   cells.forEach{assertEquals(cells[0].width,it.width,1f);assertEquals(cells[0].height,it.height,1f)}
   if(index==0)UiEvidence.capture("v130-quiz-answers.png")
   ui.onNodeWithTag("quiz-option-0").performClick().assertIsNotEnabled()
   ui.onNodeWithTag("quiz-next").performScrollTo().performClick()
  }
  ui.onNodeWithTag("quiz-summary").assertIsDisplayed();UiEvidence.capture("v130-quiz-results.png")
  ui.onNodeWithText(ui.activity.getString(R.string.ui_quiz_restart)).performScrollTo().performClick()
  ui.waitUntil(30000){runCatching{ui.onNodeWithTag("quiz-option-0").assertIsEnabled()}.isSuccess}
  app.preferences.quiz(QuizSettings())
 }
}
