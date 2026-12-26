package com.koms.app.domain.repository

import com.koms.app.domain.model.AttendanceFilterStatus
import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.StudentAchievement
import com.koms.app.domain.model.StudentAnnouncement
import com.koms.app.domain.model.StudentAttendanceData
import com.koms.app.domain.model.StudentCertificate
import com.koms.app.domain.model.StudentCertificateFile
import com.koms.app.domain.model.StudentDashboardData
import com.koms.app.domain.model.StudentDataResult
import com.koms.app.domain.model.StudentEventRegistration
import com.koms.app.domain.model.StudentFeeReceipt
import com.koms.app.domain.model.StudentFeesData
import com.koms.app.domain.model.StudentGradingData
import com.koms.app.domain.model.StudentNotification
import com.koms.app.domain.model.StudentNotificationsData
import com.koms.app.domain.model.StudentProfile
import com.koms.app.domain.model.StudentQrToken
import com.koms.app.domain.model.StudentQrVerificationResult
import com.koms.app.domain.model.StudentTournamentParticipation

interface StudentPortalRepository {
    suspend fun loadDashboard(): Result<StudentDataResult<StudentDashboardData>>

    suspend fun loadProfile(): Result<StudentDataResult<StudentProfile>>

    suspend fun updateProfile(
        phone: String?,
        email: String?,
        primaryWhatsapp: String? = null,
        alternatePhone: String? = null,
        residentialAddress: String? = null,
    ): Result<StudentProfile>

    suspend fun fetchQrId(): Result<StudentQrToken>

    suspend fun verifyQrId(token: String): Result<StudentQrVerificationResult>

    suspend fun loadAttendance(
        status: AttendanceFilterStatus = AttendanceFilterStatus.ALL,
        month: String? = null,
        from: String? = null,
        to: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<StudentAttendanceData>>

    suspend fun loadGradings(): Result<StudentDataResult<StudentGradingData>>

    suspend fun loadAchievements(
        category: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<PaginatedList<StudentAchievement>>>

    suspend fun loadCertificates(
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<PaginatedList<StudentCertificate>>>

    suspend fun loadCertificateDetail(certificateId: String): Result<StudentDataResult<StudentCertificate>>

    suspend fun fetchCertificateFile(certificateId: String): Result<StudentCertificateFile>

    suspend fun loadFees(
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<StudentFeesData>>

    suspend fun loadFeeReceipts(
        page: Int = 1,
        limit: Int = 20,
    ): Result<PaginatedList<StudentFeeReceipt>>

    suspend fun loadFeeReceiptDetail(receiptId: String): Result<StudentFeeReceipt>

    suspend fun loadAnnouncements(
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<PaginatedList<StudentAnnouncement>>>

    suspend fun loadAnnouncementDetail(
        announcementId: String,
    ): Result<StudentDataResult<StudentAnnouncement>>

    suspend fun loadNotifications(
        unreadOnly: Boolean = false,
        page: Int = 1,
        limit: Int = 20,
    ): Result<StudentDataResult<StudentNotificationsData>>

    suspend fun markNotificationRead(notificationId: String): Result<StudentNotification>

    suspend fun markAllNotificationsRead(): Result<Int>

    suspend fun loadTournaments(): Result<List<StudentTournamentParticipation>>

    suspend fun loadEvents(): Result<List<StudentEventRegistration>>

    suspend fun clearStudentCache()
}
