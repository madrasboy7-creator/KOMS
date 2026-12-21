import { Module } from '@nestjs/common';
import { DatabaseModule } from '../database/database.module';
import { GrandMasterCmsController } from './grand-master-cms.controller';
import { GrandMasterCmsService } from './grand-master-cms.service';
import { GrandMasterController } from './grand-master.controller';
import { GrandMasterService } from './grand-master.service';

@Module({
  imports: [DatabaseModule],
  controllers: [GrandMasterController, GrandMasterCmsController],
  providers: [GrandMasterService, GrandMasterCmsService],
  exports: [GrandMasterService, GrandMasterCmsService],
})
export class GrandMasterModule {}
