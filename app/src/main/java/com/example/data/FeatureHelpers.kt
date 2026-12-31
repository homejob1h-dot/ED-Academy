package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * Pure, unit-testable domain helpers for Coupons, Course Includes,
 * App Update Verification hashing, and Admin User Management filters.
 */
object FeatureHelpers {

    private val couponRegex = Regex("^[A-Z0-9_-]{3,32}$")
    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{1,64}$")

    fun normalizeCouponCode(raw: String): String =
        raw.trim().uppercase(Locale.US)

    fun isValidCouponCode(raw: String): Boolean =
        couponRegex.matches(normalizeCouponCode(raw))

    /**
     * Validates a coupon against current server-time millis, course price, and optional redemption flag.
     * Returns null if valid, or a clear user-facing error message if invalid.
     */
    fun validateCouponForPurchase(
        coupon: CouponItem?,
        coursePrice: Double,
        nowMillis: Long,
        alreadyRedeemedForCourse: Boolean = false,
    ): String? {
        if (coupon == null) return "Invalid coupon code. Please check and try again."
        if (!coupon.active) return "This coupon is currently inactive."
        val expiryMillis = coupon.expiresAt?.toDate()?.time
        if (expiryMillis != null && expiryMillis <= nowMillis) {
            return "This coupon has expired."
        }
        if (coupon.maxUses <= 0L || coupon.usedCount >= coupon.maxUses) {
            return "This coupon has reached its usage limit."
        }
        if (alreadyRedeemedForCourse) {
            return "You have already used this coupon for this course."
        }
        if (coupon.discountAmount <= 0.0) {
            return "This coupon does not have a valid discount amount."
        }
        if (coursePrice <= 0.0) {
            return "Coupons can only be applied to paid courses."
        }
        val finalAmount = coursePrice - coupon.discountAmount
        if (finalAmount <= 0.0) {
            return "This coupon discount exceeds or equals the course price. Final payable amount must be positive."
        }
        return null
    }

    /**
     * Computes exact final payable amount, never returning negative values.
     */
    fun computeFinalPayable(originalPrice: Double, discountAmount: Double): Double =
        (originalPrice.coerceAtLeast(0.0) - discountAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0)

    fun couponRemainingUses(coupon: CouponItem): Long =
        (coupon.maxUses - coupon.usedCount).coerceAtLeast(0L)

    fun sanitizeCourseIncludes(items: List<String>): List<String> =
        items.map { it.trim().take(200) }
            .filter { it.isNotEmpty() }
            .take(50)

    fun normalizeUpdateCode(raw: String): String =
        raw.trim().uppercase(Locale.US)

    fun generateSaltHex(numBytes: Int = 12): String {
        val bytes = ByteArray(numBytes)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateCampaignId(nowMillis: Long = System.currentTimeMillis()): String =
        "camp_${nowMillis}"

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun hashUpdateCode(salt: String, rawCode: String): String =
        sha256Hex("${salt}:${normalizeUpdateCode(rawCode)}")

    fun isSafeId(id: String): Boolean = safeIdRegex.matches(id)

    fun computeLockoutMillis(attempts: Long, nowMillis: Long, maxAttempts: Long = 5L): Long {
        if (attempts < maxAttempts) return 0L
        val extraSteps = (attempts - maxAttempts).coerceAtLeast(0L).coerceAtMost(4L)
        val cooldownMinutes = 5L * (1L shl extraSteps.toInt())
        return nowMillis + (cooldownMinutes * 60_000L)
    }

    fun isCurrentlyVerified(
        updateConfig: AppUpdateConfig,
        verification: UpdateVerification?,
    ): Boolean {
        if (!updateConfig.enabled) return true
        if (!updateConfig.verificationEnabled) return false
        if (verification == null) return false
        return verification.campaignId == updateConfig.campaignId && verification.verified
    }

    /**
     * Checks if the user should be shown the mandatory full-screen update gate.
     * Note: Admins are never locked out so they can manage or disable the campaign.
     */
    fun shouldBlockStudentWithUpdateScreen(
        updateConfig: AppUpdateConfig,
        verification: UpdateVerification?,
        isAdmin: Boolean,
    ): Boolean {
        if (isAdmin) return false
        if (!updateConfig.enabled) return false
        if (!updateConfig.verificationEnabled) return true
        return !isCurrentlyVerified(updateConfig, verification)
    }

    fun buildCouponRedemptionId(couponCode: String, userId: String, courseId: String): String =
        "${normalizeCouponCode(couponCode)}_${userId}_${courseId}".take(128)

    fun mergeSectionIds(legacySingle: String, multi: List<String>): List<String> {
        val result = LinkedHashSet<String>()
        legacySingle.trim().takeIf { it.isNotEmpty() }?.let(result::add)
        multi.forEach { raw ->
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty() && result.size < 30) result.add(cleaned)
        }
        return result.toList()
    }

    /**
     * Returns deduplicated courses assigned to [sectionId].
     * Never returns the same course twice inside the same section.
     */
    fun coursesForSection(courses: List<Course>, sectionId: String): List<Course> {
        val target = sectionId.trim()
        if (target.isEmpty()) return emptyList()
        return courses.filter { target in it.effectiveHomepageSectionIds() }.distinctBy { it.id }
    }

    fun sanitizeIdList(ids: List<String>, maxItems: Int = 50): List<String> =
        ids.map { it.trim() }.filter { it.isNotEmpty() && isValidDocId(it) }.distinct().take(maxItems)

    private val docIdRegex = Regex("^[a-zA-Z0-9_-]{1,128}$")
    fun isValidDocId(id: String): Boolean = docIdRegex.matches(id)

    fun computeComboSavings(originalPrice: Double, offerPrice: Double): Double =
        (originalPrice.coerceAtLeast(0.0) - offerPrice.coerceAtLeast(0.0)).coerceAtLeast(0.0)

    fun resolveComboDiscountLabel(combo: ComboOffer): String? {
        val custom = combo.discountText.trim()
        if (custom.isNotEmpty()) return custom
        val savings = computeComboSavings(combo.originalPrice, combo.offerPrice)
        if (savings <= 0.0 || combo.originalPrice <= 0.0) return null
        val pct = ((savings / combo.originalPrice) * 100.0).toInt().coerceIn(1, 99)
        return "$pct% ছাড়"
    }

    fun unlockedNoteIdsFromCombos(
        accesses: List<ComboAccess>,
        liveCombos: List<ComboOffer>,
    ): Set<String> {
        val comboMap = liveCombos.associateBy { it.id }
        val result = LinkedHashSet<String>()
        accesses.filter { it.status == "active" }.forEach { access ->
            result.addAll(access.noteIds)
            if (access.grantFutureContent) {
                comboMap[access.comboId]?.noteIds?.let(result::addAll)
            }
        }
        return result
    }

    fun unlockedQuizIdsFromCombos(
        accesses: List<ComboAccess>,
        liveCombos: List<ComboOffer>,
    ): Set<String> {
        val comboMap = liveCombos.associateBy { it.id }
        val result = LinkedHashSet<String>()
        accesses.filter { it.status == "active" }.forEach { access ->
            result.addAll(access.quizIds)
            if (access.grantFutureContent) {
                comboMap[access.comboId]?.quizIds?.let(result::addAll)
            }
        }
        return result
    }

    fun unlockedBookIdsFromCombos(
        accesses: List<ComboAccess>,
        liveCombos: List<ComboOffer>,
    ): Set<String> {
        val comboMap = liveCombos.associateBy { it.id }
        val result = LinkedHashSet<String>()
        accesses.filter { it.status == "active" }.forEach { access ->
            result.addAll(access.bookIds)
            if (access.grantFutureContent) {
                comboMap[access.comboId]?.bookIds?.let(result::addAll)
            }
        }
        return result
    }

    fun comboIdsUnlockingNote(
        noteId: String,
        accesses: List<ComboAccess>,
        liveCombos: List<ComboOffer>,
    ): List<String> {
        val comboMap = liveCombos.associateBy { it.id }
        return accesses.filter { access ->
            access.status == "active" && (
                noteId in access.noteIds ||
                    (access.grantFutureContent && comboMap[access.comboId]?.noteIds?.contains(noteId) == true)
                )
        }.map { it.comboId }.distinct()
    }

    fun comboIdsUnlockingQuiz(
        quizId: String,
        accesses: List<ComboAccess>,
        liveCombos: List<ComboOffer>,
    ): List<String> {
        val comboMap = liveCombos.associateBy { it.id }
        return accesses.filter { access ->
            access.status == "active" && (
                quizId in access.quizIds ||
                    (access.grantFutureContent && comboMap[access.comboId]?.quizIds?.contains(quizId) == true)
                )
        }.map { it.comboId }.distinct()
    }

    fun mergeDepartmentIds(legacySingle: String, multi: List<String>): List<String> {
        val result = LinkedHashSet<String>()
        legacySingle.trim().takeIf { it.isNotEmpty() }?.let(result::add)
        multi.forEach { raw ->
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty() && result.size < 30) result.add(cleaned)
        }
        return result.toList()
    }

    fun departmentsForSection(
        departments: List<McqDepartment>,
        sectionId: String,
        activeOnly: Boolean = true,
    ): List<McqDepartment> {
        val target = sectionId.trim()
        if (target.isEmpty()) return emptyList()
        return departments
            .filter { it.sectionId == target && (!activeOnly || (it.active && it.status == "published")) }
            .sortedBy { it.orderIndex }
    }

    fun subjectsForDepartment(
        subjects: List<McqSubject>,
        sectionId: String,
        departmentId: String,
        activeOnly: Boolean = true,
    ): List<McqSubject> {
        val targetSec = sectionId.trim()
        val targetDept = departmentId.trim()
        if (targetSec.isEmpty() || targetDept.isEmpty()) return emptyList()
        return subjects
            .filter {
                it.sectionId == targetSec &&
                    (!activeOnly || (it.active && it.status == "published")) &&
                    targetDept in it.effectiveDepartmentIds()
            }
            .distinctBy { it.id }
            .sortedBy { it.orderIndex }
    }

    /**
     * Returns subjects in [sectionId] that are not assigned to any currently active department
     * in that section (backward compatibility so legacy or unassigned subjects remain visible).
     */
    fun unassignedSubjectsForSection(
        subjects: List<McqSubject>,
        departments: List<McqDepartment>,
        sectionId: String,
        activeOnly: Boolean = true,
    ): List<McqSubject> {
        val targetSec = sectionId.trim()
        if (targetSec.isEmpty()) return emptyList()
        val activeDeptIds = departmentsForSection(departments, targetSec, activeOnly = true)
            .map { it.id }
            .toSet()
        return subjects
            .filter { subj ->
                subj.sectionId == targetSec &&
                    (!activeOnly || (subj.active && subj.status == "published")) &&
                    subj.effectiveDepartmentIds().none { it in activeDeptIds }
            }
            .distinctBy { it.id }
            .sortedBy { it.orderIndex }
    }

    /**
     * Dynamically computes a 1-based chapter number for [quiz] based on its position among
     * published chapters in the same subject (sorted by orderIndex). Returns null for
     * standalone/legacy chapters without a subjectId.
     */
    fun resolveChapterNumber(quiz: QuizItem, allQuizzes: List<QuizItem>): Int? {
        if (quiz.subjectId.isBlank()) return null
        val ordered = allQuizzes
            .filter { it.subjectId == quiz.subjectId }
            .sortedBy { it.orderIndex }
        val idx = ordered.indexOfFirst { it.id == quiz.id }
        return if (idx >= 0) idx + 1 else null
    }

    /**
     * Independently toggles answer visibility for a single question ID without affecting others.
     */
    fun toggleRevealedQuestionId(revealed: Set<String>, questionId: String): Set<String> {
        if (questionId.isBlank()) return revealed
        return if (questionId in revealed) revealed - questionId else revealed + questionId
    }
}

/**
 * Hoisted navigation state for the MCQ flow so opening a Quiz / Chapter run and
 * pressing Back always returns to the exact previous screen (Chapter -> Subject ->
 * Department -> Education Level -> Home).
 */
data class McqNavState(
    val selectedSectionId: String? = null,
    val selectedDepartmentId: String? = null,
    val selectedSubjectId: String? = null,
    val activeQuizId: String? = null,
    val selectedQuestionId: String? = null,
    val openedQuizDirectlyFromHome: Boolean = false,
) {
    fun openSection(sectionId: String): McqNavState = McqNavState(
        selectedSectionId = sectionId,
        selectedDepartmentId = null,
        selectedSubjectId = null,
        activeQuizId = null,
        selectedQuestionId = null,
        openedQuizDirectlyFromHome = false,
    )

    fun openDepartment(departmentId: String): McqNavState = copy(
        selectedDepartmentId = departmentId,
        selectedSubjectId = null,
        activeQuizId = null,
        selectedQuestionId = null,
        openedQuizDirectlyFromHome = false,
    )

    fun openSubject(subjectId: String): McqNavState = copy(
        selectedSubjectId = subjectId,
        activeQuizId = null,
        selectedQuestionId = null,
        openedQuizDirectlyFromHome = false,
    )

    fun openQuiz(
        quiz: QuizItem,
        fromHome: Boolean = false,
        initialQuestionId: String? = null,
    ): McqNavState = McqNavState(
        selectedSectionId = quiz.sectionId.ifBlank { selectedSectionId },
        selectedDepartmentId = if (fromHome) null else selectedDepartmentId,
        selectedSubjectId = quiz.subjectId.ifBlank { selectedSubjectId },
        activeQuizId = quiz.id,
        selectedQuestionId = initialQuestionId,
        openedQuizDirectlyFromHome = fromHome,
    )

    /**
     * Returns the previous MCQ screen state, or null when already at the root Education Level screen
     * (meaning caller should exit the MCQ overlay back to Home).
     */
    fun stepBack(sectionHasActiveDepartments: Boolean): McqNavState? = when {
        activeQuizId != null -> copy(
            activeQuizId = null,
            selectedQuestionId = null,
        )
        selectedSubjectId != null -> copy(
            selectedSubjectId = null,
            activeQuizId = null,
            selectedQuestionId = null,
        )
        selectedDepartmentId != null && sectionHasActiveDepartments -> copy(
            selectedDepartmentId = null,
            selectedSubjectId = null,
            activeQuizId = null,
            selectedQuestionId = null,
        )
        selectedSectionId != null -> McqNavState()
        else -> null
    }
}

enum class UserUpdateFilter(val label: String) {
    ALL("All"),
    VERIFIED("Verified / Updated"),
    NOT_VERIFIED("Not Verified"),
}

enum class UserEnrollmentPaymentFilter(val label: String) {
    ALL("All Status"),
    ACTIVE_ENROLLED("Enrolled"),
    PAYMENT_PENDING("Pay Pending"),
    PAYMENT_APPROVED("Pay Approved"),
    PAYMENT_REJECTED("Pay Rejected"),
    NOT_ENROLLED("Not Enrolled"),
}

data class AdminUserRow(
    val user: UserProfile,
    val enrolledCount: Int,
    val enrollments: List<Enrollment>,
    val paymentRequests: List<PaymentRequest>,
    val isUpdateVerified: Boolean,
    val latestVerification: UpdateVerification?,
)

object AdminUserManagementFilters {
    fun buildRows(
        users: List<UserProfile>,
        enrollments: List<Enrollment>,
        paymentRequests: List<PaymentRequest>,
        verifications: List<UpdateVerification>,
        currentCampaignId: String,
    ): List<AdminUserRow> {
        val enrollByUser = enrollments.groupBy { it.userId }
        val payByUser = paymentRequests.groupBy { it.userId }
        val verifByUser = verifications.groupBy { it.userId }

        return users.map { u ->
            val uEnrollments = enrollByUser[u.userId].orEmpty()
            val activeCount = uEnrollments
                .filter { it.status == "active" }
                .map { it.courseId }
                .distinct()
                .size
            val uPays = payByUser[u.userId].orEmpty()
            val uVerifs = verifByUser[u.userId].orEmpty()
            val currentCampaignVerif = uVerifs.firstOrNull {
                currentCampaignId.isNotBlank() && it.campaignId == currentCampaignId && it.verified
            }
            val latestVerif = currentCampaignVerif ?: uVerifs.maxByOrNull { it.verifiedAt?.seconds ?: 0L }
            AdminUserRow(
                user = u,
                enrolledCount = activeCount,
                enrollments = uEnrollments,
                paymentRequests = uPays,
                isUpdateVerified = currentCampaignVerif != null,
                latestVerification = latestVerif,
            )
        }.sortedByDescending { it.user.createdAt?.seconds ?: 0L }
    }

    fun filterRows(
        rows: List<AdminUserRow>,
        query: String,
        updateFilter: UserUpdateFilter,
        selectedCourseId: String,
        statusFilter: UserEnrollmentPaymentFilter,
    ): List<AdminUserRow> {
        val q = query.trim().lowercase(Locale.US)
        return rows.filter { row ->
            val matchesQuery = q.isEmpty() ||
                row.user.fullName.lowercase(Locale.US).contains(q) ||
                row.user.email.lowercase(Locale.US).contains(q) ||
                row.user.phone.lowercase(Locale.US).contains(q) ||
                row.user.userId.lowercase(Locale.US).contains(q)

            val matchesUpdate = when (updateFilter) {
                UserUpdateFilter.ALL -> true
                UserUpdateFilter.VERIFIED -> row.isUpdateVerified
                UserUpdateFilter.NOT_VERIFIED -> !row.isUpdateVerified
            }

            val matchesCourse = selectedCourseId.isBlank() ||
                row.enrollments.any { it.courseId == selectedCourseId && it.status == "active" } ||
                row.paymentRequests.any { it.courseId == selectedCourseId && it.status == "approved" }

            val matchesStatus = when (statusFilter) {
                UserEnrollmentPaymentFilter.ALL -> true
                UserEnrollmentPaymentFilter.ACTIVE_ENROLLED -> row.enrollments.any { it.status == "active" }
                UserEnrollmentPaymentFilter.PAYMENT_PENDING -> row.paymentRequests.any { it.status == "pending" }
                UserEnrollmentPaymentFilter.PAYMENT_APPROVED -> row.paymentRequests.any { it.status == "approved" }
                UserEnrollmentPaymentFilter.PAYMENT_REJECTED -> row.paymentRequests.any { it.status == "rejected" }
                UserEnrollmentPaymentFilter.NOT_ENROLLED -> row.enrolledCount == 0
            }

            matchesQuery && matchesUpdate && matchesCourse && matchesStatus
        }
    }
}
