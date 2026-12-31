package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppConfig
import com.example.data.BannerItem
import com.example.data.BookItem
import com.example.data.CategoryItem
import com.example.data.CertificateItem
import com.example.data.Course
import com.example.data.CourseChapter
import com.example.data.CourseLesson
import com.example.data.DownloadRecord
import com.example.data.Enrollment
import com.example.data.HomepageSection
import com.example.data.McqDepartment
import com.example.data.McqSection
import com.example.data.McqSubject
import com.example.data.NoteChapter
import com.example.data.NoteItem
import com.example.data.NoteSubject
import com.example.data.NotificationItem
import com.example.data.PaymentMethod
import com.example.data.PaymentRequest
import com.example.data.QuizItem
import com.example.data.QuizQuestion
import com.example.data.QuizResult
import com.example.data.ReadingState
import com.example.data.SavedItem
import com.example.data.StorageFolder
import com.example.data.StudentRepository
import com.example.data.SupabaseStorageService
import com.example.data.UserProfile
import com.example.data.toFriendlyMessage
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class StudentViewModel(
    private val repository: StudentRepository,
    val storageService: SupabaseStorageService,
    private val user: FirebaseUser,
) : ViewModel() {

    val uid: String = user.uid

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _feedback.value = (fsError ?: error).toFriendlyMessage()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = initial,
        )

    val profile: StateFlow<UserProfile?> = repository.observeUserProfile(uid).safeState(null)
    val appConfig: StateFlow<AppConfig> = repository.observeAppConfig(uid).safeState(AppConfig())
    val homeCustomization: StateFlow<com.example.data.HomeCustomizationConfig> =
        repository.observeHomeCustomization(uid).safeState(com.example.data.HomeCustomizationConfig())
    val sections: StateFlow<List<HomepageSection>> = repository.observePublishedSections(uid).safeState(emptyList())
    val banners: StateFlow<List<BannerItem>> = repository.observeBanners(uid).safeState(emptyList())
    val categories: StateFlow<List<CategoryItem>> = repository.observeCategories(uid).safeState(emptyList())
    val courses: StateFlow<List<Course>> = repository.observePublishedCourses(uid).safeState(emptyList())
    val enrollments: StateFlow<List<Enrollment>> = repository.observeEnrollments(uid).safeState(emptyList())
    val books: StateFlow<List<BookItem>> = repository.observePublishedBooks(uid).safeState(emptyList())
    val noteSubjects: StateFlow<List<NoteSubject>> = repository.observePublishedNoteSubjects(uid).safeState(emptyList())
    val noteChapters: StateFlow<List<NoteChapter>> = repository.observePublishedNoteChapters(uid).safeState(emptyList())
    val notes: StateFlow<List<NoteItem>> = repository.observePublishedNotes(uid).safeState(emptyList())
    val mcqSections: StateFlow<List<McqSection>> = repository.observePublishedMcqSections(uid).safeState(emptyList())
    val mcqDepartments: StateFlow<List<McqDepartment>> = repository.observePublishedMcqDepartments(uid).safeState(emptyList())
    val mcqSubjects: StateFlow<List<McqSubject>> = repository.observePublishedMcqSubjects(uid).safeState(emptyList())
    val quizzes: StateFlow<List<QuizItem>> = repository.observePublishedQuizzes(uid).safeState(emptyList())
    val quizResults: StateFlow<List<QuizResult>> = repository.observeQuizResults(uid).safeState(emptyList())
    val certificates: StateFlow<List<CertificateItem>> = repository.observeCertificates(uid).safeState(emptyList())
    val paymentMethods: StateFlow<List<PaymentMethod>> = repository.observeActivePaymentMethods(uid).safeState(emptyList())
    val paymentRequests: StateFlow<List<PaymentRequest>> = repository.observePaymentRequests(uid).safeState(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = repository.observeNotifications(uid).safeState(emptyList())
    val readNotificationIds: StateFlow<Set<String>> = repository.observeReadNotificationIds(uid).safeState(emptySet())
    val savedItems: StateFlow<List<SavedItem>> = repository.observeSavedItems(uid).safeState(emptyList())
    val readingStates: StateFlow<Map<String, ReadingState>> = repository.observeReadingStates(uid).safeState(emptyMap())
    val downloads: StateFlow<List<DownloadRecord>> = repository.observeDownloads(uid).safeState(emptyList())
    val combos: StateFlow<List<com.example.data.ComboOffer>> = repository.observeActiveCombos(uid).safeState(emptyList())
    val comboPurchases: StateFlow<List<com.example.data.ComboPurchase>> = repository.observeMyComboPurchases(uid).safeState(emptyList())
    val comboAccessList: StateFlow<List<com.example.data.ComboAccess>> = repository.observeMyComboAccess(uid).safeState(emptyList())

    private val _updateConfigLoaded = MutableStateFlow(false)
    val updateConfigLoaded: StateFlow<Boolean> = _updateConfigLoaded.asStateFlow()

    val appUpdateConfig: StateFlow<com.example.data.AppUpdateConfig> =
        repository.observeAppUpdateConfig(uid)
            .onEach { _updateConfigLoaded.value = true }
            .safeState(com.example.data.AppUpdateConfig())

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentUpdateVerification: StateFlow<com.example.data.UpdateVerification?> =
        appUpdateConfig
            .flatMapLatest { cfg ->
                if (!cfg.enabled || !cfg.verificationEnabled) {
                    kotlinx.coroutines.flow.flowOf(null)
                } else {
                    repository.observeMyUpdateVerification(uid, cfg.campaignId)
                }
            }
            .safeState(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentUpdateAttempt: StateFlow<com.example.data.UpdateAttemptState?> =
        appUpdateConfig
            .flatMapLatest { cfg ->
                if (!cfg.enabled || !cfg.verificationEnabled) {
                    kotlinx.coroutines.flow.flowOf(null)
                } else {
                    repository.observeMyUpdateAttempt(uid, cfg.campaignId)
                }
            }
            .safeState(null)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(user)
            _isAdmin.value = repository.checkIsAdmin(user)
        }
    }

    fun observeChapters(courseId: String): Flow<List<CourseChapter>> =
        repository.observeChapters(courseId, uid).catch { emit(emptyList()) }

    fun observeLessons(courseId: String): Flow<List<CourseLesson>> =
        repository.observeLessons(courseId, uid).catch { emit(emptyList()) }

    fun observeLessonSecrets(courseId: String): Flow<Map<String, String>> =
        repository.observeLessonSecrets(courseId, uid).catch { emit(emptyMap()) }

    fun observeNoteSecretsForCourse(courseId: String): Flow<Map<String, String>> =
        repository.observeNoteSecretsForCourse(courseId, uid).catch { emit(emptyMap()) }

    fun observeNoteSecretsForCombo(comboId: String): Flow<Map<String, String>> =
        repository.observeNoteSecretsForCombo(comboId, uid).catch { emit(emptyMap()) }

    fun observeQuizQuestions(quizId: String): Flow<List<QuizQuestion>> =
        repository.observeQuizQuestions(quizId, uid).catch { emit(emptyList()) }

    fun observeQuizQuestionSecretsForCourse(courseId: String): Flow<List<QuizQuestion>> =
        repository.observeQuizQuestionSecretsForCourse(courseId, uid).catch { emit(emptyList()) }

    fun observeQuizQuestionSecretsForCombo(comboId: String): Flow<List<QuizQuestion>> =
        repository.observeQuizQuestionSecretsForCombo(comboId, uid).catch { emit(emptyList()) }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun showFeedback(message: String) {
        _feedback.value = message
    }

    fun enrollFreeCourse(course: Course) = launchAction("Enrolled in ${course.title}!") {
        repository.enrollFreeCourse(course)
    }

    fun toggleLessonComplete(enrollment: Enrollment, lessonId: String, totalLessons: Int) {
        viewModelScope.launch {
            repository.toggleLessonComplete(enrollment, lessonId, totalLessons)
                .onFailure { _feedback.value = it.toFriendlyMessage("Could not update progress.") }
        }
    }

    fun validateCoupon(
        rawCode: String,
        course: Course,
        onSuccess: (com.example.data.CouponItem) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.validateCoupon(rawCode, course)
                    .onSuccess(onSuccess)
                    .onFailure { err ->
                        onError(err.toFriendlyMessage("Invalid coupon code."))
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun submitUpdateVerificationCode(
        campaignId: String,
        code: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.submitUpdateVerificationCode(campaignId, code)
                    .onSuccess {
                        _feedback.value = "Update verification completed!"
                        onSuccess()
                    }
                    .onFailure { err ->
                        onError(err.toFriendlyMessage("Invalid verification code."))
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun submitPaymentRequest(
        course: Course,
        method: PaymentMethod,
        senderPhone: String,
        transactionId: String,
        couponCode: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val name = profile.value?.fullName.orEmpty().ifBlank { user.displayName ?: "Student" }
                val email = profile.value?.email.orEmpty().ifBlank { user.email.orEmpty() }
                repository.submitPaymentRequest(
                    course = course,
                    method = method,
                    studentName = name,
                    studentEmail = email,
                    senderPhone = senderPhone,
                    transactionId = transactionId,
                    couponCode = couponCode,
                ).onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    val message = err.toFriendlyMessage("Failed to submit payment request.")
                    onError(message)
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun toggleSave(
        itemType: String,
        refId: String,
        title: String,
        subtitle: String,
        imageUrl: String = "",
    ) {
        val currentlySaved = savedItems.value.any { it.itemType == itemType && it.refId == refId }
        viewModelScope.launch {
            repository.toggleSavedItem(
                uid = uid,
                itemType = itemType,
                refId = refId,
                title = title,
                subtitle = subtitle,
                imageUrl = imageUrl,
                currentlySaved = currentlySaved,
            ).onSuccess {
                _feedback.value = if (currentlySaved) "Removed from Saved." else "Saved to your library."
            }.onFailure {
                _feedback.value = it.toFriendlyMessage()
            }
        }
    }

    fun updateProfile(context: Context, fullName: String, phone: String, photoUri: Uri?, currentPhotoUrl: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                var finalUrl = currentPhotoUrl
                if (photoUri != null) {
                    val upload = storageService.uploadUri(
                        context = context,
                        uri = photoUri,
                        folder = StorageFolder.PROFILE_IMAGES,
                        allowedTypes = setOf("image/jpeg", "image/png", "image/webp"),
                    )
                    if (upload.isSuccess) {
                        finalUrl = upload.getOrThrow().publicUrl
                    } else {
                        _feedback.value = upload.exceptionOrNull()?.message ?: "Image upload failed."
                        return@launch
                    }
                }
                repository.updateProfile(uid, fullName, phone, finalUrl)
                    .onSuccess { _feedback.value = "Profile updated." }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveReadingState(bookId: String, lastPage: Int, totalPages: Int, bookmarked: Boolean) {
        viewModelScope.launch {
            repository.saveReadingState(uid, bookId, lastPage, totalPages, bookmarked)
        }
    }

    fun recordDownload(book: BookItem) {
        viewModelScope.launch {
            repository.recordDownload(uid, book.id, book.title, book.pdfUrl)
        }
    }

    suspend fun downloadPdfToCache(context: Context, book: BookItem): Result<File> =
        storageService.downloadToCache(context, book.pdfUrl, "book_${book.id}")

    fun markNotificationRead(notifId: String) {
        if (notifId in readNotificationIds.value) return
        viewModelScope.launch {
            repository.markNotificationRead(uid, notifId)
        }
    }

    fun submitQuizResult(
        quiz: QuizItem,
        correct: Int,
        wrong: Int,
        unanswered: Int,
        obtainedMarks: Int,
    ) {
        viewModelScope.launch {
            repository.submitQuizResult(quiz, correct, wrong, unanswered, obtainedMarks)
                .onFailure { _feedback.value = it.toFriendlyMessage("Could not save quiz result.") }
        }
    }

    fun submitComboPurchase(
        combo: com.example.data.ComboOffer,
        method: PaymentMethod,
        senderPhone: String,
        transactionId: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            try {
                val name = profile.value?.fullName.orEmpty().ifBlank { user.displayName ?: "Student" }
                val email = profile.value?.email.orEmpty().ifBlank { user.email.orEmpty() }
                repository.submitComboPurchase(
                    combo = combo,
                    method = method,
                    studentName = name,
                    studentEmail = email,
                    senderPhone = senderPhone,
                    transactionId = transactionId,
                ).onSuccess {
                    onSuccess()
                }.onFailure { err ->
                    onError(err.toFriendlyMessage("Failed to submit combo purchase request."))
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun canReadBook(book: BookItem): Boolean {
        if (isAdmin.value) return true
        val comboUnlockedBooks = com.example.data.FeatureHelpers.unlockedBookIdsFromCombos(comboAccessList.value, combos.value)
        if (book.id in comboUnlockedBooks) return true
        val activeEnrollments = enrollments.value.filter { it.status == "active" }
        val hasPaidCourse = activeEnrollments.any { e ->
            courses.value.firstOrNull { it.id == e.courseId }?.freeCourse == false
        }
        return when (book.permission) {
            "read_only", "read_download" -> true
            "enrolled_only" -> activeEnrollments.isNotEmpty()
            "paid_only" -> hasPaidCourse
            "restricted" -> false
            else -> true
        }
    }

    fun canDownloadBook(book: BookItem): Boolean {
        if (isAdmin.value) return true
        val comboUnlockedBooks = com.example.data.FeatureHelpers.unlockedBookIdsFromCombos(comboAccessList.value, combos.value)
        return book.permission == "read_download" || book.id in comboUnlockedBooks
    }

    private fun launchAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                    .onSuccess { _feedback.value = successMessage }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }
}
