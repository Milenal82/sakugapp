// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import com.sakugapp.data.AppTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.sakugapp.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** Public read-only test: five real API batches, small-screen density, scroll chrome and state restoration. */
@RunWith(AndroidJUnit4::class)
class PublicPaginationTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @org.junit.Before fun selectPostsEntry(){enterPostsForLegacyTest(ui)}
    @Test fun fiveBatchesDensityAndDetailReturnKeepRealPostsAndScrollState(){
        val device=UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        lateinit var feed:FeedViewModel;lateinit var app:AppViewModel
        ui.runOnUiThread{feed=ViewModelProvider(ui.activity)[FeedViewModel::class.java];app=ViewModelProvider(ui.activity)[AppViewModel::class.java]}
        try {
            ui.runOnUiThread{app.theme(AppTheme.FRAME)}
            ui.waitUntil(10000){app.settings.value.theme == AppTheme.FRAME}
            device.executeShellCommand("wm size 720x1280");device.executeShellCommand("wm density 320")
            ui.waitUntil(20000){ui.activity.resources.configuration.screenWidthDp in 340..380}
            ui.waitUntil(90000){feed.state.value.posts.size>=60 && !feed.state.value.loading}
            repeat(4){
                val before=feed.state.value.nextPage
                ui.onNodeWithTag("post-grid").performScrollToIndex(feed.state.value.posts.size-2)
                ui.waitUntil(90000){feed.state.value.nextPage>before && !feed.state.value.loading}
                assertNull(feed.state.value.error)
            }
            val ids=feed.state.value.posts.map{it.id}
            assertTrue(ids.size>=300);assertEquals(ids.size,ids.distinct().size)
            println("Public pagination: ${ids.size} unique posts, next page ${feed.state.value.nextPage}")
            for(columns in listOf(1,2,3,4,6)){
                ui.onNodeWithTag("post-grid").performScrollToIndex(0)
                ui.waitUntil(10000){ui.onAllNodesWithTag("grid-columns").fetchSemanticsNodes().isNotEmpty()}
                ui.onNodeWithTag("grid-columns").performClick()
                ui.onNodeWithText(ui.activity.getString(R.string.ui_columns_count,columns),substring=false).performClick()
                ui.waitUntil(10000){app.settings.value.columns==columns}
                ui.onNodeWithTag("post-score-${ids.first()}",useUnmergedTree=true).assertIsDisplayed()
            }
            // Persistence emits before the collected Compose tree is redrawn.
            ui.onNodeWithTag("grid-columns").performClick()
            ui.onNodeWithText(ui.activity.getString(R.string.ui_columns_count,4),substring=false).performClick()
            ui.waitUntil(10000){app.settings.value.columns==4}
            val compactScore=feed.state.value.posts.first().score?.toString() ?: "?"
            ui.waitUntil(10000){ui.onAllNodes(hasTestTag("post-score-${ids.first()}") and hasText(compactScore,substring=false),useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
            val layout=mutableListOf<TextLayoutResult>()
            ui.onNodeWithTag("post-score-${ids.first()}",useUnmergedTree=true).performSemanticsAction(SemanticsActions.GetTextLayoutResult){it(layout)}
            assertEquals("Dense grid Score stays on one line",1,layout.single().lineCount)
            val measured=layout.single()
            // Verify the actual visible glyphs, including the last digit, rather than paragraph-wide metrics.
            assertFalse("Dense grid Score must not be ellipsized",measured.isLineEllipsized(0))
            assertEquals(compactScore.length,measured.getLineEnd(0,visibleEnd=true))
            for(index in compactScore.indices){
                val glyph=measured.getBoundingBox(index)
                assertTrue("Score glyph $index is inside ${measured.size}: $glyph",glyph.left>=-1f && glyph.right<=measured.size.width+1f)
            }
            println("Dense score text=$compactScore, size=${measured.size}, lastGlyph=${measured.getBoundingBox(compactScore.lastIndex)}, ellipsized=${measured.isLineEllipsized(0)}")
            assertEquals(scoreColor(false),layout.single().layoutInput.style.color)
            assertTrue(layout.single().layoutInput.style.fontSize.value>=11f)
            ui.activityRule.scenario.recreate()
            val persistedLabel=ui.activity.getString(R.string.ui_grid_selection,4)
            ui.waitUntil(10000){ui.onAllNodesWithContentDescription(persistedLabel).fetchSemanticsNodes().isNotEmpty()}
            ui.onNodeWithTag("grid-columns").assertContentDescriptionEquals(persistedLabel)
            ui.onNodeWithTag("post-grid").performScrollToIndex(32)
            ui.onNodeWithTag("post-grid").performTouchInput{swipeUp(durationMillis=400)}
            ui.waitForIdle();ui.onNodeWithTag("search-entry").assertIsNotDisplayed()
            ui.onNodeWithTag("post-grid").performTouchInput{swipeDown(durationMillis=400)}
            ui.waitForIdle();ui.onNodeWithTag("search-entry").assertIsDisplayed()
            ui.onNodeWithTag("post-grid").performScrollToIndex(0)
            ui.onNodeWithTag("search-entry").performClick()
            ui.onNodeWithTag("search-history-toggle").performScrollTo().performClick()
            ui.onNodeWithTag("search-history").assertIsDisplayed()
            ui.onNodeWithTag("search-history-toggle").performScrollTo().performClick()
            ui.onNodeWithTag("search-history").assertDoesNotExist()
            ui.onNodeWithTag("collapse-search").performClick()
            ui.onNodeWithTag("post-grid").performScrollToIndex(32)
            // Pick a real, fully visible thumbnail below the overlay rather than assuming row heights.
            fun visibleThumbnails():List<androidx.compose.ui.semantics.SemanticsNode>{
                val divider=ui.onNodeWithTag("search-divider").fetchSemanticsNode().boundsInRoot.bottom
                val bottom=ui.onNodeWithTag("post-grid").fetchSemanticsNode().boundsInRoot.bottom
                return ui.onAllNodesWithContentDescription("Post ",substring=true).fetchSemanticsNodes()
                    .filter{node->node.boundsInRoot.top>divider && node.boundsInRoot.bottom<bottom && node.config[SemanticsProperties.ContentDescription].firstOrNull{it.startsWith("Post ")}?.substringAfter(' ')?.toLongOrNull()?.let{id->feed.state.value.posts.firstOrNull{it.id==id}?.isVideo}==true}
            }
            ui.waitUntil(30000){visibleThumbnails().isNotEmpty()}
            val description=visibleThumbnails().first().config[SemanticsProperties.ContentDescription].first{it.startsWith("Post ")}
            val anchor=feed.state.value.posts.first{it.id==description.substringAfter(' ').toLong()}
            ui.onNodeWithContentDescription(description).performClick()
            ui.onNodeWithTag("detail-post-id").performScrollTo().assertIsDisplayed()
            val next=checkNotNull(feed.adjacent(1))
            assertNotNull("Five batches provide a real adjacent result",next)
            ui.waitUntil(15000){ui.onAllNodesWithTag("video-gestures",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
            ui.onNodeWithTag("video-gestures",useUnmergedTree=true).performScrollTo().performTouchInput{swipeLeft(durationMillis=400)}
            assertEquals("Edge gestures must not change posts",anchor.id,feed.selected.value!!.id)
            ui.onNodeWithTag("video-gestures",useUnmergedTree=true).performTouchInput{swipe(start=androidx.compose.ui.geometry.Offset(center.x*1.6f,center.y),end=androidx.compose.ui.geometry.Offset(center.x*0.4f,center.y),durationMillis=400)}
            try{ui.waitUntil(15000){feed.selected.value?.id==next.id && ui.onAllNodes(hasTestTag("detail-post-id") and hasText("#${next.id}",substring=true)).fetchSemanticsNodes().isNotEmpty()}}
            catch(failure:Throwable){
                val diagnostics=mutableListOf<String>()
                fun scan(view:android.view.View){if(view is VideoGestureHost)diagnostics+=view.lastGestureSummary;if(view is android.view.ViewGroup)for(i in 0 until view.childCount)scan(view.getChildAt(i))}
                ui.runOnUiThread{scan(ui.activity.window.decorView)}
                throw AssertionError("Post swipe selected=${feed.selected.value?.id}, expected=${next.id}, gestures=$diagnostics",failure)
            }
            ui.onNodeWithTag("detail-post-id").performScrollTo().assertIsDisplayed()
            assertEquals(next.id,feed.selected.value!!.id)
            ui.onNodeWithTag("previous-post").performScrollTo().performClick()
            ui.waitUntil(10000){feed.selected.value?.id==anchor.id}
            ui.onNodeWithTag("next-post").performScrollTo().performClick()
            ui.waitUntil(10000){feed.selected.value?.id==next.id}

            device.pressBack()
            ui.onNodeWithContentDescription("Post ${anchor.id}").assertExists()
            assertTrue(feed.state.value.nextPage>=6);assertEquals(ids,feed.state.value.posts.take(ids.size).map{it.id})
            UiEvidence.capture("phone-post-grid.png")
            device.executeShellCommand("wm size 1920x1200");device.executeShellCommand("wm density 160")
            ui.waitUntil(20000){ui.activity.resources.configuration.smallestScreenWidthDp>=600}
            ui.onNodeWithTag("post-grid").performScrollToIndex(0)
            for(columns in listOf(8,12)){
                ui.onNodeWithTag("grid-columns").performClick()
                ui.onNodeWithText(ui.activity.getString(R.string.ui_columns_count,columns),substring=false).performClick()
                ui.waitUntil(10000){app.settings.value.columns==columns}
                val bounds=ui.onNodeWithTag("post-media-${ids.first()}").fetchSemanticsNode().boundsInRoot
                val full=ui.onNodeWithTag("post-grid").fetchSemanticsNode().boundsInRoot
                assertTrue(bounds.width<=full.width/columns+2f)
                ui.onNodeWithTag("post-score-${ids.first()}",useUnmergedTree=true).assertIsDisplayed()
            }
            UiEvidence.capture("tablet-12-columns.png")

        }finally{
            ui.runOnUiThread{app.columns(2)}
            ui.waitUntil(10000){app.settings.value.columns==2}
            device.executeShellCommand("wm size reset");device.executeShellCommand("wm density reset")
        }
    }
}
