import { Module } from '@nestjs/common';
import { AuthModule } from '../auth/auth.module';
import { SeniorController } from './senior.controller';
import { SeniorService } from './senior.service';

@Module({
  imports: [AuthModule],
  controllers: [SeniorController],
  providers: [SeniorService],
})
export class SeniorModule {}
