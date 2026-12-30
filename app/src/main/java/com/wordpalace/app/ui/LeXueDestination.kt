package com.wordpalace.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

/** 一级导航：首页 / 学习 / 知识库 / 我的（PRD §5 信息架构） */
enum class LeXueDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "首页", Icons.Filled.Home),
    STUDY("study", "学习", Icons.AutoMirrored.Filled.List),
    KNOWLEDGE("knowledge", "知识库", Icons.Filled.Create),
    MINE("mine", "我的", Icons.Filled.Person),
}
