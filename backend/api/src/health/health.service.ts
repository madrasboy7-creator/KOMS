import { Injectable, ServiceUnavailableException } from '@nestjs/common';
import { DatabaseConnectivityStatus, DatabaseService } from '../database/database.service';

export interface LivenessResponse {
  status: 'ok';
  service: string;
  version: string;
  timestamp: string;
}

export interface ReadinessResponse {
  status: 'ready' | 'degraded';
  service: string;
  version: string;
  timestamp: string;
  checks: {
    database: DatabaseConnectivityStatus;
  };
}

@Injectable()
export class HealthService {
  constructor(private readonly databaseService: DatabaseService) {}

  getLiveness(): LivenessResponse {
    return {
      status: 'ok',
      service: 'koms-api',
      version: 'v1',
      timestamp: new Date().toISOString(),
    };
  }

  async getReadiness(): Promise<ReadinessResponse> {
    const database = await this.databaseService.checkConnectivity();
    const payload: ReadinessResponse = {
      status: database.connected ? 'ready' : 'degraded',
      service: 'koms-api',
      version: 'v1',
      timestamp: new Date().toISOString(),
      checks: { database },
    };

    if (!database.connected) {
      throw new ServiceUnavailableException(payload);
    }

    return payload;
  }
}
