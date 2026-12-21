import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { APP_GUARD } from '@nestjs/core';
import { AuthModule } from './auth/auth.module';
import { RateLimitGuard } from './common/guards/rate-limit.guard';
import { StructuredLogger } from './common/logging/structured-logger.service';
import { validateEnvironment } from './config/env.validation';
import { DatabaseModule } from './database/database.module';
import { GrandMasterModule } from './grand-master/grand-master.module';
import { HealthModule } from './health/health.module';
import { MasterModule } from './master/master.module';
import { MediaModule } from './media/media.module';
import { PublicModule } from './public/public.module';
import { SeniorModule } from './senior/senior.module';
import { StudentModule } from './student/student.module';

@Module({
  imports: [
    ConfigModule.forRoot({
      isGlobal: true,
      validate: validateEnvironment,
    }),
    DatabaseModule,
    AuthModule,
    HealthModule,
    PublicModule,
    StudentModule,
    SeniorModule,
    MasterModule,
    GrandMasterModule,
    MediaModule,
  ],
  providers: [
    StructuredLogger,
    {
      provide: APP_GUARD,
      useClass: RateLimitGuard,
    },
  ],
  exports: [StructuredLogger],
})
export class AppModule {}
