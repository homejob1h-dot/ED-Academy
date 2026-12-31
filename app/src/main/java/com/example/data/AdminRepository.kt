package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireAdminUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Admin must be signed in.")

    private fun <T> Flow<T>.logAndRethrow(path: String): Flow<T> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
        throw error
    }

    private suspend fun writeAudit(action: String, target: String, details: String = "") {
        try {
            val uid = requireAdminUid()
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to uid,
                    "action" to action.take(100),
                    "target" to target.take(200),
                    "details" to details.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Audit log write failure should not crash primary admin workflow
        }
    }

    // --- Real-time Admin Streams ---
    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users").snapshots()
            .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow("users")

    fun observeAllCourses(): Flow<List<Course>> =
        db.collection("courses").snapshots()
            .map { it.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow("courses")

    fun observeAllBooks(): Flow<List<BookItem>> =
        db.collection("books").snapshots()
            .map { it.toObjects(BookItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow("books")

    fun observeNoteSubjects(): Flow<List<NoteSubject>> =
        db.collection("note_subjects").snapshots()
            .map { snap ->
                snap.toObjects(NoteSubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("note_subjects")

    fun observeNoteChapters(): Flow<List<NoteChapter>> =
        db.collection("note_chapters").snapshots()
            .map { snap ->
                snap.toObjects(NoteChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("note_chapters")

    fun observeNoteSecrets(): Flow<Map<String, String>> =
        db.collection("note_secrets").snapshots()
            .map { snap ->
                snap.documents.associate { doc -> doc.id to doc.getString("fileUrl").orEmpty() }
            }
            .logAndRethrow("note_secrets")

    fun observeAllNotes(): Flow<List<NoteItem>> =
        db.collection("notes").snapshots()
            .map { snap ->
                snap.toObjects(NoteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("notes")

    fun observeMcqSections(): Flow<List<McqSection>> =
        db.collection("mcq_sections").snapshots()
            .map { snap ->
                snap.toObjects(McqSection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("mcq_sections")

    fun observeMcqDepartments(): Flow<List<McqDepartment>> =
        db.collection("mcq_departments").snapshots()
            .map { snap ->
                snap.toObjects(McqDepartment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("mcq_departments")

    fun observeMcqSubjects(): Flow<List<McqSubject>> =
        db.collection("mcq_subjects").snapshots()
            .map { snap ->
                snap.toObjects(McqSubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("mcq_subjects")

    fun observeAllQuizzes(): Flow<List<QuizItem>> =
        db.collection("quizzes").snapshots()
            .map { snap ->
                snap.toObjects(QuizItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("quizzes")

    fun observeQuizQuestionsForAdmin(quizId: String): Flow<List<QuizQuestion>> =
        db.collection("quiz_questions").whereEqualTo("quizId", quizId).snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("quiz_questions")

    fun observeQuizQuestionSecretsForAdmin(quizId: String): Flow<List<QuizQuestion>> =
        db.collection("quiz_question_secrets").whereEqualTo("quizId", quizId).snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("quiz_question_secrets")

    fun observeAllEnrollments(): Flow<List<Enrollment>> =
        db.collection("enrollments").snapshots()
            .map { it.toObjects(Enrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow("enrollments")

    fun observeAllPaymentRequests(): Flow<List<PaymentRequest>> =
        db.collection("payment_requests").snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow("payment_requests")

    fun observeAllPaymentMethods(): Flow<List<PaymentMethod>> =
        db.collection("payment_methods").snapshots()
            .map { snap ->
                snap.toObjects(PaymentMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("payment_methods")

    fun observeAllSections(): Flow<List<HomepageSection>> =
        db.collection("homepage_sections").snapshots()
            .map { snap ->
                snap.toObjects(HomepageSection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("homepage_sections")

    fun observeAllBanners(): Flow<List<BannerItem>> =
        db.collection("banners").snapshots()
            .map { snap ->
                snap.toObjects(BannerItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("banners")

    fun observeAllCategories(): Flow<List<CategoryItem>> =
        db.collection("categories").snapshots()
            .map { snap ->
                snap.toObjects(CategoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("categories")

    fun observeAllCertificates(): Flow<List<CertificateItem>> =
        db.collection("certificates").snapshots()
            .map { it.toObjects(CertificateItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow("certificates")

    fun observeAllNotifications(): Flow<List<NotificationItem>> =
        db.collection("notifications").snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow("notifications")

    fun observeHomepageVersions(): Flow<List<HomepageVersion>> =
        db.collection("homepage_versions").snapshots()
            .map { snap ->
                snap.toObjects(HomepageVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow("homepage_versions")

    // --- User Management ---
    suspend fun setUserActive(userId: String, active: Boolean): Result<Unit> = runAdminWrite("users/$userId") {
        db.collection("users").document(userId).update(
            mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit(if (active) "ACTIVATE_USER" else "DEACTIVATE_USER", userId)
    }

    // --- App Config & Branding ---
    suspend fun saveAppConfig(config: AppConfig): Result<Unit> = runAdminWrite("app_config/main") {
        val uid = requireAdminUid()
        val payload = mapOf(
            "appName" to config.appName.trim().ifBlank { "Ed Academy" }.take(60),
            "logoUrl" to config.logoUrl.trim().take(1000),
            "welcomeTitle" to config.welcomeTitle.trim().take(120),
            "welcomeSubtitle" to config.welcomeSubtitle.trim().take(300),
            "headerText" to config.headerText.trim().take(160),
            "primaryColorHex" to normalizeHex(config.primaryColorHex, "#21834B"),
            "secondaryColorHex" to normalizeHex(config.secondaryColorHex, "#E8F5EC"),
            "backgroundColorHex" to normalizeHex(config.backgroundColorHex, "#FFFFFF"),
            "supportEmail" to config.supportEmail.trim().take(200),
            "supportPhone" to config.supportPhone.trim().take(40),
            "website" to config.website.trim().take(300),
            "facebookUrl" to config.facebookUrl.trim().take(300),
            "youtubeUrl" to config.youtubeUrl.trim().take(300),
            "privacyPolicy" to config.privacyPolicy.take(10000),
            "termsConditions" to config.termsConditions.take(10000),
            "aboutUs" to config.aboutUs.take(5000),
            "contactUs" to config.contactUs.take(2000),
            "bannerAutoSlide" to config.bannerAutoSlide,
            "bannerSlideSeconds" to config.bannerSlideSeconds.coerceIn(2L, 30L),
            "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to uid,
        )
        db.collection("app_config").document("main").set(payload).await()
        writeAudit("UPDATE_APP_CONFIG", "app_config/main", config.appName)
    }

    // --- Independent Home Page Customization (Draft & Live) ---
    fun observeHomeCustomization(docId: String = "main"): Flow<HomeCustomizationConfig> =
        db.collection("home_customization").document(docId)
            .snapshots()
            .map { snap ->
                snap.toObject(
                    HomeCustomizationConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: HomeCustomizationConfig(id = docId)
            }
            .logAndRethrow("home_customization/$docId")

    suspend fun saveHomeCustomization(
        config: HomeCustomizationConfig,
        publishLive: Boolean,
    ): Result<Unit> = runAdminWrite(if (publishLive) "home_customization/main" else "home_customization/draft") {
        val uid = requireAdminUid()
        val batch = db.batch()
        val draftData = config.toFirestoreMap(uid, if (publishLive) "published" else "draft", ::normalizeHex)
        batch.set(db.collection("home_customization").document("draft"), draftData)
        if (publishLive) {
            val liveData = config.toFirestoreMap(uid, "published", ::normalizeHex)
            batch.set(db.collection("home_customization").document("main"), liveData)
        }
        batch.commit().await()
        writeAudit(
            if (publishLive) "PUBLISH_HOME_CUSTOMIZATION" else "SAVE_HOME_CUSTOMIZATION_DRAFT",
            if (publishLive) "home_customization/main" else "home_customization/draft",
        )
    }

    // --- Homepage Sections & Versions ---
    suspend fun saveHomepageSection(section: HomepageSection): Result<Unit> =
        runAdminWrite("homepage_sections") {
            val uid = requireAdminUid()
            val ref = if (section.id.isBlank()) {
                db.collection("homepage_sections").document()
            } else {
                db.collection("homepage_sections").document(section.id)
            }
            val map = mutableMapOf<String, Any>(
                "title" to section.title.trim().ifBlank { "Section" }.take(100),
                "description" to section.description.trim().take(300),
                "sectionType" to section.sectionType.trim().ifBlank { SectionTypes.POPULAR_COURSES },
                "orderIndex" to section.orderIndex.coerceIn(0L, 500L),
                "visible" to section.visible,
                "status" to if (section.status == "draft") "draft" else "published",
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid,
            )
            if (section.id.isBlank()) {
                map["createdAt"] = FieldValue.serverTimestamp()
                ref.set(map).await()
            } else {
                ref.update(map).await()
            }
            writeAudit("SAVE_SECTION", ref.id, section.title)
        }

    suspend fun deleteHomepageSection(id: String): Result<Unit> = runAdminWrite("homepage_sections/$id") {
        db.collection("homepage_sections").document(id).delete().await()
        writeAudit("DELETE_SECTION", id)
    }

    suspend fun saveHomepageVersionSnapshot(label: String, status: String, sections: List<HomepageSection>): Result<Unit> =
        runAdminWrite("homepage_versions") {
            val uid = requireAdminUid()
            val summary = sections.sortedBy { it.orderIndex }
                .joinToString("\n") { "${it.orderIndex}|${it.sectionType}|${it.visible}|${it.status}|${it.title}" }
            db.collection("homepage_versions").document().set(
                mapOf(
                    "label" to label.trim().ifBlank { "Snapshot" }.take(120),
                    "snapshotText" to summary.take(50000),
                    "status" to if (status == "published") "published" else "draft",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to uid,
                )
            ).await()
        }

    suspend fun restoreHomepageVersion(version: HomepageVersion): Result<Unit> =
        runAdminWrite("homepage_versions/${version.id}") {
            val uid = requireAdminUid()
            val lines = version.snapshotText.lines().filter { it.contains("|") }
            val batch = db.batch()
            val existing = db.collection("homepage_sections").get().await()
            existing.documents.forEach { batch.delete(it.reference) }
            lines.forEachIndexed { idx, line ->
                val parts = line.split("|", limit = 5)
                if (parts.size == 5) {
                    val ref = db.collection("homepage_sections").document()
                    batch.set(
                        ref,
                        mapOf(
                            "orderIndex" to (parts[0].toLongOrNull() ?: idx.toLong()),
                            "sectionType" to parts[1].take(60),
                            "visible" to parts[2].toBooleanStrictOrNull().let { it ?: true },
                            "status" to if (parts[3] == "draft") "draft" else "published",
                            "title" to parts[4].take(100),
                            "description" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "updatedBy" to uid,
                        ),
                    )
                }
            }
            batch.commit().await()
            writeAudit("RESTORE_HOMEPAGE_VERSION", version.id, version.label)
        }

    // --- Banners ---
    suspend fun saveBanner(banner: BannerItem): Result<Unit> = runAdminWrite("banners") {
        val ref = if (banner.id.isBlank()) db.collection("banners").document() else db.collection("banners").document(banner.id)
        val map = mutableMapOf<String, Any>(
            "title" to banner.title.trim().take(120),
            "subtitle" to banner.subtitle.trim().take(300),
            "imageUrl" to banner.imageUrl.trim().take(1000),
            "buttonText" to banner.buttonText.trim().take(40),
            "destination" to banner.destination.trim().take(100),
            "orderIndex" to banner.orderIndex.coerceIn(0L, 200L),
            "active" to banner.active,
            "showTextOverlay" to banner.showTextOverlay,
            "showCtaButton" to banner.showCtaButton,
            "ctaBgColorHex" to normalizeHex(banner.ctaBgColorHex, "#176036"),
            "ctaTextColorHex" to normalizeHex(banner.ctaTextColorHex, "#FFFFFF"),
            "ctaPosition" to if (banner.ctaPosition in listOf("bottom_end", "bottom_start", "center_start")) banner.ctaPosition else "bottom_end",
            "showGradient" to banner.showGradient,
            "gradientIntensity" to banner.gradientIntensity.coerceIn(0.0, 1.0),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (banner.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        writeAudit("SAVE_BANNER", ref.id, banner.title)
    }

    suspend fun deleteBanner(id: String): Result<Unit> = runAdminWrite("banners/$id") {
        db.collection("banners").document(id).delete().await()
        writeAudit("DELETE_BANNER", id)
    }

    // --- Categories ---
    suspend fun saveCategory(category: CategoryItem): Result<Unit> = runAdminWrite("categories") {
        val ref = if (category.id.isBlank()) db.collection("categories").document() else db.collection("categories").document(category.id)
        val map = mutableMapOf<String, Any>(
            "name" to category.name.trim().take(80),
            "description" to category.description.trim().take(300),
            "iconName" to category.iconName.trim().take(60),
            "imageUrl" to category.imageUrl.trim().take(1000),
            "scope" to if (category.scope in listOf("library", "course", "both", "notes")) category.scope else "both",
            "orderIndex" to category.orderIndex.coerceIn(0L, 500L),
            "active" to category.active,
            "status" to if (category.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (category.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
    }

    suspend fun deleteCategory(id: String): Result<Unit> = runAdminWrite("categories/$id") {
        db.collection("categories").document(id).delete().await()
    }

    // --- Courses, Chapters & Lessons ---
    suspend fun saveCourse(course: Course): Result<Unit> = runAdminWrite("courses") {
        val uid = requireAdminUid()
        val ref = if (course.id.isBlank()) db.collection("courses").document() else db.collection("courses").document(course.id)
        val map = mutableMapOf<String, Any>(
            "title" to course.title.trim().take(160),
            "description" to course.description.trim().take(5000),
            "instructor" to course.instructor.trim().ifBlank { "Ed Academy Faculty" }.take(120),
            "category" to course.category.trim().ifBlank { "General" }.take(80),
            "coverUrl" to course.coverUrl.trim().take(1000),
            "homepageSectionId" to course.effectiveHomepageSectionIds().firstOrNull().orEmpty().take(128),
            "homepageSectionIds" to course.effectiveHomepageSectionIds().take(30),
            "lessonCount" to course.lessonCount.coerceIn(0L, 2000L),
            "price" to if (course.freeCourse) 0.0 else course.price.coerceIn(0.0, 1000000.0),
            "originalPrice" to if (course.freeCourse) 0.0 else course.originalPrice.coerceIn(0.0, 1000000.0),
            "offer_price" to if (course.freeCourse) 0.0 else course.offer_price.coerceIn(0.0, 1000000.0),
            "discount_text" to course.discount_text.trim().take(60),
            "base_students" to course.base_students.coerceIn(0L, 10000000L),
            "freeCourse" to course.freeCourse,
            "rating" to course.rating.coerceIn(0.0, 5.0),
            "reviewCount" to course.reviewCount.coerceIn(0L, 10000000L),
            "featured" to course.featured,
            "courseIncludes" to FeatureHelpers.sanitizeCourseIncludes(course.courseIncludes),
            "status" to if (course.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (course.id.isBlank()) {
            map["enrolled_count"] = 0L
            map["createdAt"] = FieldValue.serverTimestamp()
            map["createdBy"] = uid
            ref.set(map).await()
        } else {
            // Preserve enrolled_count on ordinary edits so Admin never accidentally overwrites it.
            ref.update(map).await()
        }
        writeAudit("SAVE_COURSE", ref.id, course.title)
    }

    suspend fun recalculateEnrolledCount(courseId: String): Result<Long> {
        var syncedCount = 0L
        return runAdminWrite("courses/$courseId") {
            val snap = db.collection("enrollments")
                .whereEqualTo("courseId", courseId)
                .get()
                .await()
            val uniqueActiveStudents = snap.documents
                .filter { it.getString("status") == "active" }
                .mapNotNull { it.getString("userId")?.takeIf(String::isNotBlank) }
                .toSet()
                .size
                .toLong()
            db.collection("courses").document(courseId)
                .update(
                    mapOf(
                        "enrolled_count" to uniqueActiveStudents,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            writeAudit("SYNC_ENROLLED_COUNT", courseId, uniqueActiveStudents.toString())
            syncedCount = uniqueActiveStudents
        }.map { syncedCount }
    }

    suspend fun deleteCourse(id: String): Result<Unit> = runAdminWrite("courses/$id") {
        db.collection("courses").document(id).delete().await()
        writeAudit("DELETE_COURSE", id)
    }

    fun observeChapters(courseId: String): Flow<List<CourseChapter>> =
        db.collection("course_chapters")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CourseChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("course_chapters")

    fun observeLessons(courseId: String): Flow<List<CourseLesson>> =
        db.collection("course_lessons")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CourseLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow("course_lessons")

    fun observeLessonSecrets(courseId: String): Flow<Map<String, String>> =
        db.collection("course_lesson_secrets")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc ->
                    doc.id to doc.getString("contentUrl").orEmpty()
                }
            }
            .logAndRethrow("course_lesson_secrets")

    suspend fun addChapter(
        courseId: String,
        title: String,
        orderIndex: Long,
        status: String = "published",
    ): Result<String> =
        runAdminWriteWithValue("course_chapters") {
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Chapter title cannot be empty." }
            val ref = db.collection("course_chapters").document()
            ref.set(
                mapOf(
                    "courseId" to courseId,
                    "title" to cleanTitle,
                    "orderIndex" to orderIndex.coerceIn(0L, 500L),
                    "status" to if (status == "draft") "draft" else "published",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            writeAudit("ADD_CHAPTER", ref.id, cleanTitle)
            ref.id
        }

    suspend fun updateChapter(
        chapterId: String,
        title: String,
        orderIndex: Long,
        status: String,
    ): Result<Unit> = runAdminWrite("course_chapters/$chapterId") {
        val cleanTitle = title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "Chapter title cannot be empty." }
        db.collection("course_chapters").document(chapterId).update(
            mapOf(
                "title" to cleanTitle,
                "orderIndex" to orderIndex.coerceIn(0L, 500L),
                "status" to if (status == "draft") "draft" else "published",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAudit("UPDATE_CHAPTER", chapterId, cleanTitle)
    }

    suspend fun deleteChapter(courseId: String, chapterId: String): Result<Unit> =
        runAdminWrite("course_chapters/$chapterId") {
            val childLessons = db.collection("course_lessons")
                .whereEqualTo("courseId", courseId)
                .get()
                .await()
                .documents
                .filter { it.getString("chapterId") == chapterId }
            val batch = db.batch()
            childLessons.forEach {
                batch.delete(it.reference)
                batch.delete(db.collection("course_lesson_secrets").document(it.id))
            }
            batch.delete(db.collection("course_chapters").document(chapterId))
            batch.commit().await()
            writeAudit("DELETE_CHAPTER", chapterId, "Removed chapter and ${childLessons.size} items")
        }

    suspend fun reorderChapters(orderedIds: List<String>): Result<Unit> =
        runAdminWrite("course_chapters") {
            val batch = db.batch()
            orderedIds.forEachIndexed { idx, id ->
                batch.update(
                    db.collection("course_chapters").document(id),
                    mapOf(
                        "orderIndex" to idx.toLong().coerceIn(0L, 500L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        }

    suspend fun addLesson(lesson: CourseLesson): Result<Unit> = runAdminWrite("course_lessons") {
        val cleanTitle = lesson.title.trim().take(160)
        require(cleanTitle.isNotEmpty()) { "Content title cannot be empty." }
        val validType = if (lesson.lessonType in CourseContentTypes.allValid) lesson.lessonType else CourseContentTypes.LINK
        val rawUrl = lesson.contentUrl.trim().take(1000)
        val lessonRef = db.collection("course_lessons").document()
        val secretRef = db.collection("course_lesson_secrets").document(lessonRef.id)
        val batch = db.batch()
        batch.set(
            lessonRef,
            mapOf(
                "courseId" to lesson.courseId,
                "chapterId" to lesson.chapterId,
                "title" to cleanTitle,
                "lessonType" to validType,
                // Paid content URLs are stored exclusively in course_lesson_secrets.
                "contentUrl" to if (lesson.previewFree) rawUrl else "",
                "bodyText" to lesson.bodyText.trim().take(10000),
                "durationMinutes" to lesson.durationMinutes.coerceIn(0L, 1440L),
                "orderIndex" to lesson.orderIndex.coerceIn(0L, 500L),
                "previewFree" to lesson.previewFree,
                "status" to if (lesson.status == "draft") "draft" else "published",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (!lesson.previewFree && rawUrl.isNotEmpty()) {
            batch.set(
                secretRef,
                mapOf(
                    "courseId" to lesson.courseId,
                    "chapterId" to lesson.chapterId,
                    "contentUrl" to rawUrl,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.commit().await()
        writeAudit("ADD_COURSE_CONTENT", lessonRef.id, "$validType (${if (lesson.previewFree) "free" else "paid"}): $cleanTitle")
    }

    suspend fun updateLesson(lesson: CourseLesson): Result<Unit> =
        runAdminWrite("course_lessons/${lesson.id}") {
            val cleanTitle = lesson.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Content title cannot be empty." }
            val validType = if (lesson.lessonType in CourseContentTypes.allValid) lesson.lessonType else CourseContentTypes.LINK
            val lessonRef = db.collection("course_lessons").document(lesson.id)
            val secretRef = db.collection("course_lesson_secrets").document(lesson.id)
            val resolvedUrl = lesson.contentUrl.trim().take(1000).ifBlank {
                runCatching { secretRef.get().await().getString("contentUrl").orEmpty() }.getOrDefault("")
            }
            val batch = db.batch()
            batch.update(
                lessonRef,
                mapOf(
                    "chapterId" to lesson.chapterId,
                    "title" to cleanTitle,
                    "lessonType" to validType,
                    // Always keep public contentUrl empty when Paid; restore it when switched to Free Preview.
                    "contentUrl" to if (lesson.previewFree) resolvedUrl else "",
                    "bodyText" to lesson.bodyText.trim().take(10000),
                    "durationMinutes" to lesson.durationMinutes.coerceIn(0L, 1440L),
                    "orderIndex" to lesson.orderIndex.coerceIn(0L, 500L),
                    "previewFree" to lesson.previewFree,
                    "status" to if (lesson.status == "draft") "draft" else "published",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (lesson.previewFree) {
                batch.delete(secretRef)
            } else if (resolvedUrl.isNotEmpty()) {
                batch.set(
                    secretRef,
                    mapOf(
                        "courseId" to lesson.courseId,
                        "chapterId" to lesson.chapterId,
                        "contentUrl" to resolvedUrl,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            writeAudit("UPDATE_COURSE_CONTENT", lesson.id, "$validType (${if (lesson.previewFree) "free" else "paid"}): $cleanTitle")
        }

    suspend fun deleteLesson(lessonId: String): Result<Unit> =
        runAdminWrite("course_lessons/$lessonId") {
            val batch = db.batch()
            batch.delete(db.collection("course_lessons").document(lessonId))
            batch.delete(db.collection("course_lesson_secrets").document(lessonId))
            batch.commit().await()
            writeAudit("DELETE_COURSE_CONTENT", lessonId)
        }

    suspend fun reorderLessons(orderedIds: List<String>): Result<Unit> =
        runAdminWrite("course_lessons") {
            val batch = db.batch()
            orderedIds.forEachIndexed { idx, id ->
                batch.update(
                    db.collection("course_lessons").document(id),
                    mapOf(
                        "orderIndex" to idx.toLong().coerceIn(0L, 500L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        }

    // --- Books ---
    suspend fun saveBook(book: BookItem): Result<Unit> = runAdminWrite("books") {
        val uid = requireAdminUid()
        val ref = if (book.id.isBlank()) db.collection("books").document() else db.collection("books").document(book.id)
        val validPerm = if (BookPermissions.all.any { it.first == book.permission }) book.permission else BookPermissions.READ_ONLY
        val map = mutableMapOf<String, Any>(
            "title" to book.title.trim().take(160),
            "author" to book.author.trim().ifBlank { "Unknown Author" }.take(120),
            "description" to book.description.trim().take(4000),
            "category" to book.category.trim().ifBlank { "General Knowledge" }.take(80),
            "coverUrl" to book.coverUrl.trim().take(1000),
            "pdfUrl" to book.pdfUrl.trim().take(1000),
            "permission" to validPerm,
            "status" to if (book.status == "draft") "draft" else "published",
            "pageCount" to book.pageCount.coerceIn(0L, 10000L),
            "price" to book.price.coerceIn(0.0, 1000000.0),
            "originalPrice" to book.originalPrice.coerceIn(0.0, 1000000.0),
            "rating" to book.rating.coerceIn(0.0, 5.0),
            "reviewCount" to book.reviewCount.coerceIn(0L, 10000000L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (book.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            map["createdBy"] = uid
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        writeAudit("SAVE_BOOK", ref.id, book.title)
    }

    suspend fun deleteBook(id: String): Result<Unit> = runAdminWrite("books/$id") {
        db.collection("books").document(id).delete().await()
    }

    // --- Notes Subjects, Chapters & URL-Based Notes ---
    suspend fun saveNoteSubject(subject: NoteSubject): Result<String> = runAdminWriteWithValue("note_subjects") {
        val ref = if (subject.id.isBlank()) db.collection("note_subjects").document() else db.collection("note_subjects").document(subject.id)
        val cleanAccess = if (subject.accessType == "paid") "paid" else "free"
        val effectiveIds = if (cleanAccess == "paid") subject.effectiveCourseIds() else emptyList()
        val map = mutableMapOf<String, Any>(
            "name" to subject.name.trim().ifBlank { "Subject" }.take(120),
            "description" to subject.description.trim().take(500),
            "imageUrl" to subject.imageUrl.trim().take(1000),
            "categoryId" to subject.categoryId.trim().take(128),
            "orderIndex" to subject.orderIndex.coerceIn(0L, 500L),
            "active" to subject.active,
            "status" to if (subject.status == "draft") "draft" else "published",
            "accessType" to cleanAccess,
            "linkedCourseId" to effectiveIds.firstOrNull().orEmpty().take(128),
            "linkedCourseIds" to effectiveIds,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (subject.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        // Keep child notes aligned with subject-level paid/free protection if updated.
        if (subject.id.isNotBlank()) {
            syncNotesProtectionForSubject(subject.id)
        }
        writeAudit("SAVE_NOTE_SUBJECT", ref.id, subject.name)
        ref.id
    }

    suspend fun deleteNoteSubject(id: String): Result<Unit> = runAdminWrite("note_subjects/$id") {
        db.collection("note_subjects").document(id).delete().await()
        writeAudit("DELETE_NOTE_SUBJECT", id)
    }

    suspend fun saveNoteChapter(chapter: NoteChapter): Result<String> = runAdminWriteWithValue("note_chapters") {
        val ref = if (chapter.id.isBlank()) db.collection("note_chapters").document() else db.collection("note_chapters").document(chapter.id)
        val cleanAccess = if (chapter.accessType == "paid") "paid" else "free"
        val effectiveIds = if (cleanAccess == "paid") chapter.effectiveCourseIds() else emptyList()
        val map = mutableMapOf<String, Any>(
            "subjectId" to chapter.subjectId.trim().take(128),
            "title" to chapter.title.trim().ifBlank { "Chapter" }.take(160),
            "description" to chapter.description.trim().take(500),
            "orderIndex" to chapter.orderIndex.coerceIn(0L, 500L),
            "status" to if (chapter.status == "draft") "draft" else "published",
            "accessType" to cleanAccess,
            "linkedCourseId" to effectiveIds.firstOrNull().orEmpty().take(128),
            "linkedCourseIds" to effectiveIds,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (chapter.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        if (chapter.id.isNotBlank()) {
            syncNotesProtectionForChapter(chapter.id)
        }
        writeAudit("SAVE_NOTE_CHAPTER", ref.id, chapter.title)
        ref.id
    }

    suspend fun deleteNoteChapter(id: String): Result<Unit> = runAdminWrite("note_chapters/$id") {
        db.collection("note_chapters").document(id).delete().await()
        writeAudit("DELETE_NOTE_CHAPTER", id)
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractCourseIdsFromSnap(snap: DocumentSnapshot?, singleField: String = "linkedCourseId", listField: String = "linkedCourseIds"): List<String> {
        if (snap == null || !snap.exists()) return emptyList()
        val single = snap.getString(singleField).orEmpty()
        val list = (snap.get(listField) as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        return AccessControlHelpers.mergeCourseIds(single, list)
    }

    private suspend fun syncNotesProtectionForSubject(subjectId: String) {
        val subjectSnap = db.collection("note_subjects").document(subjectId).get().await()
        val subjPaid = subjectSnap.getString("accessType") == "paid"
        val subjCourses = extractCourseIdsFromSnap(subjectSnap)
        val chapterSnaps = db.collection("note_chapters").get().await().documents
            .filter { it.getString("subjectId") == subjectId }
            .associateBy { it.id }
        val noteDocs = db.collection("notes").get().await().documents
            .filter { it.getString("subjectId") == subjectId }
        applyNoteProtectionSync(noteDocs, subjPaid, subjCourses, chapterSnaps)
    }

    private suspend fun syncNotesProtectionForChapter(chapterId: String) {
        val chapterSnap = db.collection("note_chapters").document(chapterId).get().await()
        val subjectId = chapterSnap.getString("subjectId").orEmpty()
        val subjectSnap = if (subjectId.isNotBlank()) db.collection("note_subjects").document(subjectId).get().await() else null
        val subjPaid = subjectSnap?.getString("accessType") == "paid"
        val subjCourses = extractCourseIdsFromSnap(subjectSnap)
        val chapterMap = mapOf(chapterId to chapterSnap)
        val noteDocs = db.collection("notes").get().await().documents
            .filter { it.getString("chapterId") == chapterId }
        applyNoteProtectionSync(noteDocs, subjPaid, subjCourses, chapterMap)
    }

    private suspend fun applyNoteProtectionSync(
        noteDocs: List<DocumentSnapshot>,
        subjPaid: Boolean,
        subjCourses: List<String>,
        chapterMap: Map<String, DocumentSnapshot>,
    ) {
        if (noteDocs.isEmpty()) return
        val batch = db.batch()
        for (doc in noteDocs) {
            val chapterId = doc.getString("chapterId").orEmpty()
            val subjectId = doc.getString("subjectId").orEmpty()
            val chDoc = chapterMap[chapterId]
            val chPaid = chDoc?.getString("accessType") == "paid"
            val chCourses = extractCourseIdsFromSnap(chDoc)
            val noteOwnPaid = doc.getString("accessType") == "paid"
            val effectivePaid = noteOwnPaid || chPaid || subjPaid
            val noteCourses = extractCourseIdsFromSnap(doc)
            val effectiveCourses = AccessControlHelpers.mergeCourseIds(
                "",
                noteCourses.ifEmpty { chCourses.ifEmpty { subjCourses } },
            )
            val primaryCourse = effectiveCourses.firstOrNull().orEmpty().take(128)
            val secretRef = db.collection("note_secrets").document(doc.id)
            val publicUrl = doc.getString("fileUrl").orEmpty()
            val secretSnap = secretRef.get().await()
            val oldIndexedCourses = extractCourseIdsFromSnap(secretSnap)
            val secretUrl = secretSnap.getString("fileUrl").orEmpty()
            val realUrl = publicUrl.ifBlank { secretUrl }
            if (effectivePaid) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "accessType" to "paid",
                        "linkedCourseId" to primaryCourse,
                        "linkedCourseIds" to effectiveCourses,
                        "fileUrl" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                if (realUrl.isNotBlank()) {
                    val secretPayload = mapOf(
                        "noteId" to doc.id,
                        "subjectId" to subjectId.take(128),
                        "chapterId" to chapterId.take(128),
                        "linkedCourseId" to primaryCourse,
                        "linkedCourseIds" to effectiveCourses,
                        "fileUrl" to realUrl.take(1000),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(secretRef, secretPayload)
                    // Sync per-course secret index for OR-based access
                    effectiveCourses.forEach { cid ->
                        batch.set(
                            db.collection("note_course_secrets").document(cid).collection("items").document(doc.id),
                            secretPayload,
                        )
                    }
                    // Delete removed course indices immediately
                    (oldIndexedCourses - effectiveCourses.toSet()).forEach { removedCid ->
                        batch.delete(
                            db.collection("note_course_secrets").document(removedCid).collection("items").document(doc.id)
                        )
                    }
                }
            }
        }
        batch.commit().await()
    }

    suspend fun saveNote(note: NoteItem): Result<Unit> = runAdminWrite("notes") {
        val uid = requireAdminUid()
        val ref = if (note.id.isBlank()) db.collection("notes").document() else db.collection("notes").document(note.id)
        val secretRef = db.collection("note_secrets").document(ref.id)
        val validType = if (NoteTypes.all.any { it.first == note.noteType }) note.noteType else "pdf"
        val cleanContentType = when {
            note.contentType in listOf("pdf", "image", "text") -> note.contentType
            validType == "image" -> "image"
            validType == "pdf" -> "pdf"
            else -> ""
        }
        var effectivePaid = note.accessType == "paid"
        var effectiveCourseIds = note.effectiveCourseIds()
        if (note.chapterId.isNotBlank()) {
            val ch = runCatching { db.collection("note_chapters").document(note.chapterId).get().await() }.getOrNull()
            if (ch != null && ch.exists()) {
                if (ch.getString("accessType") == "paid") effectivePaid = true
                if (effectiveCourseIds.isEmpty()) effectiveCourseIds = extractCourseIdsFromSnap(ch)
            }
        }
        if (note.subjectId.isNotBlank()) {
            val sub = runCatching { db.collection("note_subjects").document(note.subjectId).get().await() }.getOrNull()
            if (sub != null && sub.exists()) {
                if (sub.getString("accessType") == "paid") effectivePaid = true
                if (effectiveCourseIds.isEmpty()) effectiveCourseIds = extractCourseIdsFromSnap(sub)
            }
        }
        if (!effectivePaid) effectiveCourseIds = emptyList()
        val primaryCourseId = effectiveCourseIds.firstOrNull().orEmpty().take(128)
        val existingSecretSnap = if (note.id.isNotBlank()) {
            runCatching { secretRef.get().await() }.getOrNull()
        } else null
        val oldCourseIds = extractCourseIdsFromSnap(existingSecretSnap)
        val rawUrl = note.fileUrl.trim().take(1000).ifBlank {
            existingSecretSnap?.getString("fileUrl").orEmpty()
        }
        val map = mutableMapOf<String, Any>(
            "title" to note.title.trim().take(160),
            "description" to note.description.trim().take(2000),
            "className" to note.className.trim().take(80),
            "subject" to note.subject.trim().ifBlank { "General" }.take(100),
            "chapter" to note.chapter.trim().take(120),
            "categoryId" to note.categoryId.trim().take(128),
            "categoryName" to note.categoryName.trim().take(120),
            "subjectId" to note.subjectId.trim().take(128),
            "chapterId" to note.chapterId.trim().take(128),
            "noteType" to validType,
            "contentType" to cleanContentType,
            "contentText" to note.contentText.trim().take(20000),
            // Paid note URLs are stored exclusively in note_secrets & note_course_secrets.
            "fileUrl" to if (effectivePaid) "" else rawUrl,
            "orderIndex" to note.orderIndex.coerceIn(0L, 500L),
            "accessType" to if (effectivePaid) "paid" else "free",
            "linkedCourseId" to primaryCourseId,
            "linkedCourseIds" to effectiveCourseIds,
            "status" to if (note.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val batch = db.batch()
        if (note.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            map["createdBy"] = uid
            batch.set(ref, map)
        } else {
            batch.update(ref, map)
        }
        if (effectivePaid && rawUrl.isNotEmpty()) {
            val secretPayload = mapOf(
                "noteId" to ref.id,
                "subjectId" to note.subjectId.trim().take(128),
                "chapterId" to note.chapterId.trim().take(128),
                "linkedCourseId" to primaryCourseId,
                "linkedCourseIds" to effectiveCourseIds,
                "fileUrl" to rawUrl,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(secretRef, secretPayload)
            effectiveCourseIds.forEach { cid ->
                batch.set(
                    db.collection("note_course_secrets").document(cid).collection("items").document(ref.id),
                    secretPayload,
                )
            }
            (oldCourseIds - effectiveCourseIds.toSet()).forEach { removedCid ->
                batch.delete(
                    db.collection("note_course_secrets").document(removedCid).collection("items").document(ref.id)
                )
            }
        } else if (!effectivePaid && note.id.isNotBlank()) {
            batch.delete(secretRef)
            oldCourseIds.forEach { removedCid ->
                batch.delete(
                    db.collection("note_course_secrets").document(removedCid).collection("items").document(ref.id)
                )
            }
        }
        batch.commit().await()
        writeAudit("SAVE_NOTE", ref.id, "${if (effectivePaid) "paid" else "free"}: ${note.title}")
    }

    suspend fun deleteNote(id: String): Result<Unit> = runAdminWrite("notes/$id") {
        val secretSnap = runCatching { db.collection("note_secrets").document(id).get().await() }.getOrNull()
        val oldCourses = extractCourseIdsFromSnap(secretSnap)
        val batch = db.batch()
        batch.delete(db.collection("notes").document(id))
        batch.delete(db.collection("note_secrets").document(id))
        oldCourses.forEach { cid ->
            batch.delete(db.collection("note_course_secrets").document(cid).collection("items").document(id))
        }
        batch.commit().await()
    }

    // --- MCQ Sections, Subjects, Chapters (Quizzes) & Protected Questions ---
    suspend fun saveMcqSection(section: McqSection): Result<String> = runAdminWriteWithValue("mcq_sections") {
        val ref = if (section.id.isBlank()) db.collection("mcq_sections").document() else db.collection("mcq_sections").document(section.id)
        val map = mutableMapOf<String, Any>(
            "name" to section.name.trim().ifBlank { "Section" }.take(120),
            "description" to section.description.trim().take(500),
            "orderIndex" to section.orderIndex.coerceIn(0L, 500L),
            "active" to section.active,
            "status" to if (section.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (section.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        writeAudit("SAVE_MCQ_SECTION", ref.id, section.name)
        ref.id
    }

    suspend fun deleteMcqSection(id: String): Result<Unit> = runAdminWrite("mcq_sections/$id") {
        db.collection("mcq_sections").document(id).delete().await()
        writeAudit("DELETE_MCQ_SECTION", id)
    }

    suspend fun saveMcqDepartment(department: McqDepartment): Result<String> = runAdminWriteWithValue("mcq_departments") {
        val ref = if (department.id.isBlank()) {
            db.collection("mcq_departments").document()
        } else {
            db.collection("mcq_departments").document(department.id)
        }
        val cleanSectionId = department.sectionId.trim().take(128)
        require(cleanSectionId.isNotEmpty()) { "Please select an education level for this department." }
        val map = mutableMapOf<String, Any>(
            "sectionId" to cleanSectionId,
            "name" to department.name.trim().ifBlank { "Department" }.take(120),
            "description" to department.description.trim().take(500),
            "orderIndex" to department.orderIndex.coerceIn(0L, 500L),
            "active" to department.active,
            "status" to if (department.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (department.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        writeAudit("SAVE_MCQ_DEPARTMENT", ref.id, department.name)
        ref.id
    }

    /**
     * Safely deletes a department document ONLY. Subjects, chapters, and questions
     * are preserved; stale department ID references are cleaned from subjects in that section.
     */
    suspend fun deleteMcqDepartment(id: String, sectionId: String): Result<Unit> = runAdminWrite("mcq_departments/$id") {
        val cleanId = id.trim()
        require(cleanId.isNotEmpty()) { "Invalid department ID." }
        val batch = db.batch()
        batch.delete(db.collection("mcq_departments").document(cleanId))
        if (sectionId.isNotBlank()) {
            val subjectSnaps = db.collection("mcq_subjects")
                .whereEqualTo("sectionId", sectionId.trim())
                .get()
                .await()
                .documents
            subjectSnaps.forEach { doc ->
                val obj = doc.toObject(McqSubject::class.java) ?: return@forEach
                val current = obj.effectiveDepartmentIds()
                if (cleanId in current) {
                    val updated = current.filterNot { it == cleanId }.take(30)
                    batch.update(
                        doc.reference,
                        mapOf(
                            "departmentId" to updated.firstOrNull().orEmpty().take(128),
                            "departmentIds" to updated,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }
        }
        batch.commit().await()
        writeAudit("DELETE_MCQ_DEPARTMENT", cleanId)
    }

    suspend fun reorderMcqDepartments(orderedIds: List<String>): Result<Unit> = runAdminWrite("mcq_departments_reorder") {
        val batch = db.batch()
        orderedIds.forEachIndexed { index, id ->
            if (id.isNotBlank()) {
                batch.update(
                    db.collection("mcq_departments").document(id),
                    mapOf(
                        "orderIndex" to index.toLong().coerceIn(0L, 500L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
        }
        batch.commit().await()
        writeAudit("REORDER_MCQ_DEPARTMENTS", "batch", "${orderedIds.size} departments")
    }

    suspend fun assignSubjectsToDepartment(
        departmentId: String,
        sectionId: String,
        selectedSubjectIds: Set<String>,
    ): Result<Unit> = runAdminWrite("mcq_departments/$departmentId/subjects") {
        val cleanDeptId = departmentId.trim()
        val cleanSecId = sectionId.trim()
        require(cleanDeptId.isNotEmpty() && cleanSecId.isNotEmpty()) { "Invalid department or education level." }
        val subjectSnaps = db.collection("mcq_subjects")
            .whereEqualTo("sectionId", cleanSecId)
            .get()
            .await()
            .documents
        val batch = db.batch()
        var changeCount = 0
        subjectSnaps.forEach { doc ->
            val obj = doc.toObject(McqSubject::class.java) ?: return@forEach
            val current = obj.effectiveDepartmentIds()
            val shouldContain = doc.id in selectedSubjectIds
            val updated = if (shouldContain) {
                if (cleanDeptId in current) current else (current + cleanDeptId).distinct().take(30)
            } else {
                current.filterNot { it == cleanDeptId }.take(30)
            }
            if (updated != current) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "departmentId" to updated.firstOrNull().orEmpty().take(128),
                        "departmentIds" to updated,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                changeCount++
            }
        }
        if (changeCount > 0) {
            batch.commit().await()
        }
        writeAudit("ASSIGN_MCQ_DEPARTMENT_SUBJECTS", cleanDeptId, "$changeCount updated")
    }

    suspend fun saveMcqSubject(subject: McqSubject): Result<String> = runAdminWriteWithValue("mcq_subjects") {
        val ref = if (subject.id.isBlank()) db.collection("mcq_subjects").document() else db.collection("mcq_subjects").document(subject.id)
        val cleanAllAccess = if (subject.allChaptersAccessType == "paid") "paid" else "free"
        val effectiveAllIds = if (cleanAllAccess == "paid") subject.effectiveAllChaptersCourseIds() else emptyList()
        val effectiveDeptIds = FeatureHelpers.sanitizeIdList(subject.effectiveDepartmentIds(), maxItems = 30)
        val map = mutableMapOf<String, Any>(
            "sectionId" to subject.sectionId.trim().take(128),
            "departmentId" to effectiveDeptIds.firstOrNull().orEmpty().take(128),
            "departmentIds" to effectiveDeptIds,
            "name" to subject.name.trim().ifBlank { "Subject" }.take(120),
            "description" to subject.description.trim().take(500),
            "imageUrl" to subject.imageUrl.trim().take(1000),
            "orderIndex" to subject.orderIndex.coerceIn(0L, 500L),
            "active" to subject.active,
            "status" to if (subject.status == "draft") "draft" else "published",
            "allChaptersAccessType" to cleanAllAccess,
            "allChaptersCourseId" to effectiveAllIds.firstOrNull().orEmpty().take(128),
            "allChaptersCourseIds" to effectiveAllIds,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (subject.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        writeAudit("SAVE_MCQ_SUBJECT", ref.id, subject.name)
        ref.id
    }

    suspend fun deleteMcqSubject(id: String): Result<Unit> = runAdminWrite("mcq_subjects/$id") {
        db.collection("mcq_subjects").document(id).delete().await()
        writeAudit("DELETE_MCQ_SUBJECT", id)
    }

    suspend fun saveQuiz(quiz: QuizItem): Result<String> = runAdminWriteWithValue("quizzes") {
        val uid = requireAdminUid()
        val ref = if (quiz.id.isBlank()) db.collection("quizzes").document() else db.collection("quizzes").document(quiz.id)
        val totalMarks = quiz.totalMarks.coerceIn(1L, 10000L)
        val cleanAccess = if (quiz.accessType == "paid") "paid" else "free"
        val effectiveIds = if (cleanAccess == "paid") quiz.effectiveCourseIds() else emptyList()
        val cleanLinkedCourse = effectiveIds.firstOrNull().orEmpty().take(128)
        val map = mutableMapOf<String, Any>(
            "title" to quiz.title.trim().take(160),
            "subject" to quiz.subject.trim().ifBlank { "General" }.take(100),
            "chapter" to quiz.chapter.trim().take(120),
            "courseId" to quiz.courseId.trim().take(128),
            "sectionId" to quiz.sectionId.trim().take(128),
            "subjectId" to quiz.subjectId.trim().take(128),
            "orderIndex" to quiz.orderIndex.coerceIn(0L, 500L),
            "accessType" to cleanAccess,
            "linkedCourseId" to cleanLinkedCourse,
            "linkedCourseIds" to effectiveIds,
            "totalQuestions" to quiz.totalQuestions.coerceIn(0L, 500L),
            "totalMarks" to totalMarks,
            "timeLimitMinutes" to quiz.timeLimitMinutes.coerceIn(1L, 300L),
            "passMarks" to quiz.passMarks.coerceIn(0L, totalMarks),
            "status" to if (quiz.status == "draft") "draft" else "published",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (quiz.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            map["createdBy"] = uid
            ref.set(map).await()
        } else {
            ref.update(map).await()
            migrateQuizQuestionsProtection(ref.id, cleanAccess == "paid", effectiveIds)
        }
        ref.id
    }

    private suspend fun migrateQuizQuestionsProtection(
        quizId: String,
        isPaid: Boolean,
        linkedCourseIds: List<String>,
    ) {
        val publicDocs = db.collection("quiz_questions").whereEqualTo("quizId", quizId).get().await().documents
        val secretDocs = db.collection("quiz_question_secrets").whereEqualTo("quizId", quizId).get().await().documents
        val primaryCourse = linkedCourseIds.firstOrNull().orEmpty().take(128)
        val batch = db.batch()
        if (isPaid) {
            publicDocs.forEach { doc ->
                val data = doc.data?.toMutableMap() ?: return@forEach
                data["linkedCourseId"] = primaryCourse
                data["linkedCourseIds"] = linkedCourseIds
                data["updatedAt"] = FieldValue.serverTimestamp()
                batch.set(db.collection("quiz_question_secrets").document(doc.id), data)
                linkedCourseIds.forEach { cid ->
                    batch.set(db.collection("quiz_course_secrets").document(cid).collection("items").document(doc.id), data)
                }
                batch.delete(doc.reference)
            }
            secretDocs.forEach { doc ->
                val oldCourses = extractCourseIdsFromSnap(doc)
                val fullData = doc.data?.toMutableMap() ?: return@forEach
                fullData["linkedCourseId"] = primaryCourse
                fullData["linkedCourseIds"] = linkedCourseIds
                fullData["updatedAt"] = FieldValue.serverTimestamp()
                batch.update(
                    doc.reference,
                    mapOf(
                        "linkedCourseId" to primaryCourse,
                        "linkedCourseIds" to linkedCourseIds,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                linkedCourseIds.forEach { cid ->
                    batch.set(db.collection("quiz_course_secrets").document(cid).collection("items").document(doc.id), fullData)
                }
                (oldCourses - linkedCourseIds.toSet()).forEach { removedCid ->
                    batch.delete(db.collection("quiz_course_secrets").document(removedCid).collection("items").document(doc.id))
                }
            }
        } else {
            secretDocs.forEach { doc ->
                val oldCourses = extractCourseIdsFromSnap(doc)
                val data = doc.data?.toMutableMap() ?: return@forEach
                data["linkedCourseId"] = ""
                data["linkedCourseIds"] = emptyList<String>()
                data["updatedAt"] = FieldValue.serverTimestamp()
                batch.set(db.collection("quiz_questions").document(doc.id), data)
                batch.delete(doc.reference)
                oldCourses.forEach { removedCid ->
                    batch.delete(db.collection("quiz_course_secrets").document(removedCid).collection("items").document(doc.id))
                }
            }
        }
        batch.commit().await()
    }

    suspend fun deleteQuiz(id: String): Result<Unit> = runAdminWrite("quizzes/$id") {
        val pub = db.collection("quiz_questions").whereEqualTo("quizId", id).get().await().documents
        val sec = db.collection("quiz_question_secrets").whereEqualTo("quizId", id).get().await().documents
        val batch = db.batch()
        pub.forEach { batch.delete(it.reference) }
        sec.forEach { doc ->
            extractCourseIdsFromSnap(doc).forEach { cid ->
                batch.delete(db.collection("quiz_course_secrets").document(cid).collection("items").document(doc.id))
            }
            batch.delete(doc.reference)
        }
        batch.delete(db.collection("quizzes").document(id))
        batch.commit().await()
    }

    suspend fun addQuizQuestion(
        question: QuizQuestion,
        isPaidChapter: Boolean = false,
        linkedCourseId: String = "",
        linkedCourseIds: List<String> = emptyList(),
    ): Result<Unit> =
        runAdminWrite("quiz_questions") {
            require(question.options.size == 4) { "Provide exactly 4 answer options." }
            val quizSnap = db.collection("quizzes").document(question.quizId).get().await()
            val paid = isPaidChapter || quizSnap.getString("accessType") == "paid"
            val quizCourses = extractCourseIdsFromSnap(quizSnap)
            val providedCourses = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
            val effectiveCourses = if (paid) providedCourses.ifEmpty { quizCourses } else emptyList()
            val primaryCourse = effectiveCourses.firstOrNull().orEmpty().take(128)
            val payload = mapOf(
                "quizId" to question.quizId,
                "questionText" to question.questionText.trim().take(1000),
                "options" to question.options.map { it.trim().take(300) },
                "correctIndex" to question.correctIndex.coerceIn(0L, 3L),
                "explanation" to question.explanation.trim().take(2000),
                "marks" to question.marks.coerceIn(1L, 100L),
                "orderIndex" to question.orderIndex.coerceIn(0L, 500L),
                "linkedCourseId" to primaryCourse,
                "linkedCourseIds" to effectiveCourses,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (paid) {
                val qRef = db.collection("quiz_question_secrets").document()
                val batch = db.batch()
                batch.set(qRef, payload)
                effectiveCourses.forEach { cid ->
                    batch.set(db.collection("quiz_course_secrets").document(cid).collection("items").document(qRef.id), payload)
                }
                batch.commit().await()
            } else {
                db.collection("quiz_questions").document().set(payload).await()
            }
        }

    suspend fun updateQuizQuestion(question: QuizQuestion, isSecret: Boolean): Result<Unit> =
        runAdminWrite("quiz_questions/${question.id}") {
            require(question.options.size == 4) { "Provide exactly 4 answer options." }
            val col = if (isSecret) "quiz_question_secrets" else "quiz_questions"
            val updates = mapOf(
                "questionText" to question.questionText.trim().take(1000),
                "options" to question.options.map { it.trim().take(300) },
                "correctIndex" to question.correctIndex.coerceIn(0L, 3L),
                "explanation" to question.explanation.trim().take(2000),
                "marks" to question.marks.coerceIn(1L, 100L),
                "orderIndex" to question.orderIndex.coerceIn(0L, 500L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isSecret) {
                val snap = db.collection(col).document(question.id).get().await()
                val courses = extractCourseIdsFromSnap(snap)
                val batch = db.batch()
                batch.update(db.collection(col).document(question.id), updates)
                courses.forEach { cid ->
                    val merged = snap.data?.toMutableMap() ?: mutableMapOf()
                    merged.putAll(updates)
                    batch.set(db.collection("quiz_course_secrets").document(cid).collection("items").document(question.id), merged)
                }
                batch.commit().await()
            } else {
                db.collection(col).document(question.id).update(updates).await()
            }
        }

    suspend fun deleteQuizQuestion(questionId: String, isSecret: Boolean): Result<Unit> =
        runAdminWrite("quiz_questions/$questionId") {
            val col = if (isSecret) "quiz_question_secrets" else "quiz_questions"
            if (isSecret) {
                val snap = runCatching { db.collection(col).document(questionId).get().await() }.getOrNull()
                val courses = extractCourseIdsFromSnap(snap)
                val batch = db.batch()
                batch.delete(db.collection(col).document(questionId))
                courses.forEach { cid ->
                    batch.delete(db.collection("quiz_course_secrets").document(cid).collection("items").document(questionId))
                }
                batch.commit().await()
            } else {
                db.collection(col).document(questionId).delete().await()
            }
        }

    suspend fun getExistingQuizQuestions(quizId: String, isPaid: Boolean): List<QuizQuestion> {
        if (quizId.isBlank()) return emptyList()
        val col = if (isPaid) "quiz_question_secrets" else "quiz_questions"
        return runCatching {
            db.collection(col)
                .whereEqualTo("quizId", quizId)
                .get()
                .await()
                .toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.orderIndex }
        }.getOrDefault(emptyList())
    }

    /**
     * Publishes validated MCQ drafts individually into the existing quiz_questions or
     * quiz_question_secrets collection using chunked Firestore WriteBatch commits (<= 150 ops).
     * Never silently drops failed items; reports exact saved vs failed draft IDs and reasons.
     */
    suspend fun publishBulkQuizQuestions(
        target: BulkPublishTarget,
        drafts: List<BulkMcqDraft>,
        skipDuplicates: Boolean = true,
    ): Result<BulkPublishResult> = runAdminWriteWithValue("quizzes/${target.quiz.id}/bulk_publish") {
        val quizId = target.quiz.id
        require(quizId.isNotBlank()) { "Please select an existing destination MCQ chapter." }
        val quizSnap = db.collection("quizzes").document(quizId).get().await()
        require(quizSnap.exists()) { "Selected MCQ chapter no longer exists." }

        val paid = quizSnap.getString("accessType") == "paid"
        val effectiveCourses = if (paid) extractCourseIdsFromSnap(quizSnap) else emptyList()
        val primaryCourse = effectiveCourses.firstOrNull().orEmpty().take(128)
        val col = if (paid) "quiz_question_secrets" else "quiz_questions"

        val existingDocs = db.collection(col)
            .whereEqualTo("quizId", quizId)
            .get()
            .await()
            .documents

        val existingNormSet = existingDocs
            .mapNotNull { it.getString("questionText") }
            .map { McqBulkParser.normalizeForDuplicate(it) }
            .filter { it.isNotEmpty() }
            .toMutableSet()

        var nextOrderIndex = existingDocs
            .mapNotNull { it.getLong("orderIndex") }
            .maxOrNull()
            ?.plus(1L)
            ?: 0L

        var skippedInvalidCount = 0
        var skippedDuplicateCount = 0
        val toCommit = mutableListOf<Pair<BulkMcqDraft, Map<String, Any>>>()
        val failures = mutableListOf<Pair<String, String>>()

        val topicVal = target.topic.trim().take(120)
        val classVal = target.className.trim().take(80)
        val diffVal = target.difficulty.trim().take(40)

        for (draft in drafts) {
            if (draft.published) continue
            val correctIdx = draft.correctIndex
            if (!draft.isValidForPublish || correctIdx == null) {
                skippedInvalidCount++
                continue
            }
            val normQ = McqBulkParser.normalizeForDuplicate(draft.questionText)
            if (skipDuplicates && normQ.isNotEmpty() && normQ in existingNormSet) {
                skippedDuplicateCount++
                continue
            }
            if (normQ.isNotEmpty()) existingNormSet.add(normQ)

            val payload = mapOf(
                "quizId" to quizId,
                "questionText" to draft.questionText.trim().take(1000),
                "options" to listOf(
                    draft.optionA.trim().take(300),
                    draft.optionB.trim().take(300),
                    draft.optionC.trim().take(300),
                    draft.optionD.trim().take(300),
                ),
                "correctIndex" to correctIdx.toLong().coerceIn(0L, 3L),
                "explanation" to draft.explanation.trim().take(2000),
                "marks" to draft.marks.coerceIn(1L, 100L),
                "orderIndex" to nextOrderIndex.coerceIn(0L, 500L),
                "linkedCourseId" to primaryCourse,
                "linkedCourseIds" to effectiveCourses,
                "topic" to topicVal,
                "className" to classVal,
                "difficulty" to diffVal,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            nextOrderIndex++
            toCommit.add(draft to payload)
        }

        val savedIds = mutableSetOf<String>()
        val chunkSize = if (paid && effectiveCourses.isNotEmpty()) {
            (400 / (1 + effectiveCourses.size)).coerceIn(15, 150)
        } else 150
        val chunks = toCommit.chunked(chunkSize) // Safe chunk size well below Firestore 500-op limit
        for (chunk in chunks) {
            try {
                val batch = db.batch()
                chunk.forEach { (_, payload) ->
                    val ref = db.collection(col).document()
                    batch.set(ref, payload)
                    if (paid) {
                        effectiveCourses.forEach { cid ->
                            batch.set(
                                db.collection("quiz_course_secrets").document(cid).collection("items").document(ref.id),
                                payload,
                            )
                        }
                    }
                }
                batch.commit().await()
                chunk.forEach { (draft, _) -> savedIds.add(draft.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.toFriendlyMessage("Batch write failed.")
                chunk.forEach { (draft, _) ->
                    failures.add(draft.id to errMsg)
                }
            }
        }

        if (savedIds.isNotEmpty()) {
            val newTotal = (existingDocs.size + savedIds.size).toLong().coerceIn(0L, 500L)
            runCatching {
                db.collection("quizzes").document(quizId).update(
                    mapOf(
                        "totalQuestions" to newTotal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            writeAudit(
                "BULK_PUBLISH_MCQS",
                quizId,
                "Saved ${savedIds.size}, failed ${failures.size}, dupSkipped $skippedDuplicateCount, invalidSkipped $skippedInvalidCount",
            )
        }

        val summary = buildString {
            append("Saved ${savedIds.size} MCQ${if (savedIds.size == 1) "" else "s"}")
            if (failures.isNotEmpty()) append(" · ${failures.size} failed")
            if (skippedDuplicateCount > 0) append(" · $skippedDuplicateCount duplicate skipped")
            if (skippedInvalidCount > 0) append(" · $skippedInvalidCount review-required skipped")
            append(".")
        }

        BulkPublishResult(
            savedCount = savedIds.size,
            failedCount = failures.size,
            skippedDuplicateCount = skippedDuplicateCount,
            skippedInvalidCount = skippedInvalidCount,
            savedDraftIds = savedIds,
            failures = failures,
            summaryMessage = summary,
        )
    }

    // --- Certificates ---
    suspend fun issueCertificate(
        userId: String,
        studentName: String,
        courseId: String,
        courseName: String,
        signatureText: String,
    ): Result<Unit> = runAdminWrite("certificates") {
        val uid = requireAdminUid()
        val code = "EDA-" + UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.US)
        val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        db.collection("certificates").document().set(
            mapOf(
                "userId" to userId,
                "studentName" to studentName.trim().take(120),
                "courseId" to courseId,
                "courseName" to courseName.trim().take(160),
                "certificateCode" to code,
                "completionDate" to today,
                "signatureText" to signatureText.trim().ifBlank { "Director, Ed Academy" }.take(120),
                "signatureUrl" to "",
                "status" to "active",
                "issuedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAudit("ISSUE_CERTIFICATE", userId, "$courseName ($code)")
    }

    suspend fun setCertificateStatus(certId: String, status: String): Result<Unit> =
        runAdminWrite("certificates/$certId") {
            db.collection("certificates").document(certId).update(
                mapOf(
                    "status" to if (status == "revoked") "revoked" else "active",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    // --- Payment Methods ---
    suspend fun savePaymentMethod(method: PaymentMethod): Result<Unit> = runAdminWrite("payment_methods") {
        val ref = if (method.id.isBlank()) db.collection("payment_methods").document() else db.collection("payment_methods").document(method.id)
        val map = mutableMapOf<String, Any>(
            "name" to method.name.trim().take(80),
            "accountNumber" to method.accountNumber.trim().take(100),
            "accountType" to method.accountType.trim().take(60),
            "instructions" to method.instructions.trim().take(1000),
            "logoUrl" to method.logoUrl.trim().take(1000),
            "minAmount" to method.minAmount.coerceAtLeast(0.0),
            "maxAmount" to method.maxAmount.coerceAtLeast(0.0),
            "active" to method.active,
            "orderIndex" to method.orderIndex.coerceIn(0L, 200L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (method.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
    }

    suspend fun deletePaymentMethod(id: String): Result<Unit> = runAdminWrite("payment_methods/$id") {
        db.collection("payment_methods").document(id).delete().await()
    }

    // --- Coupons Management ---
    fun observeAllCoupons(): Flow<List<CouponItem>> =
        db.collection("coupons").snapshots()
            .map { snap ->
                snap.toObjects(CouponItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow("coupons")

    suspend fun saveCoupon(coupon: CouponItem, isNew: Boolean): Result<Unit> = runAdminWrite("coupons") {
        val adminUid = requireAdminUid()
        val code = FeatureHelpers.normalizeCouponCode(coupon.code)
        require(FeatureHelpers.isValidCouponCode(code)) {
            "Coupon code must be 3–32 characters (letters, numbers, '-' or '_')."
        }
        require(coupon.discountAmount > 0.0) { "Discount amount must be greater than 0." }
        require(coupon.maxUses >= 1L) { "Maximum users must be at least 1." }
        val ref = db.collection("coupons").document(code)
        val payload = mutableMapOf<String, Any>(
            "code" to code,
            "discountAmount" to coupon.discountAmount.coerceIn(0.01, 1000000.0),
            "maxUses" to coupon.maxUses.coerceIn(1L, 1000000L),
            "active" to coupon.active,
            "description" to coupon.description.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdBy" to adminUid,
        )
        if (coupon.expiresAt != null) {
            payload["expiresAt"] = coupon.expiresAt
        }
        if (isNew) {
            val existing = ref.get().await()
            require(!existing.exists()) { "Coupon code '$code' already exists." }
            payload["usedCount"] = 0L
            payload["createdAt"] = FieldValue.serverTimestamp()
            ref.set(payload).await()
        } else {
            val existing = ref.get().await()
            val used = existing.getLong("usedCount") ?: 0L
            payload["usedCount"] = used
            ref.update(payload).await()
        }
        writeAudit(if (isNew) "CREATE_COUPON" else "UPDATE_COUPON", code, "৳${coupon.discountAmount}, max=${coupon.maxUses}")
    }

    suspend fun setCouponActive(code: String, active: Boolean): Result<Unit> = runAdminWrite("coupons/$code") {
        val clean = FeatureHelpers.normalizeCouponCode(code)
        db.collection("coupons").document(clean)
            .update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
        writeAudit("TOGGLE_COUPON", clean, "active=$active")
    }

    suspend fun deleteCoupon(code: String): Result<Unit> = runAdminWrite("coupons/$code") {
        val clean = FeatureHelpers.normalizeCouponCode(code)
        // Deletes only the coupon definition; historical payment_requests keep their snapshot amounts & couponCode.
        db.collection("coupons").document(clean).delete().await()
        writeAudit("DELETE_COUPON", clean)
    }

    // --- Mandatory App Update Management ---
    fun observeAppUpdateConfig(): Flow<AppUpdateConfig> =
        db.collection("app_update_config").document("main").snapshots()
            .map { snap ->
                snap.toObject(AppUpdateConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppUpdateConfig()
            }
            .catch { emit(AppUpdateConfig()) }

    fun observeAllUpdateVerifications(): Flow<List<UpdateVerification>> =
        db.collection("update_verifications").snapshots()
            .map { snap ->
                snap.toObjects(UpdateVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.verifiedAt?.seconds ?: 0L }
            }
            .logAndRethrow("update_verifications")

    suspend fun saveAppUpdateConfig(
        config: AppUpdateConfig,
        newPlainCode: String? = null,
        forceNewCampaign: Boolean = false,
    ): Result<String> = runAdminWriteWithValue("app_update_config/main") {
        val adminUid = requireAdminUid()
        val cleanCode = FeatureHelpers.normalizeUpdateCode(newPlainCode.orEmpty())
        val rotateCampaign = forceNewCampaign || cleanCode.isNotEmpty()
        val nextCampaignId = if (rotateCampaign) {
            FeatureHelpers.generateCampaignId()
        } else {
            config.campaignId.trim().takeIf { FeatureHelpers.isSafeId(it) } ?: "v1"
        }

        val configRef = db.collection("app_update_config").document("main")
        val cleanImages = config.imageUrls.map { it.trim().take(1000) }.filter { it.isNotEmpty() }.take(12)
        val batch = db.batch()
        batch.set(
            configRef,
            mapOf(
                "enabled" to config.enabled,
                "campaignId" to nextCampaignId,
                "title" to config.title.trim().take(160),
                "description" to config.description.trim().take(5000),
                "buttonText" to config.buttonText.trim().ifBlank { "Update Now" }.take(60),
                "destinationUrl" to config.destinationUrl.trim().take(1000),
                "imageUrls" to cleanImages,
                "videoUrl" to config.videoUrl.trim().take(1000),
                "verificationEnabled" to config.verificationEnabled,
                "verifiedCount" to if (rotateCampaign) 0L else config.verifiedCount.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to adminUid,
            ),
        )

        if (cleanCode.isNotEmpty()) {
            require(cleanCode.length in 3..64) {
                "Verification code must be 3–64 characters."
            }
            val salt = FeatureHelpers.generateSaltHex(12)
            val hash = FeatureHelpers.hashUpdateCode(salt, cleanCode)
            val secretRef = db.collection("app_update_secrets").document(nextCampaignId)
            batch.set(
                secretRef,
                mapOf(
                    "campaignId" to nextCampaignId,
                    "codeSalt" to salt,
                    "codeHash" to hash,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to adminUid,
                ),
            )
        } else if (forceNewCampaign && config.verificationEnabled) {
            val prevSecretSnap = runCatching {
                db.collection("app_update_secrets").document(config.campaignId).get().await()
            }.getOrNull()
            val prevSalt = prevSecretSnap?.getString("codeSalt").orEmpty()
            val prevHash = prevSecretSnap?.getString("codeHash").orEmpty()
            if (prevSalt.isNotEmpty() && prevHash.length == 64) {
                batch.set(
                    db.collection("app_update_secrets").document(nextCampaignId),
                    mapOf(
                        "campaignId" to nextCampaignId,
                        "codeSalt" to prevSalt,
                        "codeHash" to prevHash,
                        "active" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to adminUid,
                    ),
                )
            }
        }
        batch.commit().await()
        writeAudit("SAVE_APP_UPDATE", nextCampaignId, "enabled=${config.enabled}, verification=${config.verificationEnabled}")
        nextCampaignId
    }

    // --- Payment Verification (Idempotent Transaction: Payment + Coupon + Enrollment + Notification + enrolled_count) ---
    suspend fun approvePayment(request: PaymentRequest): Result<Unit> =
        runAdminWrite("payment_requests/${request.id}") {
            val adminUid = requireAdminUid()
            val payRef = db.collection("payment_requests").document(request.id)
            val enrollRef = db.collection("enrollments").document("${request.userId}_${request.courseId}")
            val courseRef = db.collection("courses").document(request.courseId)
            val notifRef = db.collection("notifications").document()
            val normalizedCoupon = FeatureHelpers.normalizeCouponCode(request.couponCode)
            val couponRef = if (normalizedCoupon.isNotEmpty()) db.collection("coupons").document(normalizedCoupon) else null
            val redemptionRef = if (normalizedCoupon.isNotEmpty()) {
                db.collection("coupon_redemptions").document(
                    FeatureHelpers.buildCouponRedemptionId(normalizedCoupon, request.userId, request.courseId)
                )
            } else null

            db.runTransaction { tx ->
                val paySnap = tx.get(payRef)
                val enrollSnap = tx.get(enrollRef)
                val courseSnap = tx.get(courseRef)
                val couponSnap = if (couponRef != null) tx.get(couponRef) else null
                val redemptionSnap = if (redemptionRef != null) tx.get(redemptionRef) else null

                val alreadyApproved = paySnap.exists() && paySnap.getString("status") == "approved"
                val alreadyActiveEnrollment = enrollSnap.exists() && enrollSnap.getString("status") == "active"

                // Enforce coupon usage limit atomically across concurrent approvals.
                if (!alreadyApproved && normalizedCoupon.isNotEmpty() && redemptionRef != null) {
                    val alreadyRedeemed = redemptionSnap?.exists() == true
                    if (!alreadyRedeemed) {
                        if (couponSnap != null && couponSnap.exists()) {
                            val used = (couponSnap.getLong("usedCount") ?: 0L).coerceAtLeast(0L)
                            val maxUses = (couponSnap.getLong("maxUses") ?: 0L).coerceAtLeast(0L)
                            if (maxUses <= 0L || used >= maxUses) {
                                throw IllegalStateException(
                                    "Coupon '$normalizedCoupon' has reached its usage limit ($used/$maxUses). Cannot approve with this coupon."
                                )
                            }
                            tx.update(
                                couponRef!!,
                                mapOf(
                                    "usedCount" to (used + 1L),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        }
                        tx.set(
                            redemptionRef,
                            mapOf(
                                "couponCode" to normalizedCoupon,
                                "userId" to request.userId,
                                "courseId" to request.courseId,
                                "paymentRequestId" to request.id,
                                "discountAmount" to request.discountAmount,
                                "createdAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }

                if (!alreadyApproved) {
                    tx.update(
                        payRef,
                        mapOf("status" to "approved", "rejectionReason" to "", "updatedAt" to FieldValue.serverTimestamp())
                    )
                }

                if (!alreadyActiveEnrollment) {
                    tx.set(
                        enrollRef,
                        mapOf(
                            "userId" to request.userId,
                            "courseId" to request.courseId,
                            "courseTitle" to request.courseTitle.take(160),
                            "progressPercent" to 0L,
                            "completedLessonIds" to emptyList<String>(),
                            "status" to "active",
                            "paymentRequestId" to request.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    if (courseSnap.exists()) {
                        val currentEnrolled = (courseSnap.getLong("enrolled_count") ?: 0L).coerceAtLeast(0L)
                        tx.update(
                            courseRef,
                            mapOf(
                                "enrolled_count" to (currentEnrolled + 1L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }

                if (!alreadyApproved) {
                    tx.set(
                        notifRef,
                        mapOf(
                            "title" to "Payment Approved",
                            "body" to "Your payment of ৳${com.example.util.UrlUtils.formatBdt(request.amount)} for ${request.courseTitle} has been verified. Course access is now unlocked!",
                            "category" to "payment",
                            "targetUserId" to request.userId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "createdBy" to adminUid,
                        ),
                    )
                }
                null
            }.await()

            try {
                val adminNotifRef = db.collection("notifications").document("payreq_${request.id}")
                if (adminNotifRef.get().await().exists()) {
                    adminNotifRef.update(mapOf("requestStatus" to "approved", "isReadByAdmin" to true)).await()
                }
            } catch (_: Exception) {
                // Legacy requests may not have a matching admin notification document.
            }
            writeAudit("APPROVE_PAYMENT", request.id, "${request.userId} -> ${request.courseId}${if (normalizedCoupon.isNotEmpty()) " (coupon=$normalizedCoupon)" else ""}")
        }

    suspend fun rejectPayment(request: PaymentRequest, reason: String): Result<Unit> =
        runAdminWrite("payment_requests/${request.id}") {
            val adminUid = requireAdminUid()
            val cleanReason = reason.trim().ifBlank { "Transaction ID could not be verified." }.take(500)
            val batch = db.batch()
            batch.update(
                db.collection("payment_requests").document(request.id),
                mapOf("status" to "rejected", "rejectionReason" to cleanReason, "updatedAt" to FieldValue.serverTimestamp())
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Payment Update",
                    "body" to "Your payment for ${request.courseTitle} was rejected. Reason: $cleanReason",
                    "category" to "payment",
                    "targetUserId" to request.userId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to adminUid,
                ),
            )
            batch.commit().await()
            try {
                val adminNotifRef = db.collection("notifications").document("payreq_${request.id}")
                if (adminNotifRef.get().await().exists()) {
                    adminNotifRef.update(mapOf("requestStatus" to "rejected", "isReadByAdmin" to true)).await()
                }
            } catch (_: Exception) {
                // Legacy requests may not have a matching admin notification document.
            }
            writeAudit("REJECT_PAYMENT", request.id, cleanReason)
        }

    // --- Notifications ---
    suspend fun sendNotification(title: String, body: String, category: String, targetUserId: String): Result<Unit> =
        runAdminWrite("notifications") {
            val adminUid = requireAdminUid()
            db.collection("notifications").document().set(
                mapOf(
                    "title" to title.trim().take(160),
                    "body" to body.trim().take(2000),
                    "category" to if (category in listOf("announcement", "course", "payment", "exam")) category else "announcement",
                    "targetUserId" to targetUserId.trim().take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to adminUid,
                )
            ).await()
            writeAudit("SEND_NOTIFICATION", targetUserId.ifBlank { "ALL" }, title)
        }

    suspend fun markAdminNotificationRead(id: String): Result<Unit> = runAdminWrite("notifications/$id") {
        db.collection("notifications").document(id).update("isReadByAdmin", true).await()
    }

    suspend fun deleteNotification(id: String): Result<Unit> = runAdminWrite("notifications/$id") {
        db.collection("notifications").document(id).delete().await()
    }

    // --- Initial Workspace Setup (Triggered explicitly by Admin in Dashboard) ---
    suspend fun initializeDefaultStructure(): Result<Unit> = runAdminWrite("setup") {
        val uid = requireAdminUid()
        val batch = db.batch()

        batch.set(
            db.collection("app_config").document("main"),
            mapOf(
                "appName" to "Ed Academy",
                "logoUrl" to "",
                "welcomeTitle" to "Welcome to Ed Academy",
                "welcomeSubtitle" to "Curated courses, digital PDF library, notes & quizzes.",
                "headerText" to "Edu Library",
                "primaryColorHex" to "#21834B",
                "secondaryColorHex" to "#E8F5EC",
                "backgroundColorHex" to "#FFFFFF",
                "supportEmail" to "support@edacademy.example",
                "supportPhone" to "",
                "website" to "",
                "facebookUrl" to "",
                "youtubeUrl" to "",
                "privacyPolicy" to AppConfig().privacyPolicy,
                "termsConditions" to AppConfig().termsConditions,
                "aboutUs" to AppConfig().aboutUs,
                "contactUs" to AppConfig().contactUs,
                "bannerAutoSlide" to true,
                "bannerSlideSeconds" to 5L,
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to uid,
            ),
        )

        val defaultSections = listOf(
            Triple(SectionTypes.FEATURED_CATEGORIES, "Featured Categories", "Explore subjects across courses and library"),
            Triple(SectionTypes.CONTINUE_LEARNING, "Continue Learning", "Resume your enrolled courses"),
            Triple(SectionTypes.POPULAR_COURSES, "Popular Courses", "Top programs from our instructors"),
            Triple(SectionTypes.FREE_COURSES, "Free Courses", "Start learning immediately at zero cost"),
            Triple(SectionTypes.PREMIUM_COURSES, "Premium Courses", "Deep-dive masterclasses"),
            Triple(SectionTypes.DIGITAL_LIBRARY, "Digital Library", "Curated PDF books with reading controls"),
            Triple(SectionTypes.LATEST_NOTES, "Latest Notes", "Handwritten notes, suggestions & summaries"),
            Triple(SectionTypes.MCQ_QUIZ, "MCQ & Quiz", "Practice timed exams with instant explanations"),
        )
        defaultSections.forEachIndexed { i, (type, title, desc) ->
            batch.set(
                db.collection("homepage_sections").document("sec_$type"),
                mapOf(
                    "title" to title,
                    "description" to desc,
                    "sectionType" to type,
                    "orderIndex" to i.toLong(),
                    "visible" to true,
                    "status" to "published",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid,
                ),
            )
        }

        DEFAULT_LIBRARY_CATEGORIES.forEachIndexed { i, name ->
            val slug = "cat_" + name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
            batch.set(
                db.collection("categories").document(slug),
                mapOf(
                    "name" to name,
                    "description" to "Resources for $name",
                    "iconName" to "menu_book",
                    "imageUrl" to "",
                    "scope" to "both",
                    "orderIndex" to i.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }

        val methods = listOf("bKash", "Nagad", "Rocket", "Upay", "Bank Transfer")
        methods.forEachIndexed { i, name ->
            val slug = "pay_" + name.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')
            batch.set(
                db.collection("payment_methods").document(slug),
                mapOf(
                    "name" to name,
                    "accountNumber" to "Update in Admin Panel",
                    "accountType" to if (name == "Bank Transfer") "Bank Account" else "Merchant / Personal",
                    "instructions" to "Send the exact course fee to the account number above and submit your Transaction ID.",
                    "logoUrl" to "",
                    "minAmount" to 50.0,
                    "maxAmount" to 200000.0,
                    "active" to true,
                    "orderIndex" to i.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }

        batch.commit().await()
        writeAudit("INITIALIZE_DEFAULTS", "workspace", "Default config, sections, categories, payment methods")
    }

    // --- Combo Offers Management ---
    fun observeAllCombos(): Flow<List<ComboOffer>> =
        db.collection("combos").snapshots()
            .map { snap ->
                snap.toObjects(ComboOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<ComboOffer> { it.orderIndex }.thenByDescending { it.createdAt?.seconds ?: 0L })
            }
            .logAndRethrow("combos")

    fun observeAllComboPurchases(): Flow<List<ComboPurchase>> =
        db.collection("combo_purchases").snapshots()
            .map { snap ->
                snap.toObjects(ComboPurchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow("combo_purchases")

    fun observeAllComboAccess(): Flow<List<ComboAccess>> =
        db.collection("combo_access").snapshots()
            .map { snap ->
                snap.toObjects(ComboAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.grantedAt?.seconds ?: 0L }
            }
            .logAndRethrow("combo_access")

    private suspend fun syncComboSecrets(comboId: String, noteIds: List<String>, quizIds: List<String>) {
        if (!FeatureHelpers.isValidDocId(comboId)) return
        val ops = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

        // Sync paid note secrets into note_combo_secrets/{comboId}/items/{noteId}
        noteIds.distinct().forEach { noteId ->
            if (!FeatureHelpers.isValidDocId(noteId)) return@forEach
            val secretSnap = runCatching { db.collection("note_secrets").document(noteId).get().await() }.getOrNull()
            if (secretSnap != null && secretSnap.exists()) {
                val fileUrl = secretSnap.getString("fileUrl").orEmpty().take(1000)
                val payload = mutableMapOf<String, Any>(
                    "noteId" to noteId,
                    "subjectId" to secretSnap.getString("subjectId").orEmpty().take(128),
                    "chapterId" to secretSnap.getString("chapterId").orEmpty().take(128),
                    "linkedCourseId" to secretSnap.getString("linkedCourseId").orEmpty().take(128),
                    "linkedCourseIds" to extractCourseIdsFromSnap(secretSnap).take(20),
                    "fileUrl" to fileUrl,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ops.add(
                    db.collection("note_combo_secrets").document(comboId)
                        .collection("items").document(noteId) to payload
                )
            }
        }

        // Sync paid MCQ question secrets into quiz_combo_secrets/{comboId}/items/{questionId}
        quizIds.distinct().forEach { quizId ->
            if (!FeatureHelpers.isValidDocId(quizId)) return@forEach
            val qSnap = runCatching {
                db.collection("quiz_question_secrets").whereEqualTo("quizId", quizId).get().await()
            }.getOrNull()
            qSnap?.documents?.forEach { doc ->
                val data = doc.data ?: return@forEach
                val optionsRaw = (data["options"] as? List<*>)?.map { it.toString().take(300) }.orEmpty()
                if (optionsRaw.size != 4) return@forEach
                val payload = mutableMapOf<String, Any>(
                    "quizId" to quizId,
                    "questionText" to doc.getString("questionText").orEmpty().take(1000),
                    "options" to optionsRaw,
                    "correctIndex" to (doc.getLong("correctIndex") ?: 0L).coerceIn(0L, 3L),
                    "explanation" to doc.getString("explanation").orEmpty().take(2000),
                    "marks" to (doc.getLong("marks") ?: 1L).coerceIn(1L, 100L),
                    "orderIndex" to (doc.getLong("orderIndex") ?: 0L).coerceIn(0L, 500L),
                    "linkedCourseId" to doc.getString("linkedCourseId").orEmpty().take(128),
                    "linkedCourseIds" to extractCourseIdsFromSnap(doc).take(20),
                    "createdAt" to (doc.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                doc.getString("topic")?.take(120)?.let { payload["topic"] = it }
                doc.getString("className")?.take(80)?.let { payload["className"] = it }
                doc.getString("difficulty")?.take(40)?.let { payload["difficulty"] = it }
                ops.add(
                    db.collection("quiz_combo_secrets").document(comboId)
                        .collection("items").document(doc.id) to payload
                )
            }
        }

        ops.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
            batch.commit().await()
        }
    }

    suspend fun saveCombo(combo: ComboOffer): Result<String> = runAdminWriteWithValue("combos") {
        val uid = requireAdminUid()
        val title = combo.title.trim().take(160)
        require(title.isNotEmpty()) { "Combo name is required." }
        require(combo.offerPrice > 0.0 && combo.offerPrice <= 1000000.0) { "Offer price must be greater than 0." }
        val orig = combo.originalPrice.coerceIn(0.0, 1000000.0)
        val courseIds = FeatureHelpers.sanitizeIdList(combo.courseIds, maxItems = 50)
        val noteIds = FeatureHelpers.sanitizeIdList(combo.noteIds, maxItems = 100)
        val quizIds = FeatureHelpers.sanitizeIdList(combo.quizIds, maxItems = 100)
        val bookIds = FeatureHelpers.sanitizeIdList(combo.bookIds, maxItems = 100)
        require(courseIds.isNotEmpty() || noteIds.isNotEmpty() || quizIds.isNotEmpty() || bookIds.isNotEmpty()) {
            "Select at least one Course, Note, MCQ/Quiz, or Book for this combo."
        }
        val ref = if (combo.id.isBlank()) db.collection("combos").document() else db.collection("combos").document(combo.id)
        val map = mutableMapOf<String, Any>(
            "title" to title,
            "description" to combo.description.trim().take(5000),
            "thumbnailUrl" to combo.thumbnailUrl.trim().take(1000),
            "originalPrice" to orig,
            "offerPrice" to combo.offerPrice.coerceIn(0.01, 1000000.0),
            "discountText" to combo.discountText.trim().take(60),
            "status" to if (combo.status == "inactive") "inactive" else "active",
            "showOnHome" to combo.showOnHome,
            "grantFutureContent" to combo.grantFutureContent,
            "courseIds" to courseIds,
            "noteIds" to noteIds,
            "quizIds" to quizIds,
            "bookIds" to bookIds,
            "orderIndex" to combo.orderIndex.coerceIn(0L, 10000L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (combo.id.isBlank()) {
            map["createdAt"] = FieldValue.serverTimestamp()
            map["createdBy"] = uid
            ref.set(map).await()
        } else {
            ref.update(map).await()
        }
        syncComboSecrets(ref.id, noteIds, quizIds)
        writeAudit("SAVE_COMBO", ref.id, title)
        ref.id
    }

    suspend fun setComboStatus(comboId: String, status: String): Result<Unit> = runAdminWrite("combos/$comboId") {
        val cleanStatus = if (status == "inactive") "inactive" else "active"
        db.collection("combos").document(comboId).update(
            mapOf("status" to cleanStatus, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit("COMBO_STATUS", comboId, cleanStatus)
    }

    suspend fun setComboShowOnHome(comboId: String, showOnHome: Boolean): Result<Unit> = runAdminWrite("combos/$comboId") {
        db.collection("combos").document(comboId).update(
            mapOf("showOnHome" to showOnHome, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        writeAudit("COMBO_HOME_VISIBILITY", comboId, showOnHome.toString())
    }

    /**
     * Deletes the combo offer document only.
     * Existing combo_purchases history, combo_access records, and course enrollments are preserved intact.
     */
    suspend fun deleteCombo(comboId: String): Result<Unit> = runAdminWrite("combos/$comboId") {
        db.collection("combos").document(comboId).delete().await()
        writeAudit("DELETE_COMBO", comboId, "Deleted combo (history & buyer access preserved)")
    }

    suspend fun approveComboPurchase(purchase: ComboPurchase): Result<Unit> =
        runAdminWrite("combo_purchases/${purchase.id}") {
            val adminUid = requireAdminUid()
            require(FeatureHelpers.isValidDocId(purchase.id)) { "Invalid purchase ID." }
            require(FeatureHelpers.isValidDocId(purchase.userId)) { "Invalid user ID." }
            require(FeatureHelpers.isValidDocId(purchase.comboId)) { "Invalid combo ID." }

            val payRef = db.collection("combo_purchases").document(purchase.id)
            val accessRef = db.collection("combo_access").document("${purchase.userId}_${purchase.comboId}")
            val notifRef = db.collection("notifications").document()

            val fallbackCourseIds = FeatureHelpers.sanitizeIdList(purchase.courseIds, 50)
            val fallbackNoteIds = FeatureHelpers.sanitizeIdList(purchase.noteIds, 100)
            val fallbackQuizIds = FeatureHelpers.sanitizeIdList(purchase.quizIds, 100)
            val fallbackBookIds = FeatureHelpers.sanitizeIdList(purchase.bookIds, 100)

            var finalNoteIds = fallbackNoteIds
            var finalQuizIds = fallbackQuizIds

            db.runTransaction { tx ->
                // 1. ALL reads must happen before any writes in a Firestore transaction.
                val paySnap = tx.get(payRef)
                if (!paySnap.exists()) throw IllegalStateException("Combo purchase request not found.")
                val alreadyApproved = paySnap.getString("status") == "approved"
                val currentStatus = paySnap.getString("status").orEmpty()
                if (!alreadyApproved && currentStatus != "pending") {
                    throw IllegalStateException("Only pending combo purchases can be approved.")
                }

                val accessSnap = tx.get(accessRef)
                val courseIds = ((paySnap.get("courseIds") as? List<*>)?.mapNotNull { it?.toString() } ?: fallbackCourseIds)
                    .let { FeatureHelpers.sanitizeIdList(it, 50) }
                val noteIds = ((paySnap.get("noteIds") as? List<*>)?.mapNotNull { it?.toString() } ?: fallbackNoteIds)
                    .let { FeatureHelpers.sanitizeIdList(it, 100) }
                val quizIds = ((paySnap.get("quizIds") as? List<*>)?.mapNotNull { it?.toString() } ?: fallbackQuizIds)
                    .let { FeatureHelpers.sanitizeIdList(it, 100) }
                val bookIds = ((paySnap.get("bookIds") as? List<*>)?.mapNotNull { it?.toString() } ?: fallbackBookIds)
                    .let { FeatureHelpers.sanitizeIdList(it, 100) }
                val grantFuture = paySnap.getBoolean("grantFutureContent") ?: purchase.grantFutureContent
                val comboTitle = paySnap.getString("comboTitle").orEmpty().ifBlank { purchase.comboTitle }.take(160)
                val amount = paySnap.getDouble("amount") ?: purchase.amount

                finalNoteIds = noteIds
                finalQuizIds = quizIds

                data class CourseRead(
                    val courseId: String,
                    val enrollRef: com.google.firebase.firestore.DocumentReference,
                    val courseRef: com.google.firebase.firestore.DocumentReference,
                    val alreadyActive: Boolean,
                    val courseExists: Boolean,
                    val courseTitle: String,
                    val currentEnrolled: Long,
                )

                val courseReads = courseIds.map { cid ->
                    val enrollRef = db.collection("enrollments").document("${purchase.userId}_$cid")
                    val courseRef = db.collection("courses").document(cid)
                    val enrollSnap = tx.get(enrollRef)
                    val courseSnap = tx.get(courseRef)
                    CourseRead(
                        courseId = cid,
                        enrollRef = enrollRef,
                        courseRef = courseRef,
                        alreadyActive = enrollSnap.exists() && enrollSnap.getString("status") == "active",
                        courseExists = courseSnap.exists(),
                        courseTitle = courseSnap.getString("title").orEmpty().ifBlank { "Course" }.take(160),
                        currentEnrolled = (courseSnap.getLong("enrolled_count") ?: 0L).coerceAtLeast(0L),
                    )
                }

                // 2. Writes (idempotent: never duplicate active enrollments or overwrite progress).
                if (!alreadyApproved) {
                    tx.update(
                        payRef,
                        mapOf(
                            "status" to "approved",
                            "rejectionReason" to "",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }

                if (!accessSnap.exists() || accessSnap.getString("status") != "active") {
                    tx.set(
                        accessRef,
                        mapOf(
                            "userId" to purchase.userId,
                            "comboId" to purchase.comboId,
                            "comboTitle" to comboTitle,
                            "purchaseId" to purchase.id,
                            "courseIds" to courseIds,
                            "noteIds" to noteIds,
                            "quizIds" to quizIds,
                            "bookIds" to bookIds,
                            "grantFutureContent" to grantFuture,
                            "status" to "active",
                            "grantedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }

                courseReads.forEach { read ->
                    if (!read.alreadyActive) {
                        tx.set(
                            read.enrollRef,
                            mapOf(
                                "userId" to purchase.userId,
                                "courseId" to read.courseId,
                                "courseTitle" to read.courseTitle,
                                "progressPercent" to 0L,
                                "completedLessonIds" to emptyList<String>(),
                                "status" to "active",
                                "paymentRequestId" to "combo_${purchase.id}",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                        if (read.courseExists) {
                            tx.update(
                                read.courseRef,
                                mapOf(
                                    "enrolled_count" to (read.currentEnrolled + 1L),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                        }
                    }
                }

                if (!alreadyApproved) {
                    tx.set(
                        notifRef,
                        mapOf(
                            "title" to "Combo Offer Unlocked!",
                            "body" to "Your combo purchase of ৳${com.example.util.UrlUtils.formatBdt(amount)} for $comboTitle has been approved. All included courses, notes, MCQs, and books are now unlocked!",
                            "category" to "payment",
                            "targetUserId" to purchase.userId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "createdBy" to adminUid,
                        ),
                    )
                }
                null
            }.await()

            // Ensure combo secret indexes contain all included paid notes & MCQs.
            runCatching { syncComboSecrets(purchase.comboId, finalNoteIds, finalQuizIds) }
            writeAudit("APPROVE_COMBO_PURCHASE", purchase.id, "${purchase.userId} -> ${purchase.comboId}")
        }

    suspend fun rejectComboPurchase(purchase: ComboPurchase, reason: String): Result<Unit> =
        runAdminWrite("combo_purchases/${purchase.id}") {
            val adminUid = requireAdminUid()
            val cleanReason = reason.trim().ifBlank { "Transaction ID could not be verified." }.take(500)
            val batch = db.batch()
            batch.update(
                db.collection("combo_purchases").document(purchase.id),
                mapOf(
                    "status" to "rejected",
                    "rejectionReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("notifications").document(),
                mapOf(
                    "title" to "Combo Payment Update",
                    "body" to "Your purchase request for ${purchase.comboTitle} was rejected. Reason: $cleanReason",
                    "category" to "payment",
                    "targetUserId" to purchase.userId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "createdBy" to adminUid,
                ),
            )
            batch.commit().await()
            writeAudit("REJECT_COMBO_PURCHASE", purchase.id, cleanReason)
        }

    private fun normalizeHex(raw: String, fallback: String): String {
        val cleaned = raw.trim().let { if (it.startsWith("#")) it else "#$it" }
        return if (cleaned.matches(Regex("^#[0-9A-Fa-f]{6}$"))) cleaned.uppercase(Locale.US) else fallback
    }

    private suspend fun runAdminWrite(path: String, block: suspend () -> Unit): Result<Unit> =
        try {
            requireAdminUid()
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }

    private suspend fun <T> runAdminWriteWithValue(path: String, block: suspend () -> T): Result<T> =
        try {
            requireAdminUid()
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
}
