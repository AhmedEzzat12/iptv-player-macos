package app.tuner.tv.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import app.tuner.tv.R

/** The tab bar's sections, in order. Search and Settings show as icons, Settings apart at the end. */
enum class Section(@StringRes val title: Int, val icon: ImageVector) {
    Search(R.string.nav_search, Icons.Rounded.Search),
    Home(R.string.nav_home, Icons.Rounded.Home),
    Live(R.string.nav_live, Icons.Rounded.LiveTv),
    Movies(R.string.nav_movies, Icons.Rounded.Movie),
    Shows(R.string.nav_shows, Icons.Rounded.Tv),
    Favorites(R.string.nav_favorites, Icons.Rounded.Favorite),
    Settings(R.string.nav_settings, Icons.Rounded.Settings);

    companion object {
        /** Selected on launch (resume-last-channel arrives with live TV in phase 5). */
        val launch = Home
    }
}
