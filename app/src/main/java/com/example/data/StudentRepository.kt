package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val ADMIN_BOOTSTRAP_EMAIL = "homejob1h@gmail.com"
private const val ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2"

class StudentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(fsError ?: error, op, path)
            }
            throw error
        }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = user.displayName?.trim()?.take(120).orEmpty().ifBlank {
                    user.email?.substringBefore('@')?.take(60) ?: "Student"
                }
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to displayName,
                    "email" to (user.email ?: "student@example.com"),
                    "photoUrl" to (user.photoUrl?.toString().orEmpty()),
                    "role" to "student",
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        if (user.uid == ADMIN_UID) {
            return true
        }
        if (user.email.equals(ADMIN_BOOTSTRAP_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "users/$uid", uid)

    suspend fun updateProfile(uid: String, fullName: String, phone: String, photoUrl: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Account mismatch." }
            val trimmedName = fullName.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 120) { "Please enter a valid full name." }
            val updates = mapOf(
                "fullName" to trimmedName,
                "phone" to phone.trim().take(40),
                "photoUrl" to photoUrl.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAppConfig(uid: String): Flow<AppConfig> =
        db.collection("app_config").document("main")
            .snapshots()
            .map { snap ->
                snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: AppConfig()
            }
            .logAndRethrow(OperationType.GET, "app_config/main", uid)

    fun observeHomeCustomization(uid: String): Flow<HomeCustomizationConfig> =
        db.collection("home_customization").document("main")
            .snapshots()
            .map { snap ->
                snap.toObject(
                    HomeCustomizationConfig::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: HomeCustomizationConfig()
            }
            .logAndRethrow(OperationType.GET, "home_customization/main", uid)

    fun observePublishedSections(uid: String): Flow<List<HomepageSection>> =
        db.collection("homepage_sections")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(HomepageSection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "homepage_sections", uid)

    fun observeBanners(uid: String): Flow<List<BannerItem>> =
        db.collection("banners")
            .snapshots()
            .map { snap ->
                snap.toObjects(BannerItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "banners", uid)

    fun observeCategories(uid: String): Flow<List<CategoryItem>> =
        db.collection("categories")
            .snapshots()
            .map { snap ->
                snap.toObjects(CategoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "categories", uid)

    fun observePublishedCourses(uid: String): Flow<List<Course>> =
        db.collection("courses")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.LIST, "courses", uid)

    fun observeChapters(courseId: String, uid: String): Flow<List<CourseChapter>> =
        db.collection("course_chapters")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CourseChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "course_chapters", uid)

    fun observeLessons(courseId: String, uid: String): Flow<List<CourseLesson>> =
        db.collection("course_lessons")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CourseLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "course_lessons", uid)

    fun observeLessonSecrets(courseId: String, uid: String): Flow<Map<String, String>> =
        db.collection("course_lesson_secrets")
            .whereEqualTo("courseId", courseId)
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc ->
                    doc.id to doc.getString("contentUrl").orEmpty()
                }
            }
            .logAndRethrow(OperationType.LIST, "course_lesson_secrets", uid)

    fun observeEnrollments(uid: String): Flow<List<Enrollment>> =
        db.collection("enrollments")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Enrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.LIST, "enrollments", uid)

    suspend fun enrollFreeCourse(course: Course): Result<Unit> {
        val path = "enrollments"
        return try {
            val uid = requireUserId()
            require(course.freeCourse && course.status == "published") {
                "Paid courses require admin payment verification before access."
            }
            val enrollmentId = "${uid}_${course.id}"
            val enrollRef = db.collection("enrollments").document(enrollmentId)
            val courseRef = db.collection("courses").document(course.id)
            db.runTransaction { tx ->
                val enrollSnap = tx.get(enrollRef)
                if (enrollSnap.exists() && enrollSnap.getString("status") == "active") {
                    // Already actively enrolled — do not double-count.
                    return@runTransaction null
                }
                val courseSnap = tx.get(courseRef)
                val currentEnrolled = (courseSnap.getLong("enrolled_count") ?: 0L).coerceAtLeast(0L)
                val payload = mapOf(
                    "userId" to uid,
                    "courseId" to course.id,
                    "courseTitle" to course.title.take(160),
                    "progressPercent" to 0L,
                    "completedLessonIds" to emptyList<String>(),
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.set(enrollRef, payload)
                if (courseSnap.exists() && !enrollSnap.exists()) {
                    tx.update(courseRef, mapOf("enrolled_count" to (currentEnrolled + 1L)))
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLessonComplete(
        enrollment: Enrollment,
        lessonId: String,
        totalLessons: Int,
    ): Result<Unit> {
        val path = "enrollments/${enrollment.id}"
        return try {
            requireUserId()
            val current = enrollment.completedLessonIds.toMutableSet()
            if (lessonId in current) current.remove(lessonId) else current.add(lessonId)
            val limited = current.toList().take(200)
            val percent = if (totalLessons > 0) ((limited.size * 100) / totalLessons).coerceIn(0, 100) else 0
            db.collection("enrollments").document(enrollment.id).update(
                mapOf(
                    "completedLessonIds" to limited,
                    "progressPercent" to percent.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePublishedBooks(uid: String): Flow<List<BookItem>> =
        db.collection("books")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(BookItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.LIST, "books", uid)

    fun observePublishedNoteSubjects(uid: String): Flow<List<NoteSubject>> =
        db.collection("note_subjects")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(NoteSubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "note_subjects", uid)

    fun observePublishedNoteChapters(uid: String): Flow<List<NoteChapter>> =
        db.collection("note_chapters")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(NoteChapter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "note_chapters", uid)

    fun observeNoteSecretsForCourse(courseId: String, uid: String): Flow<Map<String, String>> {
        val legacyFlow = db.collection("note_secrets")
            .whereEqualTo("linkedCourseId", courseId)
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc -> doc.id to doc.getString("fileUrl").orEmpty() }
            }
            .catch { emit(emptyMap()) }
        val indexedFlow = db.collection("note_course_secrets")
            .document(courseId)
            .collection("items")
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc -> doc.id to doc.getString("fileUrl").orEmpty() }
            }
            .catch { emit(emptyMap()) }
        return combine(legacyFlow, indexedFlow) { legacy, indexed ->
            buildMap {
                putAll(legacy.filterValues { it.isNotBlank() })
                putAll(indexed.filterValues { it.isNotBlank() })
            }
        }.logAndRethrow(OperationType.LIST, "note_course_secrets/$courseId/items", uid)
    }

    fun observePublishedNotes(uid: String): Flow<List<NoteItem>> =
        db.collection("notes")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(NoteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "notes", uid)

    fun observePublishedMcqSections(uid: String): Flow<List<McqSection>> =
        db.collection("mcq_sections")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(McqSection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "mcq_sections", uid)

    fun observePublishedMcqDepartments(uid: String): Flow<List<McqDepartment>> =
        db.collection("mcq_departments")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(McqDepartment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "mcq_departments", uid)

    fun observePublishedMcqSubjects(uid: String): Flow<List<McqSubject>> =
        db.collection("mcq_subjects")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(McqSubject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "mcq_subjects", uid)

    fun observePublishedQuizzes(uid: String): Flow<List<QuizItem>> =
        db.collection("quizzes")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "quizzes", uid)

    fun observeQuizQuestions(quizId: String, uid: String): Flow<List<QuizQuestion>> =
        db.collection("quiz_questions")
            .whereEqualTo("quizId", quizId)
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "quiz_questions", uid)

    fun observeQuizQuestionSecretsForCourse(courseId: String, uid: String): Flow<List<QuizQuestion>> {
        val legacyFlow = db.collection("quiz_question_secrets")
            .whereEqualTo("linkedCourseId", courseId)
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { emit(emptyList()) }
        val indexedFlow = db.collection("quiz_course_secrets")
            .document(courseId)
            .collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { emit(emptyList()) }
        return combine(legacyFlow, indexedFlow) { legacy, indexed ->
            (legacy + indexed)
                .distinctBy { it.id }
                .sortedBy { it.orderIndex }
        }.logAndRethrow(OperationType.LIST, "quiz_course_secrets/$courseId/items", uid)
    }

    fun observeQuizResults(uid: String): Flow<List<QuizResult>> =
        db.collection("quiz_results")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "quiz_results", uid)

    suspend fun submitQuizResult(
        quiz: QuizItem,
        correct: Int,
        wrong: Int,
        unanswered: Int,
        obtainedMarks: Int,
    ): Result<Unit> {
        val path = "quiz_results"
        return try {
            val uid = requireUserId()
            val total = quiz.totalMarks.coerceAtLeast(1L).toInt()
            val clampedObtained = obtainedMarks.coerceIn(0, total)
            val percentage = (clampedObtained * 100.0) / total.toDouble()
            val passed = clampedObtained >= quiz.passMarks
            val payload = mapOf(
                "userId" to uid,
                "quizId" to quiz.id,
                "quizTitle" to quiz.title.take(160),
                "totalMarks" to total.toLong(),
                "obtainedMarks" to clampedObtained.toLong(),
                "correctCount" to correct.toLong(),
                "wrongCount" to wrong.toLong(),
                "unansweredCount" to unanswered.toLong(),
                "percentage" to percentage,
                "passed" to passed,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("quiz_results").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCertificates(uid: String): Flow<List<CertificateItem>> =
        db.collection("certificates")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CertificateItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "active" }
            }
            .logAndRethrow(OperationType.LIST, "certificates", uid)

    fun observeActivePaymentMethods(uid: String): Flow<List<PaymentMethod>> =
        db.collection("payment_methods")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "payment_methods", uid)

    fun observePaymentRequests(uid: String): Flow<List<PaymentRequest>> =
        db.collection("payment_requests")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "payment_requests", uid)

    suspend fun validateCoupon(rawCode: String, course: Course): Result<CouponItem> {
        val code = FeatureHelpers.normalizeCouponCode(rawCode)
        val path = "coupons/$code"
        return try {
            val uid = requireUserId()
            require(FeatureHelpers.isValidCouponCode(code)) {
                "Invalid coupon format. Use 3–32 letters, numbers, '-' or '_'."
            }
            val courseSnap = db.collection("courses").document(course.id).get().await()
            require(courseSnap.exists()) { "This course is no longer available." }
            val isFree = courseSnap.getBoolean("freeCourse") ?: false
            val serverPrice = courseSnap.getDouble("price") ?: 0.0
            require(!isFree && serverPrice > 0.0) { "Coupons apply only to paid courses." }

            val couponSnap = db.collection("coupons").document(code).get().await()
            val coupon = if (couponSnap.exists()) {
                couponSnap.toObject(CouponItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            val redemptionId = FeatureHelpers.buildCouponRedemptionId(code, uid, course.id)
            val alreadyRedeemed = db.collection("coupon_redemptions").document(redemptionId).get().await().exists()
            val err = FeatureHelpers.validateCouponForPurchase(
                coupon = coupon,
                coursePrice = serverPrice,
                nowMillis = System.currentTimeMillis(),
                alreadyRedeemedForCourse = alreadyRedeemed,
            )
            require(err == null) { err ?: "Invalid coupon code." }
            Result.success(requireNotNull(coupon))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun submitPaymentRequest(
        course: Course,
        method: PaymentMethod,
        studentName: String,
        studentEmail: String,
        senderPhone: String,
        transactionId: String,
        couponCode: String? = null,
    ): Result<Unit> {
        val path = "payment_requests"
        return try {
            val uid = requireUserId()
            val phoneError = com.example.util.UrlUtils.validateSenderPhone(senderPhone)
            require(phoneError == null) { phoneError ?: "Please enter a valid sender phone number." }
            val cleanTrx = transactionId.trim().take(120)
            require(cleanTrx.length >= 3) { "Please enter a valid Transaction ID." }

            // Fetch authoritative course record so price always matches server data.
            val courseSnap = db.collection("courses").document(course.id).get().await()
            require(courseSnap.exists()) { "This course is no longer available." }
            val status = courseSnap.getString("status").orEmpty()
            val isFree = courseSnap.getBoolean("freeCourse") ?: false
            val serverPrice = courseSnap.getDouble("price") ?: 0.0
            val serverCourseTitle = courseSnap.getString("title").orEmpty().ifBlank { course.title }.take(160)
            require(status == "published" && !isFree && serverPrice > 0.0) {
                "This course does not require manual payment."
            }

            // Prevent duplicate pending submission for the same student & course.
            val existingReqs = db.collection("payment_requests")
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .documents
            val hasPending = existingReqs.any {
                it.getString("courseId") == course.id && it.getString("status") == "pending"
            }
            require(!hasPending) {
                "You already have a pending payment request for this course. Please wait for Admin verification."
            }

            // Revalidate coupon against authoritative backend record right before submission.
            val normalizedCoupon = FeatureHelpers.normalizeCouponCode(couponCode.orEmpty())
            var appliedDiscount = 0.0
            var finalAmount = serverPrice
            if (normalizedCoupon.isNotEmpty()) {
                require(FeatureHelpers.isValidCouponCode(normalizedCoupon)) {
                    "Invalid coupon code."
                }
                val couponSnap = db.collection("coupons").document(normalizedCoupon).get().await()
                val coupon = if (couponSnap.exists()) {
                    couponSnap.toObject(CouponItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
                val redemptionId = FeatureHelpers.buildCouponRedemptionId(normalizedCoupon, uid, course.id)
                val alreadyRedeemed = db.collection("coupon_redemptions").document(redemptionId).get().await().exists()
                val couponErr = FeatureHelpers.validateCouponForPurchase(
                    coupon = coupon,
                    coursePrice = serverPrice,
                    nowMillis = System.currentTimeMillis(),
                    alreadyRedeemedForCourse = alreadyRedeemed,
                )
                require(couponErr == null) { couponErr ?: "Coupon is no longer valid." }
                appliedDiscount = requireNotNull(coupon).discountAmount
                finalAmount = FeatureHelpers.computeFinalPayable(serverPrice, appliedDiscount)
                require(finalAmount > 0.0) {
                    "Final payable amount must be greater than zero."
                }
            }

            val cleanName = studentName.trim().ifBlank { "Student" }.take(120)
            val cleanEmail = studentEmail.trim().take(200)
            val cleanPhone = senderPhone.trim().take(40)
            val cleanMethodName = method.name.trim().ifBlank { "Manual Payment" }.take(80)
            val amountLabel = com.example.util.UrlUtils.formatBdt(finalAmount)

            val payRef = db.collection("payment_requests").document()
            val notifRef = db.collection("notifications").document("payreq_${payRef.id}")

            val payPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "studentName" to cleanName,
                "senderPhone" to cleanPhone,
                "courseId" to course.id,
                "courseTitle" to serverCourseTitle,
                "methodName" to cleanMethodName,
                "amount" to finalAmount,
                "transactionId" to cleanTrx,
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (normalizedCoupon.isNotEmpty()) {
                payPayload["originalAmount"] = serverPrice
                payPayload["couponCode"] = normalizedCoupon
                payPayload["discountAmount"] = appliedDiscount
            }
            if (cleanEmail.isNotEmpty()) payPayload["studentEmail"] = cleanEmail
            if (method.id.isNotBlank()) payPayload["methodId"] = method.id

            val adminNotifBody = buildString {
                append("Student: ").append(cleanName).append(" (ID: ").append(uid).append(")\n")
                append("Course: ").append(serverCourseTitle).append(" (ID: ").append(course.id).append(")\n")
                append("Amount: ৳").append(amountLabel).append(" BDT · ").append(cleanMethodName)
                if (normalizedCoupon.isNotEmpty()) {
                    append(" (Coupon ").append(normalizedCoupon)
                        .append(": -৳").append(com.example.util.UrlUtils.formatBdt(appliedDiscount)).append(")")
                }
                append("\n")
                append("Sender Phone: ").append(cleanPhone).append(" · TrxID: ").append(cleanTrx).append("\n")
                append("Status: Pending")
            }.take(2000)

            val notifPayload = mapOf(
                "title" to "New Course Enrollment / Payment Request",
                "body" to adminNotifBody,
                "category" to "payment",
                "targetUserId" to "ADMIN",
                "paymentRequestId" to payRef.id,
                "studentName" to cleanName,
                "studentId" to uid,
                "courseName" to serverCourseTitle,
                "courseId" to course.id,
                "amount" to finalAmount,
                "methodName" to cleanMethodName,
                "senderPhone" to cleanPhone,
                "transactionId" to cleanTrx,
                "requestStatus" to "pending",
                "isReadByAdmin" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "createdBy" to uid,
            )

            // Atomic batch guarantees one payment request and exactly one admin notification.
            val batch = db.batch()
            batch.set(payRef, payPayload)
            batch.set(notifRef, notifPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Mandatory App Update & Individual Code Verification ---
    fun observeAppUpdateConfig(uid: String): Flow<AppUpdateConfig> =
        db.collection("app_update_config").document("main")
            .snapshots()
            .map { snap ->
                snap.toObject(AppUpdateConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppUpdateConfig()
            }
            .catch { emit(AppUpdateConfig()) }

    fun observeMyUpdateVerification(uid: String, campaignId: String): Flow<UpdateVerification?> {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isEmpty()) return kotlinx.coroutines.flow.flowOf(null)
        return db.collection("update_verifications").document("${uid}_${cleanCampaign}")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UpdateVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { emit(null) }
    }

    fun observeMyUpdateAttempt(uid: String, campaignId: String): Flow<UpdateAttemptState?> {
        val cleanCampaign = campaignId.trim()
        if (cleanCampaign.isEmpty()) return kotlinx.coroutines.flow.flowOf(null)
        return db.collection("update_attempts").document("${uid}_${cleanCampaign}")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UpdateAttemptState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { emit(null) }
    }

    suspend fun submitUpdateVerificationCode(campaignId: String, rawCode: String): Result<Unit> {
        val cleanCampaign = campaignId.trim()
        val normalizedCode = FeatureHelpers.normalizeUpdateCode(rawCode)
        val path = "update_verifications"
        return try {
            val uid = requireUserId()
            require(cleanCampaign.isNotEmpty() && FeatureHelpers.isSafeId(cleanCampaign)) {
                "Update campaign is not configured."
            }
            require(normalizedCode.isNotEmpty() && normalizedCode.length <= 64) {
                "Please enter a valid update verification code."
            }
            val nowMillis = System.currentTimeMillis()
            val attemptRef = db.collection("update_attempts").document("${uid}_${cleanCampaign}")
            val attemptSnap = runCatching { attemptRef.get().await() }.getOrNull()
            val currentAttempts = attemptSnap?.getLong("attempts") ?: 0L
            val lockedUntil = attemptSnap?.getLong("lockedUntilMillis") ?: 0L
            if (lockedUntil > nowMillis) {
                val secs = ((lockedUntil - nowMillis) / 1000L).coerceAtLeast(1L)
                return Result.failure(
                    IllegalStateException("Too many incorrect attempts. Please wait ${secs}s before trying again.")
                )
            }

            val verifRef = db.collection("update_verifications").document("${uid}_${cleanCampaign}")
            try {
                verifRef.set(
                    mapOf(
                        "userId" to uid,
                        "campaignId" to cleanCampaign,
                        "verified" to true,
                        "submittedCode" to normalizedCode,
                        "verifiedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                Result.success(Unit)
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    // Record failed attempt monotonically (cannot be reset by student).
                    val nextAttempts = currentAttempts + 1L
                    val nextLockout = FeatureHelpers.computeLockoutMillis(nextAttempts, nowMillis)
                    runCatching {
                        if (attemptSnap?.exists() == true) {
                            attemptRef.update(
                                mapOf(
                                    "attempts" to nextAttempts,
                                    "lockedUntilMillis" to nextLockout,
                                    "lastAttemptAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        } else {
                            attemptRef.set(
                                mapOf(
                                    "userId" to uid,
                                    "campaignId" to cleanCampaign,
                                    "attempts" to 1L,
                                    "lockedUntilMillis" to nextLockout,
                                    "lastAttemptAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                    }
                    val msg = if (nextLockout > nowMillis) {
                        val mins = ((nextLockout - nowMillis) / 60_000L).coerceAtLeast(1L)
                        "Incorrect verification code. Too many attempts — try again in $mins minute(s)."
                    } else {
                        val remaining = (5L - nextAttempts).coerceAtLeast(0L)
                        if (remaining > 0L) {
                            "Incorrect verification code. $remaining attempt(s) remaining before temporary cooldown."
                        } else {
                            "Incorrect verification code. Please check the update instructions and try again."
                        }
                    }
                    Result.failure(IllegalArgumentException(msg))
                } else {
                    handleFirestoreError(e, OperationType.CREATE, path)
                    Result.failure(e)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> {
        val globalFlow = db.collection("notifications")
            .whereEqualTo("targetUserId", "")
            .snapshots()
            .map { it.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val directFlow = db.collection("notifications")
            .whereEqualTo("targetUserId", uid)
            .snapshots()
            .map { it.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        return combine(globalFlow, directFlow) { a, b ->
            (a + b).distinctBy { it.id }.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.logAndRethrow(OperationType.LIST, "notifications", uid)
    }

    fun observeReadNotificationIds(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("read_notifications")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .logAndRethrow(OperationType.LIST, "users/$uid/read_notifications", uid)

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> = try {
        requireUserId()
        db.collection("users").document(uid).collection("read_notifications").document(notifId)
            .set(mapOf("readAt" to FieldValue.serverTimestamp())).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$uid/read_notifications/$notifId")
        Result.failure(e)
    }

    fun observeSavedItems(uid: String): Flow<List<SavedItem>> =
        db.collection("users").document(uid).collection("saved_items")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/saved_items", uid)

    suspend fun toggleSavedItem(
        uid: String,
        itemType: String,
        refId: String,
        title: String,
        subtitle: String,
        imageUrl: String = "",
        currentlySaved: Boolean,
    ): Result<Unit> {
        val itemId = "${itemType}_$refId"
        val docRef = db.collection("users").document(uid).collection("saved_items").document(itemId)
        return try {
            requireUserId()
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "itemType" to itemType,
                    "refId" to refId,
                    "title" to title.take(160),
                    "subtitle" to subtitle.take(200),
                    "imageUrl" to imageUrl.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeReadingStates(uid: String): Flow<Map<String, ReadingState>> =
        db.collection("users").document(uid).collection("reading_state")
            .snapshots()
            .map { snap ->
                snap.toObjects(ReadingState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.bookId }
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/reading_state", uid)

    suspend fun saveReadingState(
        uid: String,
        bookId: String,
        lastPage: Int,
        totalPages: Int,
        bookmarked: Boolean,
    ): Result<Unit> {
        val docRef = db.collection("users").document(uid).collection("reading_state").document(bookId)
        return try {
            requireUserId()
            val payload = mapOf(
                "bookId" to bookId,
                "lastPage" to lastPage.coerceAtLeast(1).toLong(),
                "totalPages" to totalPages.coerceAtLeast(1).toLong(),
                "bookmarked" to bookmarked,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeDownloads(uid: String): Flow<List<DownloadRecord>> =
        db.collection("users").document(uid).collection("downloads")
            .orderBy("downloadedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(DownloadRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.LIST, "users/$uid/downloads", uid)

    suspend fun recordDownload(uid: String, bookId: String, title: String, fileUrl: String): Result<Unit> = try {
        requireUserId()
        val payload = mapOf(
            "bookId" to bookId,
            "title" to title.take(160),
            "fileUrl" to fileUrl.take(1000),
            "downloadedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("users").document(uid).collection("downloads").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$uid/downloads")
        Result.failure(e)
    }

    // --- Combo Offers ---
    fun observeActiveCombos(uid: String): Flow<List<ComboOffer>> =
        db.collection("combos")
            .whereEqualTo("status", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(ComboOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<ComboOffer> { it.orderIndex }.thenByDescending { it.createdAt?.seconds ?: 0L })
            }
            .catch { emit(emptyList()) }

    fun observeMyComboPurchases(uid: String): Flow<List<ComboPurchase>> =
        db.collection("combo_purchases")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ComboPurchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { emit(emptyList()) }

    fun observeMyComboAccess(uid: String): Flow<List<ComboAccess>> =
        db.collection("combo_access")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ComboAccess::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "active" }
            }
            .catch { emit(emptyList()) }

    fun observeNoteSecretsForCombo(comboId: String, uid: String): Flow<Map<String, String>> =
        db.collection("note_combo_secrets")
            .document(comboId)
            .collection("items")
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc -> doc.id to doc.getString("fileUrl").orEmpty() }
                    .filterValues { it.isNotBlank() }
            }
            .catch { emit(emptyMap()) }

    fun observeQuizQuestionSecretsForCombo(comboId: String, uid: String): Flow<List<QuizQuestion>> =
        db.collection("quiz_combo_secrets")
            .document(comboId)
            .collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(QuizQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .catch { emit(emptyList()) }

    suspend fun submitComboPurchase(
        combo: ComboOffer,
        method: PaymentMethod,
        studentName: String,
        studentEmail: String,
        senderPhone: String,
        transactionId: String,
    ): Result<Unit> {
        val path = "combo_purchases"
        return try {
            val uid = requireUserId()
            val phoneError = com.example.util.UrlUtils.validateSenderPhone(senderPhone)
            require(phoneError == null) { phoneError ?: "Please enter a valid sender phone number." }
            val cleanTrx = transactionId.trim().take(120)
            require(cleanTrx.length >= 3) { "Please enter a valid Transaction ID." }

            // Fetch authoritative combo document so price and content always match server state.
            val comboSnap = db.collection("combos").document(combo.id).get().await()
            require(comboSnap.exists()) { "This combo offer is no longer available." }
            require(comboSnap.getString("status") == "active") { "This combo offer is currently inactive." }
            val serverOfferPrice = comboSnap.getDouble("offerPrice") ?: 0.0
            val serverOrigPrice = comboSnap.getDouble("originalPrice") ?: 0.0
            val serverTitle = comboSnap.getString("title").orEmpty().ifBlank { combo.title }.take(160)
            val serverGrantFuture = comboSnap.getBoolean("grantFutureContent") ?: combo.grantFutureContent
            require(serverOfferPrice > 0.0) { "Invalid combo offer price." }

            val existing = db.collection("combo_purchases")
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .documents
            val hasPending = existing.any {
                it.getString("comboId") == combo.id && it.getString("status") == "pending"
            }
            require(!hasPending) {
                "You already have a pending purchase request for this combo. Please wait for Admin approval."
            }

            val courseIds = ((comboSnap.get("courseIds") as? List<*>)?.mapNotNull { it?.toString() } ?: combo.courseIds)
                .let { FeatureHelpers.sanitizeIdList(it, 50) }
            val noteIds = ((comboSnap.get("noteIds") as? List<*>)?.mapNotNull { it?.toString() } ?: combo.noteIds)
                .let { FeatureHelpers.sanitizeIdList(it, 100) }
            val quizIds = ((comboSnap.get("quizIds") as? List<*>)?.mapNotNull { it?.toString() } ?: combo.quizIds)
                .let { FeatureHelpers.sanitizeIdList(it, 100) }
            val bookIds = ((comboSnap.get("bookIds") as? List<*>)?.mapNotNull { it?.toString() } ?: combo.bookIds)
                .let { FeatureHelpers.sanitizeIdList(it, 100) }

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "studentName" to studentName.trim().ifBlank { "Student" }.take(120),
                "senderPhone" to senderPhone.trim().take(40),
                "comboId" to combo.id,
                "comboTitle" to serverTitle,
                "methodName" to method.name.trim().ifBlank { "Manual Payment" }.take(80),
                "originalPrice" to serverOrigPrice,
                "amount" to serverOfferPrice,
                "transactionId" to cleanTrx,
                "status" to "pending",
                "courseIds" to courseIds,
                "noteIds" to noteIds,
                "quizIds" to quizIds,
                "bookIds" to bookIds,
                "grantFutureContent" to serverGrantFuture,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            // Do NOT include rejectionReason on create (disallowed by Firestore rules).
            val cleanEmail = studentEmail.trim().take(200)
            if (cleanEmail.isNotEmpty()) payload["studentEmail"] = cleanEmail
            if (method.id.isNotBlank()) payload["methodId"] = method.id

            db.collection("combo_purchases").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
