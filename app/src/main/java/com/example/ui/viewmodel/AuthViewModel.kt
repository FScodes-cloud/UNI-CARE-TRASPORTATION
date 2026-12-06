package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BusSection
import com.example.data.model.PortalType
import com.example.data.model.RoleGrant
import com.example.data.model.UniUser
import com.example.data.model.UserRole
import com.example.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProfileState {
    data object Loading : ProfileState
    data object NeedsOnboarding : ProfileState
    data class Ready(val user: UniUser) : ProfileState
    data class Error(val message: String) : ProfileState
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedPortal = MutableStateFlow(PortalType.STUDENT)
    val selectedPortal: StateFlow<PortalType> = _selectedPortal.asStateFlow()

    private val _pendingGrant = MutableStateFlow<RoleGrant?>(null)
    val pendingGrant: StateFlow<RoleGrant?> = _pendingGrant.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    val isBootstrapAdmin: Boolean = authRepository.isBootstrapAdmin()

    val profileState: StateFlow<ProfileState> = authRepository.observeCurrentUserProfile(currentUserId)
        .map { user ->
            if (user == null) ProfileState.NeedsOnboarding else ProfileState.Ready(user)
        }
        .catch { error ->
            emit(ProfileState.Error(error.message ?: "Unable to verify user profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProfileState.Loading
        )

    init {
        viewModelScope.launch {
            if (isBootstrapAdmin) {
                authRepository.ensureBootstrapAdminProfile()
            } else {
                _pendingGrant.value = authRepository.checkPendingRoleGrant()
            }
        }
    }

    fun selectPortal(portal: PortalType) {
        _selectedPortal.value = portal
        _actionError.value = null
    }

    fun clearError() {
        _actionError.value = null
    }

    fun registerStudent(
        fullName: String,
        rollNumber: String,
        section: BusSection,
        phone: String?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _actionError.value = null
            authRepository.registerStudentProfile(fullName, rollNumber, section, phone)
                .onFailure { _actionError.value = it.localizedMessage ?: "Registration failed" }
            _isSubmitting.value = false
        }
    }

    fun claimRoleGrant(grant: RoleGrant) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _actionError.value = null
            authRepository.claimRoleGrantProfile(grant)
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to activate staff account" }
            _isSubmitting.value = false
        }
    }

    fun ensureAdminBootstrap() {
        viewModelScope.launch {
            _isSubmitting.value = true
            _actionError.value = null
            authRepository.ensureBootstrapAdminProfile()
                .onFailure { _actionError.value = it.localizedMessage ?: "Failed to verify admin account" }
            _isSubmitting.value = false
        }
    }

    fun canEnterPortal(user: UniUser, portal: PortalType): Boolean {
        if (user.accountStatus != "active") return false
        val verifiedRole = UserRole.fromRaw(user.role)
        return when (portal) {
            PortalType.STUDENT -> verifiedRole == UserRole.STUDENT || isBootstrapAdmin
            PortalType.DRIVER -> verifiedRole == UserRole.DRIVER || isBootstrapAdmin
            PortalType.ADMIN -> verifiedRole == UserRole.ADMIN || isBootstrapAdmin
        }
    }
}
