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

@Serializable
data class RegisterMasterAccountRequestDto(
    val fullName: String,
    val phone: String,
    val email: String? = null,
    val experienceYears: Int,
    val beltRank: String,
    val age: Int,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val professionalWork: String? = null,
    val profileImageUrl: String? = null,
)

@Serializable
data class RegisterMasterAccountResponseDto(
    val userId: String,
    val authorisationId: String,
    val masterCode: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val beltRank: String,
    val experienceYears: Int,
    val temporaryPassword: String,
    val mustChangePassword: Boolean = true,
    val authProvisioningMode: String = "LOCAL_PROVISIONED",
)

@Serializable
data class DojoInstructorRequestDto(
    val fullName: String,
    val phone: String? = null,
    val beltRank: String? = null,
    val experienceYears: Int? = null,
    val profileImageUrl: String? = null,
    val status: String = "ACTIVE",
)

@Serializable
data class RegisterDojoRequestDto(
    val dojoName: String,
    val dojoCode: String? = null,
    val primaryMasterUserId: String,
    val classDays: List<String>,
    val entryFeeInr: Double,
    val monthlyFeeInr: Double,
    val googleMapsUrl: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String? = null,
    val area: String? = null,
    val city: String? = null,
    val contactNumber: String,
    val coverImageUrl: String? = null,
    val additionalInstructors: List<DojoInstructorRequestDto> = emptyList(),
)

@Serializable
data class RegisterDojoResponseDto(
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val approvalStatus: String,
    val applicationId: String,
    val primaryMasterUserId: String,
    val primaryMasterName: String,
)

@Serializable
data class RegisterCandidateRequestDto(
    val fullName: String,
    val phone: String,
    val email: String? = null,
)

@Serializable
data class RegisterCandidateResponseDto(
    val userId: String,
    val membershipId: String,
    val candidateCode: String,
    val dojoId: String,
    val dojoName: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val temporaryPassword: String,
    val mustChangePassword: Boolean = true,
    val status: String,
    val authProvisioningMode: String = "LOCAL_PROVISIONED",
)

@Serializable
data class GmOnboardingStatsDto(
    val totalMasters: Int = 0,
    val totalDojos: Int = 0,
    val pendingApprovals: Int = 0,
    val approvedDojos: Int = 0,
    val rejectedRegistrations: Int = 0,
)

@Serializable
data class GmOnboardingMasterItemDto(
    val userId: String,
    val masterCode: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val beltRank: String? = null,
    val experienceYears: Int? = null,
    val age: Int? = null,
    val professionalWork: String? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val profileImageUrl: String? = null,
    val approvalStatus: String = "PENDING",
    val accountActive: Boolean = true,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val candidateCount: Int = 0,
)

@Serializable
data class GmOnboardingDojoItemDto(
    val id: String,
    val name: String,
    val code: String,
    val approvalStatus: String = "PENDING",
    val primaryMasterName: String? = null,
    val classDays: List<String> = emptyList(),
    val entryFeeInr: Double? = null,
    val monthlyFeeInr: Double? = null,
    val contactNumber: String? = null,
    val googleMapsUrl: String? = null,
    val candidateCount: Int = 0,
)

@Serializable
data class GmOnboardingOverviewDto(
    val stats: GmOnboardingStatsDto = GmOnboardingStatsDto(),
    val masters: List<GmOnboardingMasterItemDto> = emptyList(),
    val dojos: List<GmOnboardingDojoItemDto> = emptyList(),
)

@Serializable
data class OnboardingMasterDojoRequestDto(
    val master: RegisterMasterAccountRequestDto,
    val dojoName: String,
    val dojoCode: String? = null,
    val classDays: List<String>,
    val entryFeeInr: Double,
    val monthlyFeeInr: Double,
    val googleMapsUrl: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String? = null,
    val area: String? = null,
    val city: String? = null,
    val contactNumber: String,
    val coverImageUrl: String? = null,
    val additionalInstructors: List<DojoInstructorRequestDto> = emptyList(),
)

@Serializable
data class OnboardingMasterDojoResponseDto(
    val userId: String,
    val masterCode: String,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val beltRank: String,
    val experienceYears: Int,
    val temporaryPassword: String,
    val mustChangePassword: Boolean = true,
    val accountStatus: String = "ACTIVE",
    val dojoId: String,
    val dojoName: String,
    val dojoCode: String,
    val approvalStatus: String,
    val applicationId: String,
    val authProvisioningMode: String = "LOCAL_PROVISIONED",
)

@Serializable
data class GmMasterApprovalStatsDto(
    val totalApplications: Int = 0,
    val pendingApplications: Int = 0,
    val approvedMasters: Int = 0,
    val rejectedApplications: Int = 0,
    val suspendedMasters: Int = 0,
    val actionRequiredApplications: Int = 0,
)

@Serializable
data class GmMasterApplicationItemDto(
    val id: String,
    val userId: String,
    val applicationCode: String,
    val masterCode: String? = null,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val profilePhotoUrl: String? = null,
    val address: String? = null,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoLogoUrl: String? = null,
    val dojoAddress: String? = null,
    val dojoDescription: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val styleId: String? = null,
    val styleName: String? = null,
    val qualification: String? = null,
    val experienceYears: Int? = null,
    val supportingDocs: List<String> = emptyList(),
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
    val status: String = "PENDING",
    val accountActive: Boolean = false,
    val rejectionReason: String? = null,
    val correctionNotes: String? = null,
    val reviewedByName: String? = null,
    val reviewedAt: String? = null,
    val submittedAt: String = "",
)

@Serializable
data class GmMasterApplicationsListDto(
    val stats: GmMasterApprovalStatsDto = GmMasterApprovalStatsDto(),
    val items: List<GmMasterApplicationItemDto> = emptyList(),
)

@Serializable
data class GmMasterApprovalHistoryItemDto(
    val id: String,
    val previousStatus: String? = null,
    val newStatus: String,
    val actionByName: String = "System",
    val actionDate: String,
    val remarks: String? = null,
)

@Serializable
data class GmMasterApplicationDetailDto(
    val id: String,
    val userId: String,
    val applicationCode: String,
    val masterCode: String? = null,
    val fullName: String,
    val email: String,
    val phone: String? = null,
    val profilePhotoUrl: String? = null,
    val address: String? = null,
    val dojoId: String? = null,
    val dojoName: String? = null,
    val dojoLogoUrl: String? = null,
    val dojoAddress: String? = null,
    val dojoDescription: String? = null,
    val categoryId: String? = null,
    val categoryName: String? = null,
    val styleId: String? = null,
    val styleName: String? = null,
    val qualification: String? = null,
    val experienceYears: Int? = null,
    val trainedUnder: String? = null,
    val achievements: String? = null,
    val supportingDocs: List<String> = emptyList(),
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
    val status: String = "PENDING",
    val accountActive: Boolean = false,
    val mustChangePassword: Boolean = true,
    val rejectionReason: String? = null,
    val correctionNotes: String? = null,
    val notes: String? = null,
    val reviewedByName: String? = null,
    val reviewedAt: String? = null,
    val submittedAt: String = "",
    val approvalHistory: List<GmMasterApprovalHistoryItemDto> = emptyList(),
)

@Serializable
data class ApproveMasterAppRequestDto(
    val remarks: String? = null,
    val dojoId: String? = null,
)

@Serializable
data class RejectMasterAppRequestDto(
    val reason: String,
)

@Serializable
data class RequestCorrectionMasterAppRequestDto(
    val comments: String,
)

@Serializable
data class SuspendOrReactivateMasterRequestDto(
    val remarks: String? = null,
)

@Serializable
data class EditApprovedMasterRequestDto(
    val fullName: String? = null,
    val phone: String? = null,
    val qualification: String? = null,
    val experienceYears: Int? = null,
    val categoryName: String? = null,
    val styleName: String? = null,
    val dojoName: String? = null,
    val notes: String? = null,
)

@Serializable
data class MasterApplicationDecisionResponseDto(
    val id: String,
    val status: String,
    val masterCode: String? = null,
    val dojoId: String? = null,
    val accountActive: Boolean? = null,
    val fcmDispatch: FcmOutboxDispatchResponseDto? = null,
)
