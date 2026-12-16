import { ServiceUnavailableException } from '@nestjs/common';
import { Test, TestingModule } from '@nestjs/testing';
import { DatabaseService } from '../database/database.service';
import { HealthController } from './health.controller';
import { HealthService } from './health.service';

describe('HealthController', () => {
  let controller: HealthController;
  let databaseService: { checkConnectivity: jest.Mock };

  beforeEach(async () => {
    databaseService = {
      checkConnectivity: jest.fn(),
    };

    const module: TestingModule = await Test.createTestingModule({
      controllers: [HealthController],
      providers: [
        HealthService,
        {
          provide: DatabaseService,
          useValue: databaseService,
        },
      ],
    }).compile();

    controller = module.get<HealthController>(HealthController);
  });

  it('returns liveness status ok', () => {
    const live = controller.getLiveness();

    expect(live.status).toBe('ok');
    expect(live.service).toBe('koms-api');
    expect(live.version).toBe('v1');
    expect(typeof live.timestamp).toBe('string');
  });

  it('returns readiness status ready when database connectivity succeeds', async () => {
    databaseService.checkConnectivity.mockResolvedValue({
      connected: true,
      status: 'up',
      detail: 'PostgreSQL endpoint reachable',
    });

    const ready = await controller.getReadiness();

    expect(ready.status).toBe('ready');
    expect(ready.checks.database.connected).toBe(true);
  });

  it('throws ServiceUnavailableException when database is not configured or unreachable', async () => {
    databaseService.checkConnectivity.mockResolvedValue({
      connected: false,
      status: 'not_configured',
      detail: 'DATABASE_URL is not configured',
    });

    await expect(controller.getReadiness()).rejects.toThrow(ServiceUnavailableException);
  });
});
