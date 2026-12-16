import { Injectable } from '@nestjs/common';
import { PrismaService } from './prisma.service';

export interface DatabaseConnectivityStatus {
  connected: boolean;
  status: 'up' | 'down' | 'not_configured';
  detail: string;
}

@Injectable()
export class DatabaseService {
  constructor(private readonly prismaService: PrismaService) {}

  async checkConnectivity(): Promise<DatabaseConnectivityStatus> {
    if (!this.prismaService.isConfigured()) {
      return {
        connected: false,
        status: 'not_configured',
        detail: 'DATABASE_URL is not configured',
      };
    }

    try {
      await this.prismaService.$queryRaw`SELECT 1`;
      return {
        connected: true,
        status: 'up',
        detail: 'PostgreSQL connectivity verified via Prisma',
      };
    } catch (error) {
      return {
        connected: false,
        status: 'down',
        detail: error instanceof Error ? error.message : 'PostgreSQL connectivity check failed',
      };
    }
  }
}
