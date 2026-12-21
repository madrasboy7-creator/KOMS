import { Module } from '@nestjs/common';
import { DatabaseModule } from '../database/database.module';
import { GrandMasterController } from './grand-master.controller';
import { GrandMasterService } from './grand-master.service';

@Module({
  imports: [DatabaseModule],
  controllers: [GrandMasterController],
  providers: [GrandMasterService],
  exports: [GrandMasterService],
})
export class GrandMasterModule {}
