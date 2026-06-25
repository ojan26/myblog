package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.BlogPost
import com.example.ui.screens.ArticleReaderScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.MainDashboardScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.BlogViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val intentUrlFlow = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Capture starting URL from cold launch
        val startingUrl = intent?.getStringExtra("POST_URL")
        if (startingUrl != null) {
            intentUrlFlow.value = startingUrl
        }

        setContent {
            MyApplicationTheme {
                val viewModel: BlogViewModel = viewModel()
                val externalUrl by intentUrlFlow.collectAsState()

                BlogAppContainer(
                    viewModel = viewModel,
                    externalUrl = externalUrl,
                    onUrlConsumed = { intentUrlFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Capture URL from hot resume click
        val url = intent.getStringExtra("POST_URL")
        if (url != null) {
            intentUrlFlow.value = url
        }
    }
}

sealed class NavigationItem(val route: String, val title: String, val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector, val unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector) {
    object Beranda : NavigationItem("beranda", "Beranda", Icons.Default.Home, Icons.Outlined.Home)
    object Tersimpan : NavigationItem("tersimpan", "Tersimpan", Icons.Default.Bookmark, Icons.Outlined.BookmarkBorder)
    object Notifikasi : NavigationItem("notifikasi", "Notifikasi", Icons.Default.Notifications, Icons.Outlined.Notifications)
    object Info : NavigationItem("info", "Info", Icons.Default.Info, Icons.Outlined.Info)
}

@Composable
fun BlogAppContainer(
    viewModel: BlogViewModel,
    externalUrl: String?,
    onUrlConsumed: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NavigationItem.Beranda.route
    val posts by viewModel.rawPosts.collectAsState()
    var showInfoDialog by remember { mutableStateOf(false) }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = {
                Text(
                    text = "Apresiasi Developer",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Semoga aplikasi fasen.my.id ini semakin berkembang pesat, bebas dari bug yang meresahkan, dan masa depannya secerah layar HP saat brightness mentok kanan.\n\n" +
                                "semoga aplikasi ini sukses besar, biar Mas Fawzan selaku developer bisa segera kaya raya, pensiun dini dengan tenang jadi juragan tanah, dan tidak perlu lagi begadang sampai subuh cuma demi coding dan revisi.\n\n" +
                                "Maju terus zan !!",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Image(
                        painter = painterResource(id = R.drawable.img_qris),
                        contentDescription = "QRIS Sawer Fawzan",
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Sawer saya seihklasnya, belum ngopi loh ini",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aamiin! 🤲",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }

    // Listening for push notifications clicked
    LaunchedEffect(externalUrl, posts) {
        if (externalUrl != null && posts.isNotEmpty()) {
            val matchingPost = posts.find { it.url.contains(externalUrl) || externalUrl.contains(it.id) }
            if (matchingPost != null) {
                navController.navigate("reader/${matchingPost.id}") {
                    popUpTo(NavigationItem.Beranda.route) { saveState = true }
                    launchSingleTop = true
                }
                onUrlConsumed()
            }
        }
    }

    // Determine if we should show the bottom navigation bar (only on top-level screens)
    val isRootScreen = currentRoute == NavigationItem.Beranda.route ||
            currentRoute == NavigationItem.Tersimpan.route ||
            currentRoute == NavigationItem.Notifikasi.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            AnimatedVisibility(
                visible = isRootScreen,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                NavigationBar(
                    tonalElevation = 8.dp,
                    modifier = Modifier.testTag("app_bottom_bar")
                ) {
                    val items = listOf(
                        NavigationItem.Beranda,
                        NavigationItem.Tersimpan,
                        NavigationItem.Notifikasi,
                        NavigationItem.Info
                    )
                    items.forEach { item ->
                        val isSelected = currentRoute == item.route
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.title
                                )
                            },
                            label = { Text(item.title) },
                            selected = isSelected,
                            onClick = {
                                if (item == NavigationItem.Info) {
                                    showInfoDialog = true
                                } else if (currentRoute != item.route) {
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("nav_item_${item.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = NavigationItem.Beranda.route,
            modifier = Modifier.fillMaxSize()
        ) {
            // Dashboard Route
            composable(NavigationItem.Beranda.route) {
                MainDashboardScreen(
                    viewModel = viewModel,
                    onArticleClick = { post ->
                        navController.navigate("reader/${post.id}")
                    },
                    onNotificationTabClick = {
                        navController.navigate(NavigationItem.Notifikasi.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            // Bookmarks Route
            composable(NavigationItem.Tersimpan.route) {
                BookmarksScreen(
                    viewModel = viewModel,
                    onArticleClick = { post ->
                        navController.navigate("reader/${post.id}")
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            // Notifications Route
            composable(NavigationItem.Notifikasi.route) {
                NotificationCenterScreen(
                    viewModel = viewModel,
                    onNotificationClick = { url ->
                        val matchingPost = posts.find { it.url == url }
                        if (matchingPost != null) {
                            navController.navigate("reader/${matchingPost.id}")
                        } else {
                            // If not found in memory, just trigger sync and look for it
                            viewModel.syncPosts()
                        }
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }

            // Detail Reader Route
            composable(
                route = "reader/{postId}",
                arguments = listOf(navArgument("postId") { type = NavType.StringType })
            ) { backStackEntry ->
                val postId = backStackEntry.arguments?.getString("postId") ?: ""
                val post = if (postId.startsWith("static_")) {
                    val title = when (postId) {
                        "static_about" -> "About"
                        "static_privacy" -> "Kebijakan Privasi"
                        "static_terms" -> "Syarat dan Ketentuan"
                        "static_disclaimer" -> "Disclaimer"
                        "static_contact" -> "Contact"
                        else -> "Halaman"
                    }
                    val url = when (postId) {
                        "static_about" -> "https://fasen.my.id/p/about-me.html"
                        "static_privacy" -> "https://www.fasen.my.id/p/kebijakan-privasi.html"
                        "static_terms" -> "https://www.fasen.my.id/p/syarat-dan-ketentuan.html"
                        "static_disclaimer" -> "https://www.fasen.my.id/p/disclaimer.html"
                        "static_contact" -> "https://fasen.my.id/p/contact-form.html"
                        else -> "https://www.fasen.my.id"
                    }
                    BlogPost(
                        id = postId,
                        title = title,
                        content = "",
                        published = 0L,
                        url = url,
                        thumbnail = null,
                        authorName = "Alfan Fazan Jr.",
                        authorAvatar = null,
                        categories = emptyList(),
                        isBookmarked = false
                    )
                } else {
                    posts.find { it.id == postId }
                }
                if (post != null) {
                    ArticleReaderScreen(
                        post = post,
                        viewModel = viewModel,
                        onBackClick = { navController.popBackStack() },
                        onRelatedArticleClick = { relPost ->
                            // Replace current screen with the related article
                            navController.navigate("reader/${relPost.id}") {
                                popUpTo("reader/$postId") { inclusive = true }
                            }
                        }
                    )
                } else {
                    // Fallback backpress if not found
                    LaunchedEffect(Unit) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
