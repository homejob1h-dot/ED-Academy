const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_a";
const STUDENT_B = "student_b";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "homejob1h@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = () => new Date(Date.now() - 5000);
const futureTs = () => new Date(Date.now() + 60000);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function studentContext(uid, email = "student@example.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated requests are denied across collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("app_config").doc("main").get());
  await assertFails(db.collection("courses").where("status", "==", "published").get());
  await assertFails(db.collection("books").where("status", "==", "published").get());
  await assertFails(db.collection("users").doc(STUDENT_A).get());
  await assertFails(
    db.collection("users").doc(STUDENT_A).set({
      userId: STUDENT_A,
      fullName: "Ghost",
      email: "ghost@example.com",
      role: "student",
      active: true,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("User profile: owner creates student profile, cannot escalate role or deactivate self, cannot read other user", async () => {
  const aDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B, "b@example.com").firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("users").doc(STUDENT_A).set({
      userId: STUDENT_A,
      fullName: "Alice Learner",
      email: "student@example.com",
      photoUrl: "",
      role: "student",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aDb.collection("users").doc(STUDENT_A).update({
      fullName: "Alice Updated",
      phone: "01700000000",
      photoUrl: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Role escalation denied
  await assertFails(
    aDb.collection("users").doc(STUDENT_A).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user get and list denied
  await assertFails(bDb.collection("users").doc(STUDENT_A).get());
  await assertFails(aDb.collection("users").get());

  // Fresh admin role self-create denied
  await assertFails(
    bDb.collection("users").doc(STUDENT_B).set({
      userId: STUDENT_B,
      fullName: "Bob Escalator",
      email: "b@example.com",
      role: "admin",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Unverified admin email spoof is denied; verified admin email succeeds", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  const aDb = adminContext().firestore();
  const ts = pastTs();

  const configPayload = {
    appName: "Ed Academy",
    logoUrl: "",
    welcomeTitle: "Welcome",
    welcomeSubtitle: "Learn",
    headerText: "Edu Library",
    primaryColorHex: "#21834B",
    secondaryColorHex: "#E8F5EC",
    backgroundColorHex: "#FFFFFF",
    supportEmail: "support@edacademy.example",
    supportPhone: "",
    website: "",
    facebookUrl: "",
    youtubeUrl: "",
    privacyPolicy: "Policy",
    termsConditions: "Terms",
    aboutUs: "About",
    contactUs: "Contact",
    bannerAutoSlide: true,
    bannerSlideSeconds: 5,
    updatedAt: ts,
    updatedBy: ADMIN_UID,
  };

  await assertFails(spoofDb.collection("app_config").doc("main").set(configPayload));
  await assertSucceeds(aDb.collection("app_config").doc("main").set(configPayload));

  // Admin can list users
  await assertSucceeds(aDb.collection("users").get());
});

test("Courses & enrollments: free published self-enrollment allowed; paid self-enrollment denied; admin approval batch succeeds", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("courses").doc("free_1").set({
      title: "HSC Physics Free",
      description: "Free intro",
      instructor: "Prof Rahman",
      category: "HSC Books",
      coverUrl: "",
      lessonCount: 4,
      price: 0,
      freeCourse: true,
      rating: 4.8,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  await assertSucceeds(
    aDb.collection("courses").doc("paid_1").set({
      title: "IELTS Masterclass",
      description: "Paid course",
      instructor: "Instructor Karim",
      category: "English",
      coverUrl: "",
      lessonCount: 12,
      price: 1500,
      freeCourse: false,
      rating: 4.9,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  await assertSucceeds(
    aDb.collection("courses").doc("draft_1").set({
      title: "Draft Course",
      description: "",
      instructor: "Staff",
      category: "ICT",
      coverUrl: "",
      lessonCount: 0,
      price: 0,
      freeCourse: true,
      rating: 0,
      featured: false,
      status: "draft",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  // Exact client query succeeds; unfiltered list fails for student
  await assertSucceeds(sDb.collection("courses").where("status", "==", "published").get());
  await assertFails(sDb.collection("courses").get());
  await assertFails(sDb.collection("courses").doc("draft_1").get());

  // Free course self-enrollment succeeds
  await assertSucceeds(
    sDb.collection("enrollments").doc(`${STUDENT_A}_free_1`).set({
      userId: STUDENT_A,
      courseId: "free_1",
      courseTitle: "HSC Physics Free",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    sDb.collection("enrollments").doc(`${STUDENT_A}_bad_ts`).set({
      userId: STUDENT_A,
      courseId: "free_1",
      courseTitle: "HSC Physics Free",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: futureTs(),
      updatedAt: futureTs(),
    })
  );

  // Paid course self-enrollment MUST fail
  await assertFails(
    sDb.collection("enrollments").doc(`${STUDENT_A}_paid_1`).set({
      userId: STUDENT_A,
      courseId: "paid_1",
      courseTitle: "IELTS Masterclass",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student submits pending payment request (no rejectionReason, optional empty strings omitted)
  await assertSucceeds(
    sDb.collection("payment_requests").doc("pay_req_1").set({
      userId: STUDENT_A,
      studentName: "Alice Learner",
      studentEmail: "student@example.com",
      courseId: "paid_1",
      courseTitle: "IELTS Masterclass",
      methodId: "pay_bkash",
      methodName: "bKash",
      amount: 1500,
      transactionId: "TXN998877",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student cannot self-approve payment
  await assertFails(
    sDb.collection("payment_requests").doc("pay_req_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student cannot create pre-approved payment request
  await assertFails(
    sDb.collection("payment_requests").doc("pay_req_2").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "paid_1",
      courseTitle: "IELTS Masterclass",
      methodName: "bKash",
      amount: 1500,
      transactionId: "TXN12345",
      status: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin approves payment + unlocks paid enrollment + sends notification atomically
  const batch = aDb.batch();
  batch.update(aDb.collection("payment_requests").doc("pay_req_1"), {
    status: "approved",
    rejectionReason: "",
    updatedAt: new Date(Date.now() - 1000),
  });
  batch.set(aDb.collection("enrollments").doc(`${STUDENT_A}_paid_1`), {
    userId: STUDENT_A,
    courseId: "paid_1",
    courseTitle: "IELTS Masterclass",
    progressPercent: 0,
    completedLessonIds: [],
    status: "active",
    paymentRequestId: "pay_req_1",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(aDb.collection("notifications").doc("notif_1"), {
    title: "Payment Approved",
    body: "Access unlocked",
    category: "payment",
    targetUserId: STUDENT_A,
    createdAt: ts,
    createdBy: ADMIN_UID,
  });
  await assertSucceeds(batch.commit());
});

test("Client list queries match security rules for library, notes, quizzes, payment methods, and notifications", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B).firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("books").doc("book_1").set({
      title: "ICT Guide",
      author: "Author X",
      description: "Guide",
      category: "ICT",
      coverUrl: "",
      pdfUrl: "",
      permission: "read_only",
      status: "published",
      pageCount: 120,
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("notes").doc("note_1").set({
      title: "Chapter 1 Summary",
      className: "HSC",
      subject: "Physics",
      chapter: "Vectors",
      noteType: "handwritten",
      contentText: "Notes text",
      fileUrl: "",
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("quizzes").doc("quiz_1").set({
      title: "Vectors MCQ",
      subject: "Physics",
      chapter: "Vectors",
      courseId: "",
      totalQuestions: 1,
      totalMarks: 10,
      timeLimitMinutes: 5,
      passMarks: 4,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("payment_methods").doc("pay_bkash").set({
      name: "bKash",
      accountNumber: "01700000000",
      accountType: "Merchant",
      instructions: "Send fee",
      logoUrl: "",
      minAmount: 50,
      maxAmount: 200000,
      active: true,
      orderIndex: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("notifications").doc("notif_global").set({
      title: "Welcome",
      body: "Hello students",
      category: "announcement",
      targetUserId: "",
      createdAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  // Filtered queries mirror StudentRepository.kt
  await assertSucceeds(sDb.collection("books").where("status", "==", "published").get());
  await assertSucceeds(sDb.collection("notes").where("status", "==", "published").get());
  await assertSucceeds(sDb.collection("quizzes").where("status", "==", "published").get());
  await assertSucceeds(sDb.collection("payment_methods").where("active", "==", true).get());
  await assertSucceeds(sDb.collection("notifications").where("targetUserId", "==", "").get());
  await assertSucceeds(sDb.collection("notifications").where("targetUserId", "==", STUDENT_A).get());

  // Unfiltered queries denied
  await assertFails(sDb.collection("books").get());
  await assertFails(sDb.collection("payment_methods").get());
  await assertFails(sDb.collection("notifications").get());

  // Cross-user isolation on saved_items & reading_state
  await assertSucceeds(
    sDb.collection("users").doc(STUDENT_A).collection("saved_items").doc("book_book_1").set({
      itemType: "book",
      refId: "book_1",
      title: "ICT Guide",
      subtitle: "Author X",
      imageUrl: "",
      createdAt: ts,
    })
  );
  await assertFails(
    bDb.collection("users").doc(STUDENT_A).collection("saved_items").get()
  );
  await assertSucceeds(
    sDb.collection("users").doc(STUDENT_A).collection("reading_state").doc("book_1").set({
      bookId: "book_1",
      lastPage: 5,
      totalPages: 120,
      bookmarked: true,
      updatedAt: ts,
    })
  );
  await assertFails(
    bDb.collection("users").doc(STUDENT_A).collection("reading_state").doc("book_1").get()
  );
});

test("Quiz results & certificates enforce ownership and admin issuing", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B).firestore();
  const ts = pastTs();

  await assertSucceeds(
    sDb.collection("quiz_results").doc("res_1").set({
      userId: STUDENT_A,
      quizId: "quiz_1",
      quizTitle: "Vectors MCQ",
      totalMarks: 10,
      obtainedMarks: 8,
      correctCount: 8,
      wrongCount: 2,
      unansweredCount: 0,
      percentage: 80.0,
      passed: true,
      createdAt: ts,
    })
  );
  await assertFails(bDb.collection("quiz_results").doc("res_1").get());

  // Student cannot issue their own certificate
  await assertFails(
    sDb.collection("certificates").doc("cert_1").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "free_1",
      courseName: "Course",
      certificateCode: "EDA-12345678",
      completionDate: "29 Dec 2026",
      signatureText: "Director",
      signatureUrl: "",
      status: "active",
      issuedBy: STUDENT_A,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin can issue certificate; owner reads it; other student cannot
  await assertSucceeds(
    aDb.collection("certificates").doc("cert_1").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "free_1",
      courseName: "Course",
      certificateCode: "EDA-12345678",
      completionDate: "29 Dec 2026",
      signatureText: "Director",
      signatureUrl: "",
      status: "active",
      issuedBy: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(sDb.collection("certificates").where("userId", "==", STUDENT_A).get());
  await assertFails(bDb.collection("certificates").doc("cert_1").get());
});

test("Target UID QKz5RkuoXqfg5LIcG415Wzx0nGl2 has full admin access; normal students cannot self-promote or access admin ops", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const targetDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  // Target UID can manage app_config, list users, and manage admin-only collections
  await assertSucceeds(
    targetDb.collection("app_config").doc("main").set({
      appName: "Ed Academy",
      logoUrl: "",
      welcomeTitle: "Welcome",
      welcomeSubtitle: "Learn",
      headerText: "Edu Library",
      primaryColorHex: "#21834B",
      secondaryColorHex: "#E8F5EC",
      backgroundColorHex: "#FFFFFF",
      supportEmail: "support@edacademy.example",
      supportPhone: "",
      website: "",
      facebookUrl: "",
      youtubeUrl: "",
      privacyPolicy: "Policy",
      termsConditions: "Terms",
      aboutUs: "About",
      contactUs: "Contact",
      bannerAutoSlide: true,
      bannerSlideSeconds: 5,
      updatedAt: ts,
      updatedBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(targetDb.collection("users").get());
  await assertSucceeds(
    targetDb.collection("banners").doc("banner_admin_test").set({
      title: "Welcome Banner",
      subtitle: "Admin access verified",
      imageUrl: "",
      buttonText: "Explore",
      destination: "courses",
      orderIndex: 0,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Normal student remains strictly denied from admin operations and self-promotion
  await assertFails(sDb.collection("users").get());
  await assertFails(
    sDb.collection("admins").doc(STUDENT_A).set({
      email: "student@example.com",
      grantedBy: STUDENT_A,
      grantedAt: ts,
    })
  );
  await assertFails(
    sDb.collection("banners").doc("banner_student_fail").set({
      title: "Unauthorized",
      subtitle: "",
      imageUrl: "",
      buttonText: "Explore",
      destination: "courses",
      orderIndex: 0,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Course chapters & URL content: admin manages multi-chapter video/pdf/image/link items; students blocked from drafts and writes; legacy records stay readable", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("courses").doc("course_url_1").set({
      title: "HSC Full Course",
      description: "URL-based course",
      instructor: "Faculty",
      category: "HSC Books",
      coverUrl: "https://example.com/cover.jpg",
      lessonCount: 0,
      price: 0,
      freeCourse: true,
      rating: 4.5,
      featured: false,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );

  // Admin creates published, draft, and legacy (no status) chapters
  await assertSucceeds(
    aDb.collection("course_chapters").doc("ch_1").set({
      courseId: "course_url_1",
      title: "Chapter 1",
      orderIndex: 0,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("course_chapters").doc("ch_draft").set({
      courseId: "course_url_1",
      title: "Chapter 2 Draft",
      orderIndex: 1,
      status: "draft",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("course_chapters").doc("ch_legacy").set({
      courseId: "course_url_1",
      title: "Legacy Chapter",
      orderIndex: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin adds YouTube, Facebook, Drive PDF, Telegram Link, and Image URLs inside Chapter 1
  const items = [
    { id: "c_yt", type: "video", url: "https://www.youtube.com/watch?v=dQw4w9WgXcQ", status: "published", order: 0 },
    { id: "c_fb", type: "video", url: "https://www.facebook.com/watch/?v=123456", status: "published", order: 1 },
    { id: "c_pdf", type: "pdf", url: "https://drive.google.com/file/d/abc123/view", status: "published", order: 2 },
    { id: "c_img", type: "image", url: "https://example.com/diagram.png", status: "published", order: 3 },
    { id: "c_tg", type: "link", url: "https://t.me/examplechannel/42", status: "published", order: 4 },
    { id: "c_draft", type: "link", url: "https://dropbox.com/s/secret/file.pdf", status: "draft", order: 5 },
  ];
  for (const it of items) {
    await assertSucceeds(
      aDb.collection("course_lessons").doc(it.id).set({
        courseId: "course_url_1",
        chapterId: "ch_1",
        title: `Item ${it.id}`,
        lessonType: it.type,
        contentUrl: it.url,
        bodyText: "Optional description",
        durationMinutes: 0,
        orderIndex: it.order,
        previewFree: true,
        status: it.status,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Admin edits & reorders
  await assertSucceeds(
    aDb.collection("course_lessons").doc("c_tg").update({
      title: "Updated Telegram Resource",
      orderIndex: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aDb.collection("course_chapters").doc("ch_1").update({
      title: "Chapter 1: Intro",
      orderIndex: 0,
      status: "published",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student can read published & legacy chapters/items, CANNOT get draft chapter/item directly, CANNOT write
  await assertSucceeds(sDb.collection("course_chapters").doc("ch_1").get());
  await assertSucceeds(sDb.collection("course_chapters").doc("ch_legacy").get());
  await assertFails(sDb.collection("course_chapters").doc("ch_draft").get());
  await assertSucceeds(sDb.collection("course_lessons").doc("c_yt").get());
  await assertFails(sDb.collection("course_lessons").doc("c_draft").get());
  await assertSucceeds(sDb.collection("course_lessons").where("courseId", "==", "course_url_1").get());

  await assertFails(
    sDb.collection("course_chapters").doc("ch_evil").set({
      courseId: "course_url_1",
      title: "Evil Chapter",
      orderIndex: 9,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    sDb.collection("course_lessons").doc("c_yt").update({
      contentUrl: "https://evil.example",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aDb.collection("course_lessons").doc("c_bad_type").set({
    courseId: "course_url_1",
    chapterId: "ch_1",
    title: "Bad Type",
    lessonType: "executable",
    contentUrl: "https://example.com/a",
    bodyText: "",
    durationMinutes: 0,
    orderIndex: 6,
    previewFree: false,
    status: "published",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Admin can delete content item
  await assertSucceeds(aDb.collection("course_lessons").doc("c_draft").delete());
});

test("Free/Paid content access control: paid URLs stay isolated in course_lesson_secrets and unlock only after approved enrollment for that exact course", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  // Create two paid courses: Course A and Course B
  for (const [id, title] of [["course_a", "Paid Course A"], ["course_b", "Paid Course B"]]) {
    await assertSucceeds(
      aDb.collection("courses").doc(id).set({
        title,
        description: "Paid course",
        instructor: "Faculty",
        category: "ICT",
        coverUrl: "",
        lessonCount: 2,
        price: 1000,
        freeCourse: false,
        rating: 4.9,
        featured: false,
        status: "published",
        createdAt: ts,
        updatedAt: ts,
        createdBy: TARGET_ADMIN_UID,
      })
    );
    await assertSucceeds(
      aDb.collection("course_chapters").doc(`ch_${id}`).set({
        courseId: id,
        title: "Chapter 1",
        orderIndex: 0,
        status: "published",
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Rule prevents creating a Paid lesson with a non-empty public contentUrl
  await assertFails(
    aDb.collection("course_lessons").doc("bad_public_paid").set({
      courseId: "course_a",
      chapterId: "ch_course_a",
      title: "Leaked Paid Video",
      lessonType: "video",
      contentUrl: "https://youtube.com/watch?v=secret",
      bodyText: "",
      durationMinutes: 0,
      orderIndex: 0,
      previewFree: false,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Free Preview item stores URL publicly in course_lessons
  await assertSucceeds(
    aDb.collection("course_lessons").doc("a_free_1").set({
      courseId: "course_a",
      chapterId: "ch_course_a",
      title: "Class 1 Free Preview",
      lessonType: "video",
      contentUrl: "https://youtube.com/watch?v=free1",
      bodyText: "",
      durationMinutes: 0,
      orderIndex: 0,
      previewFree: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Paid items store empty contentUrl in course_lessons and real URL only in course_lesson_secrets
  await assertSucceeds(
    aDb.collection("course_lessons").doc("a_paid_1").set({
      courseId: "course_a",
      chapterId: "ch_course_a",
      title: "Class 2 Paid",
      lessonType: "video",
      contentUrl: "",
      bodyText: "",
      durationMinutes: 0,
      orderIndex: 1,
      previewFree: false,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("course_lesson_secrets").doc("a_paid_1").set({
      courseId: "course_a",
      chapterId: "ch_course_a",
      contentUrl: "https://youtube.com/watch?v=paidA1",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("course_lesson_secrets").doc("b_paid_1").set({
      courseId: "course_b",
      chapterId: "ch_course_b",
      contentUrl: "https://drive.google.com/file/d/paidB1/view",
      updatedAt: ts,
    })
  );

  // 1. Unenrolled student can read Free Preview lesson, CANNOT get/list paid URL secrets
  const freeDoc = await assertSucceeds(sDb.collection("course_lessons").doc("a_free_1").get());
  if (freeDoc.data().contentUrl !== "https://youtube.com/watch?v=free1") {
    throw new Error("Free preview URL mismatch");
  }
  const paidMeta = await assertSucceeds(sDb.collection("course_lessons").doc("a_paid_1").get());
  if (paidMeta.data().contentUrl !== "") {
    throw new Error("Paid lesson metadata leaked a URL!");
  }
  await assertFails(sDb.collection("course_lesson_secrets").doc("a_paid_1").get());
  await assertFails(
    sDb.collection("course_lesson_secrets").where("courseId", "==", "course_a").get()
  );

  // 2. Student submits pending payment request -> still CANNOT read paid URL secrets
  await assertSucceeds(
    sDb.collection("payment_requests").doc("req_a").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "course_a",
      courseTitle: "Paid Course A",
      methodName: "bKash",
      amount: 1000,
      transactionId: "TRX112233",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(sDb.collection("course_lesson_secrets").doc("a_paid_1").get());

  // 3. Admin rejects payment -> still CANNOT read paid URL secrets
  await assertSucceeds(
    aDb.collection("payment_requests").doc("req_a").update({
      status: "rejected",
      rejectionReason: "Invalid TrxID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(sDb.collection("course_lesson_secrets").doc("a_paid_1").get());

  // 4. Admin approves payment + creates active enrollment for Course A ONLY
  const batch = aDb.batch();
  batch.update(aDb.collection("payment_requests").doc("req_a"), {
    status: "approved",
    rejectionReason: "",
    updatedAt: new Date(Date.now() - 1000),
  });
  batch.set(aDb.collection("enrollments").doc(`${STUDENT_A}_course_a`), {
    userId: STUDENT_A,
    courseId: "course_a",
    courseTitle: "Paid Course A",
    progressPercent: 0,
    completedLessonIds: [],
    status: "active",
    paymentRequestId: "req_a",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // 5. Enrolled student CAN read Course A protected URLs (both get and list query)
  await assertSucceeds(sDb.collection("course_lesson_secrets").doc("a_paid_1").get());
  await assertSucceeds(
    sDb.collection("course_lesson_secrets").where("courseId", "==", "course_a").get()
  );

  // 6. Enrollment in Course A does NOT unlock Course B!
  await assertFails(sDb.collection("course_lesson_secrets").doc("b_paid_1").get());
  await assertFails(
    sDb.collection("course_lesson_secrets").where("courseId", "==", "course_b").get()
  );

  // 7. Students cannot modify course_lesson_secrets
  await assertFails(
    sDb.collection("course_lesson_secrets").doc("a_paid_1").update({
      contentUrl: "https://evil.example",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Manual payment price integrity & atomic ADMIN notifications: tampered amount/fake/duplicate alerts denied; ordinary students blocked from ADMIN notifications; admin reads & approves", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B, "b@example.com").firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("courses").doc("paid_bdt").set({
      title: "SSC Higher Math",
      description: "Complete batch",
      instructor: "Faculty",
      category: "SSC",
      coverUrl: "http://example.com/cover.jpg",
      lessonCount: 10,
      price: 1250,
      freeCourse: false,
      rating: 4.9,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );

  await assertSucceeds(
    aDb.collection("courses").doc("free_bdt").set({
      title: "Free Orientation",
      description: "Free batch",
      instructor: "Faculty",
      category: "SSC",
      coverUrl: "",
      lessonCount: 2,
      price: 0,
      freeCourse: true,
      rating: 4.8,
      featured: false,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );

  // 1. Tampered amount fails
  await assertFails(
    sDb.collection("payment_requests").doc("pay_tampered").set({
      userId: STUDENT_A,
      studentName: "Alice Learner",
      studentEmail: "student@example.com",
      senderPhone: "01711223344",
      courseId: "paid_bdt",
      courseTitle: "SSC Higher Math",
      methodId: "m_bkash",
      methodName: "bKash",
      amount: 10,
      transactionId: "TRXBAD001",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Payment request for free course fails
  await assertFails(
    sDb.collection("payment_requests").doc("pay_free_fail").set({
      userId: STUDENT_A,
      studentName: "Alice Learner",
      studentEmail: "student@example.com",
      senderPhone: "01711223344",
      courseId: "free_bdt",
      courseTitle: "Free Orientation",
      methodId: "m_bkash",
      methodName: "bKash",
      amount: 100,
      transactionId: "TRXFREE01",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Fake standalone ADMIN notification without matching pending payment request fails
  await assertFails(
    sDb.collection("notifications").doc("payreq_ghost_req").set({
      title: "New Payment Request",
      body: "Fake alert",
      category: "payment",
      targetUserId: "ADMIN",
      paymentRequestId: "ghost_req",
      studentName: "Alice Learner",
      studentId: STUDENT_A,
      courseName: "SSC Higher Math",
      courseId: "paid_bdt",
      amount: 1250,
      methodName: "bKash",
      senderPhone: "01711223344",
      transactionId: "TRXGHOST",
      requestStatus: "pending",
      isReadByAdmin: false,
      createdAt: ts,
      createdBy: STUDENT_A,
    })
  );

  // 4. Atomic batch with valid pending payment_request + deterministic ADMIN notification succeeds
  const payId = "pay_ok_1";
  const notifId = `payreq_${payId}`;
  const validBatch = sDb.batch();
  validBatch.set(sDb.collection("payment_requests").doc(payId), {
    userId: STUDENT_A,
    studentName: "Alice Learner",
    studentEmail: "student@example.com",
    senderPhone: "01711223344",
    courseId: "paid_bdt",
    courseTitle: "SSC Higher Math",
    methodId: "m_bkash",
    methodName: "bKash",
    amount: 1250,
    transactionId: "TRXOK1234",
    status: "pending",
    createdAt: ts,
    updatedAt: ts,
  });
  validBatch.set(sDb.collection("notifications").doc(notifId), {
    title: "New Payment Request",
    body: "Alice Learner paid ৳1,250 for SSC Higher Math",
    category: "payment",
    targetUserId: "ADMIN",
    paymentRequestId: payId,
    studentName: "Alice Learner",
    studentId: STUDENT_A,
    courseName: "SSC Higher Math",
    courseId: "paid_bdt",
    amount: 1250,
    methodName: "bKash",
    senderPhone: "01711223344",
    transactionId: "TRXOK1234",
    requestStatus: "pending",
    isReadByAdmin: false,
    createdAt: ts,
    createdBy: STUDENT_A,
  });
  await assertSucceeds(validBatch.commit());

  // 5. Duplicate notification with non-deterministic ID fails
  await assertFails(
    sDb.collection("notifications").doc(`dup_${payId}`).set({
      title: "Duplicate Alert",
      body: "Duplicate",
      category: "payment",
      targetUserId: "ADMIN",
      paymentRequestId: payId,
      studentName: "Alice Learner",
      studentId: STUDENT_A,
      courseName: "SSC Higher Math",
      courseId: "paid_bdt",
      amount: 1250,
      methodName: "bKash",
      senderPhone: "01711223344",
      transactionId: "TRXOK1234",
      requestStatus: "pending",
      isReadByAdmin: false,
      createdAt: ts,
      createdBy: STUDENT_A,
    })
  );

  // 6. Overwriting existing deterministic notification fails for student
  await assertFails(
    sDb.collection("notifications").doc(notifId).set({
      title: "Tampered",
      body: "Tampered",
      category: "payment",
      targetUserId: "ADMIN",
      paymentRequestId: payId,
      studentName: "Alice Learner",
      studentId: STUDENT_A,
      courseName: "SSC Higher Math",
      courseId: "paid_bdt",
      amount: 1250,
      methodName: "bKash",
      senderPhone: "01711223344",
      transactionId: "TRXOK1234",
      requestStatus: "pending",
      isReadByAdmin: false,
      createdAt: ts,
      createdBy: STUDENT_A,
    })
  );

  // 7. Ordinary students CANNOT get or list targetUserId == 'ADMIN' notifications
  await assertFails(sDb.collection("notifications").doc(notifId).get());
  await assertFails(sDb.collection("notifications").where("targetUserId", "==", "ADMIN").get());
  await assertFails(bDb.collection("notifications").doc(notifId).get());
  await assertFails(bDb.collection("notifications").where("targetUserId", "==", "ADMIN").get());

  // 8. Admin CAN read ADMIN notification, mark read, approve payment + sync status + enroll student
  const adminNotif = await assertSucceeds(aDb.collection("notifications").doc(notifId).get());
  if (adminNotif.data().senderPhone !== "01711223344") {
    throw new Error("senderPhone missing in admin notification");
  }
  await assertSucceeds(
    aDb.collection("notifications").where("targetUserId", "==", "ADMIN").get()
  );
  await assertSucceeds(
    aDb.collection("notifications").doc(notifId).update({
      isReadByAdmin: true,
    })
  );

  const approveBatch = aDb.batch();
  approveBatch.update(aDb.collection("payment_requests").doc(payId), {
    status: "approved",
    rejectionReason: "",
    updatedAt: new Date(Date.now() - 1000),
  });
  approveBatch.set(aDb.collection("enrollments").doc(`${STUDENT_A}_paid_bdt`), {
    userId: STUDENT_A,
    courseId: "paid_bdt",
    courseTitle: "SSC Higher Math",
    progressPercent: 0,
    completedLessonIds: [],
    status: "active",
    paymentRequestId: payId,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(approveBatch.commit());

  await assertSucceeds(
    aDb.collection("notifications").doc(notifId).update({
      requestStatus: "approved",
      isReadByAdmin: true,
    })
  );
});

test("Notes customization, MCQ hierarchy & secrets, and academic_group homepage sections enforce zero-trust rules", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  // 1. Dynamic Notes category (scope = 'notes', active, status)
  await assertSucceeds(
    aDb.collection("categories").doc("cat_notes_1").set({
      name: "Board Notes",
      description: "Exam notes",
      iconName: "description",
      imageUrl: "",
      scope: "notes",
      orderIndex: 0,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(sDb.collection("categories").get());
  await assertFails(
    sDb.collection("categories").doc("cat_notes_evil").set({
      name: "Evil",
      scope: "notes",
      orderIndex: 1,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Academic homepage section + courses with homepageSectionId
  await assertSucceeds(
    aDb.collection("homepage_sections").doc("sec_acad_1").set({
      title: "Group Alpha",
      description: "Academic group courses",
      sectionType: "academic_group",
      orderIndex: 0,
      visible: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      updatedBy: TARGET_ADMIN_UID,
    })
  );
  for (const [id, price, free] of [["course_ok", 500, false], ["course_other", 700, false]]) {
    await assertSucceeds(
      aDb.collection("courses").doc(id).set({
        title: `Course ${id}`,
        description: "Desc",
        instructor: "Faculty",
        category: "Academic",
        coverUrl: "",
        homepageSectionId: "sec_acad_1",
        lessonCount: 1,
        price,
        freeCourse: free,
        rating: 4.5,
        featured: false,
        status: "published",
        createdAt: ts,
        updatedAt: ts,
        createdBy: TARGET_ADMIN_UID,
      })
    );
  }
  await assertSucceeds(
    sDb.collection("homepage_sections").where("status", "==", "published").get()
  );

  // 3. Note Subjects & Chapters (draft denied to student)
  await assertSucceeds(
    aDb.collection("note_subjects").doc("ns_pub").set({
      name: "Subject A",
      description: "Published subject",
      imageUrl: "",
      categoryId: "cat_notes_1",
      orderIndex: 0,
      active: true,
      status: "published",
      accessType: "free",
      linkedCourseId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("note_subjects").doc("ns_draft").set({
      name: "Draft Subject",
      description: "",
      imageUrl: "",
      categoryId: "cat_notes_1",
      orderIndex: 1,
      active: true,
      status: "draft",
      accessType: "free",
      linkedCourseId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("note_chapters").doc("nc_pub").set({
      subjectId: "ns_pub",
      title: "Chapter 1",
      description: "",
      orderIndex: 0,
      status: "published",
      accessType: "paid",
      linkedCourseId: "course_ok",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("note_chapters").doc("nc_draft").set({
      subjectId: "ns_pub",
      title: "Draft Chapter",
      description: "",
      orderIndex: 1,
      status: "draft",
      accessType: "free",
      linkedCourseId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(sDb.collection("note_subjects").where("status", "==", "published").get());
  await assertFails(sDb.collection("note_subjects").doc("ns_draft").get());
  await assertSucceeds(sDb.collection("note_chapters").where("status", "==", "published").get());
  await assertFails(sDb.collection("note_chapters").doc("nc_draft").get());

  // 4. Paid note URL isolation enforcement
  await assertFails(
    aDb.collection("notes").doc("note_leaked").set({
      title: "Leaked Paid Note",
      className: "",
      subject: "Subject A",
      chapter: "Chapter 1",
      subjectId: "ns_pub",
      chapterId: "nc_pub",
      noteType: "pdf",
      contentType: "pdf",
      contentText: "",
      fileUrl: "https://drive.google.com/file/d/secret/view",
      orderIndex: 0,
      accessType: "paid",
      linkedCourseId: "course_ok",
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("notes").doc("note_paid_1").set({
      title: "Paid Note 1",
      className: "",
      subject: "Subject A",
      chapter: "Chapter 1",
      subjectId: "ns_pub",
      chapterId: "nc_pub",
      noteType: "pdf",
      contentType: "pdf",
      contentText: "Summary",
      fileUrl: "",
      orderIndex: 0,
      accessType: "paid",
      linkedCourseId: "course_ok",
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("note_secrets").doc("note_paid_1").set({
      noteId: "note_paid_1",
      subjectId: "ns_pub",
      chapterId: "nc_pub",
      linkedCourseId: "course_ok",
      fileUrl: "https://drive.google.com/file/d/secret/view",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("note_secrets").doc("note_other_course").set({
      noteId: "note_other_course",
      subjectId: "ns_pub",
      chapterId: "nc_pub",
      linkedCourseId: "course_other",
      fileUrl: "https://dropbox.com/s/other/file.pdf",
      updatedAt: ts,
    })
  );

  // Unenrolled student denied note_secrets; admin allowed
  await assertFails(sDb.collection("note_secrets").doc("note_paid_1").get());
  await assertFails(sDb.collection("note_secrets").where("linkedCourseId", "==", "course_ok").get());
  await assertSucceeds(aDb.collection("note_secrets").doc("note_paid_1").get());

  // 5. MCQ Sections, Subjects, Chapters & Protected Questions
  await assertSucceeds(
    aDb.collection("mcq_sections").doc("ms_pub").set({
      name: "Section One",
      description: "Top section",
      orderIndex: 0,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("mcq_sections").doc("ms_draft").set({
      name: "Draft Section",
      description: "",
      orderIndex: 1,
      active: true,
      status: "draft",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("mcq_subjects").doc("msub_pub").set({
      sectionId: "ms_pub",
      name: "Subject MCQ",
      description: "",
      imageUrl: "",
      orderIndex: 0,
      active: true,
      status: "published",
      allChaptersAccessType: "paid",
      allChaptersCourseId: "course_ok",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("mcq_subjects").doc("msub_draft").set({
      sectionId: "ms_pub",
      name: "Draft Subject MCQ",
      description: "",
      imageUrl: "",
      orderIndex: 1,
      active: true,
      status: "draft",
      allChaptersAccessType: "free",
      allChaptersCourseId: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("quizzes").doc("q_paid_ch").set({
      title: "Paid Chapter 1",
      subject: "Subject MCQ",
      chapter: "Ch 1",
      courseId: "",
      sectionId: "ms_pub",
      subjectId: "msub_pub",
      orderIndex: 0,
      accessType: "paid",
      linkedCourseId: "course_ok",
      totalQuestions: 1,
      totalMarks: 1,
      timeLimitMinutes: 5,
      passMarks: 1,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("quiz_question_secrets").doc("qq_paid_1").set({
      quizId: "q_paid_ch",
      questionText: "Secret Q?",
      options: ["A", "B", "C", "D"],
      correctIndex: 1,
      explanation: "Because B",
      marks: 1,
      orderIndex: 0,
      linkedCourseId: "course_ok",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("quiz_question_secrets").doc("qq_other_1").set({
      quizId: "q_paid_ch",
      questionText: "Other Course Q?",
      options: ["1", "2", "3", "4"],
      correctIndex: 0,
      explanation: "Because 1",
      marks: 1,
      orderIndex: 0,
      linkedCourseId: "course_other",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Draft MCQ denied, student writes denied, unenrolled secret read denied
  await assertSucceeds(sDb.collection("mcq_sections").where("status", "==", "published").get());
  await assertFails(sDb.collection("mcq_sections").doc("ms_draft").get());
  await assertSucceeds(sDb.collection("mcq_subjects").where("status", "==", "published").get());
  await assertFails(sDb.collection("mcq_subjects").doc("msub_draft").get());
  await assertFails(sDb.collection("quiz_question_secrets").doc("qq_paid_1").get());
  await assertFails(
    sDb.collection("quiz_question_secrets").where("linkedCourseId", "==", "course_ok").get()
  );
  await assertFails(
    sDb.collection("mcq_sections").doc("ms_evil").set({
      name: "Evil",
      orderIndex: 0,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin enrolls STUDENT_A in course_ok ONLY
  await assertSucceeds(
    aDb.collection("enrollments").doc(`${STUDENT_A}_course_ok`).set({
      userId: STUDENT_A,
      courseId: "course_ok",
      courseTitle: "Course course_ok",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      paymentRequestId: "pay_ok_xyz",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Enrolled student CAN read course_ok note & MCQ secrets, CANNOT read course_other secrets
  await assertSucceeds(sDb.collection("note_secrets").doc("note_paid_1").get());
  await assertSucceeds(sDb.collection("note_secrets").where("linkedCourseId", "==", "course_ok").get());
  await assertFails(sDb.collection("note_secrets").doc("note_other_course").get());
  await assertSucceeds(sDb.collection("quiz_question_secrets").doc("qq_paid_1").get());
  await assertSucceeds(
    sDb.collection("quiz_question_secrets").where("linkedCourseId", "==", "course_ok").get()
  );
  await assertFails(sDb.collection("quiz_question_secrets").doc("qq_other_1").get());
});

test("Bulk MCQ optional metadata fields (topic, className, difficulty) validated on public and secret collections", async () => {
  const aDb = adminContext().firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("quizzes").doc("q_bulk_free").set({
      title: "Bulk Free Chapter",
      subject: "Physics",
      chapter: "Motion",
      orderIndex: 0,
      accessType: "free",
      linkedCourseId: "",
      totalQuestions: 0,
      totalMarks: 10,
      timeLimitMinutes: 10,
      passMarks: 4,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  // Valid bulk MCQ with optional metadata
  await assertSucceeds(
    aDb.collection("quiz_questions").doc("qq_bulk_meta_1").set({
      quizId: "q_bulk_free",
      questionText: "বাংলাদেশের রাজধানী কোনটি?",
      options: ["চট্টগ্রাম", "ঢাকা", "খুলনা", "রাজশাহী"],
      correctIndex: 1,
      explanation: "ঢাকা বাংলাদেশের রাজধানী।",
      marks: 1,
      orderIndex: 0,
      linkedCourseId: "",
      topic: "Geography",
      className: "HSC",
      difficulty: "Easy",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Overly long difficulty rejected
  await assertFails(
    aDb.collection("quiz_questions").doc("qq_bulk_meta_bad").set({
      quizId: "q_bulk_free",
      questionText: "Bad diff?",
      options: ["A", "B", "C", "D"],
      correctIndex: 0,
      explanation: "",
      marks: 1,
      orderIndex: 1,
      linkedCourseId: "",
      topic: "T",
      className: "C",
      difficulty: "X".repeat(60),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid secret question with optional metadata
  await assertSucceeds(
    aDb.collection("quiz_question_secrets").doc("qq_bulk_secret_1").set({
      quizId: "q_bulk_free",
      questionText: "Paid Q?",
      options: ["A", "B", "C", "D"],
      correctIndex: 2,
      explanation: "",
      marks: 1,
      orderIndex: 0,
      linkedCourseId: "course_paid_1",
      topic: "Optics",
      className: "SSC",
      difficulty: "Medium",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("home_customization: main readable by signed-in, draft admin-only, writes admin-only, and optional banner/course/book fields validated", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const uDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastTs();

  const validHomeCustom = {
    greetingTemplate: "হ্যালো, {name}! 👋",
    greetingSubtitle: "আজকে কোন বিষয়টি শিখতে চাও?",
    greetingFontSizeSp: 22,
    greetingColorHex: "#111A14",
    subtitleColorHex: "#5E6D63",
    showAvatar: true,
    avatarSizeDp: 38,
    searchHeightDp: 46,
    searchPlaceholder: "Search...",
    searchIconMode: "filter",
    searchBgColorHex: "#FFFFFF",
    searchIconColorHex: "#1E7F47",
    quickNotesEnabled: true,
    quickNotesLabel: "Notes",
    quickNotesBgHex: "#E3F2FD",
    quickNotesIconHex: "#1565C0",
    quickNotesTextHex: "#102A43",
    quickNotesOrder: 0,
    quickMcqEnabled: true,
    quickMcqLabel: "MCQ",
    quickMcqBgHex: "#FFF3E0",
    quickMcqIconHex: "#E65100",
    quickMcqTextHex: "#4E2600",
    quickMcqOrder: 1,
    quickLibraryEnabled: true,
    quickLibraryLabel: "Library",
    quickLibraryBgHex: "#E8F5E9",
    quickLibraryIconHex: "#2E7D32",
    quickLibraryTextHex: "#1B3B1E",
    quickLibraryOrder: 2,
    quickDailyQuizEnabled: false,
    quickDailyQuizLabel: "Daily Quiz",
    quickDailyQuizBgHex: "#F3E5F5",
    quickDailyQuizIconHex: "#6A1B9A",
    quickDailyQuizTextHex: "#38006B",
    quickDailyQuizOrder: 3,
    continueEnabled: true,
    continueTitle: "Continue Learning",
    continueSubtitle: "যেখানে শেষ করেছিলেন",
    continueShowEmptyState: false,
    continueBgColorHex: "#FFFFFF",
    continueTextColorHex: "#111A14",
    continueSubtitleColorHex: "#5E6D63",
    continueCardStyle: "card",
    continueProgressColorHex: "#1E7F47",
    continueButtonText: "আবার শুরু করুন",
    continueButtonBgHex: "#1E7F47",
    continueButtonTextHex: "#FFFFFF",
    cardSectionTitle: "",
    cardSectionVisible: true,
    cardBgColorHex: "#FFFFFF",
    cardTextColorHex: "#111A14",
    cardPriceColorHex: "#1E7F47",
    cardOriginalPriceColorHex: "#8A948E",
    cardShowRating: true,
    cardShowReviewCount: true,
    navLabelSizeSp: 11,
    navLabelBold: true,
    navLabelColorHex: "#111A14",
    navActiveBgColorHex: "#DDF1E4",
    navActiveIconColorHex: "#176036",
    status: "published",
    updatedAt: ts,
    updatedBy: ADMIN_UID,
  };

  // Admin can write both main and draft
  await assertSucceeds(aDb.collection("home_customization").doc("main").set(validHomeCustom));
  await assertSucceeds(
    aDb.collection("home_customization").doc("draft").set({ ...validHomeCustom, status: "draft" })
  );

  // Student can read main ONLY, not draft; unauthenticated denied; student writes denied
  await assertSucceeds(sDb.collection("home_customization").doc("main").get());
  await assertFails(sDb.collection("home_customization").doc("draft").get());
  await assertFails(uDb.collection("home_customization").doc("main").get());
  await assertFails(sDb.collection("home_customization").doc("main").set(validHomeCustom));

  // Optional fields on Banner, Course, and Book accepted
  await assertSucceeds(
    aDb.collection("banners").doc("b_custom").set({
      title: "Promo",
      subtitle: "",
      imageUrl: "https://example.com/banner.jpg",
      buttonText: "Buy Now",
      destination: "courses",
      orderIndex: 0,
      active: true,
      showTextOverlay: false,
      showCtaButton: true,
      ctaBgColorHex: "#176036",
      ctaTextColorHex: "#FFFFFF",
      ctaPosition: "bottom_end",
      showGradient: false,
      gradientIntensity: 0.4,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("courses").doc("c_custom").set({
      title: "Discounted Course",
      description: "Desc",
      instructor: "Faculty",
      category: "HSC",
      coverUrl: "",
      lessonCount: 10,
      price: 500,
      originalPrice: 1200,
      freeCourse: false,
      rating: 4.7,
      reviewCount: 38,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("books").doc("bk_custom").set({
      title: "Priced Book",
      author: "Author",
      description: "Book desc",
      category: "HSC",
      coverUrl: "",
      pdfUrl: "https://example.com/book.pdf",
      permission: "read_only",
      status: "published",
      pageCount: 200,
      price: 250,
      originalPrice: 400,
      rating: 4.9,
      reviewCount: 12,
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
});

test("Multiple purchase options (OR-unlock) via note_course_secrets and quiz_course_secrets enforce per-course enrollment and instant revocation", async () => {
  const aDb = adminContext().firestore();
  const s1Db = studentContext("stu_opt1", "s1@example.com").firestore();
  const s2Db = studentContext("stu_opt2", "s2@example.com").firestore();
  const s3Db = studentContext("stu_opt3", "s3@example.com").firestore();
  const sNoneDb = studentContext("stu_none", "none@example.com").firestore();
  const ts = pastTs();

  // Admin publishes paid note & paid MCQ linked to 3 courses (opt1, opt2, opt3)
  await assertSucceeds(
    aDb.collection("notes").doc("note_multi").set({
      title: "Multi Unlock Note",
      className: "",
      subject: "Physics",
      chapter: "Ch 1",
      noteType: "pdf",
      contentType: "pdf",
      contentText: "",
      fileUrl: "",
      orderIndex: 0,
      accessType: "paid",
      linkedCourseId: "opt1",
      linkedCourseIds: ["opt1", "opt2", "opt3"],
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("quizzes").doc("quiz_multi").set({
      title: "Multi Unlock MCQ",
      subject: "Physics",
      chapter: "Ch 1",
      orderIndex: 0,
      accessType: "paid",
      linkedCourseId: "opt1",
      linkedCourseIds: ["opt1", "opt2", "opt3"],
      totalQuestions: 1,
      totalMarks: 1,
      timeLimitMinutes: 5,
      passMarks: 1,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  for (const cid of ["opt1", "opt2", "opt3"]) {
    await assertSucceeds(
      aDb.collection("note_course_secrets").doc(cid).collection("items").doc("note_multi").set({
        noteId: "note_multi",
        subjectId: "",
        chapterId: "",
        linkedCourseId: cid,
        fileUrl: "https://drive.google.com/file/d/multi-note/view",
        updatedAt: ts,
      })
    );
    await assertSucceeds(
      aDb.collection("quiz_course_secrets").doc(cid).collection("items").doc("qq_multi").set({
        quizId: "quiz_multi",
        questionText: "Multi Q?",
        options: ["A", "B", "C", "D"],
        correctIndex: 0,
        explanation: "Exp",
        marks: 1,
        orderIndex: 0,
        linkedCourseId: cid,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Enroll stu_opt1 -> opt1 (active), stu_opt2 -> opt2 (active), stu_opt3 -> opt3 (active), stu_none -> pending
  for (const [uid, cid, status] of [
    ["stu_opt1", "opt1", "active"],
    ["stu_opt2", "opt2", "active"],
    ["stu_opt3", "opt3", "active"],
    ["stu_none", "opt1", "pending"],
  ]) {
    await assertSucceeds(
      aDb.collection("enrollments").doc(`${uid}_${cid}`).set({
        userId: uid,
        courseId: cid,
        courseTitle: cid,
        progressPercent: 0,
        completedLessonIds: [],
        status,
        paymentRequestId: "pr_1",
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Option 1 unlocks ONLY opt1; Option 2 unlocks ONLY opt2; Option 3 unlocks ONLY opt3
  await assertSucceeds(s1Db.collection("note_course_secrets").doc("opt1").collection("items").get());
  await assertFails(s1Db.collection("note_course_secrets").doc("opt2").collection("items").get());
  await assertSucceeds(s2Db.collection("note_course_secrets").doc("opt2").collection("items").doc("note_multi").get());
  await assertSucceeds(s3Db.collection("quiz_course_secrets").doc("opt3").collection("items").get());
  await assertFails(s3Db.collection("quiz_course_secrets").doc("opt1").collection("items").get());

  // Pending enrollment stays strictly locked
  await assertFails(sNoneDb.collection("note_course_secrets").doc("opt1").collection("items").get());
  await assertFails(sNoneDb.collection("quiz_course_secrets").doc("opt1").collection("items").get());

  // Student cannot write to secret index collections
  await assertFails(
    s1Db.collection("note_course_secrets").doc("opt1").collection("items").doc("evil").set({
      noteId: "evil",
      fileUrl: "https://evil.example",
      updatedAt: ts,
    })
  );

  // Instant revocation when Admin removes opt2 option
  await assertSucceeds(
    aDb.collection("note_course_secrets").doc("opt2").collection("items").doc("note_multi").delete()
  );
  const afterRevoke = await assertSucceeds(
    s2Db.collection("note_course_secrets").doc("opt2").collection("items").doc("note_multi").get()
  );
  if (afterRevoke.exists) {
    throw new Error("Revoked opt2 note secret should no longer exist");
  }
});

test("HSC Course Card: discount & student count fields, atomic +1 free enrollment, anti-tamper, payment approval +1, and admin base_students edit preserves enrolled_count", async () => {
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "target-admin@example.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B, "b@example.com").firestore();
  const ts = pastTs();

  // Admin creates free & paid HSC courses with new fields
  await assertSucceeds(
    aDb.collection("courses").doc("hsc_free").set({
      title: "HSC Physics Free",
      description: "Free intro",
      instructor: "Prof A",
      category: "HSC",
      coverUrl: "https://example.com/hsc_free.jpg",
      lessonCount: 0,
      price: 0,
      originalPrice: 0,
      offer_price: 0,
      discount_text: "",
      base_students: 500,
      enrolled_count: 0,
      freeCourse: true,
      rating: 4.8,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );

  await assertSucceeds(
    aDb.collection("courses").doc("hsc_paid").set({
      title: "HSC Chemistry Pro",
      description: "Paid HSC course",
      instructor: "Prof B",
      category: "HSC",
      coverUrl: "https://example.com/hsc_paid.jpg",
      lessonCount: 5,
      price: 350,
      originalPrice: 350,
      offer_price: 199,
      discount_text: "ঈদ অফার",
      base_students: 1200,
      enrolled_count: 0,
      freeCourse: false,
      rating: 4.9,
      featured: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );

  // Invalid negative base_students rejected even for admin
  await assertFails(
    aDb.collection("courses").doc("hsc_free").update({
      base_students: -5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student CANNOT modify base_students, offer_price, discount_text, or enrolled_count standalone
  await assertFails(
    sDb.collection("courses").doc("hsc_free").update({ base_students: 9999 })
  );
  await assertFails(
    sDb.collection("courses").doc("hsc_paid").update({ offer_price: 1 })
  );
  await assertFails(
    sDb.collection("courses").doc("hsc_paid").update({ discount_text: "ফ্রি" })
  );
  await assertFails(
    sDb.collection("courses").doc("hsc_free").update({ enrolled_count: 1 })
  );

  // Student trying to increment enrolled_count by 2 alongside valid enrollment fails
  {
    const batch = sDb.batch();
    batch.set(sDb.collection("enrollments").doc(`${STUDENT_A}_hsc_free`), {
      userId: STUDENT_A,
      courseId: "hsc_free",
      courseTitle: "HSC Physics Free",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    batch.update(sDb.collection("courses").doc("hsc_free"), { enrolled_count: 2 });
    await assertFails(batch.commit());
  }

  // Student trying to increment enrolled_count on a paid course fails
  {
    const batch = sDb.batch();
    batch.set(sDb.collection("enrollments").doc(`${STUDENT_A}_hsc_paid`), {
      userId: STUDENT_A,
      courseId: "hsc_paid",
      courseTitle: "HSC Chemistry Pro",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    batch.update(sDb.collection("courses").doc("hsc_paid"), { enrolled_count: 1 });
    await assertFails(batch.commit());
  }

  // Student atomic free enrollment + enrolled_count +1 succeeds
  {
    const batch = sDb.batch();
    batch.set(sDb.collection("enrollments").doc(`${STUDENT_A}_hsc_free`), {
      userId: STUDENT_A,
      courseId: "hsc_free",
      courseTitle: "HSC Physics Free",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    batch.update(sDb.collection("courses").doc("hsc_free"), { enrolled_count: 1 });
    await assertSucceeds(batch.commit());
  }

  // Duplicate increment when enrollment already exists MUST fail
  await assertFails(
    sDb.collection("courses").doc("hsc_free").update({ enrolled_count: 2 })
  );

  // Student B submits pending payment for paid course -> enrolled_count stays 0
  await assertSucceeds(
    bDb.collection("payment_requests").doc("pay_hsc_b").set({
      userId: STUDENT_B,
      studentName: "Bob",
      courseId: "hsc_paid",
      courseTitle: "HSC Chemistry Pro",
      methodName: "bKash",
      amount: 350,
      transactionId: "TRX_HSC_B1",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Admin rejects payment -> enrolled_count stays 0
  await assertSucceeds(
    aDb.collection("payment_requests").doc("pay_hsc_b").update({
      status: "rejected",
      rejectionReason: "Bad TrxID",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  const afterReject = await assertSucceeds(aDb.collection("courses").doc("hsc_paid").get());
  if (afterReject.data().enrolled_count !== 0) {
    throw new Error("Rejected payment must not change enrolled_count");
  }

  // Admin approves paid payment + creates active enrollment + increments enrolled_count by 1
  {
    const batch = aDb.batch();
    batch.update(aDb.collection("payment_requests").doc("pay_hsc_b"), {
      status: "approved",
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 1000),
    });
    batch.set(aDb.collection("enrollments").doc(`${STUDENT_B}_hsc_paid`), {
      userId: STUDENT_B,
      courseId: "hsc_paid",
      courseTitle: "HSC Chemistry Pro",
      progressPercent: 0,
      completedLessonIds: [],
      status: "active",
      paymentRequestId: "pay_hsc_b",
      createdAt: ts,
      updatedAt: ts,
    });
    batch.update(aDb.collection("courses").doc("hsc_paid"), {
      enrolled_count: 1,
      updatedAt: new Date(Date.now() - 1000),
    });
    await assertSucceeds(batch.commit());
  }

  // Admin editing base_students & discount_text preserves enrolled_count == 1
  await assertSucceeds(
    aDb.collection("courses").doc("hsc_paid").update({
      base_students: 1500,
      discount_text: "৩৩% ছাড়",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  const afterAdminEdit = await assertSucceeds(aDb.collection("courses").doc("hsc_paid").get());
  if (afterAdminEdit.data().base_students !== 1500 || afterAdminEdit.data().enrolled_count !== 1) {
    throw new Error(
      `Expected base_students=1500 & enrolled_count=1, got ${JSON.stringify(afterAdminEdit.data())}`
    );
  }
});

test("Features 2-6: coupons, courseIncludes, mandatory update salted SHA-256 verification, lockout, and admin-only user privacy", async () => {
  const crypto = require("crypto");
  const TARGET_ADMIN_UID = "QKz5RkuoXqfg5LIcG415Wzx0nGl2";
  const aDb = testEnv
    .authenticatedContext(TARGET_ADMIN_UID, { email: "homejob1h@gmail.com", email_verified: true })
    .firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B, "b@example.com").firestore();
  const ts = pastTs();

  // Feature 3: Course with Bengali & English courseIncludes
  await assertSucceeds(
    aDb.collection("courses").doc("c_feat").set({
      title: "HSC Full Prep",
      description: "Full prep",
      instructor: "Teacher",
      category: "HSC",
      coverUrl: "",
      lessonCount: 1,
      price: 1000,
      freeCourse: false,
      rating: 4.9,
      featured: false,
      courseIncludes: ["৩০+ রেকর্ডেড ক্লাস", "Complete PDF Notes", "Weekly MCQ Tests"],
      status: "published",
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  const featCourse = await assertSucceeds(sDb.collection("courses").doc("c_feat").get());
  if (featCourse.data().courseIncludes.length !== 3) {
    throw new Error("Expected 3 courseIncludes items");
  }

  // Feature 2: Coupons — Admin creates, Student can get exact code, CANNOT list or mutate
  await assertSucceeds(
    aDb.collection("coupons").doc("SAVE200").set({
      code: "SAVE200",
      discountAmount: 200,
      maxUses: 1,
      usedCount: 0,
      active: true,
      description: "Fixed 200 BDT off",
      expiresAt: new Date(Date.now() + 86_400_000),
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("coupons").doc("EXPIRED100").set({
      code: "EXPIRED100",
      discountAmount: 100,
      maxUses: 10,
      usedCount: 0,
      active: true,
      expiresAt: new Date(Date.now() - 86_400_000),
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("coupons").doc("INACTIVE50").set({
      code: "INACTIVE50",
      discountAmount: 50,
      maxUses: 10,
      usedCount: 0,
      active: false,
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("coupons").doc("TOOBIG2000").set({
      code: "TOOBIG2000",
      discountAmount: 2000,
      maxUses: 10,
      usedCount: 0,
      active: true,
      createdAt: ts,
      updatedAt: ts,
      createdBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(sDb.collection("coupons").doc("SAVE200").get());
  await assertFails(sDb.collection("coupons").get());
  await assertFails(sDb.collection("coupons").doc("SAVE200").update({ usedCount: 0 }));

  // Tampered final amount denied
  await assertFails(
    sDb.collection("payment_requests").doc("pay_coupon_tamper").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "c_feat",
      courseTitle: "HSC Full Prep",
      methodName: "bKash",
      originalAmount: 1000,
      couponCode: "SAVE200",
      discountAmount: 200,
      amount: 500, // tampered! should be 800
      transactionId: "TRX_TAMP",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Expired, inactive, and negative-final coupons denied
  for (const [id, code, disc, amt] of [
    ["pay_exp", "EXPIRED100", 100, 900],
    ["pay_inact", "INACTIVE50", 50, 950],
    ["pay_neg", "TOOBIG2000", 2000, -1000],
  ]) {
    await assertFails(
      sDb.collection("payment_requests").doc(id).set({
        userId: STUDENT_A,
        studentName: "Alice",
        courseId: "c_feat",
        courseTitle: "HSC Full Prep",
        methodName: "bKash",
        originalAmount: 1000,
        couponCode: code,
        discountAmount: disc,
        amount: amt,
        transactionId: `TRX_${id}`,
        status: "pending",
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }
  // Valid coupon submission succeeds
  await assertSucceeds(
    sDb.collection("payment_requests").doc("pay_coupon_ok").set({
      userId: STUDENT_A,
      studentName: "Alice",
      courseId: "c_feat",
      courseTitle: "HSC Full Prep",
      methodName: "bKash",
      originalAmount: 1000,
      couponCode: "SAVE200",
      discountAmount: 200,
      amount: 800,
      transactionId: "TRX_SAVE200_1",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Admin approves & atomically increments usedCount and creates redemption record
  {
    const batch = aDb.batch();
    batch.update(aDb.collection("payment_requests").doc("pay_coupon_ok"), {
      status: "approved",
      rejectionReason: "",
      updatedAt: new Date(Date.now() - 500),
    });
    batch.update(aDb.collection("coupons").doc("SAVE200"), {
      usedCount: 1,
      updatedAt: new Date(Date.now() - 500),
    });
    batch.set(aDb.collection("coupon_redemptions").doc(`SAVE200_${STUDENT_A}_c_feat`), {
      couponCode: "SAVE200",
      userId: STUDENT_A,
      courseId: "c_feat",
      paymentRequestId: "pay_coupon_ok",
      createdAt: ts,
    });
    await assertSucceeds(batch.commit());
  }
  // Coupon now at maxUses (1/1): Student B is blocked from using SAVE200
  await assertFails(
    bDb.collection("payment_requests").doc("pay_coupon_full").set({
      userId: STUDENT_B,
      studentName: "Bob",
      courseId: "c_feat",
      courseTitle: "HSC Full Prep",
      methodName: "bKash",
      originalAmount: 1000,
      couponCode: "SAVE200",
      discountAmount: 200,
      amount: 800,
      transactionId: "TRX_FULL",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Safe delete of coupon preserves historical payment_requests record
  await assertSucceeds(aDb.collection("coupons").doc("SAVE200").delete());
  const preservedPay = await assertSucceeds(aDb.collection("payment_requests").doc("pay_coupon_ok").get());
  if (preservedPay.data().couponCode !== "SAVE200" || preservedPay.data().discountAmount !== 200) {
    throw new Error("Deleting coupon broke historical payment snapshot");
  }

  // Features 4 & 5: Mandatory App Update + server-side salted SHA-256 verification
  const saltV1 = "1122334455667788aabbccdd";
  const hashV1 = crypto.createHash("sha256").update(`${saltV1}:EDU-V1`).digest("hex");
  await assertSucceeds(
    aDb.collection("app_update_config").doc("main").set({
      enabled: true,
      campaignId: "camp_v1",
      title: "Update Available",
      description: "Please update now.",
      buttonText: "Update Now",
      destinationUrl: "https://example.com/update",
      imageUrls: ["https://example.com/img1.png"],
      videoUrl: "",
      verificationEnabled: true,
      verifiedCount: 0,
      updatedAt: ts,
      updatedBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("app_update_secrets").doc("camp_v1").set({
      campaignId: "camp_v1",
      codeSalt: saltV1,
      codeHash: hashV1,
      active: true,
      updatedAt: ts,
      updatedBy: TARGET_ADMIN_UID,
    })
  );
  // Student can read public config, CANNOT read secrets or list verifications
  await assertSucceeds(sDb.collection("app_update_config").doc("main").get());
  await assertFails(sDb.collection("app_update_secrets").doc("camp_v1").get());
  await assertFails(sDb.collection("app_update_secrets").get());
  await assertFails(sDb.collection("update_verifications").get());

  // Wrong code denied
  await assertFails(
    sDb.collection("update_verifications").doc(`${STUDENT_A}_camp_v1`).set({
      userId: STUDENT_A,
      campaignId: "camp_v1",
      verified: true,
      submittedCode: "WRONG-CODE",
      verifiedAt: ts,
    })
  );
  // Attempt counter is strictly monotonic (create=1, update=2, reset to 0 denied)
  await assertSucceeds(
    sDb.collection("update_attempts").doc(`${STUDENT_A}_camp_v1`).set({
      userId: STUDENT_A,
      campaignId: "camp_v1",
      attempts: 1,
      lockedUntilMillis: 0,
      lastAttemptAt: ts,
    })
  );
  await assertFails(
    sDb.collection("update_attempts").doc(`${STUDENT_A}_camp_v1`).update({
      attempts: 0,
      lockedUntilMillis: 0,
      lastAttemptAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    sDb.collection("update_attempts").doc(`${STUDENT_A}_camp_v1`).update({
      attempts: 2,
      lockedUntilMillis: 0,
      lastAttemptAt: new Date(Date.now() - 500),
    })
  );
  // Valid code (case-insensitive & whitespace trimmed) succeeds via server-side hashing.sha256!
  await assertSucceeds(
    sDb.collection("update_verifications").doc(`${STUDENT_A}_camp_v1`).set({
      userId: STUDENT_A,
      campaignId: "camp_v1",
      verified: true,
      submittedCode: "  edu-v1 ",
      verifiedAt: ts,
    })
  );

  // Campaign rotation: old verification stays stored, new campaign requires new code
  const saltV2 = "ffeeddccbbaa998877665544";
  const hashV2 = crypto.createHash("sha256").update(`${saltV2}:EDU-V2`).digest("hex");
  await assertSucceeds(
    aDb.collection("app_update_secrets").doc("camp_v2").set({
      campaignId: "camp_v2",
      codeSalt: saltV2,
      codeHash: hashV2,
      active: true,
      updatedAt: ts,
      updatedBy: TARGET_ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("app_update_config").doc("main").update({
      campaignId: "camp_v2",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  // Lockout blocks even a valid code while lockedUntilMillis > request.time
  await assertSucceeds(
    sDb.collection("update_attempts").doc(`${STUDENT_A}_camp_v2`).set({
      userId: STUDENT_A,
      campaignId: "camp_v2",
      attempts: 1,
      lockedUntilMillis: Date.now() + 600_000,
      lastAttemptAt: ts,
    })
  );
  await assertFails(
    sDb.collection("update_verifications").doc(`${STUDENT_A}_camp_v2`).set({
      userId: STUDENT_A,
      campaignId: "camp_v2",
      verified: true,
      submittedCode: "EDU-V2",
      verifiedAt: ts,
    })
  );
  // Student B (not locked out) succeeds on camp_v2 with EDU-V2
  await assertSucceeds(
    bDb.collection("update_verifications").doc(`${STUDENT_B}_camp_v2`).set({
      userId: STUDENT_B,
      campaignId: "camp_v2",
      verified: true,
      submittedCode: "EDU-V2",
      verifiedAt: ts,
    })
  );
  // Student A's historical camp_v1 verification is preserved
  const oldVerif = await assertSucceeds(aDb.collection("update_verifications").doc(`${STUDENT_A}_camp_v1`).get());
  if (!oldVerif.exists || oldVerif.data().campaignId !== "camp_v1") {
    throw new Error("Previous campaign verification was lost");
  }

  // Feature 6: Admin-only user management privacy
  await assertFails(sDb.collection("users").get());
  await assertFails(sDb.collection("enrollments").get());
  await assertFails(sDb.collection("payment_requests").get());
  await assertSucceeds(aDb.collection("users").get());
  await assertSucceeds(aDb.collection("enrollments").get());
  await assertSucceeds(aDb.collection("payment_requests").get());
  await assertSucceeds(aDb.collection("update_verifications").get());
});

test("Multi-section courses & Combo Offers enforce strict pricing, unlock, and secret isolation", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const bDb = studentContext(STUDENT_B).firestore();
  const ts = pastTs();

  // 1. Course supports homepageSectionIds (multiple sections)
  await assertSucceeds(
    aDb.collection("courses").doc("c_multi").set({
      title: "HSC Full Combo Course",
      description: "Covers multiple sections",
      instructor: "Faculty",
      category: "HSC",
      coverUrl: "",
      homepageSectionId: "sec_hsc",
      homepageSectionIds: ["sec_hsc", "sec_popular", "sec_ict"],
      price: 1000,
      freeCourse: false,
      status: "published",
      enrolled_count: 0,
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  // 2. Active combo readable by students; inactive combo admin-only
  await assertSucceeds(
    aDb.collection("combos").doc("combo_active").set({
      title: "HSC Mega Combo",
      description: "Course + Note + MCQ + Book",
      thumbnailUrl: "",
      originalPrice: 2000,
      offerPrice: 1200,
      discountText: "40% ছাড়",
      status: "active",
      showOnHome: true,
      grantFutureContent: false,
      courseIds: ["c_multi"],
      noteIds: ["n_paid_1"],
      quizIds: ["q_paid_1"],
      bookIds: ["b_1"],
      orderIndex: 0,
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    aDb.collection("combos").doc("combo_inactive").set({
      title: "Hidden Combo",
      description: "",
      thumbnailUrl: "",
      originalPrice: 1500,
      offerPrice: 900,
      discountText: "",
      status: "inactive",
      showOnHome: false,
      grantFutureContent: false,
      courseIds: ["c_multi"],
      noteIds: [],
      quizIds: [],
      bookIds: [],
      orderIndex: 1,
      createdAt: ts,
      updatedAt: ts,
      createdBy: ADMIN_UID,
    })
  );

  await assertSucceeds(sDb.collection("combos").doc("combo_active").get());
  await assertFails(sDb.collection("combos").doc("combo_inactive").get());
  await assertSucceeds(aDb.collection("combos").doc("combo_inactive").get());
  await assertSucceeds(sDb.collection("combos").where("status", "==", "active").get());
  await assertFails(
    sDb.collection("combos").doc("combo_student_hack").set({
      title: "Hack",
      originalPrice: 1000,
      offerPrice: 1,
      status: "active",
      createdAt: ts,
      updatedAt: ts,
      createdBy: STUDENT_A,
    })
  );

  // 3. Seed protected combo secret indexes
  await assertSucceeds(
    aDb.collection("note_combo_secrets").doc("combo_active").collection("items").doc("n_paid_1").set({
      noteId: "n_paid_1",
      subjectId: "s1",
      chapterId: "ch1",
      linkedCourseId: "",
      linkedCourseIds: [],
      fileUrl: "https://example.com/secret.pdf",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("quiz_combo_secrets").doc("combo_active").collection("items").doc("qq_1").set({
      quizId: "q_paid_1",
      questionText: "Secret Q?",
      options: ["A", "B", "C", "D"],
      correctIndex: 1,
      explanation: "Because B",
      marks: 1,
      orderIndex: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Before purchase/approval, secrets are strictly locked
  await assertFails(sDb.collection("note_combo_secrets").doc("combo_active").collection("items").get());
  await assertFails(sDb.collection("quiz_combo_secrets").doc("combo_active").collection("items").get());

  // 5. Combo purchase validation: tampered price denied, inactive denied, student self-approve denied
  await assertFails(
    sDb.collection("combo_purchases").doc("cp_tampered").set({
      userId: STUDENT_A,
      studentName: "Alice",
      senderPhone: "01700000000",
      comboId: "combo_active",
      comboTitle: "HSC Mega Combo",
      methodName: "bKash",
      originalPrice: 2000,
      amount: 100, // tampered!
      transactionId: "TRX123",
      status: "pending",
      courseIds: ["c_multi"],
      noteIds: ["n_paid_1"],
      quizIds: ["q_paid_1"],
      bookIds: ["b_1"],
      grantFutureContent: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    sDb.collection("combo_purchases").doc("cp_inactive").set({
      userId: STUDENT_A,
      studentName: "Alice",
      senderPhone: "01700000000",
      comboId: "combo_inactive",
      comboTitle: "Hidden Combo",
      methodName: "bKash",
      originalPrice: 1500,
      amount: 900,
      transactionId: "TRX456",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    sDb.collection("combo_purchases").doc("cp_ok").set({
      userId: STUDENT_A,
      studentName: "Alice",
      senderPhone: "01700000000",
      comboId: "combo_active",
      comboTitle: "HSC Mega Combo",
      methodName: "bKash",
      originalPrice: 2000,
      amount: 1200,
      transactionId: "TRX789",
      status: "pending",
      courseIds: ["c_multi"],
      noteIds: ["n_paid_1"],
      quizIds: ["q_paid_1"],
      bookIds: ["b_1"],
      grantFutureContent: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Still locked while pending!
  await assertFails(sDb.collection("note_combo_secrets").doc("combo_active").collection("items").get());
  await assertFails(sDb.collection("quiz_combo_secrets").doc("combo_active").collection("items").get());
  // Student cannot self-approve or write combo_access
  await assertFails(
    sDb.collection("combo_purchases").doc("cp_ok").update({
      status: "approved",
      updatedAt: ts,
    })
  );
  await assertFails(
    sDb.collection("combo_access").doc(`${STUDENT_A}_combo_active`).set({
      userId: STUDENT_A,
      comboId: "combo_active",
      comboTitle: "HSC Mega Combo",
      status: "active",
      grantedAt: ts,
      updatedAt: ts,
    })
  );
  // Other student cannot read Student A's purchase
  await assertFails(bDb.collection("combo_purchases").doc("cp_ok").get());

  // 6. Admin approves & grants combo_access -> unlocks secrets ONLY for Student A
  await assertSucceeds(
    aDb.collection("combo_purchases").doc("cp_ok").update({
      status: "approved",
      rejectionReason: "",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("combo_access").doc(`${STUDENT_A}_combo_active`).set({
      userId: STUDENT_A,
      comboId: "combo_active",
      comboTitle: "HSC Mega Combo",
      purchaseId: "cp_ok",
      courseIds: ["c_multi"],
      noteIds: ["n_paid_1"],
      quizIds: ["q_paid_1"],
      bookIds: ["b_1"],
      grantFutureContent: false,
      status: "active",
      grantedAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(sDb.collection("note_combo_secrets").doc("combo_active").collection("items").get());
  await assertSucceeds(sDb.collection("quiz_combo_secrets").doc("combo_active").collection("items").get());
  await assertFails(bDb.collection("note_combo_secrets").doc("combo_active").collection("items").get());
  await assertFails(bDb.collection("quiz_combo_secrets").doc("combo_active").collection("items").get());

  // 7. Deleting combo preserves purchase history and existing buyer's combo_access & secrets
  await assertSucceeds(aDb.collection("combos").doc("combo_active").delete());
  await assertSucceeds(sDb.collection("combo_purchases").doc("cp_ok").get());
  await assertSucceeds(sDb.collection("combo_access").doc(`${STUDENT_A}_combo_active`).get());
  await assertSucceeds(sDb.collection("note_combo_secrets").doc("combo_active").collection("items").get());
});

test("MCQ departments enforce admin-only writes, immutable sectionId, published-only student reads, and valid subject departmentIds", async () => {
  const aDb = adminContext().firestore();
  const sDb = studentContext(STUDENT_A).firestore();
  const ts = pastTs();

  await assertSucceeds(
    aDb.collection("mcq_sections").doc("sec_hsc").set({
      name: "HSC",
      description: "Higher Secondary",
      orderIndex: 0,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin creates published & draft departments
  await assertSucceeds(
    aDb.collection("mcq_departments").doc("dept_sci").set({
      sectionId: "sec_hsc",
      name: "Science",
      description: "Science stream",
      orderIndex: 0,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aDb.collection("mcq_departments").doc("dept_draft").set({
      sectionId: "sec_hsc",
      name: "Draft Dept",
      description: "",
      orderIndex: 1,
      active: true,
      status: "draft",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student reads published departments, cannot read draft or unfiltered list, cannot write
  await assertSucceeds(
    sDb.collection("mcq_departments").where("status", "==", "published").get()
  );
  await assertFails(sDb.collection("mcq_departments").doc("dept_draft").get());
  await assertFails(sDb.collection("mcq_departments").get());
  await assertFails(
    sDb.collection("mcq_departments").doc("dept_bad").set({
      sectionId: "sec_hsc",
      name: "Hack Dept",
      description: "",
      orderIndex: 2,
      active: true,
      status: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin cannot change sectionId on existing department
  await assertFails(
    aDb.collection("mcq_departments").doc("dept_sci").update({
      sectionId: "sec_ssc",
      updatedAt: ts,
    })
  );

  // Subject supports optional departmentId and departmentIds list (<= 30)
  await assertSucceeds(
    aDb.collection("mcq_subjects").doc("sub_ict").set({
      sectionId: "sec_hsc",
      departmentId: "dept_sci",
      departmentIds: ["dept_sci", "dept_hum"],
      name: "ICT",
      description: "Shared subject",
      imageUrl: "",
      orderIndex: 0,
      active: true,
      status: "published",
      allChaptersAccessType: "free",
      allChaptersCourseId: "",
      allChaptersCourseIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Oversized departmentIds list (> 30) is rejected
  const oversized = Array.from({ length: 31 }, (_, i) => `dept_${i}`);
  await assertFails(
    aDb.collection("mcq_subjects").doc("sub_too_many").set({
      sectionId: "sec_hsc",
      departmentId: "dept_0",
      departmentIds: oversized,
      name: "Bad Subject",
      description: "",
      imageUrl: "",
      orderIndex: 1,
      active: true,
      status: "published",
      allChaptersAccessType: "free",
      allChaptersCourseId: "",
      allChaptersCourseIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Legacy subject without department fields continues to succeed
  await assertSucceeds(
    aDb.collection("mcq_subjects").doc("sub_legacy").set({
      sectionId: "sec_hsc",
      name: "Bangla",
      description: "",
      imageUrl: "",
      orderIndex: 2,
      active: true,
      status: "published",
      allChaptersAccessType: "free",
      allChaptersCourseId: "",
      allChaptersCourseIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Deleting department leaves existing subjects intact
  await assertSucceeds(aDb.collection("mcq_departments").doc("dept_sci").delete());
  await assertSucceeds(aDb.collection("mcq_subjects").doc("sub_ict").get());
  await assertSucceeds(aDb.collection("mcq_subjects").doc("sub_legacy").get());
});





