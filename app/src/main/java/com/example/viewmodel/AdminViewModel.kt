package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminRepository
import com.example.data.AppConfig
import com.example.data.BannerItem
import com.example.data.BookItem
import com.example.data.CategoryItem
import com.example.data.CertificateItem
import com.example.data.Course
import com.example.data.CourseChapter
import com.example.data.CourseLesson
import com.example.data.Enrollment
import com.example.data.HomepageSection
import com.example.data.HomepageVersion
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
import com.example.data.StorageFolder
import com.example.data.SupabaseStorageService
import com.example.data.UserProfile
import com.example.data.toFriendlyMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository,
    val storageService: SupabaseStorageService,
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val bulkMcq: BulkMcqController = BulkMcqController(
        repository = repository,
        scope = viewModelScope,
        onFeedback = { msg -> _feedback.value = msg },
    )

    private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _feedback.value = (fsError ?: error).toFriendlyMessage()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val users: StateFlow<List<UserProfile>> = repository.observeAllUsers().safeState(emptyList())
    val courses: StateFlow<List<Course>> = repository.observeAllCourses().safeState(emptyList())
    val books: StateFlow<List<BookItem>> = repository.observeAllBooks().safeState(emptyList())
    val noteSubjects: StateFlow<List<NoteSubject>> = repository.observeNoteSubjects().safeState(emptyList())
    val noteChapters: StateFlow<List<NoteChapter>> = repository.observeNoteChapters().safeState(emptyList())
    val noteSecrets: StateFlow<Map<String, String>> = repository.observeNoteSecrets().safeState(emptyMap())
    val notes: StateFlow<List<NoteItem>> = repository.observeAllNotes().safeState(emptyList())
    val mcqSections: StateFlow<List<McqSection>> = repository.observeMcqSections().safeState(emptyList())
    val mcqDepartments: StateFlow<List<McqDepartment>> = repository.observeMcqDepartments().safeState(emptyList())
    val mcqSubjects: StateFlow<List<McqSubject>> = repository.observeMcqSubjects().safeState(emptyList())
    val quizzes: StateFlow<List<QuizItem>> = repository.observeAllQuizzes().safeState(emptyList())
    val enrollments: StateFlow<List<Enrollment>> = repository.observeAllEnrollments().safeState(emptyList())
    val paymentRequests: StateFlow<List<PaymentRequest>> = repository.observeAllPaymentRequests().safeState(emptyList())
    val paymentMethods: StateFlow<List<PaymentMethod>> = repository.observeAllPaymentMethods().safeState(emptyList())
    val sections: StateFlow<List<HomepageSection>> = repository.observeAllSections().safeState(emptyList())
    val banners: StateFlow<List<BannerItem>> = repository.observeAllBanners().safeState(emptyList())
    val categories: StateFlow<List<CategoryItem>> = repository.observeAllCategories().safeState(emptyList())
    val certificates: StateFlow<List<CertificateItem>> = repository.observeAllCertificates().safeState(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = repository.observeAllNotifications().safeState(emptyList())
    val versions: StateFlow<List<HomepageVersion>> = repository.observeHomepageVersions().safeState(emptyList())
    val homeCustomization: StateFlow<com.example.data.HomeCustomizationConfig> =
        repository.observeHomeCustomization("main").safeState(com.example.data.HomeCustomizationConfig())
    val homeCustomizationDraft: StateFlow<com.example.data.HomeCustomizationConfig> =
        repository.observeHomeCustomization("draft").safeState(com.example.data.HomeCustomizationConfig(id = "draft"))
    val coupons: StateFlow<List<com.example.data.CouponItem>> =
        repository.observeAllCoupons().safeState(emptyList())
    val appUpdateConfig: StateFlow<com.example.data.AppUpdateConfig> =
        repository.observeAppUpdateConfig().safeState(com.example.data.AppUpdateConfig())
    val updateVerifications: StateFlow<List<com.example.data.UpdateVerification>> =
        repository.observeAllUpdateVerifications().safeState(emptyList())
    val combos: StateFlow<List<com.example.data.ComboOffer>> =
        repository.observeAllCombos().safeState(emptyList())
    val comboPurchases: StateFlow<List<com.example.data.ComboPurchase>> =
        repository.observeAllComboPurchases().safeState(emptyList())
    val comboAccessList: StateFlow<List<com.example.data.ComboAccess>> =
        repository.observeAllComboAccess().safeState(emptyList())

    fun clearFeedback() {
        _feedback.value = null
    }

    fun initializeDefaults() = launchOp("Default categories, sections, branding & payment methods initialized.") {
        repository.initializeDefaultStructure()
    }

    fun setUserActive(userId: String, active: Boolean) = launchOp(
        if (active) "Account activated." else "Account deactivated."
    ) {
        repository.setUserActive(userId, active)
    }

    fun saveAppConfig(config: AppConfig) = launchOp("Branding & app settings saved live.") {
        repository.saveAppConfig(config)
    }

    fun saveHomeCustomizationDraft(config: com.example.data.HomeCustomizationConfig) =
        launchOp("Home customization draft saved.") {
            repository.saveHomeCustomization(config, publishLive = false)
        }

    fun publishHomeCustomization(config: com.example.data.HomeCustomizationConfig) =
        launchOp("Home customization published live.") {
            repository.saveHomeCustomization(config, publishLive = true)
        }

    fun saveSection(section: HomepageSection) = launchOp("Homepage section saved.") {
        repository.saveHomepageSection(section)
    }

    fun deleteSection(id: String) = launchOp("Section removed.") {
        repository.deleteHomepageSection(id)
    }

    fun publishHomepageSnapshot(label: String) = launchOp("Homepage version published & saved.") {
        repository.saveHomepageVersionSnapshot(label, "published", sections.value)
    }

    fun saveHomepageDraft(label: String) = launchOp("Draft snapshot saved to history.") {
        repository.saveHomepageVersionSnapshot(label, "draft", sections.value)
    }

    fun restoreVersion(version: HomepageVersion) = launchOp("Version restored.") {
        repository.restoreHomepageVersion(version)
    }

    fun saveBanner(banner: BannerItem) = launchOp("Banner saved.") {
        repository.saveBanner(banner)
    }

    fun deleteBanner(id: String) = launchOp("Banner deleted.") {
        repository.deleteBanner(id)
    }

    fun saveCategory(category: CategoryItem) = launchOp("Category saved.") {
        repository.saveCategory(category)
    }

    fun deleteCategory(id: String) = launchOp("Category deleted.") {
        repository.deleteCategory(id)
    }

    fun saveCourse(course: Course, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveCourse(course)
                    .onSuccess {
                        _feedback.value = "Course saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteCourse(id: String) = launchOp("Course deleted.") {
        repository.deleteCourse(id)
    }

    fun recalculateEnrolledCount(courseId: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.recalculateEnrolledCount(courseId)
                    .onSuccess { count -> _feedback.value = "Synced enrolled count: $count" }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun observeChapters(courseId: String): Flow<List<CourseChapter>> =
        repository.observeChapters(courseId).catch { emit(emptyList()) }

    fun observeLessons(courseId: String): Flow<List<CourseLesson>> =
        repository.observeLessons(courseId).catch { emit(emptyList()) }

    fun observeLessonSecrets(courseId: String): Flow<Map<String, String>> =
        repository.observeLessonSecrets(courseId).catch { emit(emptyMap()) }

    fun addChapter(courseId: String, title: String, orderIndex: Long, status: String = "published") =
        launchOp("Chapter added.") {
            repository.addChapter(courseId, title, orderIndex, status).map { }
        }

    fun updateChapter(chapterId: String, title: String, orderIndex: Long, status: String) =
        launchOp("Chapter updated.") {
            repository.updateChapter(chapterId, title, orderIndex, status)
        }

    fun deleteChapter(courseId: String, chapterId: String) =
        launchOp("Chapter deleted.") {
            repository.deleteChapter(courseId, chapterId)
        }

    fun reorderChapters(orderedIds: List<String>) = launchOp("Chapter order updated.") {
        repository.reorderChapters(orderedIds)
    }

    fun addLesson(lesson: CourseLesson, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.addLesson(lesson)
                    .onSuccess {
                        _feedback.value = if (lesson.status == "published") "Content published." else "Content saved as draft."
                        onDone()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateLesson(lesson: CourseLesson, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.updateLesson(lesson)
                    .onSuccess {
                        _feedback.value = "Content updated."
                        onDone()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteLesson(lessonId: String) = launchOp("Content item deleted.") {
        repository.deleteLesson(lessonId)
    }

    fun reorderLessons(orderedIds: List<String>) = launchOp("Content order updated.") {
        repository.reorderLessons(orderedIds)
    }

    fun addChapterAndLesson(
        courseId: String,
        chapterTitle: String,
        lessonTitle: String,
        lessonType: String,
        contentUrl: String,
        bodyText: String,
        durationMinutes: Long,
        previewFree: Boolean,
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val chapterRes = repository.addChapter(courseId, chapterTitle, 0L)
                val chapterId = chapterRes.getOrElse {
                    _feedback.value = it.toFriendlyMessage("Failed to create chapter.")
                    return@launch
                }
                repository.addLesson(
                    CourseLesson(
                        courseId = courseId,
                        chapterId = chapterId,
                        title = lessonTitle,
                        lessonType = lessonType,
                        contentUrl = contentUrl,
                        bodyText = bodyText,
                        durationMinutes = durationMinutes,
                        orderIndex = 0L,
                        previewFree = previewFree,
                        status = "published",
                    )
                ).onSuccess {
                    _feedback.value = "Chapter & lesson added."
                }.onFailure {
                    _feedback.value = it.toFriendlyMessage()
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveBook(book: BookItem) = launchOp("Book saved to Digital Library.") {
        repository.saveBook(book)
    }

    fun deleteBook(id: String) = launchOp("Book deleted.") {
        repository.deleteBook(id)
    }

    fun saveNoteSubject(subject: NoteSubject, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveNoteSubject(subject)
                    .onSuccess {
                        _feedback.value = "Note subject saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteNoteSubject(id: String) = launchOp("Note subject deleted.") {
        repository.deleteNoteSubject(id)
    }

    fun saveNoteChapter(chapter: NoteChapter, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveNoteChapter(chapter)
                    .onSuccess {
                        _feedback.value = "Note chapter saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteNoteChapter(id: String) = launchOp("Note chapter deleted.") {
        repository.deleteNoteChapter(id)
    }

    fun saveNote(note: NoteItem, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveNote(note)
                    .onSuccess {
                        _feedback.value = "Note saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteNote(id: String) = launchOp("Note deleted.") {
        repository.deleteNote(id)
    }

    fun saveMcqSection(section: McqSection, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveMcqSection(section)
                    .onSuccess {
                        _feedback.value = "MCQ section saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteMcqSection(id: String) = launchOp("MCQ section deleted.") {
        repository.deleteMcqSection(id)
    }

    fun saveMcqDepartment(department: McqDepartment, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveMcqDepartment(department)
                    .onSuccess {
                        _feedback.value = "Department saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteMcqDepartment(id: String, sectionId: String) = launchOp("Department removed. Existing subjects and questions were preserved.") {
        repository.deleteMcqDepartment(id, sectionId)
    }

    fun reorderMcqDepartments(orderedIds: List<String>) = launchOp("Department order updated.") {
        repository.reorderMcqDepartments(orderedIds)
    }

    fun assignSubjectsToDepartment(
        departmentId: String,
        sectionId: String,
        selectedSubjectIds: Set<String>,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.assignSubjectsToDepartment(departmentId, sectionId, selectedSubjectIds)
                    .onSuccess {
                        _feedback.value = "Department subjects updated."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveMcqSubject(subject: McqSubject, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveMcqSubject(subject)
                    .onSuccess {
                        _feedback.value = "MCQ subject saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteMcqSubject(id: String) = launchOp("MCQ subject deleted.") {
        repository.deleteMcqSubject(id)
    }

    fun observeQuizQuestionsForAdmin(quizId: String): Flow<List<QuizQuestion>> =
        repository.observeQuizQuestionsForAdmin(quizId).catch { emit(emptyList()) }

    fun observeQuizQuestionSecretsForAdmin(quizId: String): Flow<List<QuizQuestion>> =
        repository.observeQuizQuestionSecretsForAdmin(quizId).catch { emit(emptyList()) }

    fun saveQuiz(quiz: QuizItem, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveQuiz(quiz)
                    .onSuccess {
                        _feedback.value = "MCQ chapter saved."
                        onCreated(it)
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteQuiz(id: String) = launchOp("MCQ chapter deleted.") {
        repository.deleteQuiz(id)
    }

    fun addQuizQuestion(
        question: QuizQuestion,
        isPaidChapter: Boolean = false,
        linkedCourseId: String = "",
        linkedCourseIds: List<String> = emptyList(),
    ) =
        launchOp("MCQ question added.") {
            repository.addQuizQuestion(question, isPaidChapter, linkedCourseId, linkedCourseIds)
        }

    fun updateQuizQuestion(question: QuizQuestion, isSecret: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.updateQuizQuestion(question, isSecret)
                    .onSuccess {
                        _feedback.value = "Question updated."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deleteQuizQuestion(questionId: String, isSecret: Boolean) = launchOp("Question deleted.") {
        repository.deleteQuizQuestion(questionId, isSecret)
    }

    fun issueCertificate(
        userId: String,
        studentName: String,
        courseId: String,
        courseName: String,
        signatureText: String,
    ) = launchOp("Certificate issued.") {
        repository.issueCertificate(userId, studentName, courseId, courseName, signatureText)
    }

    fun setCertificateStatus(id: String, status: String) = launchOp("Certificate status updated.") {
        repository.setCertificateStatus(id, status)
    }

    fun savePaymentMethod(method: PaymentMethod, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.savePaymentMethod(method)
                    .onSuccess {
                        _feedback.value = "Payment settings saved."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun deletePaymentMethod(id: String) = launchOp("Payment method removed.") {
        repository.deletePaymentMethod(id)
    }

    fun approvePayment(request: PaymentRequest) = launchOp("Payment approved & student enrolled.") {
        repository.approvePayment(request)
    }

    fun rejectPayment(request: PaymentRequest, reason: String) = launchOp("Payment rejected.") {
        repository.rejectPayment(request, reason)
    }

    fun sendNotification(title: String, body: String, category: String, targetUserId: String) =
        launchOp("Notification sent.") {
            repository.sendNotification(title, body, category, targetUserId)
        }

    fun markAdminNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markAdminNotificationRead(notifId)
        }
    }

    fun deleteNotification(id: String) = launchOp("Notification deleted.") {
        repository.deleteNotification(id)
    }

    fun saveCoupon(coupon: com.example.data.CouponItem, isNew: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveCoupon(coupon, isNew)
                    .onSuccess {
                        _feedback.value = if (isNew) "Coupon created." else "Coupon updated."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun setCouponActive(code: String, active: Boolean) = launchOp(
        if (active) "Coupon activated." else "Coupon deactivated."
    ) {
        repository.setCouponActive(code, active)
    }

    fun deleteCoupon(code: String) = launchOp("Coupon deleted. Historical payment records preserved.") {
        repository.deleteCoupon(code)
    }

    fun saveAppUpdateConfig(
        config: com.example.data.AppUpdateConfig,
        newPlainCode: String? = null,
        forceNewCampaign: Boolean = false,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveAppUpdateConfig(config, newPlainCode, forceNewCampaign)
                    .onSuccess { campaignId ->
                        _feedback.value = if (forceNewCampaign || !newPlainCode.isNullOrBlank()) {
                            "New update campaign published ($campaignId)."
                        } else {
                            "App update settings saved."
                        }
                        onSaved(campaignId)
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun uploadFileToSupabase(
        context: Context,
        uri: Uri,
        folder: StorageFolder,
        allowedTypes: Set<String> = storageService.allowedMimeTypes,
        onUploaded: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                storageService.uploadUri(context, uri, folder, allowedTypes)
                    .onSuccess {
                        _feedback.value = "Uploaded ${it.fileName} to Supabase Storage."
                        onUploaded(it.publicUrl)
                    }
                    .onFailure {
                        _feedback.value = it.message ?: "Supabase upload failed."
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveCombo(combo: com.example.data.ComboOffer, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveCombo(combo)
                    .onSuccess {
                        _feedback.value = if (combo.id.isBlank()) "Combo offer created." else "Combo offer updated."
                        onSuccess()
                    }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }

    fun setComboStatus(comboId: String, status: String) = launchOp(
        if (status == "active") "Combo offer activated." else "Combo offer deactivated. Existing buyer access preserved."
    ) {
        repository.setComboStatus(comboId, status)
    }

    fun setComboShowOnHome(comboId: String, showOnHome: Boolean) = launchOp(
        if (showOnHome) "Combo shown on Home Page." else "Combo hidden from Home Page."
    ) {
        repository.setComboShowOnHome(comboId, showOnHome)
    }

    fun deleteCombo(comboId: String) = launchOp(
        "Combo deleted. Purchase history & existing buyer access preserved."
    ) {
        repository.deleteCombo(comboId)
    }

    fun approveComboPurchase(purchase: com.example.data.ComboPurchase) = launchOp(
        "Combo purchase approved & all included content unlocked!"
    ) {
        repository.approveComboPurchase(purchase)
    }

    fun rejectComboPurchase(purchase: com.example.data.ComboPurchase, reason: String) = launchOp(
        "Combo purchase rejected."
    ) {
        repository.rejectComboPurchase(purchase, reason)
    }

    private fun launchOp(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                    .onSuccess { _feedback.value = successMsg }
                    .onFailure { _feedback.value = it.toFriendlyMessage() }
            } finally {
                _busy.value = false
            }
        }
    }
}
