// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp

import com.sakugapp.data.AppTheme
import android.content.res.Configuration
import android.content.pm.ActivityInfo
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
import androidx.test.uiautomator.UiDevice
import com.sakugapp.data.AppSettings
import com.sakugapp.ui.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class PlayerRotationDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun manualRotationWithSystemLockPreservesThePlayerPositionAndControls(){
        val instrumentation=InstrumentationRegistry.getInstrumentation();val device=UiDevice.getInstance(instrumentation)
        val oldLock=device.executeShellCommand("settings get system accelerometer_rotation").trim()
        val oldImmersive=device.executeShellCommand("settings get secure immersive_mode_confirmations").trim()
        val file=File(ui.activity.cacheDir,"rotation-fixture.mp4")
        instrumentation.context.assets.open("frame-index-vfr.mp4").use{input->file.outputStream().use{input.copyTo(it)}}
        val instances=AtomicInteger();var player:Player?=null
        fun playerMatches(predicate:(Player?)->Boolean):Boolean {
            var result=false;ui.runOnUiThread{result=predicate(player)};return result
        }
        val activity=ui.activity
        val initialOrientation=activity.requestedOrientation
        fun awaitStage(name:String,timeout:Long,condition:()->Boolean){
            println("Rotation stage: $name")
            try{ui.waitUntil(timeout){condition()}}
            catch(failure:Throwable){
                var diagnostic=""
                ui.runOnUiThread{diagnostic="stage=$name state=${player?.playbackState} error=${player?.playerError?.errorCodeName} orientation=${ui.activity.resources.configuration.orientation} requested=${ui.activity.requestedOrientation} initial=$initialOrientation sameActivity=${activity===ui.activity} instances=${instances.get()}"}
                throw AssertionError("Rotation stage failed: $diagnostic",failure)
            }
        }
        try {
            device.executeShellCommand("settings put system accelerometer_rotation 0")
            // Android's first-use immersive education is a separate System UI window.
            // Confirm it in the emulator fixture so the single Back targets the app.
            device.executeShellCommand("settings put secure immersive_mode_confirmations confirmed")
            // Establish the ordinary browsing policy before mounting this isolated player scene.
            if(activity.resources.configuration.smallestScreenWidthDp<600){
                ui.runOnUiThread{activity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT}
                awaitStage("initial portrait",15000){ui.activity.resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT}
            }
            val browseConfiguration=ui.activity.resources.configuration.orientation
            ui.runOnUiThread{activity.setContent{SakugappTheme(AppTheme.FRAME){Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState())){VideoPanel(file.toURI().toString(),AppSettings(),onPlayerReady={player=it;instances.incrementAndGet()})}}}}
            awaitStage("video ready",15000){playerMatches{it?.playbackState==Player.STATE_READY}}
            ui.onNodeWithTag("more-controls").scrollIntoViewIfNeeded().performClick()
            ui.onNodeWithTag("speed-1.5").performScrollTo().performClick()
            awaitStage("speed selected",5000){playerMatches{it?.playbackParameters?.speed==1.5f}}
            ui.onNodeWithTag("speed-1.5").assertIsSelected()
            ui.runOnUiThread{player!!.pause();player!!.seekTo(400)}
            awaitStage("seek paused video",5000){playerMatches{it!=null && it.currentPosition>=350}}
            val retained=player
            ui.onNodeWithTag("toggle-fullscreen").scrollIntoViewIfNeeded().performClick();ui.waitForIdle();ui.onNodeWithTag("video-gestures").performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.25f,height*.3f))};Thread.sleep(400);ui.waitForIdle()
            // Wide videos now enter landscape automatically; verify both manual directions.
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE}
            ui.onNodeWithTag("rotate-video").performClick()
            ui.waitUntil(15000){ui.activity.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT}
            ui.onNodeWithTag("rotate-video").performClick()
            awaitStage("manual landscape",15000){ui.activity.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE}
            ui.runOnUiThread{
                assertSame(retained,player);assertEquals(1,instances.get());assertFalse(player!!.playWhenReady)
                assertEquals(1.5f,player!!.playbackParameters.speed,0.001f);assertEquals(Player.REPEAT_MODE_ONE,player!!.repeatMode);assertEquals(0f,player!!.volume,0.001f)
                assertTrue(kotlin.math.abs(player!!.currentPosition-400)<=100)
            }
            ui.waitForIdle()
            ui.onNodeWithTag("toggle-fullscreen").assertIsDisplayed()
            println("Rotation active package before Back: ${device.currentPackageName}")
            if(device.currentPackageName!=activity.packageName){
                val hierarchy=java.io.ByteArrayOutputStream()
                device.dumpWindowHierarchy(hierarchy)
                throw AssertionError("Unexpected foreground window before Back: ${hierarchy.toString("UTF-8")}")
            }
            androidx.test.espresso.Espresso.pressBack()
            awaitStage("restore browse orientation",15000){ui.activity.resources.configuration.orientation==browseConfiguration}
            ui.onNodeWithTag("toggle-fullscreen").assertExists()
            assertSame(activity,ui.activity);assertEquals(1,instances.get())
            ui.runOnUiThread{
                assertFalse(player!!.playWhenReady)
                assertEquals(1.5f,player!!.playbackParameters.speed,0.001f)
                assertEquals(Player.REPEAT_MODE_ONE,player!!.repeatMode);assertEquals(0f,player!!.volume,0.001f)
                assertTrue(kotlin.math.abs(player!!.currentPosition-400)<=100)
            }
        }finally{
            device.executeShellCommand("settings put system accelerometer_rotation ${oldLock.toIntOrNull() ?: 1}")
            if(oldImmersive=="null")device.executeShellCommand("settings delete secure immersive_mode_confirmations")
            else if(oldImmersive.matches(Regex("[A-Za-z0-9_,.-]+")))device.executeShellCommand("settings put secure immersive_mode_confirmations $oldImmersive")
            file.delete()
        }
    }
}
