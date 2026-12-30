package com.wordpalace.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 一级导航（2.4 改版）：首页 / 学习 / 阅读 / 文库 / 我的。
 * - 阅读（分级短文 + RSS）与个人文库（OCR / AI 整理笔记）从原来的隐藏入口提升为底部 Dock 一级 Tab
 * - 词典保留为独立页面（route "dict"），从首页「离线词典」快捷入口进入，Dock 仍显示
 */
enum class LeXueDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "首页", Icons.Filled.Home),
    STUDY("study", "学习", Icons.Filled.CheckCircle),
    READING("reading", "阅读", Icons.AutoMirrored.Filled.List),
    LIBRARY("library", "文库", Icons.Filled.Create),
    MINE("mine", "我的", Icons.Filled.Person),
}

/** 非底部 Tab 但保留 Dock 的独立页面路由 */
const val ROUTE_DICT = "dict"