package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode {
    LIGHT, DARK, SYSTEM;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LIGHT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val role: String = "student",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val appName: String = "Ed Academy",
    val logoUrl: String = "",
    val welcomeTitle: String = "Learn without limits",
    val welcomeSubtitle: String = "Courses, PDF library, notes & quizzes in one calm workspace.",
    val headerText: String = "Edu Library",
    val primaryColorHex: String = "#21834B",
    val secondaryColorHex: String = "#E8F5EC",
    val backgroundColorHex: String = "#FFFFFF",
    val supportEmail: String = "support@edacademy.example",
    val supportPhone: String = "",
    val website: String = "",
    val facebookUrl: String = "",
    val youtubeUrl: String = "",
    val privacyPolicy: String = "Your data is kept secure and used strictly to support your learning progress, enrollments, and certificates.",
    val termsConditions: String = "Use courses, books, and notes responsibly according to each resource's reading and download permissions.",
    val aboutUs: String = "Ed Academy (Edu Library) brings structured courses, curated PDF books, handwritten notes, quizzes, and verified certificates together.",
    val contactUs: String = "Reach out to your academy administrator for enrollment, payment verification, or technical support.",
    val bannerAutoSlide: Boolean = true,
    val bannerSlideSeconds: Long = 5L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val updatedBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class HomepageSection(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val sectionType: String = "popular_courses",
    val orderIndex: Long = 0L,
    val visible: Boolean = true,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val updatedBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class HomepageVersion(
    @DocumentId val id: String = "",
    val label: String = "",
    val snapshotText: String = "",
    val status: String = "draft",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val createdBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class BannerItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imageUrl: String = "",
    val buttonText: String = "Explore",
    val destination: String = "courses",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val showTextOverlay: Boolean = false,
    val showCtaButton: Boolean = true,
    val ctaBgColorHex: String = "#176036",
    val ctaTextColorHex: String = "#FFFFFF",
    val ctaPosition: String = "bottom_end", // "bottom_end", "bottom_start", "center_start"
    val showGradient: Boolean = false,
    val gradientIntensity: Double = 0.45,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconName: String = "menu_book",
    val imageUrl: String = "",
    val scope: String = "both",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val instructor: String = "",
    val category: String = "",
    val coverUrl: String = "",
    val lessonCount: Long = 0L,
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val offer_price: Double = 0.0,
    val discount_text: String = "",
    val base_students: Long = 0L,
    val enrolled_count: Long = 0L,
    val freeCourse: Boolean = true,
    val rating: Double = 0.0,
    val reviewCount: Long = 0L,
    val featured: Boolean = false,
    val status: String = "published",
    val homepageSectionId: String = "",
    val homepageSectionIds: List<String> = emptyList(),
    val courseIncludes: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
) {
    fun effectiveHomepageSectionIds(): List<String> =
        FeatureHelpers.mergeSectionIds(homepageSectionId, homepageSectionIds)
}

@Keep
@IgnoreExtraProperties
data class CourseChapter(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val title: String = "",
    val orderIndex: Long = 0L,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CourseLesson(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val chapterId: String = "",
    val title: String = "",
    val lessonType: String = "video",
    val contentUrl: String = "",
    val bodyText: String = "",
    val durationMinutes: Long = 0L,
    val orderIndex: Long = 0L,
    val previewFree: Boolean = false,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Enrollment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val progressPercent: Long = 0L,
    val completedLessonIds: List<String> = emptyList(),
    val status: String = "active",
    val paymentRequestId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val author: String = "",
    val description: String = "",
    val category: String = "",
    val coverUrl: String = "",
    val pdfUrl: String = "",
    val permission: String = "read_only",
    val status: String = "published",
    val pageCount: Long = 0L,
    val price: Double = 0.0,
    val originalPrice: Double = 0.0,
    val rating: Double = 0.0,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class NoteSubject(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val categoryId: String = "",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val status: String = "published",
    val accessType: String = "free",
    val linkedCourseId: String = "",
    val linkedCourseIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveCourseIds(): List<String> = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
}

@Keep
@IgnoreExtraProperties
data class NoteChapter(
    @DocumentId val id: String = "",
    val subjectId: String = "",
    val title: String = "",
    val description: String = "",
    val orderIndex: Long = 0L,
    val status: String = "published",
    val accessType: String = "free",
    val linkedCourseId: String = "",
    val linkedCourseIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveCourseIds(): List<String> = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
}

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val className: String = "",
    val subject: String = "",
    val chapter: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val subjectId: String = "",
    val chapterId: String = "",
    val noteType: String = "pdf",
    val contentType: String = "",
    val contentText: String = "",
    val fileUrl: String = "",
    val orderIndex: Long = 0L,
    val accessType: String = "free",
    val linkedCourseId: String = "",
    val linkedCourseIds: List<String> = emptyList(),
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
) {
    fun effectiveCourseIds(): List<String> = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
}

@Keep
@IgnoreExtraProperties
data class McqSection(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class McqDepartment(
    @DocumentId val id: String = "",
    val sectionId: String = "",
    val name: String = "",
    val description: String = "",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class McqSubject(
    @DocumentId val id: String = "",
    val sectionId: String = "",
    val departmentId: String = "",
    val departmentIds: List<String> = emptyList(),
    val name: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val orderIndex: Long = 0L,
    val active: Boolean = true,
    val status: String = "published",
    val allChaptersAccessType: String = "free",
    val allChaptersCourseId: String = "",
    val allChaptersCourseIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveDepartmentIds(): List<String> =
        FeatureHelpers.mergeDepartmentIds(departmentId, departmentIds)

    fun effectiveAllChaptersCourseIds(): List<String> =
        AccessControlHelpers.mergeCourseIds(allChaptersCourseId, allChaptersCourseIds)
}

@Keep
@IgnoreExtraProperties
data class QuizItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val courseId: String = "",
    val sectionId: String = "",
    val subjectId: String = "",
    val orderIndex: Long = 0L,
    val accessType: String = "free",
    val linkedCourseId: String = "",
    val linkedCourseIds: List<String> = emptyList(),
    val totalQuestions: Long = 0L,
    val totalMarks: Long = 10L,
    val timeLimitMinutes: Long = 10L,
    val passMarks: Long = 4L,
    val status: String = "published",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
) {
    fun effectiveCourseIds(): List<String> = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
}

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    @DocumentId val id: String = "",
    val quizId: String = "",
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val marks: Long = 1L,
    val orderIndex: Long = 0L,
    val linkedCourseId: String = "",
    val linkedCourseIds: List<String> = emptyList(),
    val topic: String = "",
    val className: String = "",
    val difficulty: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveCourseIds(): List<String> = AccessControlHelpers.mergeCourseIds(linkedCourseId, linkedCourseIds)
}

@Keep
@IgnoreExtraProperties
data class QuizResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val totalMarks: Long = 0L,
    val obtainedMarks: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val percentage: Double = 0.0,
    val passed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CertificateItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val certificateCode: String = "",
    val completionDate: String = "",
    val signatureText: String = "Director, Ed Academy",
    val signatureUrl: String = "",
    val status: String = "active",
    val issuedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentMethod(
    @DocumentId val id: String = "",
    val name: String = "",
    val accountNumber: String = "",
    val accountType: String = "Personal",
    val instructions: String = "",
    val logoUrl: String = "",
    val minAmount: Double = 0.0,
    val maxAmount: Double = 500000.0,
    val active: Boolean = true,
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val senderPhone: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val methodId: String = "",
    val methodName: String = "",
    val amount: Double = 0.0,
    val originalAmount: Double = 0.0,
    val couponCode: String = "",
    val discountAmount: Double = 0.0,
    val transactionId: String = "",
    val proofUrl: String = "",
    val status: String = "pending",
    val rejectionReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CouponItem(
    @DocumentId val id: String = "",
    val code: String = "",
    val discountAmount: Double = 0.0,
    val maxUses: Long = 100L,
    val usedCount: Long = 0L,
    val active: Boolean = true,
    val description: String = "",
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
    @DocumentId val id: String = "main",
    val enabled: Boolean = false,
    val campaignId: String = "v1",
    val title: String = "",
    val description: String = "",
    val buttonText: String = "Update Now",
    val destinationUrl: String = "",
    val imageUrls: List<String> = emptyList(),
    val videoUrl: String = "",
    val verificationEnabled: Boolean = true,
    val verifiedCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val updatedBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class UpdateVerification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val campaignId: String = "",
    val verified: Boolean = true,
    @ServerTimestamp val verifiedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UpdateAttemptState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val campaignId: String = "",
    val attempts: Long = 0L,
    val lockedUntilMillis: Long = 0L,
    @ServerTimestamp val lastAttemptAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "announcement",
    val targetUserId: String = "",
    val paymentRequestId: String = "",
    val studentName: String = "",
    val studentId: String = "",
    val courseName: String = "",
    val courseId: String = "",
    val amount: Double = 0.0,
    val methodName: String = "",
    val senderPhone: String = "",
    val transactionId: String = "",
    val requestStatus: String = "",
    val isReadByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val createdBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class ComboOffer(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val thumbnailUrl: String = "",
    val originalPrice: Double = 0.0,
    val offerPrice: Double = 0.0,
    val discountText: String = "",
    val status: String = "active", // "active" or "inactive"
    val showOnHome: Boolean = true,
    val grantFutureContent: Boolean = false,
    val courseIds: List<String> = emptyList(),
    val noteIds: List<String> = emptyList(),
    val quizIds: List<String> = emptyList(),
    val bookIds: List<String> = emptyList(),
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val createdBy: String = "",
)

@Keep
@IgnoreExtraProperties
data class ComboPurchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val studentEmail: String = "",
    val senderPhone: String = "",
    val comboId: String = "",
    val comboTitle: String = "",
    val methodId: String = "",
    val methodName: String = "",
    val originalPrice: Double = 0.0,
    val amount: Double = 0.0,
    val transactionId: String = "",
    val proofUrl: String = "",
    val status: String = "pending", // "pending", "approved", "rejected"
    val rejectionReason: String = "",
    val courseIds: List<String> = emptyList(),
    val noteIds: List<String> = emptyList(),
    val quizIds: List<String> = emptyList(),
    val bookIds: List<String> = emptyList(),
    val grantFutureContent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ComboAccess(
    @DocumentId val id: String = "",
    val userId: String = "",
    val comboId: String = "",
    val comboTitle: String = "",
    val purchaseId: String = "",
    val courseIds: List<String> = emptyList(),
    val noteIds: List<String> = emptyList(),
    val quizIds: List<String> = emptyList(),
    val bookIds: List<String> = emptyList(),
    val grantFutureContent: Boolean = false,
    val status: String = "active",
    @ServerTimestamp val grantedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedItem(
    @DocumentId val id: String = "",
    val itemType: String = "course",
    val refId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imageUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReadingState(
    @DocumentId val id: String = "",
    val bookId: String = "",
    val lastPage: Long = 1L,
    val totalPages: Long = 1L,
    val bookmarked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DownloadRecord(
    @DocumentId val id: String = "",
    val bookId: String = "",
    val title: String = "",
    val fileUrl: String = "",
    @ServerTimestamp val downloadedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

object SectionTypes {
    const val FEATURED_CATEGORIES = "featured_categories"
    const val CONTINUE_LEARNING = "continue_learning"
    const val POPULAR_COURSES = "popular_courses"
    const val FREE_COURSES = "free_courses"
    const val PREMIUM_COURSES = "premium_courses"
    const val DIGITAL_LIBRARY = "digital_library"
    const val LATEST_NOTES = "latest_notes"
    const val MCQ_QUIZ = "mcq_quiz"
    const val CUSTOM_FEATURED = "custom_featured"
    const val ACADEMIC_GROUP = "academic_group"

    val all = listOf(
        FEATURED_CATEGORIES to "Featured Categories",
        CONTINUE_LEARNING to "Continue Learning",
        POPULAR_COURSES to "Popular Courses",
        FREE_COURSES to "Free Courses",
        PREMIUM_COURSES to "Premium Courses",
        DIGITAL_LIBRARY to "Digital Library",
        LATEST_NOTES to "Latest Notes",
        MCQ_QUIZ to "MCQ",
        CUSTOM_FEATURED to "Featured Highlight",
        ACADEMIC_GROUP to "Academic Section (Below Banner)",
    )
}

object BookPermissions {
    const val READ_ONLY = "read_only"
    const val READ_DOWNLOAD = "read_download"
    const val RESTRICTED = "restricted"
    const val ENROLLED_ONLY = "enrolled_only"
    const val PAID_ONLY = "paid_only"

    val all = listOf(
        READ_ONLY to "Read Only",
        READ_DOWNLOAD to "Read & Download",
        RESTRICTED to "Restricted",
        ENROLLED_ONLY to "Enrolled Students Only",
        PAID_ONLY to "Paid Users Only",
    )

    fun label(value: String): String = all.firstOrNull { it.first == value }?.second ?: "Read Only"
}

object NoteTypes {
    val all = listOf(
        "handwritten" to "Handwritten",
        "important_q" to "Important Qs",
        "suggestion" to "Suggestion",
        "pdf" to "PDF Note",
        "image" to "Image Note",
        "text" to "Text Note",
    )

    fun label(value: String): String = all.firstOrNull { it.first == value }?.second ?: "Note"
}

object CourseContentTypes {
    const val VIDEO = "video"
    const val PDF = "pdf"
    const val IMAGE = "image"
    const val LINK = "link"

    val selectable = listOf(
        VIDEO to "Video",
        PDF to "PDF / Document",
        IMAGE to "Image",
        LINK to "Other Link",
    )

    val allValid = setOf(VIDEO, PDF, IMAGE, LINK, "note", "quiz")

    fun label(value: String): String = when (value) {
        VIDEO -> "Video"
        PDF -> "PDF / Document"
        IMAGE -> "Image"
        LINK -> "Other Link"
        "note" -> "Note"
        "quiz" -> "Quiz"
        else -> "Link"
    }
}

val DEFAULT_LIBRARY_CATEGORIES = listOf(
    "HSC Books",
    "SSC Books",
    "English",
    "ICT",
    "Admission Preparation",
    "Job Preparation",
    "Islamic Books",
    "General Knowledge",
)
