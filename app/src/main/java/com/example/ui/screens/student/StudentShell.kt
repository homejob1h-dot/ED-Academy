package com.example.ui.screens.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BookItem
import com.example.data.Course
import com.example.data.FeatureHelpers
import com.example.data.HomepageSection
import com.example.data.McqNavState
import com.example.data.McqSubject
import com.example.data.QuizItem
import com.example.data.ThemeMode
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.StudentViewModel

private enum class StudentTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    COURSES("Courses", Icons.Rounded.School, Icons.Outlined.School, "nav_courses"),
    LIBRARY("Library", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_library"),
    SAVED("Saved", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_saved"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile"),
}

private sealed interface StudentOverlay {
    data object None : StudentOverlay
    data class CourseDetail(val course: Course) : StudentOverlay
    data class ComboDetail(val combo: com.example.data.ComboOffer) : StudentOverlay
    data class AcademicSectionCourses(val section: HomepageSection) : StudentOverlay
    data class PdfReader(val book: BookItem) : StudentOverlay
    data object Notes : StudentOverlay
    data object Quizzes : StudentOverlay
    data class ChapterReading(
        val quiz: QuizItem,
        val subjectName: String,
        val chapterNumber: Int? = null,
    ) : StudentOverlay
    data class QuizRun(val quiz: QuizItem) : StudentOverlay
    data class AllChaptersMcqRun(val subject: McqSubject, val chapters: List<QuizItem>) : StudentOverlay
    data object Notifications : StudentOverlay
}

@Composable
fun StudentShell(
    viewModel: StudentViewModel,
    fallbackName: String,
    fallbackEmail: String,
    themeMode: ThemeMode,
    onChangeTheme: (ThemeMode) -> Unit,
    onOpenAdminDashboard: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val homeConfig by viewModel.homeCustomization.collectAsStateWithLifecycle()
    val sections by viewModel.sections.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val enrollments by viewModel.enrollments.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val noteSubjects by viewModel.noteSubjects.collectAsStateWithLifecycle()
    val noteChapters by viewModel.noteChapters.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val mcqSections by viewModel.mcqSections.collectAsStateWithLifecycle()
    val mcqDepartments by viewModel.mcqDepartments.collectAsStateWithLifecycle()
    val mcqSubjects by viewModel.mcqSubjects.collectAsStateWithLifecycle()
    val quizzes by viewModel.quizzes.collectAsStateWithLifecycle()
    val quizResults by viewModel.quizResults.collectAsStateWithLifecycle()
    val certificates by viewModel.certificates.collectAsStateWithLifecycle()
    val paymentMethods by viewModel.paymentMethods.collectAsStateWithLifecycle()
    val paymentRequests by viewModel.paymentRequests.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val readNotifIds by viewModel.readNotificationIds.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val readingStates by viewModel.readingStates.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val updateConfigLoaded by viewModel.updateConfigLoaded.collectAsStateWithLifecycle()
    val appUpdateConfig by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val currentUpdateVerification by viewModel.currentUpdateVerification.collectAsStateWithLifecycle()
    val currentUpdateAttempt by viewModel.currentUpdateAttempt.collectAsStateWithLifecycle()
    val combos by viewModel.combos.collectAsStateWithLifecycle()
    val comboPurchases by viewModel.comboPurchases.collectAsStateWithLifecycle()
    val comboAccessList by viewModel.comboAccessList.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(StudentTab.HOME) }
    var libraryCategory by remember { mutableStateOf<String?>(null) }
    var overlay by remember { mutableStateOf<StudentOverlay>(StudentOverlay.None) }
    var mcqNavState by remember { mutableStateOf(McqNavState()) }
    var readingReturnOverlay by remember { mutableStateOf<StudentOverlay>(StudentOverlay.Quizzes) }
    var quizReturnOverlay by remember { mutableStateOf<StudentOverlay>(StudentOverlay.Quizzes) }

    LaunchedEffect(feedback) {
        feedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val unreadCount = remember(notifications, readNotifIds) {
        notifications.count { it.id !in readNotifIds }
    }

    val mustShowMandatoryUpdate = updateConfigLoaded &&
        FeatureHelpers.shouldBlockStudentWithUpdateScreen(
            updateConfig = appUpdateConfig,
            verification = currentUpdateVerification,
            isAdmin = isAdmin,
        )

    if (mustShowMandatoryUpdate) {
        MandatoryUpdateScreen(
            config = appUpdateConfig,
            attemptState = currentUpdateAttempt,
            busy = busy,
            onSubmitCode = { rawCode, onError ->
                viewModel.submitUpdateVerificationCode(
                    campaignId = appUpdateConfig.campaignId,
                    code = rawCode,
                    onSuccess = {},
                    onError = onError,
                )
            },
        )
        return
    }

    when (val activeOverlay = overlay) {
        is StudentOverlay.CourseDetail -> CourseDetailScreen(
            course = activeOverlay.course,
            viewModel = viewModel,
            enrollment = enrollments.firstOrNull { it.courseId == activeOverlay.course.id },
            paymentRequests = paymentRequests,
            paymentMethods = paymentMethods,
            isSaved = savedItems.any { it.itemType == "course" && it.refId == activeOverlay.course.id },
            isAdmin = isAdmin,
            onBack = { overlay = StudentOverlay.None },
            onOpenPdfBook = { book -> overlay = StudentOverlay.PdfReader(book) },
            onOpenQuizzes = { overlay = StudentOverlay.Quizzes },
        )

        is StudentOverlay.ComboDetail -> ComboDetailScreen(
            combo = activeOverlay.combo,
            courses = courses,
            notes = notes,
            quizzes = quizzes,
            books = books,
            paymentMethods = paymentMethods,
            comboAccess = comboAccessList.firstOrNull { it.comboId == activeOverlay.combo.id && it.status == "active" },
            comboPurchases = comboPurchases,
            busy = busy,
            isAdmin = isAdmin,
            onBack = { overlay = StudentOverlay.None },
            onOpenCourse = { course -> overlay = StudentOverlay.CourseDetail(course) },
            onOpenNotes = { overlay = StudentOverlay.Notes },
            onOpenQuiz = { quiz ->
                val subjName = mcqSubjects.firstOrNull { it.id == quiz.subjectId }?.name ?: quiz.subject
                val chNum = FeatureHelpers.resolveChapterNumber(quiz, quizzes)
                readingReturnOverlay = activeOverlay
                mcqNavState = mcqNavState.openQuiz(quiz, fromHome = true)
                overlay = StudentOverlay.ChapterReading(quiz, subjName, chNum)
            },
            onOpenBook = { book ->
                if (viewModel.canReadBook(book)) {
                    overlay = StudentOverlay.PdfReader(book)
                } else {
                    viewModel.showFeedback("This book requires elevated access permissions.")
                }
            },
            onSubmitPurchase = { method, phone, trx, onSuccess, onError ->
                viewModel.submitComboPurchase(
                    combo = activeOverlay.combo,
                    method = method,
                    senderPhone = phone,
                    transactionId = trx,
                    onSuccess = {
                        viewModel.showFeedback("Combo payment request submitted! Waiting for Admin verification.")
                        onSuccess()
                    },
                    onError = onError,
                )
            },
        )

        is StudentOverlay.AcademicSectionCourses -> AcademicSectionCoursesScreen(
            section = activeOverlay.section,
            courses = courses,
            enrollments = enrollments,
            savedItems = savedItems,
            onBack = { overlay = StudentOverlay.None },
            onOpenCourse = { course -> overlay = StudentOverlay.CourseDetail(course) },
            onToggleSave = { course ->
                viewModel.toggleSave("course", course.id, course.title, course.instructor, course.coverUrl)
            },
        )

        is StudentOverlay.PdfReader -> PdfReaderScreen(
            book = activeOverlay.book,
            viewModel = viewModel,
            initialState = readingStates[activeOverlay.book.id],
            allowDownload = viewModel.canDownloadBook(activeOverlay.book),
            onBack = { overlay = StudentOverlay.None },
        )

        StudentOverlay.Notes -> NotesScreen(
            categories = categories,
            noteSubjects = noteSubjects,
            noteChapters = noteChapters,
            notes = notes,
            enrollments = enrollments,
            courses = courses,
            isAdmin = isAdmin,
            viewModel = viewModel,
            savedItems = savedItems,
            onBack = { overlay = StudentOverlay.None },
            onToggleSave = { note ->
                viewModel.toggleSave("note", note.id, note.title, note.subject)
            },
            onOpenPdfUrl = { book -> overlay = StudentOverlay.PdfReader(book) },
            onOpenCourse = { course -> overlay = StudentOverlay.CourseDetail(course) },
            comboAccessList = comboAccessList,
            liveCombos = combos,
        )

        StudentOverlay.Quizzes -> QuizzesScreen(
            mcqSections = mcqSections,
            mcqDepartments = mcqDepartments,
            mcqSubjects = mcqSubjects,
            quizzes = quizzes,
            quizResults = quizResults,
            enrollments = enrollments,
            courses = courses,
            isAdmin = isAdmin,
            navState = mcqNavState,
            onNavStateChange = { mcqNavState = it },
            onBack = {
                mcqNavState = McqNavState()
                overlay = StudentOverlay.None
            },
            onStartQuiz = { quiz ->
                val subjName = mcqSubjects.firstOrNull { it.id == quiz.subjectId }?.name ?: quiz.subject
                val chNum = FeatureHelpers.resolveChapterNumber(quiz, quizzes)
                mcqNavState = mcqNavState.openQuiz(quiz, fromHome = false)
                readingReturnOverlay = StudentOverlay.Quizzes
                overlay = StudentOverlay.ChapterReading(quiz, subjName, chNum)
            },
            onStartAllChapters = { subject, chapters ->
                mcqNavState = mcqNavState.openSubject(subject.id)
                quizReturnOverlay = StudentOverlay.Quizzes
                overlay = StudentOverlay.AllChaptersMcqRun(subject, chapters)
            },
            onOpenCourse = { course -> overlay = StudentOverlay.CourseDetail(course) },
            comboAccessList = comboAccessList,
            liveCombos = combos,
        )

        is StudentOverlay.ChapterReading -> ChapterMcqReadingScreen(
            quiz = activeOverlay.quiz,
            subjectName = activeOverlay.subjectName,
            chapterNumber = activeOverlay.chapterNumber,
            enrollments = enrollments,
            isAdmin = isAdmin,
            viewModel = viewModel,
            onBack = {
                mcqNavState = mcqNavState.copy(activeQuizId = null, selectedQuestionId = null)
                overlay = readingReturnOverlay
            },
            onPracticeMcq = {
                quizReturnOverlay = activeOverlay
                overlay = StudentOverlay.QuizRun(activeOverlay.quiz)
            },
            comboAccessList = comboAccessList,
            liveCombos = combos,
        )

        is StudentOverlay.QuizRun -> QuizRunnerScreen(
            quiz = activeOverlay.quiz,
            initialQuestionId = mcqNavState.selectedQuestionId,
            enrollments = enrollments,
            isAdmin = isAdmin,
            viewModel = viewModel,
            onBack = {
                mcqNavState = mcqNavState.copy(activeQuizId = null, selectedQuestionId = null)
                overlay = quizReturnOverlay
            },
            comboAccessList = comboAccessList,
            liveCombos = combos,
        )

        is StudentOverlay.AllChaptersMcqRun -> QuizRunnerScreen(
            allChaptersSubject = activeOverlay.subject,
            quizList = activeOverlay.chapters,
            enrollments = enrollments,
            isAdmin = isAdmin,
            viewModel = viewModel,
            onBack = {
                mcqNavState = mcqNavState.copy(activeQuizId = null, selectedQuestionId = null)
                overlay = quizReturnOverlay
            },
            comboAccessList = comboAccessList,
            liveCombos = combos,
        )

        StudentOverlay.Notifications -> NotificationsScreen(
            notifications = notifications,
            readIds = readNotifIds,
            onBack = { overlay = StudentOverlay.None },
            onMarkRead = viewModel::markNotificationRead,
        )

        StudentOverlay.None -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                val mainContent: @Composable (Modifier) -> Unit = { mod ->
                    Box(modifier = mod) {
                        when (selectedTab) {
                            StudentTab.HOME -> HomeScreen(
                                appConfig = appConfig,
                                homeConfig = homeConfig,
                                studentName = profile?.fullName.orEmpty().ifBlank { fallbackName },
                                profilePhotoUrl = profile?.photoUrl.orEmpty(),
                                unreadNotifications = unreadCount,
                                banners = banners,
                                sections = sections,
                                categories = categories,
                                courses = courses,
                                enrollments = enrollments,
                                books = books,
                                notes = notes,
                                quizzes = quizzes,
                                readingStates = readingStates,
                                quizResults = quizResults,
                                onOpenNotifications = { overlay = StudentOverlay.Notifications },
                                onOpenProfileTab = { selectedTab = StudentTab.PROFILE },
                                onOpenCoursesTab = { selectedTab = StudentTab.COURSES },
                                onOpenLibraryTab = { cat ->
                                    libraryCategory = cat
                                    selectedTab = StudentTab.LIBRARY
                                },
                                onOpenCourse = { overlay = StudentOverlay.CourseDetail(it) },
                                onOpenBook = { book ->
                                    if (viewModel.canReadBook(book)) {
                                        overlay = StudentOverlay.PdfReader(book)
                                    } else {
                                        viewModel.showFeedback("This book requires elevated access permissions.")
                                    }
                                },
                                onOpenNotes = { overlay = StudentOverlay.Notes },
                                onOpenNote = { overlay = StudentOverlay.Notes },
                                onOpenQuizzes = {
                                    mcqNavState = McqNavState()
                                    overlay = StudentOverlay.Quizzes
                                },
                                onOpenQuiz = { quiz ->
                                    val subjName = mcqSubjects.firstOrNull { it.id == quiz.subjectId }?.name ?: quiz.subject
                                    val chNum = FeatureHelpers.resolveChapterNumber(quiz, quizzes)
                                    readingReturnOverlay = StudentOverlay.None
                                    mcqNavState = mcqNavState.openQuiz(quiz, fromHome = true)
                                    overlay = StudentOverlay.ChapterReading(quiz, subjName, chNum)
                                },
                                onOpenDailyQuiz = {
                                    val latest = quizzes.firstOrNull()
                                    if (latest != null) {
                                        val subjName = mcqSubjects.firstOrNull { it.id == latest.subjectId }?.name ?: latest.subject
                                        val chNum = FeatureHelpers.resolveChapterNumber(latest, quizzes)
                                        readingReturnOverlay = StudentOverlay.None
                                        mcqNavState = mcqNavState.openQuiz(latest, fromHome = true)
                                        overlay = StudentOverlay.ChapterReading(latest, subjName, chNum)
                                    } else {
                                        mcqNavState = McqNavState()
                                        overlay = StudentOverlay.Quizzes
                                    }
                                },
                                onOpenAcademicSection = { section ->
                                    overlay = StudentOverlay.AcademicSectionCourses(section)
                                },
                                combos = combos,
                                onOpenCombo = { combo -> overlay = StudentOverlay.ComboDetail(combo) },
                            )

                            StudentTab.COURSES -> CoursesScreen(
                                courses = courses,
                                enrollments = enrollments,
                                savedItems = savedItems,
                                onOpenCourse = { overlay = StudentOverlay.CourseDetail(it) },
                                onToggleSave = { course ->
                                    viewModel.toggleSave("course", course.id, course.title, course.instructor, course.coverUrl)
                                },
                            )

                            StudentTab.LIBRARY -> LibraryScreen(
                                books = books,
                                categories = categories,
                                savedItems = savedItems,
                                readingStates = readingStates,
                                initialCategory = libraryCategory,
                                canRead = viewModel::canReadBook,
                                canDownload = viewModel::canDownloadBook,
                                onOpenReader = { overlay = StudentOverlay.PdfReader(it) },
                                onToggleSave = { book ->
                                    viewModel.toggleSave("book", book.id, book.title, book.author, book.coverUrl)
                                },
                            )

                            StudentTab.SAVED -> SavedItemsScreen(
                                savedItems = savedItems,
                                onRemove = { item ->
                                    viewModel.toggleSave(item.itemType, item.refId, item.title, item.subtitle, item.imageUrl)
                                },
                                onOpenSaved = { item ->
                                    when (item.itemType) {
                                        "course" -> courses.firstOrNull { it.id == item.refId }
                                            ?.let { overlay = StudentOverlay.CourseDetail(it) }
                                        "book" -> books.firstOrNull { it.id == item.refId }
                                            ?.let {
                                                if (viewModel.canReadBook(it)) overlay = StudentOverlay.PdfReader(it)
                                                else viewModel.showFeedback("Access restricted for this book.")
                                            }
                                        "note" -> overlay = StudentOverlay.Notes
                                    }
                                },
                            )

                            StudentTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                fallbackName = fallbackName,
                                fallbackEmail = fallbackEmail,
                                appConfig = appConfig,
                                enrollments = enrollments,
                                paymentRequests = paymentRequests,
                                certificates = certificates,
                                downloads = downloads,
                                themeMode = themeMode,
                                isAdmin = isAdmin,
                                busy = busy,
                                onChangeTheme = onChangeTheme,
                                onUpdateProfile = { name, phone, uri, curUrl ->
                                    viewModel.updateProfile(context, name, phone, uri, curUrl)
                                },
                                onOpenAdminDashboard = onOpenAdminDashboard,
                                onCertificateResult = viewModel::showFeedback,
                                onLogout = onLogout,
                            )
                        }
                    }
                }

                if (useRail) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                    ) { padding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding),
                        ) {
                            NavigationRail {
                                StudentTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                            mainContent(Modifier.weight(1f))
                        }
                    }
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            val navLabelSize = homeConfig.navLabelSizeSp.coerceIn(9L, 14L).toInt().sp
                            val navLabelWeight = if (homeConfig.navLabelBold) FontWeight.Bold else FontWeight.Medium
                            val navLabelColor = parseHexColor(homeConfig.navLabelColorHex, androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                            val navActiveBg = parseHexColor(homeConfig.navActiveBgColorHex, androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer)
                            val navActiveIcon = parseHexColor(homeConfig.navActiveIconColorHex, androidx.compose.material3.MaterialTheme.colorScheme.primary)
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                StudentTab.entries.forEach { tab ->
                                    NavigationBarItem(
                                        selected = selectedTab == tab,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                fontSize = navLabelSize,
                                                fontWeight = navLabelWeight,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = navActiveIcon,
                                            selectedTextColor = navActiveIcon,
                                            indicatorColor = navActiveBg,
                                            unselectedIconColor = navLabelColor.copy(alpha = 0.7f),
                                            unselectedTextColor = navLabelColor.copy(alpha = 0.85f),
                                        ),
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        },
                    ) { padding ->
                        mainContent(
                            Modifier
                                .fillMaxSize()
                                .padding(padding)
                        )
                    }
                }
            }
        }
    }
}
