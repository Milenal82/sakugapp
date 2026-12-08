// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import android.content.res.Configuration
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sakugapp.data.*
import com.sakugapp.ui.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

/** Short resource/interaction checks; no website writes, extended soak or unrelated suite. */
@RunWith(AndroidJUnit4::class)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerStabilityDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private class Owner:LifecycleOwner {val registry=LifecycleRegistry(this);override val lifecycle:Lifecycle get()=registry}
    private fun acknowledgeSystemFullscreenEducation(){
        val device=androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val button=androidx.test.uiautomator.By.pkg("com.android.systemui").text("Got it")
        // Android's first-use immersive instruction is a separate window, not app controls.
        // Acknowledge it through the normal system UI before testing actual video touches.
        device.wait(androidx.test.uiautomator.Until.findObject(button),4000)?.let{gotIt->
            assertTrue(device.hasObject(androidx.test.uiautomator.By.pkg("com.android.systemui").text("Viewing full screen")))
            gotIt.click()
            assertTrue(device.wait(androidx.test.uiautomator.Until.gone(button),5000))
        }
    }
    private fun tapVideo(shown:Boolean){
        // GestureDetector uses real event timestamps. Separate singles must not become a
        // synthetic double tap when Compose's animation clock is idle between actions.
        val bounds=ui.onNodeWithTag("video-gestures").fetchSemanticsNode().boundsInWindow
        androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            .click((bounds.left+bounds.width*.25f).toInt(),(bounds.top+bounds.height*.3f).toInt())
        // Allow native controller visibility animations to complete, well before its
        // five-second automatic timeout; this verifies the tap itself changed visibility.
        ui.waitUntil(2000){runCatching{ui.onNodeWithTag("more-controls").assertIsDisplayed()}.isSuccess==shown}
        Thread.sleep(android.view.ViewConfiguration.getDoubleTapTimeout()+50L);ui.waitForIdle()
    }
    private fun posts():List<Post>{val assets=InstrumentationRegistry.getInstrumentation().context.assets
        val types=assets.open("personal-tag-summary.json").bufferedReader().use{PostParser.tagSummary(it.readText())}
        return assets.open("library-real-posts.json").bufferedReader().use{PostParser.posts(it.readText(),types)}}
    @org.junit.Before fun selectPostsEntry(){enterPostsForLegacyTest(ui)}
    @Test fun fullscreenReusesPlayerPreservesPositionAndGesturesAcrossLifecycleAndVideoSwitches(){
        val context=ui.activity;val originalOrientation=context.resources.configuration.orientation;val assets=InstrumentationRegistry.getInstrumentation().context.assets
        val wide=File(context.cacheDir,"stability-wide.mp4");val tall=File(context.cacheDir,"stability-tall.mp4")
        assets.open("frame-index-vfr.mp4").use{input->wide.outputStream().use{input.copyTo(it)}}
        assets.open("portrait-pattern.mp4").use{input->tall.outputStream().use{input.copyTo(it)}}
        var url by mutableStateOf(wide.toURI().toString());var shown by mutableStateOf(true)
        lateinit var owner1:Owner;lateinit var owner2:Owner
        var owner by mutableStateOf<LifecycleOwner?>(null);var current:Player?=null;var creations=0
        ui.runOnUiThread{owner1=Owner();owner2=Owner();owner1.registry.currentState=Lifecycle.State.RESUMED;owner2.registry.currentState=Lifecycle.State.RESUMED;owner=owner1
            context.setContent{SakugappTheme(AppTheme.FRAME){Surface(Modifier.fillMaxSize().systemBarsPadding()){
                CompositionLocalProvider(LocalLifecycleOwner provides owner!!){
                    // The actual detail screen owns the vertical scroll; expanded tools follow it.
                    Column(Modifier.verticalScroll(rememberScrollState())){
                        if(shown)VideoPanel(url,onPlayerReady={current=it;creations++})
                    }
                }
            }}}
        }
        fun ready(){
            ui.waitUntil(20000){var value=false;ui.runOnUiThread{value=current?.playbackState==Player.STATE_READY};value}
            ui.waitUntil(20000){ui.onAllNodesWithContentDescription(context.getString(R.string.ui_video_frame_rendered)).fetchSemanticsNodes().isNotEmpty()}
        }
        try {
            ready();val first=current
            ui.runOnUiThread{current!!.seekTo(400);current!!.setPlaybackSpeed(1.5f)};ready()
            ui.runOnUiThread{owner1.registry.currentState=Lifecycle.State.STARTED;owner=owner2}
            ready();assertSame(first,current);assertEquals(1,creations)
            repeat(3){
                ui.runOnUiThread{current!!.pause();current!!.seekTo(400)};ready()
                ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick()
                ui.waitUntil(15000){ui.onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty() && context.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE}
                acknowledgeSystemFullscreenEducation()
                ui.onNodeWithTag("toggle-fullscreen").assertIsNotDisplayed()
                ui.onNodeWithTag("more-controls").assertIsNotDisplayed()
                assertSame(first,current);assertEquals(1,creations)
                ui.runOnUiThread{assertTrue(kotlin.math.abs(current!!.currentPosition-400)<=50)}
                if(it==0)UiEvidence.capture("stability-full-hidden.png")
                tapVideo(true);ui.onNodeWithTag("toggle-fullscreen").assertIsDisplayed()
                tapVideo(false);ui.onNodeWithTag("more-controls").assertIsNotDisplayed()
                ui.onNodeWithTag("video-gestures").performTouchInput{doubleClick(Offset(width*.25f,height*.3f))}
                Thread.sleep(400);ui.waitForIdle();ui.onNodeWithTag("more-controls").assertIsNotDisplayed()
                ui.runOnUiThread{current!!.pause();current!!.seekTo(400)};ready()
                tapVideo(true)
                // The expanded panel is deliberately retained across fullscreen round trips.
                if(ui.onAllNodesWithTag("advanced-controls").fetchSemanticsNodes().isEmpty())
                    ui.onNodeWithTag("more-controls").performClick()
                ui.onNodeWithTag("speed-1.5").performScrollTo().performClick().assertIsSelected()
                ui.onNodeWithTag("set-a").performScrollTo().performClick()
                ui.runOnUiThread{current!!.seekTo(1200)};ready()
                ui.onNodeWithTag("set-b").performScrollTo().performClick()
                ui.onNodeWithTag("ab-toggle").performScrollTo().assertIsEnabled().performClick().assertIsSelected()
                ui.onNodeWithTag("step--1").scrollIntoViewIfNeeded().assertIsDisplayed()
                if(it==0)UiEvidence.capture("stability-full-controls.png")
                // Enabling A-B deliberately seeks to A. Fullscreen exit must preserve that
                // current position, rather than incorrectly require the former B position.
                var positionBeforeExit=0L
                ui.runOnUiThread{positionBeforeExit=current!!.currentPosition}
                ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick()
                ui.waitUntil(15000){context.resources.configuration.orientation==originalOrientation}
                assertSame(first,current);assertEquals(1,creations)
                ui.runOnUiThread{assertEquals(1.5f,current!!.playbackParameters.speed,0f);assertTrue(kotlin.math.abs(current!!.currentPosition-positionBeforeExit)<=50)}
                ui.onNodeWithTag("ab-toggle").performScrollTo().assertIsSelected()
            }
            repeat(4){index->ui.runOnUiThread{url=if(index%2==0)tall.toURI().toString()else wide.toURI().toString()};ui.waitUntil(10000){creations==index+2};ready()}
            ui.runOnUiThread{url=tall.toURI().toString()};ui.waitUntil(10000){creations==6};ready()
            ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick()
            ui.waitUntil(15000){
                val bounds=ui.onNodeWithTag("video-gestures").fetchSemanticsNode().boundsInWindow
                val device=androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                context.resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT && bounds.height>bounds.width &&
                    device.displayHeight>device.displayWidth && kotlin.math.abs(bounds.width-device.displayWidth)<2
            }
            acknowledgeSystemFullscreenEducation()
            ui.onNodeWithTag("more-controls").assertIsNotDisplayed()
            tapVideo(true);ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick()
            ui.runOnUiThread{shown=false};ui.waitForIdle()
            ui.runOnUiThread{assertTrue((current as ExoPlayer).isReleased)}
        }catch(failure:Throwable){UiEvidence.capture("v130-player-failure.png");throw failure}
        finally{ui.runOnUiThread{shown=false};wide.delete();tall.delete()}
    }
    @Test fun zeroSpacingIsTightAndFolderTilesToggleIndependentMembershipsInBothThemes(){
        val post=posts().first();lateinit var app:AppViewModel
        ui.runOnUiThread{app=ViewModelProvider(ui.activity)[AppViewModel::class.java]}
        val folder=runBlocking{app.localLibrary.ready();app.localLibrary.createFolder("Stability test")}
        val previousSpacing=app.settings.value.tagVerticalSpacing
        runBlocking{app.preferences.number("tagVerticalSpacing",20f);assertEquals(20f,PreferencesStore(ui.activity).settings.first().tagVerticalSpacing,0f)}
        var gap by mutableFloatStateOf(0f);var light by mutableStateOf(false);var query=""
        ui.runOnUiThread{ui.activity.setContent{SakugappTheme(if (light) AppTheme.MIST else AppTheme.FRAME){Surface(Modifier.fillMaxSize().systemBarsPadding()){
            Column(Modifier.verticalScroll(rememberScrollState())){
                Box(Modifier.width(156.dp)){PostCard(post,AppSettings(theme = if (light) AppTheme.MIST else AppTheme.FRAME,tagVerticalSpacing=gap),false,false,{}, {query=it}, {}, {})}
                FavoriteControl(post,app)
            }
        }}}}
        try {
            val image=ui.onNodeWithTag("post-media-${post.id}").fetchSemanticsNode().boundsInRoot
            val zero=ui.onNodeWithTag("post-caption-${post.id}").fetchSemanticsNode().boundsInRoot.height
            ui.onNodeWithTag("tag-mokmok",useUnmergedTree=true).performClick();assertEquals("mokmok",query)
            UiEvidence.capture("stability-tags-zero.png")
            ui.runOnUiThread{gap=20f};ui.waitForIdle()
            assertTrue(ui.onNodeWithTag("post-caption-${post.id}").fetchSemanticsNode().boundsInRoot.height>zero+20)
            assertEquals(image,ui.onNodeWithTag("post-media-${post.id}").fetchSemanticsNode().boundsInRoot)
            UiEvidence.capture("stability-tags-twenty.png")
            for(value in listOf(false,true)){
                ui.runOnUiThread{light=value}
                ui.onNodeWithTag("favorite-action").performScrollTo().performClick()
                ui.onNodeWithTag("favorite-folder-1").performScrollTo().performClick()
                ui.waitUntil(10000){app.library.value.contains(post.id,1)}
                ui.onNodeWithTag("favorite-folder-$folder").performScrollTo().performClick()
                ui.waitUntil(10000){app.library.value.contains(post.id,folder)}
                ui.onNodeWithTag("favorite-folder-$folder").assertIsOn()
                UiEvidence.capture("stability-favorite-${if(value)"light"else"dark"}.png")
                ui.onNodeWithTag("favorite-folder-1").performScrollTo().performClick()
                ui.waitUntil(10000){!app.library.value.contains(post.id,1)}
                assertTrue(app.library.value.contains(post.id,folder))
                ui.onNodeWithTag("favorite-folder-$folder").performClick();ui.waitUntil(10000){!app.library.value.contains(post.id,folder)}
                ui.onNodeWithText(ui.activity.getString(R.string.ui_close),substring=false).performClick()
            }
        }finally{runBlocking{app.localLibrary.deleteFolder(folder);app.localLibrary.membership(post,1,false);app.preferences.number("tagVerticalSpacing",previousSpacing)}}
    }
}
