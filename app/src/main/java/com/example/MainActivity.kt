package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdminRepository
import com.example.data.StudentRepository
import com.example.data.SupabaseStorageService
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.ui.screens.admin.AdminShell
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.student.StudentShell
import com.example.ui.theme.EdAcademyTheme
import com.example.util.authStateFlow
import com.example.util.configureAppCheck
import com.example.util.performSignOut
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.StudentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            EdAcademyRoot()
        }
    }
}

@Composable
private fun EdAcademyRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
    val themeMode by themePrefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        EdAcademyTheme(themeMode = themeMode) {
            AuthScreen(onAuthSuccess = { /* AuthStateListener drives navigation */ })
        }
    } else {
        key(user.uid) {
            val studentViewModel: StudentViewModel = viewModel(
                key = "student_${user.uid}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        StudentViewModel(
                            repository = StudentRepository(db),
                            storageService = SupabaseStorageService(),
                            user = user,
                        )
                    }
                },
            )
            val appConfig by studentViewModel.appConfig.collectAsStateWithLifecycle()
            val isAdmin by studentViewModel.isAdmin.collectAsStateWithLifecycle()
            var showAdmin by remember { mutableStateOf(false) }

            EdAcademyTheme(
                themeMode = themeMode,
                primaryHex = appConfig.primaryColorHex,
                secondaryHex = appConfig.secondaryColorHex,
                backgroundHex = appConfig.backgroundColorHex,
            ) {
                if (showAdmin && isAdmin) {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "admin_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val dbId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(dbId)
                                AdminViewModel(
                                    repository = AdminRepository(db),
                                    storageService = SupabaseStorageService(),
                                )
                            }
                        },
                    )
                    AdminShell(
                        viewModel = adminViewModel,
                        currentAppConfig = appConfig,
                        onExitAdmin = { showAdmin = false },
                    )
                } else {
                    StudentShell(
                        viewModel = studentViewModel,
                        fallbackName = user.displayName ?: "Student",
                        fallbackEmail = user.email.orEmpty(),
                        themeMode = themeMode,
                        onChangeTheme = { mode ->
                            scope.launch { themePrefs.setThemeMode(mode) }
                        },
                        onOpenAdminDashboard = {
                            if (isAdmin) showAdmin = true
                        },
                        onLogout = {
                            showAdmin = false
                            performSignOut(credentialManager, scope)
                        },
                    )
                }
            }
        }
    }
}
