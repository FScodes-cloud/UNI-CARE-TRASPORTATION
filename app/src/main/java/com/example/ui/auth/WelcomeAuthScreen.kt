package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BusSection
import com.example.data.model.PortalType
import com.example.data.model.RoleGrant
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.ui.components.GoogleSignInButton
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.ProfileState

@Composable
fun WelcomeSignInScreen(
    selectedPortal: PortalType,
    onSelectPortal: (PortalType) -> Unit,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_uniride_hero),
                    contentDescription = "UniRide UAJK Smart Campus Transport",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xCC063E34)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.20f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "UAJK MUZAFFARABAD • SMART TRANSPORT",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "UniRide",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = "Live GPS Tracking • Seats • Delay Alerts • Gemini AI",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text("Select Your Portal", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Backend verifies your university role after Google Sign-In.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            PortalType.entries.forEach { portal ->
                PortalSelectionCard(
                    portal = portal,
                    selected = portal == selectedPortal,
                    onClick = { onSelectPortal(portal) }
                )
                Spacer(Modifier.height(10.dp))
            }

            if (!authError.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = StatusError.copy(alpha = 0.12f),
                    contentColor = StatusError,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            GoogleSignInButton(isLoading = isSigningIn, onClick = onGoogleSignIn)

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Department of Software Engineering • University of Azad Jammu & Kashmir",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PortalSelectionCard(
    portal: PortalType,
    selected: Boolean,
    onClick: () -> Unit
) {
    val icon = when (portal) {
        PortalType.STUDENT -> Icons.Default.School
        PortalType.DRIVER -> Icons.Default.DirectionsBus
        PortalType.ADMIN -> Icons.Default.AdminPanelSettings
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("portal_card_${portal.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = portal.label)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(portal.label, style = MaterialTheme.typography.titleMedium)
                Text(
                    portal.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AuthenticatedGateScreen(
    selectedPortal: PortalType,
    onSelectPortal: (PortalType) -> Unit,
    profileState: ProfileState,
    pendingGrant: RoleGrant?,
    isBootstrapAdmin: Boolean,
    isSubmitting: Boolean,
    actionError: String?,
    defaultDisplayName: String,
    defaultEmail: String,
    onRegisterStudent: (String, String, BusSection, String?) -> Unit,
    onClaimGrant: (RoleGrant) -> Unit,
    onRetryBootstrapAdmin: () -> Unit,
    onSignOut: () -> Unit,
    canEnterPortal: (UniUser, PortalType) -> Boolean,
    onAuthorizedContent: @Composable (UniUser, PortalType) -> Unit
) {
    when (profileState) {
        is ProfileState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Verifying university transport role...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is ProfileState.Error -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = StatusError, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Verification Error", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Text(profileState.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_error_button")) {
                    Text("Sign Out")
                }
            }
        }

        is ProfileState.NeedsOnboarding -> {
            OnboardingOrDeniedScreen(
                selectedPortal = selectedPortal,
                onSelectPortal = onSelectPortal,
                pendingGrant = pendingGrant,
                isBootstrapAdmin = isBootstrapAdmin,
                isSubmitting = isSubmitting,
                actionError = actionError,
                defaultDisplayName = defaultDisplayName,
                defaultEmail = defaultEmail,
                onRegisterStudent = onRegisterStudent,
                onClaimGrant = onClaimGrant,
                onRetryBootstrapAdmin = onRetryBootstrapAdmin,
                onSignOut = onSignOut
            )
        }

        is ProfileState.Ready -> {
            val user = profileState.user
            if (canEnterPortal(user, selectedPortal)) {
                onAuthorizedContent(user, selectedPortal)
            } else {
                RoleDeniedScreen(
                    user = user,
                    attemptedPortal = selectedPortal,
                    onSwitchToAuthorizedPortal = {
                        val authorized = when (UserRole.fromRaw(user.role)) {
                            UserRole.STUDENT -> PortalType.STUDENT
                            UserRole.DRIVER -> PortalType.DRIVER
                            UserRole.ADMIN -> PortalType.ADMIN
                        }
                        onSelectPortal(authorized)
                    },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun OnboardingOrDeniedScreen(
    selectedPortal: PortalType,
    onSelectPortal: (PortalType) -> Unit,
    pendingGrant: RoleGrant?,
    isBootstrapAdmin: Boolean,
    isSubmitting: Boolean,
    actionError: String?,
    defaultDisplayName: String,
    defaultEmail: String,
    onRegisterStudent: (String, String, BusSection, String?) -> Unit,
    onClaimGrant: (RoleGrant) -> Unit,
    onRetryBootstrapAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName) }
    var rollNumber by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var section by remember { mutableStateOf(BusSection.BOYS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Account Setup", style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("onboarding_sign_out_button")) {
                    Text("Sign Out")
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Signed in as $defaultEmail",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            if (isBootstrapAdmin) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Administrator Account Detected", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("Click below to initialize your verified UAJK Transport Admin profile.")
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onRetryBootstrapAdmin,
                            enabled = !isSubmitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Activate Admin Portal")
                        }
                    }
                }
            } else if (pendingGrant != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Staff Role Pre-Authorized", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Name: ${pendingGrant.fullName} (${pendingGrant.identifier})")
                        Text("Provisioned Role: ${pendingGrant.role.uppercase()}", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onClaimGrant(pendingGrant) },
                            enabled = !isSubmitting,
                            modifier = Modifier.fillMaxWidth().testTag("claim_staff_role_button")
                        ) {
                            Text("Activate ${pendingGrant.role.replaceFirstChar { it.uppercase() }} Account")
                        }
                    }
                }
            } else if (selectedPortal != PortalType.STUDENT) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StatusError.copy(alpha = 0.08f))
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = StatusError)
                            Spacer(Modifier.width(8.dp))
                            Text("Provisioned Account Required", style = MaterialTheme.typography.titleMedium, color = StatusError)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Driver and Administrator accounts cannot be self-registered. Please contact the UAJK Transport Office to authorize $defaultEmail, or switch to the Student Portal.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { onSelectPortal(PortalType.STUDENT) },
                            modifier = Modifier.fillMaxWidth().testTag("switch_to_student_portal_button")
                        ) {
                            Text("Continue to Student Registration")
                        }
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Student Roll-Number Registration", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Link your university roll number to access live UAJK shuttle tracking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("student_name_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = rollNumber,
                            onValueChange = { rollNumber = it },
                            label = { Text("University Roll Number (e.g., 2022-SE-014)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("student_roll_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone Number (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("student_phone_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Transport Section", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BusSection.entries.forEach { sec ->
                                FilterChip(
                                    selected = section == sec,
                                    onClick = { section = sec },
                                    label = { Text("${sec.raw} Section") },
                                    modifier = Modifier.testTag("section_chip_${sec.raw.lowercase()}")
                                )
                            }
                        }

                        if (!actionError.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(actionError, color = StatusError, style = MaterialTheme.typography.bodySmall)
                        }

                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { onRegisterStudent(fullName, rollNumber, section, phone) },
                            enabled = !isSubmitting && fullName.isNotBlank() && rollNumber.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("complete_student_registration_button")
                        ) {
                            Text(if (isSubmitting) "Creating Profile..." else "Complete Student Registration")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleDeniedScreen(
    user: UniUser,
    attemptedPortal: PortalType,
    onSwitchToAuthorizedPortal: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.widthIn(max = 480.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(22.dp)) {
                Icon(Icons.Default.Lock, contentDescription = "Access denied", tint = StatusWarning, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(12.dp))
                Text("Access Restricted", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (user.accountStatus != "active") {
                        "Your account (${user.identifier}) is currently deactivated by Transport Administration."
                    } else {
                        "Your verified backend role is '${user.role}', so you cannot access the ${attemptedPortal.label}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                if (user.accountStatus == "active") {
                    Button(
                        onClick = onSwitchToAuthorizedPortal,
                        modifier = Modifier.fillMaxWidth().testTag("open_authorized_portal_button")
                    ) {
                        Text("Open Authorized ${user.role.replaceFirstChar { it.uppercase() }} Portal")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("role_denied_sign_out_button")
                ) {
                    Text("Sign Out & Switch Account")
                }
            }
        }
    }
}
