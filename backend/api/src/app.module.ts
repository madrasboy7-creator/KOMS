import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { AuthModule } from './auth/auth.module';
import { StructuredLogger } from './common/logging/structured-logger.service';
import { validateEnvironment } from './config/env.validation';
import { DatabaseModule } from './database/database.module';
import { HealthModule } from './health/health.module';
import { MasterModule } from './master/master.module';
import { PublicModule } from './public/public.module';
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
    MasterModule,
  ],
  providers: [StructuredLogger],
  exports: [StructuredLogger],
})
export class AppModule {}
