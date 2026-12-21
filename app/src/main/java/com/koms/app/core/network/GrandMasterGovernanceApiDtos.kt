package com.koms.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class RegisterDeviceTokenRequestDto(
    val fcmToken: String,
    val platform: String = "ANDROID",
)

@Serializable
data class RegisterDeviceTokenResponseDto(
    val registered: Boolean = false,
)

@Serializable
data class GmMasterAuthorisationItemDto(
    val id: String,
    val userId: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val status: String,
    val qualification: String? = null,
    val experienceYears: Int? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val notes: String? = null,
    val reviewedByName: String? = null,
    val reviewedAt: String? = null,
    val createdAt: String,
)

@Serializable
data class GmMasterAuthorisationsListDto(
    val items: List<GmMasterAuthorisationItemDto> = emptyList(),
)

@Serializable
data class CreateGmMasterAuthorisationRequestDto(
    val userId: String,
    val qualification: String? = null,
    val experienceYears: Int? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val notes: String? = null,
    val status: String = "APPROVED",
)

@Serializable
data class UpdateGmMasterAuthStatusRequestDto(
    val status: String,
    val notes: String? = null,
)

@Serializable
data class GmDojoApplicationItemDto(
    val id: String,
    val applicantUserId: String,
    val masterName: String,
    val masterEmail: String,
    val masterPhone: String? = null,
    val proposedName: String,
    val proposedCode: String,
    val address: String? = null,
    val city: String? = null,
    val area: String? = null,
    val district: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val contactNumber: String? = null,
    val email: String? = null,
    val masterExperience: String? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val trainingTimings: String? = null,
    val entryFeeInr: String? = null,
    val monthlyFeeInr: String? = null,
    val status: String,
    val reviewNotes: String? = null,
    val approvedDojoId: String? = null,
    val submittedAt: String,
)

@Serializable
data class GmDojoApplicationsListDto(
    val items: List<GmDojoApplicationItemDto> = emptyList(),
)

@Serializable
data class ReviewDojoAppRequestDto(
    val reviewNotes: String? = null,
)

@Serializable
data class RejectDojoAppRequestDto(
    val reviewNotes: String,
)

@Serializable
data class DojoApprovalDecisionResponseDto(
    val applicationId: String,
    val status: String,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoCode: String? = null,
)

@Serializable
data class FcmOutboxDispatchResponseDto(
    val configured: Boolean = false,
    val processed: Int = 0,
    val sent: Int = 0,
    val failed: Int = 0,
    val status: String = "",
)
