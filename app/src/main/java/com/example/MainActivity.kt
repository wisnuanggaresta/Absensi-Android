package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UserRole
import com.example.security.signOutFirebase
import com.example.ui.MainViewModel
import com.example.ui.admin.AdminShell
import com.example.ui.auth.AuthScreen
import com.example.ui.components.GoogleLinkReminderBanner
import com.example.ui.components.MandatoryCredentialChangeDialog
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.RolePreviewBanner
import com.example.ui.gurubk.GuruBkShell
import com.example.ui.perpustakaan.PerpustakaanShell
import com.example.ui.siswa.SiswaShell
import com.example.ui.theme.UptSmpn3Theme
import com.example.ui.walikelas.WaliKelasShell

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UptSmpn3Theme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember { CredentialManager.create(context) }
                val snackbarHostState = remember { SnackbarHostState() }

                val session by viewModel.session.collectAsStateWithLifecycle()
                val previewRole by viewModel.previewRole.collectAsStateWithLifecycle()
                val authLoading by viewModel.authLoading.collectAsStateWithLifecycle()
                val authError by viewModel.authError.collectAsStateWithLifecycle()
                val snackbarMsg by viewModel.snackbar.collectAsStateWithLifecycle()
                val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { /* permission handled cleanly */ }

                LaunchedEffect(session?.account?.id) {
                    if (session != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(snackbarMsg) {
                    val msg = snackbarMsg
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearSnackbar()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val currentSession = session
                    if (currentSession == null) {
                        AuthScreen(
                            isLoading = authLoading,
                            errorMessage = authError,
                            onGoogleSuccess = { email, uid, onRejected ->
                                viewModel.onGoogleAuthenticated(email, uid, onRejected)
                            },
                            onUsernamePasswordLogin = { user, pass ->
                                viewModel.loginWithUsernamePassword(user, pass)
                            },
                            onError = { err -> viewModel.setAuthError(err) }
                        )
                    } else {
                        key(currentSession.account.id) {
                            val account = currentSession.account
                            val effectiveRole = if (account.userRole == UserRole.ADMIN && previewRole != null) {
                                previewRole!!
                            } else {
                                account.userRole
                            }

                            val handleLogout: () -> Unit = {
                                viewModel.logout {
                                    signOutFirebase(credentialManager, scope)
                                }
                            }

                            val topBanners: @Composable () -> Unit = {
                                Column {
                                    OfflineSyncBanner(
                                        isOnline = isOnline,
                                        pendingCount = pendingSyncCount,
                                        onSyncClick = { viewModel.syncNow() }
                                    )
                                    if (!currentSession.isGoogleAuthenticated) {
                                        GoogleLinkReminderBanner(
                                            accountEmail = account.email,
                                            onGoogleLinked = { email, uid ->
                                                viewModel.linkGoogleToSession(email, uid)
                                            },
                                            onError = { err -> viewModel.showMessage(err) }
                                        )
                                    }
                                    if (account.userRole == UserRole.ADMIN && previewRole != null) {
                                        RolePreviewBanner(
                                            previewRole = previewRole!!,
                                            onExitPreview = { viewModel.setPreviewRole(null) }
                                        )
                                    }
                                }
                            }

                            if (account.mustChangeCredentials) {
                                MandatoryCredentialChangeDialog(
                                    currentUsername = account.username,
                                    onSave = { newU, newP ->
                                        viewModel.updateOwnCredentials(newU, newP)
                                    }
                                )
                            }

                            when (effectiveRole) {
                                UserRole.ADMIN -> AdminShell(
                                    adminAccount = account,
                                    viewModel = viewModel,
                                    onLogout = handleLogout,
                                    topBanners = topBanners
                                )

                                UserRole.WALI_KELAS -> WaliKelasShell(
                                    account = account,
                                    viewModel = viewModel,
                                    onLogout = handleLogout,
                                    topBanners = topBanners
                                )

                                UserRole.GURU_BK -> GuruBkShell(
                                    account = account,
                                    viewModel = viewModel,
                                    onLogout = handleLogout,
                                    topBanners = topBanners
                                )

                                UserRole.PERPUSTAKAAN -> PerpustakaanShell(
                                    account = account,
                                    viewModel = viewModel,
                                    onLogout = handleLogout,
                                    topBanners = topBanners
                                )

                                UserRole.SISWA -> SiswaShell(
                                    account = account,
                                    isGoogleLinked = currentSession.isGoogleAuthenticated,
                                    viewModel = viewModel,
                                    onLogout = handleLogout,
                                    topBanners = topBanners
                                )
                            }
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 84.dp)
                    )
                }
            }
        }
    }
}
