// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import com.sakugapp.data.AppTheme
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import com.sakugapp.data.AppSettings
import com.sakugapp.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class ProfessionalPlayerDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun actualLoopPinchPanDoubleTapAndSwipeRespectTransportControls(){
        val instrumentation=InstrumentationRegistry.getInstrumentation();val device=UiDevice.getInstance(instrumentation)
        val file=File(ui.activity.cacheDir,"professional-fixture.mp4")
        instrumentation.context.assets.open("frame-index-vfr.mp4").use{input->file.outputStream().use{input.copyTo(it)}}
        var player:Player?=null;val seeks=AtomicInteger();val directions=mutableListOf<Int>()
        fun matches(test:(Player)->Boolean):Boolean{var result=false;ui.runOnUiThread{player?.let{result=test(it)}};return result}
        fun host(view:View=ui.activity.window.decorView):VideoGestureHost?{
            if(view is VideoGestureHost)return view
            if(view is ViewGroup)for(i in 0 until view.childCount)host(view.getChildAt(i))?.let{return it}
            return null
        }
        try{
            ui.runOnUiThread{ui.activity.setContent{SakugappTheme(AppTheme.FRAME){Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState())){VideoPanel(file.toURI().toString(),AppSettings(),onPlayerReady={
                player=it;it.addListener(object:Player.Listener{
                    override fun onPositionDiscontinuity(old:Player.PositionInfo,new:Player.PositionInfo,reason:Int){if(reason==Player.DISCONTINUITY_REASON_SEEK)seeks.incrementAndGet()}
                })
            },onNavigate={directions+=it;false})}}}}
            ui.waitUntil(20000){matches{it.playbackState==Player.STATE_READY}}
            ui.onNodeWithText("Set A").assertDoesNotExist()
            ui.onNodeWithTag("more-controls").scrollIntoViewIfNeeded().performClick()
            ui.runOnUiThread{player!!.pause();player!!.seekTo(500)}
            ui.waitUntil(10000){matches{it.playbackState==Player.STATE_READY && it.currentPosition==500L}}
            ui.onNodeWithText("Set A",substring=false).performScrollTo().performClick()
            ui.runOnUiThread{player!!.seekTo(1200)}
            ui.waitUntil(10000){matches{it.playbackState==Player.STATE_READY && it.currentPosition==1200L}}
            ui.onNodeWithText("Set B",substring=false).performScrollTo().performClick()
            ui.onNodeWithTag("ab-toggle").performScrollTo().performClick()
            val beforeLoop=seeks.get()
            ui.runOnUiThread{player!!.seekTo(800);player!!.play()}
            ui.waitUntil(15000){seeks.get()>beforeLoop+1 && matches{it.currentPosition in 500..700}}
            ui.onNodeWithText("Disable A–B loop",substring=false).assertExists()
            ui.runOnUiThread{player!!.pause()}
            ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick();ui.waitForIdle();ui.onNodeWithTag("video-gestures").performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.25f,height*.3f))};Thread.sleep(400);ui.waitForIdle()
            // Wide videos now enter landscape automatically; verify both manual directions.
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
            ui.onNodeWithTag("rotate-video").performClick()
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT}
            ui.onNodeWithTag("rotate-video").performClick()
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
            ui.onNodeWithText("Disable A–B loop",substring=false).assertExists()
            ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick()
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT}
            ui.onNodeWithTag("ab-toggle").performScrollTo().performClick()
            ui.runOnUiThread{player!!.pause();player!!.seekTo(500)}
            ui.waitUntil(10000){matches{it.playbackState==Player.STATE_READY && it.currentPosition==500L}}
            ui.runOnUiThread{player!!.seekTo(0)}
            ui.onNodeWithTag("step-1").performScrollTo().performClick()
            ui.waitUntil(20000){ui.onNodeWithTag("frame-counter").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].any{it.text.startsWith("2·") || it.text.startsWith("2/")}}
            ui.onNodeWithTag("step--1").performScrollTo().performClick()
            ui.waitUntil(10000){ui.onNodeWithTag("frame-counter").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].any{it.text.startsWith("1·") || it.text.startsWith("1/")}}
            assertTrue(matches{!it.playWhenReady})
            ui.onNodeWithTag("more-controls").scrollIntoViewIfNeeded().performClick()
            val beforeDouble=seeks.get()
            ui.onNodeWithTag("video-gestures").performTouchInput{doubleClick(androidx.compose.ui.geometry.Offset(center.x,center.y*0.5f))}
            ui.waitUntil(5000){matches{it.playWhenReady}}
            Thread.sleep(350) // Separate two intentional double taps beyond Android's double-tap timeout.
            ui.onNodeWithTag("video-gestures").performTouchInput{advanceEventTime(400);doubleClick(androidx.compose.ui.geometry.Offset(center.x,center.y*0.5f))}
            ui.waitUntil(5000){matches{!it.playWhenReady}}
            assertEquals("Double tap must not seek",beforeDouble,seeks.get())
            // Drag the actual native scrubber: it must seek without switching posts.
            var barY=0f
            ui.runOnUiThread{host()!!.playerView.showController()}
            ui.waitForIdle()
            ui.runOnUiThread{
                val h=host()!!
                val bar=h.playerView.findViewById<View>(androidx.media3.ui.R.id.exo_progress)
                val barLocation=IntArray(2);val hostLocation=IntArray(2)
                bar.getLocationOnScreen(barLocation);h.getLocationOnScreen(hostLocation)
                barY=(barLocation[1]-hostLocation[1])+bar.height/2f
            }
            val beforeScrub=seeks.get()
            ui.onNodeWithTag("video-gestures").performTouchInput{swipe(start=androidx.compose.ui.geometry.Offset(center.x*0.6f,barY),end=androidx.compose.ui.geometry.Offset(center.x*1.4f,barY),durationMillis=400)}
            ui.waitUntil(5000){seeks.get()>beforeScrub}
            assertTrue(directions.isEmpty())
            // Pinch in the image above the transport bar, using real two-pointer MotionEvents.
            ui.onNodeWithTag("video-gestures").performTouchInput{
                val y=center.y*0.5f
                down(0,androidx.compose.ui.geometry.Offset(center.x*0.85f,y))
                down(1,androidx.compose.ui.geometry.Offset(center.x*1.15f,y))
                for(step in 1..12){val radius=center.x*(0.15f+step*0.04f);updatePointerTo(0,androidx.compose.ui.geometry.Offset(center.x-radius,y));updatePointerTo(1,androidx.compose.ui.geometry.Offset(center.x+radius,y));move(16)}
                up(0);up(1)
            }
            ui.waitUntil(10000){var zoom=1f;ui.runOnUiThread{zoom=host()!!.transform.scale};zoom>1.05f}
            ui.onNodeWithTag("video-gestures").performTouchInput{swipe(start=androidx.compose.ui.geometry.Offset(center.x*1.6f,center.y*0.5f),end=androidx.compose.ui.geometry.Offset(center.x*0.4f,center.y*0.5f),durationMillis=400)}
            ui.runOnUiThread{assertTrue(host()!!.transform.panX!=0f);assertTrue(directions.isEmpty())}
            ui.onNodeWithTag("more-controls").scrollIntoViewIfNeeded().performClick()
            ui.onNodeWithTag("reset-zoom").performScrollTo().performClick()
            ui.onNodeWithTag("more-controls").scrollIntoViewIfNeeded().performClick()
            ui.runOnUiThread{assertEquals(1f,host()!!.transform.scale,0.001f)}
            ui.onNodeWithTag("video-gestures").performTouchInput{swipe(start=androidx.compose.ui.geometry.Offset(center.x*1.6f,center.y*0.5f),end=androidx.compose.ui.geometry.Offset(center.x*0.4f,center.y*0.5f),durationMillis=400)}
            ui.waitUntil(5000){directions==listOf(1)}
            UiEvidence.capture("professional-controls.png")
        }finally{file.delete()}
    }
}
