package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.configureAppCheck
import com.example.data.local.TransitCacheStore
import com.example.data.model.PortalType
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.TransportRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.authStateFlow
import com.example.data.repository.onGoogleSignInClicked
import com.example.data.repository.signOutUser
import com.example.ui.admin.AdminPortalScreen
import com.example.ui.auth.AuthenticatedGateScreen
import com.example.ui.auth.WelcomeSignInScreen
import com.example.ui.driver.DriverPortalScreen
import com.example.ui.student.StudentPortalScreen
import com.example.ui.theme.UniRideTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.DriverViewModel
import com.example.ui.viewmodel.StudentViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            UniRideTheme {
                UniRideAppRoot()
            }
        }
    }
}

@Composable
private fun UniRideAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var selectedPortalBeforeAuth by remember { mutableStateOf(PortalType.STUDENT) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    authError = null
                },
                onUnauthenticated = {
                    isSigningIn = false
                },
                scope = scope
            )
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        WelcomeSignInScreen(
            selectedPortal = selectedPortalBeforeAuth,
            onSelectPortal = {
                selectedPortalBeforeAuth = it
                authError = null
            },
            isSigningIn = isSigningIn,
            authError = authError,
            onGoogleSignIn = {
                isSigningIn = true
                authError = null
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        isSigningIn = false
                        authError = null
                    },
                    onAuthError = { message ->
                        isSigningIn = false
                        authError = message
                    },
                    scope = scope,
                    onAuthCancelled = {
                        isSigningIn = false
                    }
                )
            }
        )
    } else {
        key(signedInUser.uid) {
            UniRideAuthenticatedFlow(
                firebaseUser = signedInUser,
                initialPortal = selectedPortalBeforeAuth,
                credentialManager = credentialManager,
                scope = scope
            )
        }
    }
}

@Composable
private fun UniRideAuthenticatedFlow(
    firebaseUser: FirebaseUser,
    initialPortal: PortalType,
    credentialManager: CredentialManager,
    scope: CoroutineScope
) {
    val authViewModel: AuthViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AuthViewModel(
                    authRepository = AuthRepository(db),
                    currentUserId = firebaseUser.uid
                )
            }
        }
    )

    LaunchedEffect(initialPortal) {
        authViewModel.selectPortal(initialPortal)
    }

    val selectedPortal by authViewModel.selectedPortal.collectAsStateWithLifecycle()
    val profileState by authViewModel.profileState.collectAsStateWithLifecycle()
    val pendingGrant by authViewModel.pendingGrant.collectAsStateWithLifecycle()
    val isSubmitting by authViewModel.isSubmitting.collectAsStateWithLifecycle()
    val actionError by authViewModel.actionError.collectAsStateWithLifecycle()

    var showPortalSwitcher by remember { mutableStateOf(false) }

    val onSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    AuthenticatedGateScreen(
        selectedPortal = selectedPortal,
        onSelectPortal = { authViewModel.selectPortal(it) },
        profileState = profileState,
        pendingGrant = pendingGrant,
        isBootstrapAdmin = authViewModel.isBootstrapAdmin,
        isSubmitting = isSubmitting,
        actionError = actionError,
        defaultDisplayName = firebaseUser.displayName.orEmpty(),
        defaultEmail = firebaseUser.email.orEmpty(),
        onRegisterStudent = { fullName, rollNumber, section, phone ->
            authViewModel.registerStudent(fullName, rollNumber, section, phone)
        },
        onClaimGrant = { grant ->
            authViewModel.claimRoleGrant(grant)
        },
        onRetryBootstrapAdmin = {
            authViewModel.ensureAdminBootstrap()
        },
        onSignOut = onSignOut,
        canEnterPortal = { user, portal -> authViewModel.canEnterPortal(user, portal) },
        onAuthorizedContent = { uniUser, portal ->
            val switchCallback: (() -> Unit)? = if (authViewModel.isBootstrapAdmin) {
                { showPortalSwitcher = true }
            } else {
                null
            }

            when (portal) {
                PortalType.STUDENT -> {
                    val studentViewModel: StudentViewModel = viewModel(
                        key = "${firebaseUser.uid}_student",
                        factory = viewModelFactory {
                            initializer {
                                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                StudentViewModel(
                                    transportRepo = TransportRepository(db),
                                    authRepo = AuthRepository(db),
                                    aiRepo = AiAssistantRepository(db),
                                    cacheStore = TransitCacheStore(app),
                                    currentUserId = firebaseUser.uid
                                )
                            }
                        }
                    )
                    StudentPortalScreen(
                        user = uniUser,
                        viewModel = studentViewModel,
                        onSignOut = onSignOut,
                        onSwitchPortalRequest = switchCallback
                    )
                }

                PortalType.DRIVER -> {
                    val driverViewModel: DriverViewModel = viewModel(
                        key = "${firebaseUser.uid}_driver",
                        factory = viewModelFactory {
                            initializer {
                                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                DriverViewModel(
                                    transportRepo = TransportRepository(db),
                                    aiRepo = AiAssistantRepository(db),
                                    currentUserId = firebaseUser.uid
                                )
                            }
                        }
                    )
                    DriverPortalScreen(
                        user = uniUser,
                        viewModel = driverViewModel,
                        onSignOut = onSignOut,
                        onSwitchPortalRequest = switchCallback
                    )
                }

                PortalType.ADMIN -> {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "${firebaseUser.uid}_admin",
                        factory = viewModelFactory {
                            initializer {
                                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                AdminViewModel(
                                    transportRepo = TransportRepository(db),
                                    currentUserId = firebaseUser.uid
                                )
                            }
                        }
                    )
                    AdminPortalScreen(
                        user = uniUser,
                        viewModel = adminViewModel,
                        onSignOut = onSignOut,
                        onSwitchPortalRequest = switchCallback
                    )
                }
            }

            if (showPortalSwitcher && authViewModel.isBootstrapAdmin) {
                BackHandler { showPortalSwitcher = false }
                AlertDialog(
                    onDismissRequest = { showPortalSwitcher = false },
                    title = { Text("Switch UniRide Portal") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Bootstrap administrator access allows previewing any portal:")
                            PortalType.entries.forEach { target ->
                                if (target == selectedPortal) {
                                    Button(
                                        onClick = { showPortalSwitcher = false },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("switch_portal_${target.name.lowercase()}")
                                    ) {
                                        Text("${target.label} (Active)")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            authViewModel.selectPortal(target)
                                            showPortalSwitcher = false
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("switch_portal_${target.name.lowercase()}")
                                    ) {
                                        Text("Open ${target.label}")
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPortalSwitcher = false }) {
                            Text("Close")
                        }
                    }
                )
            }
        }
    )
}
