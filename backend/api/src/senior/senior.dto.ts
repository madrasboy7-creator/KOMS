import { ApiPropertyOptional } from '@nestjs/swagger';
import { IsOptional, IsUUID } from 'class-validator';
import {
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateMasterAnnouncementDto,
  MasterApplicationQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
} from '../master/master.dto';

export {
  BulkMarkAttendanceDto,
  CreateAttendanceSessionDto,
  CreateFeeAssessmentDto,
  CreateMasterAnnouncementDto,
  MasterApplicationQueryDto,
  MasterPaginationQueryDto,
  MasterStudentQueryDto,
  QrCheckInDto,
  RecordGradingDto,
  RecordManualFeePaymentDto,
  RequestCorrectionDto,
  ReviewApplicationDto,
  SubmitJudgeScoreDto,
};

export class SeniorDojoScopeQueryDto {
  @ApiPropertyOptional({ format: 'uuid' })
  @IsUUID()
  @IsOptional()
  dojoId?: string;
}
