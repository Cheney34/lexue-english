package com.wordpalace.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector

/** 一级导航（2.0 原生版）：首页 / 学习 / 词典 / 我的 */
enum class LeXueDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "首页", Icons.Filled.Home),
    STUDY("study", "学习", Icons.AutoMirrored.Filled.List),
    DICT("dict", "词典", Icons.Filled.Search),
    MINE("mine", "我的", Icons.Filled.Person),
}
