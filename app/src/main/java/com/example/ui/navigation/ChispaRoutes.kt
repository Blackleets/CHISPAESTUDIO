package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import kotlinx.serialization.Serializable

@Serializable
data object RouteParaTi

@Serializable
data object RoutePopular

@Serializable
data object RouteNovedades

@Serializable
data object RouteMiEspacio

@Serializable
data object RouteSearch

@Serializable
data class RouteSeriesDetail(val seriesId: String)

@Serializable
data class RoutePlayer(val seriesId: String, val episodeNumber: Long)

@Serializable
data object RouteAdmin

@Serializable
data object RouteAuth

enum class ChispaTab(
    val label: String,
    @StringRes val labelRes: Int,
    val testTag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PARA_TI("Para ti", R.string.tab_para_ti, "tab_para_ti", Icons.Filled.Explore, Icons.Outlined.Explore),
    POPULAR("Popular", R.string.tab_popular, "tab_popular", Icons.Filled.LocalFireDepartment, Icons.Outlined.LocalFireDepartment),
    NOVEDADES("Novedades", R.string.tab_novedades, "tab_novedades", Icons.Filled.NewReleases, Icons.Outlined.NewReleases),
    MI_ESPACIO("Mi espacio", R.string.tab_mi_espacio, "tab_mi_espacio", Icons.Filled.Person, Icons.Outlined.Person)
}
