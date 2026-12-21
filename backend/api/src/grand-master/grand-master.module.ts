import { Module } from '@nestjs/common';
import { DatabaseModule } from '../database/database.module';
import { FcmDispatcherService } from './fcm-dispatcher.service';
import { GrandMasterCmsController } from './grand-master-cms.controller';
import { GrandMasterCmsService } from './grand-master-cms.service';
import { GrandMasterController } from './grand-master.controller';
import { GrandMasterGovernanceController } from './grand-master-governance.controller';
import { GrandMasterGovernanceService } from './grand-master-governance.service';
import { GrandMasterService } from './grand-master.service';

@Module({
  imports: [DatabaseModule],
  controllers: [GrandMasterController, GrandMasterCmsController, GrandMasterGovernanceController],
  providers: [
    GrandMasterService,
    GrandMasterCmsService,
    GrandMasterGovernanceService,
    FcmDispatcherService,
  ],
  exports: [
    GrandMasterService,
    GrandMasterCmsService,
    GrandMasterGovernanceService,
    FcmDispatcherService,
  ],
})
export class GrandMasterModule {}
