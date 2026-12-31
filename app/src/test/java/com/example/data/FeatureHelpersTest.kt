package com.example.data

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class FeatureHelpersTest {

    @Test
    fun couponValidation_handlesValidExpiredInactiveLimitDuplicateAndNegative() {
        val now = 1_750_000_000_000L
        val valid = CouponItem(
            id = "SAVE200",
            code = "SAVE200",
            discountAmount = 200.0,
            maxUses = 10L,
            usedCount = 3L,
            active = true,
            expiresAt = Timestamp(Date(now + 86_400_000L)),
        )
        assertNull(FeatureHelpers.validateCouponForPurchase(valid, 1000.0, now))
        assertEquals(800.0, FeatureHelpers.computeFinalPayable(1000.0, 200.0), 0.001)
        assertEquals(7L, FeatureHelpers.couponRemainingUses(valid))

        assertNotNull(FeatureHelpers.validateCouponForPurchase(null, 1000.0, now))
        assertNotNull(FeatureHelpers.validateCouponForPurchase(valid.copy(active = false), 1000.0, now))
        assertNotNull(
            FeatureHelpers.validateCouponForPurchase(
                valid.copy(expiresAt = Timestamp(Date(now - 1000L))),
                1000.0,
                now,
            )
        )
        assertNotNull(FeatureHelpers.validateCouponForPurchase(valid.copy(usedCount = 10L), 1000.0, now))
        assertNotNull(
            FeatureHelpers.validateCouponForPurchase(valid, 1000.0, now, alreadyRedeemedForCourse = true)
        )
        // Discount equal to or greater than price is rejected so payable amount is always positive
        assertNotNull(FeatureHelpers.validateCouponForPurchase(valid.copy(discountAmount = 1000.0), 1000.0, now))
        assertNotNull(FeatureHelpers.validateCouponForPurchase(valid.copy(discountAmount = 1500.0), 1000.0, now))
        assertEquals(0.0, FeatureHelpers.computeFinalPayable(500.0, 900.0), 0.001)
        // Free courses cannot use coupons
        assertNotNull(FeatureHelpers.validateCouponForPurchase(valid, 0.0, now))
    }

    @Test
    fun couponCodeNormalization_andValidation() {
        assertEquals("EID-2026", FeatureHelpers.normalizeCouponCode("  eid-2026 "))
        assertTrue(FeatureHelpers.isValidCouponCode("SAVE200"))
        assertTrue(FeatureHelpers.isValidCouponCode("eid_50-off"))
        assertFalse(FeatureHelpers.isValidCouponCode("ab"))
        assertFalse(FeatureHelpers.isValidCouponCode("bad code!"))
        assertEquals(
            "SAVE200_uid1_course1",
            FeatureHelpers.buildCouponRedemptionId(" save200 ", "uid1", "course1"),
        )
    }

    @Test
    fun courseIncludes_sanitizesBlanksAndTrims() {
        val result = FeatureHelpers.sanitizeCourseIncludes(
            listOf("  ৩০+ ক্লাস  ", "", "   ", "PDF নোটস", "a".repeat(250))
        )
        assertEquals(3, result.size)
        assertEquals("৩০+ ক্লাস", result[0])
        assertEquals("PDF নোটস", result[1])
        assertEquals(200, result[2].length)
    }

    @Test
    fun updateVerification_hashingLockoutAndCampaignGating() {
        val salt = "abcdef1234567890"
        val h1 = FeatureHelpers.hashUpdateCode(salt, "  edu-2026 ")
        val h2 = FeatureHelpers.hashUpdateCode(salt, "EDU-2026")
        assertEquals(h1, h2)
        assertEquals(64, h1.length)

        val now = 1_750_000_000_000L
        assertEquals(0L, FeatureHelpers.computeLockoutMillis(4L, now))
        assertEquals(now + 5 * 60_000L, FeatureHelpers.computeLockoutMillis(5L, now))
        assertEquals(now + 10 * 60_000L, FeatureHelpers.computeLockoutMillis(6L, now))

        val cfg = AppUpdateConfig(enabled = true, campaignId = "camp_v2", verificationEnabled = true)
        val oldVerif = UpdateVerification(userId = "u1", campaignId = "camp_v1", verified = true)
        val newVerif = UpdateVerification(userId = "u1", campaignId = "camp_v2", verified = true)

        // Admin is never locked out
        assertFalse(FeatureHelpers.shouldBlockStudentWithUpdateScreen(cfg, null, isAdmin = true))
        // Student without verification or with old campaign verification is blocked
        assertTrue(FeatureHelpers.shouldBlockStudentWithUpdateScreen(cfg, null, isAdmin = false))
        assertTrue(FeatureHelpers.shouldBlockStudentWithUpdateScreen(cfg, oldVerif, isAdmin = false))
        // Student verified for current campaign is unlocked
        assertFalse(FeatureHelpers.shouldBlockStudentWithUpdateScreen(cfg, newVerif, isAdmin = false))
        // Disabled update gate unlocks everyone
        assertFalse(FeatureHelpers.shouldBlockStudentWithUpdateScreen(cfg.copy(enabled = false), null, isAdmin = false))
        // Notice enabled with verification disabled strictly blocks students
        assertTrue(
            FeatureHelpers.shouldBlockStudentWithUpdateScreen(
                cfg.copy(verificationEnabled = false),
                newVerif,
                isAdmin = false,
            )
        )
    }

    @Test
    fun adminUserManagementFilters_searchAndFilterAccurately() {
        val u1 = UserProfile(userId = "uid_alpha", fullName = "Noman Ahmed", email = "noman@test.com", phone = "01711111111")
        val u2 = UserProfile(userId = "uid_beta", fullName = "Sara Islam", email = "sara@test.com", phone = "01822222222")
        val enrollments = listOf(
            Enrollment(id = "e1", userId = "uid_alpha", courseId = "c_hsc", courseTitle = "HSC Physics", status = "active"),
        )
        val payments = listOf(
            PaymentRequest(id = "p1", userId = "uid_alpha", courseId = "c_hsc", status = "approved"),
            PaymentRequest(id = "p2", userId = "uid_beta", courseId = "c_hsc", status = "pending"),
        )
        val verifications = listOf(
            UpdateVerification(id = "uid_alpha_camp2", userId = "uid_alpha", campaignId = "camp2", verified = true),
            UpdateVerification(id = "uid_beta_camp1", userId = "uid_beta", campaignId = "camp1", verified = true),
        )

        val rows = AdminUserManagementFilters.buildRows(
            users = listOf(u1, u2),
            enrollments = enrollments,
            paymentRequests = payments,
            verifications = verifications,
            currentCampaignId = "camp2",
        )
        assertEquals(2, rows.size)
        val alphaRow = rows.first { it.user.userId == "uid_alpha" }
        val betaRow = rows.first { it.user.userId == "uid_beta" }
        assertTrue(alphaRow.isUpdateVerified)
        assertEquals(1, alphaRow.enrolledCount)
        assertFalse(betaRow.isUpdateVerified)
        assertEquals(0, betaRow.enrolledCount)

        // Filter by phone/UID
        assertEquals(
            listOf("uid_beta"),
            AdminUserManagementFilters.filterRows(rows, "01822", UserUpdateFilter.ALL, "", UserEnrollmentPaymentFilter.ALL)
                .map { it.user.userId },
        )
        assertEquals(
            listOf("uid_alpha"),
            AdminUserManagementFilters.filterRows(rows, "uid_alpha", UserUpdateFilter.ALL, "", UserEnrollmentPaymentFilter.ALL)
                .map { it.user.userId },
        )
        // Filter by update status
        assertEquals(
            listOf("uid_alpha"),
            AdminUserManagementFilters.filterRows(rows, "", UserUpdateFilter.VERIFIED, "", UserEnrollmentPaymentFilter.ALL)
                .map { it.user.userId },
        )
        assertEquals(
            listOf("uid_beta"),
            AdminUserManagementFilters.filterRows(rows, "", UserUpdateFilter.NOT_VERIFIED, "", UserEnrollmentPaymentFilter.ALL)
                .map { it.user.userId },
        )
        // Filter by payment pending
        assertEquals(
            listOf("uid_beta"),
            AdminUserManagementFilters.filterRows(rows, "", UserUpdateFilter.ALL, "", UserEnrollmentPaymentFilter.PAYMENT_PENDING)
                .map { it.user.userId },
        )
        // Filter by course
        assertEquals(
            listOf("uid_alpha"),
            AdminUserManagementFilters.filterRows(rows, "", UserUpdateFilter.ALL, "c_hsc", UserEnrollmentPaymentFilter.ACTIVE_ENROLLED)
                .map { it.user.userId },
        )
    }

    @Test
    fun courseMultiSectionMergeAndDeduplicationWorks() {
        val merged = FeatureHelpers.mergeSectionIds(
            "sec_hsc",
            listOf("sec_pop", "sec_hsc", " sec_ict ", "", "sec_pop"),
        )
        assertEquals(listOf("sec_hsc", "sec_pop", "sec_ict"), merged)

        val c1 = Course(id = "c1", title = "HSC Full", homepageSectionId = "sec_hsc", homepageSectionIds = listOf("sec_hsc", "sec_pop"))
        val c1Dup = Course(id = "c1", title = "HSC Full", homepageSectionId = "sec_hsc", homepageSectionIds = listOf("sec_hsc", "sec_pop"))
        val c2 = Course(id = "c2", title = "Legacy Only", homepageSectionId = "sec_hsc")
        val c3 = Course(id = "c3", title = "ICT Only", homepageSectionIds = listOf("sec_ict"))

        assertEquals(listOf("c1", "c2"), FeatureHelpers.coursesForSection(listOf(c1, c1Dup, c2, c3), "sec_hsc").map { it.id })
        assertEquals(listOf("c1"), FeatureHelpers.coursesForSection(listOf(c1, c2, c3), "sec_pop").map { it.id })
        assertEquals(listOf("c3"), FeatureHelpers.coursesForSection(listOf(c1, c2, c3), "sec_ict").map { it.id })
        assertEquals(emptyList<String>(), FeatureHelpers.coursesForSection(listOf(c1, c2, c3), "sec_other").map { it.id })
    }

    @Test
    fun comboDiscountAndAccessHelpersRespectGrantFuturePolicy() {
        val savings = FeatureHelpers.computeComboSavings(2000.0, 1200.0)
        assertEquals(800.0, savings, 0.001)

        val autoCombo = ComboOffer(id = "cb1", originalPrice = 2000.0, offerPrice = 1200.0, discountText = "")
        assertEquals("40% ছাড়", FeatureHelpers.resolveComboDiscountLabel(autoCombo))

        val customCombo = autoCombo.copy(discountText = "ঈদ অফার")
        assertEquals("ঈদ অফার", FeatureHelpers.resolveComboDiscountLabel(customCombo))

        val liveCombo = ComboOffer(
            id = "cb1",
            noteIds = listOf("n1", "n2_new"),
            quizIds = listOf("q1", "q2_new"),
            bookIds = listOf("b1", "b2_new"),
        )
        val snapshotOnlyAccess = ComboAccess(
            id = "u1_cb1",
            userId = "u1",
            comboId = "cb1",
            noteIds = listOf("n1"),
            quizIds = listOf("q1"),
            bookIds = listOf("b1"),
            grantFutureContent = false,
            status = "active",
        )
        assertEquals(setOf("n1"), FeatureHelpers.unlockedNoteIdsFromCombos(listOf(snapshotOnlyAccess), listOf(liveCombo)))
        assertEquals(setOf("q1"), FeatureHelpers.unlockedQuizIdsFromCombos(listOf(snapshotOnlyAccess), listOf(liveCombo)))
        assertEquals(setOf("b1"), FeatureHelpers.unlockedBookIdsFromCombos(listOf(snapshotOnlyAccess), listOf(liveCombo)))

        val futureEnabledAccess = snapshotOnlyAccess.copy(grantFutureContent = true)
        assertEquals(setOf("n1", "n2_new"), FeatureHelpers.unlockedNoteIdsFromCombos(listOf(futureEnabledAccess), listOf(liveCombo)))
        assertEquals(setOf("q1", "q2_new"), FeatureHelpers.unlockedQuizIdsFromCombos(listOf(futureEnabledAccess), listOf(liveCombo)))
        assertEquals(setOf("b1", "b2_new"), FeatureHelpers.unlockedBookIdsFromCombos(listOf(futureEnabledAccess), listOf(liveCombo)))

        // Revoked combo grants nothing
        val revokedAccess = futureEnabledAccess.copy(status = "revoked")
        assertEquals(emptySet<String>(), FeatureHelpers.unlockedNoteIdsFromCombos(listOf(revokedAccess), listOf(liveCombo)))
    }

    @Test
    fun mcqDepartmentsFilteringAndBackwardCompatibility() {
        val sci = McqDepartment(id = "dept_sci", sectionId = "sec_hsc", name = "Science", orderIndex = 1, active = true, status = "published")
        val hum = McqDepartment(id = "dept_hum", sectionId = "sec_hsc", name = "Humanities", orderIndex = 0, active = true, status = "published")
        val draftDept = McqDepartment(id = "dept_draft", sectionId = "sec_hsc", name = "Draft", orderIndex = 2, active = true, status = "draft")
        val inactiveDept = McqDepartment(id = "dept_off", sectionId = "sec_hsc", name = "Hidden", orderIndex = 3, active = false, status = "published")
        val otherSecDept = McqDepartment(id = "dept_ssc", sectionId = "sec_ssc", name = "General", orderIndex = 0, active = true, status = "published")
        val allDepts = listOf(sci, hum, draftDept, inactiveDept, otherSecDept)

        // Only active & published departments for the requested education level, sorted by orderIndex
        assertEquals(
            listOf("dept_hum", "dept_sci"),
            FeatureHelpers.departmentsForSection(allDepts, "sec_hsc").map { it.id },
        )
        assertEquals(
            listOf("dept_ssc"),
            FeatureHelpers.departmentsForSection(allDepts, "sec_ssc").map { it.id },
        )

        val physics = McqSubject(id = "sub_phy", sectionId = "sec_hsc", departmentIds = listOf("dept_sci"), name = "Physics", orderIndex = 0)
        val ict = McqSubject(id = "sub_ict", sectionId = "sec_hsc", departmentId = "dept_sci", departmentIds = listOf("dept_sci", "dept_hum"), name = "ICT", orderIndex = 1)
        val history = McqSubject(id = "sub_his", sectionId = "sec_hsc", departmentIds = listOf("dept_hum"), name = "History", orderIndex = 0)
        val legacyUnassigned = McqSubject(id = "sub_legacy", sectionId = "sec_hsc", name = "Bangla", orderIndex = 2)
        val orphanDeptSubject = McqSubject(id = "sub_orphan", sectionId = "sec_hsc", departmentIds = listOf("dept_deleted"), name = "English", orderIndex = 3)
        val allSubjects = listOf(physics, ict, history, legacyUnassigned, orphanDeptSubject)

        // Multi-department subject appears in BOTH assigned departments
        assertEquals(listOf("sub_phy", "sub_ict"), FeatureHelpers.subjectsForDepartment(allSubjects, "sec_hsc", "dept_sci").map { it.id })
        assertEquals(listOf("sub_his", "sub_ict"), FeatureHelpers.subjectsForDepartment(allSubjects, "sec_hsc", "dept_hum").map { it.id })
        assertEquals(emptyList<String>(), FeatureHelpers.subjectsForDepartment(allSubjects, "sec_hsc", "dept_empty").map { it.id })

        // Backward compatibility: subjects without active department remain discoverable
        assertEquals(
            listOf("sub_legacy", "sub_orphan"),
            FeatureHelpers.unassignedSubjectsForSection(allSubjects, allDepts, "sec_hsc").map { it.id },
        )

        // mergeDepartmentIds deduplicates and caps at 30
        assertEquals(
            listOf("dept_sci", "dept_hum"),
            FeatureHelpers.mergeDepartmentIds("dept_sci", listOf(" dept_sci ", "dept_hum", "")),
        )
        val tooMany = (1..40).map { "d_$it" }
        assertEquals(30, FeatureHelpers.mergeDepartmentIds("", tooMany).size)
    }

    @Test
    fun mcqNavStateDeterministicBackNavigation() {
        val quiz = QuizItem(id = "quiz_ch1", sectionId = "sec_hsc", subjectId = "sub_phy", title = "Chapter 1")

        // Education Level -> Department -> Subject -> Chapter/Quiz -> Back steps strictly reverse
        val atRoot = McqNavState()
        val atSection = atRoot.openSection("sec_hsc")
        val atDept = atSection.openDepartment("dept_sci")
        val atSubject = atDept.openSubject("sub_phy")
        val atQuiz = atSubject.openQuiz(quiz, fromHome = false, initialQuestionId = "q_3")

        assertEquals("sec_hsc", atQuiz.selectedSectionId)
        assertEquals("dept_sci", atQuiz.selectedDepartmentId)
        assertEquals("sub_phy", atQuiz.selectedSubjectId)
        assertEquals("quiz_ch1", atQuiz.activeQuizId)
        assertEquals("q_3", atQuiz.selectedQuestionId)

        // Quiz -> Back -> Chapter (preserves section, department, and subject!)
        val backToChapters = atQuiz.stepBack(sectionHasActiveDepartments = true)!!
        assertEquals("sec_hsc", backToChapters.selectedSectionId)
        assertEquals("dept_sci", backToChapters.selectedDepartmentId)
        assertEquals("sub_phy", backToChapters.selectedSubjectId)
        assertEquals(null, backToChapters.activeQuizId)
        assertEquals(null, backToChapters.selectedQuestionId)

        // Chapter -> Back -> Subject list (preserves section and department!)
        val backToSubjects = backToChapters.stepBack(sectionHasActiveDepartments = true)!!
        assertEquals("sec_hsc", backToSubjects.selectedSectionId)
        assertEquals("dept_sci", backToSubjects.selectedDepartmentId)
        assertEquals(null, backToSubjects.selectedSubjectId)

        // Subject list -> Back -> Department list (preserves section!)
        val backToDepts = backToSubjects.stepBack(sectionHasActiveDepartments = true)!!
        assertEquals("sec_hsc", backToDepts.selectedSectionId)
        assertEquals(null, backToDepts.selectedDepartmentId)

        // Department list -> Back -> Education Level root
        val backToSections = backToDepts.stepBack(sectionHasActiveDepartments = true)!!
        assertEquals(null, backToSections.selectedSectionId)

        // Root -> Back -> null (exit MCQ overlay)
        assertEquals(null, backToSections.stepBack(sectionHasActiveDepartments = true))

        // When education level has NO departments, Back skips straight to Education Level root
        val noDeptSubject = atSection.openSubject("sub_legacy")
        val noDeptBack = noDeptSubject.stepBack(sectionHasActiveDepartments = false)!!
        assertEquals("sec_hsc", noDeptBack.selectedSectionId)
        assertEquals(null, noDeptBack.selectedSubjectId)
        val noDeptRoot = noDeptBack.stepBack(sectionHasActiveDepartments = false)!!
        assertEquals(null, noDeptRoot.selectedSectionId)
    }

    @Test
    fun mcqReadingChapterNumberAndIndependentAnswerToggle() {
        val ch2 = QuizItem(id = "q_ch2", subjectId = "sub_his", orderIndex = 1, title = "Chapter 2")
        val ch1 = QuizItem(id = "q_ch1", subjectId = "sub_his", orderIndex = 0, title = "Chapter 1")
        val other = QuizItem(id = "q_other", subjectId = "sub_phy", orderIndex = 0, title = "Vectors")
        val legacy = QuizItem(id = "q_legacy", subjectId = "", orderIndex = 0, title = "Standalone MCQ")
        val all = listOf(ch2, other, ch1, legacy)

        // Dynamically resolves 1-based chapter number ordered by orderIndex within same subject
        assertEquals(1, FeatureHelpers.resolveChapterNumber(ch1, all))
        assertEquals(2, FeatureHelpers.resolveChapterNumber(ch2, all))
        assertEquals(1, FeatureHelpers.resolveChapterNumber(other, all))
        assertEquals(null, FeatureHelpers.resolveChapterNumber(legacy, all))

        // Show Answer toggle affects ONLY the selected question ID
        val initial = emptySet<String>()
        val revealQ1 = FeatureHelpers.toggleRevealedQuestionId(initial, "ques_1")
        assertEquals(setOf("ques_1"), revealQ1)

        val revealQ1AndQ3 = FeatureHelpers.toggleRevealedQuestionId(revealQ1, "ques_3")
        assertEquals(setOf("ques_1", "ques_3"), revealQ1AndQ3)

        val hideQ1Only = FeatureHelpers.toggleRevealedQuestionId(revealQ1AndQ3, "ques_1")
        assertEquals(setOf("ques_3"), hideQ1Only)

        val hideBlank = FeatureHelpers.toggleRevealedQuestionId(hideQ1Only, "")
        assertEquals(setOf("ques_3"), hideBlank)
    }
}
