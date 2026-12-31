package com.example.ui.screens.student

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayLesson
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccessControlHelpers
import com.example.data.AppConfig
import com.example.data.BannerItem
import com.example.data.BookItem
import com.example.data.CategoryItem
import com.example.data.ContinueLearningBuilder
import com.example.data.ContinueLearningItem
import com.example.data.Course
import com.example.data.CourseCardHelpers
import com.example.data.Enrollment
import com.example.data.HomeCustomizationConfig
import com.example.data.HomepageSection
import com.example.data.NoteItem
import com.example.data.NoteTypes
import com.example.data.QuizItem
import com.example.data.QuizResult
import com.example.data.ReadingState
import com.example.data.SectionTypes
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.parseHexColor
import com.example.util.UrlUtils
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    appConfig: AppConfig,
    homeConfig: HomeCustomizationConfig = HomeCustomizationConfig(),
    studentName: String,
    profilePhotoUrl: String = "",
    unreadNotifications: Int,
    banners: List<BannerItem>,
    sections: List<HomepageSection>,
    categories: List<CategoryItem>,
    courses: List<Course>,
    enrollments: List<Enrollment>,
    books: List<BookItem>,
    notes: List<NoteItem>,
    quizzes: List<QuizItem>,
    readingStates: Map<String, ReadingState> = emptyMap(),
    quizResults: List<QuizResult> = emptyList(),
    onOpenNotifications: () -> Unit,
    onOpenProfileTab: () -> Unit = {},
    onOpenCoursesTab: () -> Unit,
    onOpenLibraryTab: (String?) -> Unit,
    onOpenCourse: (Course) -> Unit,
    onOpenBook: (BookItem) -> Unit,
    onOpenNotes: () -> Unit,
    onOpenNote: (NoteItem) -> Unit,
    onOpenQuizzes: () -> Unit,
    onOpenQuiz: (QuizItem) -> Unit,
    onOpenDailyQuiz: () -> Unit = onOpenQuizzes,
    onOpenAcademicSection: (HomepageSection) -> Unit = {},
    combos: List<com.example.data.ComboOffer> = emptyList(),
    onOpenCombo: (com.example.data.ComboOffer) -> Unit = {},
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var showSearchFilters by remember { mutableStateOf(false) }
    var activeSearchFilter by remember { mutableStateOf("all") } // "all", "courses", "books", "notes", "mcq"

    val voiceSearchAvailable = remember(context) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.resolveActivity(context.packageManager) != null
    }
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                searchQuery = spoken
            }
        }
    }

    val academicSections = remember(sections) {
        sections.filter {
            it.sectionType == SectionTypes.ACADEMIC_GROUP && it.visible && it.status != "draft"
        }.sortedBy { it.orderIndex }
    }

    val effectiveSections = remember(sections) {
        val raw = if (sections.isNotEmpty()) {
            sections.filter {
                it.visible && it.status != "draft" &&
                    it.sectionType != SectionTypes.ACADEMIC_GROUP &&
                    it.sectionType != SectionTypes.CONTINUE_LEARNING
            }.sortedBy { it.orderIndex }
        } else {
            listOf(
                HomepageSection(id = "d1", title = "Featured Categories", sectionType = SectionTypes.FEATURED_CATEGORIES, orderIndex = 0),
                HomepageSection(id = "d3", title = "Popular Courses", sectionType = SectionTypes.POPULAR_COURSES, orderIndex = 1),
                HomepageSection(id = "d4", title = "Free Courses", sectionType = SectionTypes.FREE_COURSES, orderIndex = 2),
                HomepageSection(id = "d5", title = "Premium Courses", sectionType = SectionTypes.PREMIUM_COURSES, orderIndex = 3),
                HomepageSection(id = "d6", title = "Digital Library", sectionType = SectionTypes.DIGITAL_LIBRARY, orderIndex = 4),
                HomepageSection(id = "d7", title = "Latest Notes", sectionType = SectionTypes.LATEST_NOTES, orderIndex = 5),
                HomepageSection(id = "d8", title = "MCQ", sectionType = SectionTypes.MCQ_QUIZ, orderIndex = 6),
            )
        }
        raw
    }

    val continueItems = remember(courses, enrollments, books, readingStates, quizzes, quizResults) {
        ContinueLearningBuilder.buildItems(
            courses = courses,
            enrollments = enrollments,
            books = books,
            readingStates = readingStates,
            quizzes = quizzes,
            quizResults = quizResults,
            maxItems = 6,
        )
    }

    val filteredCourses = remember(courses, searchQuery) {
        if (searchQuery.isBlank()) courses
        else courses.filter {
            it.title.contains(searchQuery, true) ||
                it.instructor.contains(searchQuery, true) ||
                it.category.contains(searchQuery, true)
        }
    }
    val filteredBooks = remember(books, searchQuery) {
        if (searchQuery.isBlank()) books
        else books.filter {
            it.title.contains(searchQuery, true) ||
                it.author.contains(searchQuery, true) ||
                it.category.contains(searchQuery, true)
        }
    }
    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) notes
        else notes.filter {
            it.title.contains(searchQuery, true) ||
                it.subject.contains(searchQuery, true) ||
                it.chapter.contains(searchQuery, true)
        }
    }
    val filteredQuizzes = remember(quizzes, searchQuery) {
        if (searchQuery.isBlank()) quizzes
        else quizzes.filter {
            it.title.contains(searchQuery, true) ||
                it.subject.contains(searchQuery, true)
        }
    }

    val greetingText = remember(homeConfig.greetingTemplate, studentName) {
        AccessControlHelpers.formatGreeting(homeConfig.greetingTemplate, studentName)
    }
    val greetingColor = parseHexColor(homeConfig.greetingColorHex, MaterialTheme.colorScheme.onBackground)
    val subtitleColor = parseHexColor(homeConfig.subtitleColorHex, MaterialTheme.colorScheme.onSurfaceVariant)
    val searchBgColor = parseHexColor(homeConfig.searchBgColorHex, MaterialTheme.colorScheme.surface)
    val searchIconColor = parseHexColor(homeConfig.searchIconColorHex, MaterialTheme.colorScheme.primary)
    val avatarSize = homeConfig.avatarSizeDp.coerceIn(28L, 48L).toInt().dp
    val searchHeight = homeConfig.searchHeightDp.coerceIn(42L, 58L).toInt().dp

    val visibleQuickActions = remember(homeConfig, quizzes.size) {
        homeConfig.quickActionsOrdered().filter { action ->
            if (!action.enabled) return@filter false
            if (action.id == "daily_quiz" && quizzes.isEmpty()) return@filter false
            true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header, Personalized Greeting & Search Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.background,
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (appConfig.logoUrl.startsWith("http")) {
                            EdAsyncImage(
                                imageUrl = appConfig.logoUrl,
                                fallbackRes = R.drawable.ic_ed_academy_mark,
                                contentDescription = appConfig.appName,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(38.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = appConfig.appName,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = appConfig.appName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = appConfig.headerText.ifBlank { "Edu Library" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotifications > 0) {
                                        Badge { Text(unreadNotifications.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Notifications",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                        if (homeConfig.showAvatar) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenProfileTab)
                                    .testTag("home_profile_avatar"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (UrlUtils.isHttpUrl(profilePhotoUrl)) {
                                    EdAsyncImage(
                                        imageUrl = profilePhotoUrl,
                                        fallbackRes = R.drawable.ic_ed_academy_mark,
                                        contentDescription = "Profile",
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(avatarSize)
                                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                                    )
                                } else {
                                    val initial = studentName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
                                    Box(
                                        modifier = Modifier
                                            .size(avatarSize)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = initial,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = greetingText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = homeConfig.greetingFontSizeSp.coerceIn(16L, 30L).toInt().sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = greetingColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_greeting_title"),
                )
                if (homeConfig.greetingSubtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = homeConfig.greetingSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_greeting_subtitle"),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = searchBgColor,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = searchHeight),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = searchIconColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = homeConfig.searchPlaceholder.ifBlank { "Search courses, books, notes, MCQ..." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(searchIconColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                                    .testTag("home_search_input"),
                            )
                        }
                        if (searchQuery.isNotBlank()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("home_search_clear"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else if (homeConfig.searchIconMode == "voice" && voiceSearchAvailable) {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search...")
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                },
                                modifier = Modifier.testTag("home_search_voice_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Voice search",
                                    tint = searchIconColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { showSearchFilters = !showSearchFilters },
                                modifier = Modifier.testTag("home_search_filter_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Filter search",
                                    tint = if (showSearchFilters) MaterialTheme.colorScheme.primary else searchIconColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                if (showSearchFilters) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val filters = listOf(
                            "all" to "All",
                            "courses" to "Courses",
                            "books" to "Books",
                            "notes" to "Notes",
                            "mcq" to "MCQ",
                        )
                        items(filters) { (key, label) ->
                            FilterChip(
                                selected = activeSearchFilter == key,
                                onClick = { activeSearchFilter = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("home_filter_$key"),
                            )
                        }
                    }
                }
            }
        }

        // Pastel Quick Action Shortcuts
        if (visibleQuickActions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    visibleQuickActions.forEach { action ->
                        val iconVec = when (action.id) {
                            "notes" -> Icons.Rounded.Description
                            "mcq" -> Icons.Rounded.Quiz
                            "library" -> Icons.Rounded.MenuBook
                            else -> Icons.Rounded.Timer
                        }
                        val bg = parseHexColor(action.bgColorHex, MaterialTheme.colorScheme.primaryContainer)
                        val iconTint = parseHexColor(action.iconColorHex, MaterialTheme.colorScheme.primary)
                        val textTint = parseHexColor(action.textColorHex, MaterialTheme.colorScheme.onSurface)
                        val onClick: () -> Unit = when (action.id) {
                            "notes" -> onOpenNotes
                            "mcq" -> onOpenQuizzes
                            "library" -> { { onOpenLibraryTab(null) } }
                            else -> onOpenDailyQuiz
                        }
                        QuickActionTile(
                            title = action.label,
                            icon = iconVec,
                            bgColor = bg,
                            iconColor = iconTint,
                            textColor = textTint,
                            onClick = onClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_${action.id}"),
                        )
                    }
                }
            }
        }

        // Auto-sliding Banner Carousel (clean image by default, customizable CTA)
        item {
            BannerSlider(
                banners = banners,
                autoSlide = appConfig.bannerAutoSlide,
                slideSeconds = appConfig.bannerSlideSeconds,
                onBannerAction = { dest ->
                    when (dest.lowercase()) {
                        "library" -> onOpenLibraryTab(null)
                        "notes" -> onOpenNotes()
                        "quizzes" -> onOpenQuizzes()
                        else -> onOpenCoursesTab()
                    }
                },
            )
        }

        // Continue Learning Section immediately below Hero Banner
        if (homeConfig.continueEnabled && (continueItems.isNotEmpty() || homeConfig.continueShowEmptyState)) {
            item {
                ContinueLearningSection(
                    config = homeConfig,
                    items = continueItems,
                    onResumeItem = { item ->
                        when {
                            item.course != null -> onOpenCourse(item.course)
                            item.book != null -> onOpenBook(item.book)
                            item.quiz != null -> onOpenQuiz(item.quiz)
                            item.contentType == "mcq" -> onOpenQuizzes()
                        }
                    },
                    onBrowseCourses = onOpenCoursesTab,
                )
            }
        }

        // Dynamic Academic Sections directly below Continue Learning
        if (academicSections.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(academicSections, key = { "acad_${it.id}" }) { section ->
                        Surface(
                            onClick = { onOpenAcademicSection(section) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("academic_section_${section.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                if (section.description.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = section.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Combo Offers Shelf (shown only when active combos have showOnHome enabled)
        val homeCombos = combos.filter { it.status == "active" && it.showOnHome }
        if ((activeSearchFilter == "all" || activeSearchFilter == "courses") && homeCombos.isNotEmpty()) {
            item {
                ComboOffersShelf(
                    combos = homeCombos,
                    onOpenCombo = onOpenCombo,
                )
            }
        }

        // Render any Academic Group sections that have courses explicitly assigned (deduplicated)
        if (activeSearchFilter == "all" || activeSearchFilter == "courses") {
            items(academicSections, key = { "acadshelf_${it.id}" }) { acadSec ->
                val assigned = com.example.data.FeatureHelpers.coursesForSection(filteredCourses, acadSec.id)
                if (assigned.isNotEmpty()) {
                    CourseShelf(
                        section = acadSec,
                        items = assigned,
                        homeConfig = homeConfig,
                        onSeeAll = { onOpenAcademicSection(acadSec) },
                        onOpenCourse = onOpenCourse,
                    )
                }
            }
        }

        // Dynamic Admin-Controlled Homepage Sections
        items(effectiveSections, key = { it.id }) { section ->
            when (section.sectionType) {
                SectionTypes.FEATURED_CATEGORIES -> {
                    if (activeSearchFilter == "all" && categories.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = section.title,
                                subtitle = section.description,
                                actionLabel = "Browse",
                                onAction = { onOpenLibraryTab(null) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(categories, key = { it.id }) { cat ->
                                    Surface(
                                        onClick = { onOpenLibraryTab(cat.name) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bookmark,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SectionTypes.POPULAR_COURSES -> {
                    if (activeSearchFilter == "all" || activeSearchFilter == "courses") {
                        val assigned = com.example.data.FeatureHelpers.coursesForSection(filteredCourses, section.id)
                        val fallback = filteredCourses.sortedByDescending { if (it.featured) 1 else 0 }
                        val list = (assigned + fallback).distinctBy { it.id }.take(8)
                        CourseShelf(section, list, homeConfig, onOpenCoursesTab, onOpenCourse)
                    }
                }

                SectionTypes.FREE_COURSES -> {
                    if (activeSearchFilter == "all" || activeSearchFilter == "courses") {
                        val assigned = com.example.data.FeatureHelpers.coursesForSection(filteredCourses, section.id)
                        val fallback = filteredCourses.filter { it.freeCourse }
                        val list = (assigned + fallback).distinctBy { it.id }.take(8)
                        CourseShelf(section, list, homeConfig, onOpenCoursesTab, onOpenCourse)
                    }
                }

                SectionTypes.PREMIUM_COURSES -> {
                    if (activeSearchFilter == "all" || activeSearchFilter == "courses") {
                        val assigned = com.example.data.FeatureHelpers.coursesForSection(filteredCourses, section.id)
                        val fallback = filteredCourses.filter { !it.freeCourse }
                        val list = (assigned + fallback).distinctBy { it.id }.take(8)
                        CourseShelf(section, list, homeConfig, onOpenCoursesTab, onOpenCourse)
                    }
                }

                SectionTypes.DIGITAL_LIBRARY -> {
                    if (homeConfig.cardSectionVisible && (activeSearchFilter == "all" || activeSearchFilter == "books") && filteredBooks.isNotEmpty()) {
                        val sectionTitle = homeConfig.cardSectionTitle.ifBlank { section.title }
                        val cardBg = parseHexColor(homeConfig.cardBgColorHex, MaterialTheme.colorScheme.surface)
                        val cardText = parseHexColor(homeConfig.cardTextColorHex, MaterialTheme.colorScheme.onSurface)
                        val priceColor = parseHexColor(homeConfig.cardPriceColorHex, MaterialTheme.colorScheme.primary)
                        val origPriceColor = parseHexColor(homeConfig.cardOriginalPriceColorHex, MaterialTheme.colorScheme.onSurfaceVariant)

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = sectionTitle,
                                subtitle = section.description,
                                actionLabel = "See all",
                                onAction = { onOpenLibraryTab(null) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filteredBooks.take(10), key = { it.id }) { book ->
                                    Surface(
                                        onClick = { onOpenBook(book) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .width(160.dp)
                                            .testTag("home_book_card_${book.id}"),
                                    ) {
                                        Column {
                                            EdAsyncImage(
                                                imageUrl = book.coverUrl,
                                                fallbackRes = R.drawable.img_library_books,
                                                contentDescription = book.title,
                                                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(114.dp),
                                            )
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = book.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = cardText,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = book.author,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (homeConfig.cardShowRating && book.rating > 0.0) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = null,
                                                            tint = Color(0xFFD49B1A),
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Spacer(Modifier.width(3.dp))
                                                        Text(
                                                            text = "%.1f".format(book.rating),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                            color = cardText,
                                                        )
                                                        if (homeConfig.cardShowReviewCount && book.reviewCount > 0L) {
                                                            Spacer(Modifier.width(3.dp))
                                                            Text(
                                                                text = "(${book.reviewCount})",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    }
                                                }
                                                if (book.price > 0.0 || book.originalPrice > 0.0) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        if (book.originalPrice > book.price && book.originalPrice > 0.0) {
                                                            Text(
                                                                text = "৳${UrlUtils.formatBdt(book.originalPrice)}",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    textDecoration = TextDecoration.LineThrough,
                                                                ),
                                                                color = origPriceColor,
                                                            )
                                                        }
                                                        if (book.price > 0.0) {
                                                            Text(
                                                                text = "৳${UrlUtils.formatBdt(book.price)}",
                                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = priceColor,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SectionTypes.LATEST_NOTES -> {
                    if ((activeSearchFilter == "all" || activeSearchFilter == "notes") && filteredNotes.isNotEmpty()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(
                                title = section.title,
                                subtitle = section.description,
                                actionLabel = "All notes",
                                onAction = onOpenNotes,
                            )
                            filteredNotes.take(4).forEach { note ->
                                Surface(
                                    onClick = { onOpenNote(note) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(note.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                text = listOf(note.subject, note.chapter).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        EdBadge(NoteTypes.label(note.noteType))
                                    }
                                }
                            }
                        }
                    }
                }

                SectionTypes.MCQ_QUIZ -> {
                    if ((activeSearchFilter == "all" || activeSearchFilter == "mcq") && filteredQuizzes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = section.title,
                                subtitle = section.description,
                                actionLabel = "All MCQ",
                                onAction = onOpenQuizzes,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(filteredQuizzes.take(8), key = { it.id }) { quiz ->
                                    Surface(
                                        onClick = { onOpenQuiz(quiz) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.width(220.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            EdBadge("${quiz.timeLimitMinutes} min · ${quiz.totalMarks} marks")
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = quiz.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = quiz.subject,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val assigned = com.example.data.FeatureHelpers.coursesForSection(filteredCourses, section.id)
                    if (assigned.isNotEmpty() && (activeSearchFilter == "all" || activeSearchFilter == "courses")) {
                        CourseShelf(
                            section = section,
                            items = assigned,
                            homeConfig = homeConfig,
                            onSeeAll = { onOpenAcademicSection(section) },
                            onOpenCourse = onOpenCourse,
                        )
                    } else if (activeSearchFilter == "all") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(section.title, style = MaterialTheme.typography.titleLarge)
                                if (section.description.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = section.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComboOffersShelf(
    combos: List<com.example.data.ComboOffer>,
    onOpenCombo: (com.example.data.ComboOffer) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "কম্বো অফার (Combo Offers)",
            subtitle = "একসাথে কোর্স, নোট, MCQ ও বই — বিশেষ ছাড়ে!",
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(combos, key = { "combo_${it.id}" }) { combo ->
                val badge = com.example.data.FeatureHelpers.resolveComboDiscountLabel(combo)
                val savings = com.example.data.FeatureHelpers.computeComboSavings(combo.originalPrice, combo.offerPrice)
                val itemSummary = buildList {
                    if (combo.courseIds.isNotEmpty()) add("${combo.courseIds.size} Course")
                    if (combo.noteIds.isNotEmpty()) add("${combo.noteIds.size} Note")
                    if (combo.quizIds.isNotEmpty()) add("${combo.quizIds.size} MCQ")
                    if (combo.bookIds.isNotEmpty()) add("${combo.bookIds.size} Book")
                }.joinToString(" · ")
                Surface(
                    onClick = { onOpenCombo(combo) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(248.dp)
                        .testTag("home_combo_card_${combo.id}"),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                        ) {
                            if (combo.thumbnailUrl.isNotBlank()) {
                                EdAsyncImage(
                                    imageUrl = combo.thumbnailUrl,
                                    fallbackRes = R.drawable.img_course_cover,
                                    contentDescription = combo.title,
                                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.Center).size(40.dp),
                                )
                            }
                            if (badge != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFFF1744),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp),
                                ) {
                                    Text(
                                        text = badge,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = combo.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (itemSummary.isNotBlank()) {
                                Text(
                                    text = itemSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "৳${UrlUtils.formatBdt(combo.offerPrice)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (combo.originalPrice > combo.offerPrice) {
                                    Text(
                                        text = "৳${UrlUtils.formatBdt(combo.originalPrice)}",
                                        style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (savings > 0.0) {
                                    Text(
                                        text = "Save ৳${UrlUtils.formatBdt(savings)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFF176036),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueLearningSection(
    config: HomeCustomizationConfig,
    items: List<ContinueLearningItem>,
    onResumeItem: (ContinueLearningItem) -> Unit,
    onBrowseCourses: () -> Unit,
) {
    val bg = parseHexColor(config.continueBgColorHex, MaterialTheme.colorScheme.surface)
    val titleColor = parseHexColor(config.continueTextColorHex, MaterialTheme.colorScheme.onSurface)
    val subtitleColor = parseHexColor(config.continueSubtitleColorHex, MaterialTheme.colorScheme.onSurfaceVariant)
    val progressColor = parseHexColor(config.continueProgressColorHex, MaterialTheme.colorScheme.primary)
    val btnBg = parseHexColor(config.continueButtonBgHex, MaterialTheme.colorScheme.primary)
    val btnText = parseHexColor(config.continueButtonTextHex, Color.White)

    val effectiveBg = when (config.continueCardStyle) {
        "soft" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> bg
    }
    val border = if (config.continueCardStyle == "outlined") {
        BorderStroke(1.2.dp, progressColor.copy(alpha = 0.45f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = config.continueTitle.ifBlank { "Continue Learning" },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = titleColor,
            )
            if (config.continueSubtitle.isNotBlank()) {
                Text(
                    text = config.continueSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                )
            }
        }

        if (items.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = effectiveBg,
                border = border,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No recent activity yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = titleColor,
                        )
                        Text(
                            text = "Start a course, PDF book, or MCQ to track your progress here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = subtitleColor,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onBrowseCourses,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnText),
                    ) {
                        Text("Explore")
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    Surface(
                        onClick = { onResumeItem(item) },
                        shape = RoundedCornerShape(18.dp),
                        color = effectiveBg,
                        border = border,
                        modifier = Modifier
                            .width(282.dp)
                            .testTag("continue_card_${item.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (item.thumbnailUrl.isNotBlank()) {
                                    EdAsyncImage(
                                        imageUrl = item.thumbnailUrl,
                                        fallbackRes = if (item.contentType == "book") R.drawable.img_library_books else R.drawable.img_course_cover,
                                        contentDescription = item.title,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(56.dp),
                                    )
                                } else {
                                    val fallbackIcon = when (item.contentType) {
                                        "book" -> Icons.Rounded.MenuBook
                                        "mcq" -> Icons.Rounded.Quiz
                                        else -> Icons.Rounded.PlayLesson
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(progressColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = fallbackIcon,
                                            contentDescription = null,
                                            tint = progressColor,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    EdBadge(
                                        text = item.contentTypeLabel,
                                        containerColor = progressColor.copy(alpha = 0.12f),
                                        contentColor = progressColor,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = titleColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                                    color = progressColor,
                                    trackColor = progressColor.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                                Text(
                                    text = "${item.progressPercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = progressColor,
                                )
                            }
                            Button(
                                onClick = { onResumeItem(item) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = btnBg,
                                    contentColor = btnText,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("continue_resume_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = config.continueButtonText.ifBlank { "আবার শুরু করুন" },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerSlider(
    banners: List<BannerItem>,
    autoSlide: Boolean,
    slideSeconds: Long,
    onBannerAction: (String) -> Unit,
) {
    val items = banners.ifEmpty {
        listOf(
            BannerItem(
                id = "default_hero",
                title = "Master your studies with Ed Academy",
                subtitle = "Structured courses, curated PDF library, notes & timed MCQ.",
                buttonText = "Explore Courses",
                destination = "courses",
                showTextOverlay = false,
                showCtaButton = true,
                ctaBgColorHex = "#176036",
                ctaTextColorHex = "#FFFFFF",
                ctaPosition = "bottom_end",
                showGradient = false,
            )
        )
    }
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size, autoSlide, slideSeconds) {
        if (autoSlide && items.size > 1) {
            while (true) {
                delay(slideSeconds.coerceIn(2L, 30L) * 1000L)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val banner = items[page]
            val ctaBg = parseHexColor(banner.ctaBgColorHex, Color(0xFF176036))
            val ctaText = parseHexColor(banner.ctaTextColorHex, Color.White)
            val gradAlpha = banner.gradientIntensity.toFloat().coerceIn(0f, 0.9f)
            val ctaAlign = when (banner.ctaPosition) {
                "bottom_start" -> Alignment.BottomStart
                "center_start" -> Alignment.CenterStart
                else -> Alignment.BottomEnd
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.5f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onBannerAction(banner.destination) }
                    .testTag("home_banner_${banner.id}"),
            ) {
                EdAsyncImage(
                    imageUrl = banner.imageUrl,
                    fallbackRes = R.drawable.img_hero_banner,
                    contentDescription = banner.title.ifBlank { "Promotional banner" },
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxSize(),
                )
                if (banner.showGradient && gradAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = gradAlpha),
                                        Color.Black.copy(alpha = gradAlpha * 0.45f),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                }
                if (banner.showTextOverlay && (banner.title.isNotBlank() || banner.subtitle.isNotBlank())) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .align(Alignment.CenterStart)
                            .padding(18.dp),
                    ) {
                        if (banner.title.isNotBlank()) {
                            Text(
                                text = banner.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (banner.subtitle.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = banner.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (banner.showCtaButton) {
                    Button(
                        onClick = { onBannerAction(banner.destination) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ctaBg,
                            contentColor = ctaText,
                        ),
                        modifier = Modifier
                            .align(ctaAlign)
                            .padding(14.dp)
                            .testTag("home_banner_cta_${banner.id}"),
                    ) {
                        Text(
                            text = banner.buttonText.ifBlank { "Explore" },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
        if (items.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(items.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseShelf(
    section: HomepageSection,
    items: List<Course>,
    homeConfig: HomeCustomizationConfig,
    onSeeAll: () -> Unit,
    onOpenCourse: (Course) -> Unit,
) {
    if (items.isEmpty()) return
    val cardBg = parseHexColor(homeConfig.cardBgColorHex, MaterialTheme.colorScheme.surface)
    val cardText = parseHexColor(homeConfig.cardTextColorHex, MaterialTheme.colorScheme.onSurface)
    val priceColor = parseHexColor(homeConfig.cardPriceColorHex, MaterialTheme.colorScheme.primary)
    val origPriceColor = parseHexColor(homeConfig.cardOriginalPriceColorHex, MaterialTheme.colorScheme.onSurfaceVariant)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = section.title,
            subtitle = section.description,
            actionLabel = "See all",
            onAction = onSeeAll,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { course ->
                val isHsc = CourseCardHelpers.isHscCourse(course.category, section.title)
                if (isHsc) {
                    val badgeText = CourseCardHelpers.resolveDiscountBadgeText(course)
                    val offerPrice = CourseCardHelpers.effectiveOfferPrice(course)
                    val showStrike = !course.freeCourse && course.originalPrice > offerPrice && course.originalPrice > 0.0
                    val studentCountText = CourseCardHelpers.formatBengaliStudentCount(course)

                    Surface(
                        onClick = { onOpenCourse(course) },
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .width(226.dp)
                            .testTag("home_hsc_course_card_${course.id}"),
                    ) {
                        Column {
                            Box {
                                EdAsyncImage(
                                    imageUrl = course.coverUrl,
                                    fallbackRes = R.drawable.img_course_cover,
                                    contentDescription = course.title,
                                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(122.dp),
                                )
                                if (badgeText != null) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFFF1744),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .testTag("hsc_discount_badge_${course.id}"),
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.Start,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                // 1. Course Name (Bold)
                                Text(
                                    text = course.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = cardText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                // 2. Category
                                if (course.category.isNotBlank()) {
                                    Text(
                                        text = course.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                                // 3. Dynamic Student Count
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.testTag("hsc_student_count_${course.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = studentCountText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                // 4. Price (offer price in bold green + strikethrough original price)
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (course.freeCourse && offerPrice <= 0.0) "FREE" else "৳${UrlUtils.formatBdt(offerPrice)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF1E7F47),
                                    )
                                    if (showStrike) {
                                        Text(
                                            text = "৳${UrlUtils.formatBdt(course.originalPrice)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                textDecoration = TextDecoration.LineThrough,
                                            ),
                                            color = origPriceColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                Surface(
                    onClick = { onOpenCourse(course) },
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(226.dp)
                        .testTag("home_course_card_${course.id}"),
                ) {
                    Column {
                        // Clean thumbnail — no black price badge overlay
                        EdAsyncImage(
                            imageUrl = course.coverUrl,
                            fallbackRes = R.drawable.img_course_cover,
                            contentDescription = course.title,
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(122.dp),
                        )
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = course.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = cardText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = course.instructor,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PlayLesson, null, Modifier.size(14.dp), MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(4.dp))
                                    Text("${course.lessonCount} lessons", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (homeConfig.cardShowRating && course.rating > 0.0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, null, Modifier.size(14.dp), Color(0xFFD49B1A))
                                        Spacer(Modifier.width(2.dp))
                                        Text(
                                            text = "%.1f".format(course.rating),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = cardText,
                                        )
                                        if (homeConfig.cardShowReviewCount && course.reviewCount > 0L) {
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                text = "(${course.reviewCount})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!course.freeCourse && course.originalPrice > course.price && course.originalPrice > 0.0) {
                                    Text(
                                        text = "৳${UrlUtils.formatBdt(course.originalPrice)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textDecoration = TextDecoration.LineThrough,
                                        ),
                                        color = origPriceColor,
                                    )
                                }
                                Text(
                                    text = if (course.freeCourse) "FREE" else "৳${UrlUtils.formatBdt(course.price)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = priceColor,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    bgColor: Color,
    iconColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconColor,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
