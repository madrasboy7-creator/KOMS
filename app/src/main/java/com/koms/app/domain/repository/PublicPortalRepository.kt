package com.koms.app.domain.repository

import com.koms.app.domain.model.PaginatedList
import com.koms.app.domain.model.PublicDataResult
import com.koms.app.domain.model.PublicDojoDetail
import com.koms.app.domain.model.PublicDojoSummary
import com.koms.app.domain.model.PublicEvent
import com.koms.app.domain.model.PublicGalleryItem
import com.koms.app.domain.model.PublicHomeData
import com.koms.app.domain.model.PublicTournament
import com.koms.app.domain.model.StudentApplicationConfirmation
import com.koms.app.domain.model.StudentApplicationSubmission
import com.koms.app.domain.model.TimeframeFilter

interface PublicPortalRepository {
    suspend fun loadHome(): Result<PublicDataResult<PublicHomeData>>

    suspend fun loadDojos(
        query: String? = null,
        city: String? = null,
        area: String? = null,
        state: String? = null,
        lat: Double? = null,
        lng: Double? = null,
        sort: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PublicDataResult<PaginatedList<PublicDojoSummary>>>

    suspend fun loadDojoDetail(dojoId: String): Result<PublicDataResult<PublicDojoDetail>>

    suspend fun loadEvents(
        timeframe: TimeframeFilter = TimeframeFilter.UPCOMING,
        dojoId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PublicDataResult<PaginatedList<PublicEvent>>>

    suspend fun loadEventDetail(eventId: String): Result<PublicDataResult<PublicEvent>>

    suspend fun loadTournaments(
        timeframe: TimeframeFilter = TimeframeFilter.UPCOMING,
        dojoId: String? = null,
        page: Int = 1,
        limit: Int = 20,
    ): Result<PublicDataResult<PaginatedList<PublicTournament>>>

    suspend fun loadTournamentDetail(tournamentId: String): Result<PublicDataResult<PublicTournament>>

    suspend fun loadGallery(
        page: Int = 1,
        limit: Int = 30,
    ): Result<PublicDataResult<PaginatedList<PublicGalleryItem>>>

    suspend fun submitStudentApplication(
        submission: StudentApplicationSubmission,
    ): Result<StudentApplicationConfirmation>

    suspend fun submitTransferRequest(
        targetDojoId: String,
        reason: String?,
    ): Result<StudentApplicationConfirmation>

    suspend fun syncPublicCatalogForOffline(): Boolean
}
