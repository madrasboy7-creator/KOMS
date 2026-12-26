import { ApiPropertyOptional } from '@nestjs/swagger';
import { IsOptional, IsUUID } from 'class-validator';
import {
  AttendanceReportQueryDto,
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateFeeTypeDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  MasterApplicationQueryDto,
  MasterAttendanceQueryDto,
  MasterFeeQueryDto,
  MasterFeeReportQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
  UpdateMasterEventDto,
  UpdateMasterStudentDto,
} from '../master/master.dto';

export {
  AttendanceReportQueryDto,
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateFeeTypeDto,
  CreateMasterAnnouncementDto,
  CreateMasterEventDto,
  MasterApplicationQueryDto,
  MasterAttendanceQueryDto,
  MasterFeeQueryDto,
  MasterFeeReportQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RejectApplicationDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
  UpdateMasterEventDto,
  UpdateMasterStudentDto,
};

export class SeniorDojoScopeQueryDto {
  @ApiPropertyOptional({ format: 'uuid' })
  @IsUUID()
  @IsOptional()
  dojoId?: string;
}
