// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.sakugapp.R
import com.sakugapp.data.AppTheme
import com.sakugapp.data.LocalProfile

object AppRoutes {const val SEARCH="search_home";const val POSTS="posts";const val PROFILE="profile";val main=setOf(SEARCH,POSTS,PROFILE)}
private const val brandPrefix = "SAKUG"
private const val brandSuffix = "APP"

@Composable internal fun RowScope.BrandAndProfile(profile:LocalProfile,showProfile:Boolean,open:()->Unit){
    val theme = LocalAppTheme.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.testTag("brand-logo"), verticalAlignment = Alignment.CenterVertically) {
        Text(brandPrefix, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        val frame = theme == AppTheme.FRAME
        Text(brandSuffix, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (frame) colors.onPrimary else if (theme == AppTheme.CUT) colors.primary else colors.onSurface,
            modifier = if (frame) Modifier.background(colors.primary, MaterialTheme.shapes.extraSmall).padding(horizontal = 3.dp) else Modifier)
    }
    Spacer(Modifier.width(8.dp))
    if(showProfile)Row(Modifier.weight(1f).widthIn(max=140.dp).clickable(onClick=open).padding(vertical=4.dp).testTag("top-profile"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        LocalAvatar(profile,30);Text(profile.nickname ?: text(R.string.ui_local_user),style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f,false))
    }else Spacer(Modifier.weight(1f))
}
@Composable internal fun MainBottomBar(route:String,select:(String)->Unit){
    val theme = LocalAppTheme.current
    val colors = MaterialTheme.colorScheme
    val activeColor = if (theme == AppTheme.CUT) colors.secondary else colors.primary
    val activeIcon = if (theme == AppTheme.CUT) colors.onSecondary else colors.onPrimary
    Column(Modifier.navigationBarsPadding().testTag("main-bottom-nav")) {
        HorizontalDivider(color = colors.outlineVariant)
        NavigationBar(
            modifier = Modifier.height(71.dp), windowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (theme == AppTheme.MIST) colors.background else colors.surface,
        ) {
            val destinations = listOf(
                Triple(AppRoutes.SEARCH, R.drawable.ic_search, R.string.ui_search),
                Triple(AppRoutes.POSTS, R.drawable.ic_book, R.string.ui_posts),
                Triple(AppRoutes.PROFILE, R.drawable.ic_profile, R.string.ui_profile),
            )
            destinations.forEach { (target, icon, label) ->
                val selected = route == target
                NavigationBarItem(
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = activeColor, selectedTextColor = activeColor, indicatorColor = Color.Transparent,
                    ),
                    selected = selected, onClick = { select(target) },
                    icon = {
                        Box(Modifier.size(width = 56.dp, height = 32.dp), contentAlignment = Alignment.Center) {
                            if (selected && theme == AppTheme.MIST) {
                                Box(Modifier.align(Alignment.BottomCenter).size(width = 14.dp, height = 2.dp).background(activeColor))
                            } else if (selected) {
                                Box(Modifier.matchParentSize().background(activeColor, MaterialTheme.shapes.small))
                            }
                            Icon(painterResource(icon), null, Modifier.size(24.dp),
                                tint = if (selected && theme != AppTheme.MIST) activeIcon else LocalContentColor.current)
                        }
                    },
                    label = { Text(text(label), maxLines = 1) },
                    modifier = Modifier.testTag("nav-$target"),
                )
            }
        }
    }
}
