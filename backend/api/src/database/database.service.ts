import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import * as net from 'node:net';

export interface DatabaseConnectivityStatus {
  connected: boolean;
  status: 'up' | 'down' | 'not_configured';
  detail: string;
}

/**
 * Placeholder database boundary for Supabase PostgreSQL + Prisma ORM.
 * Readiness probes call checkConnectivity() without assuming a live DB when unconfigured.
 */
@Injectable()
export class DatabaseService {
  constructor(private readonly configService: ConfigService) {}

  async checkConnectivity(): Promise<DatabaseConnectivityStatus> {
    const databaseUrl = this.configService.get<string>('DATABASE_URL');
    if (!databaseUrl) {
      return {
        connected: false,
        status: 'not_configured',
        detail: 'DATABASE_URL is not configured',
      };
    }

    let parsedUrl: URL;
    try {
      parsedUrl = new URL(databaseUrl);
    } catch {
      return {
        connected: false,
        status: 'down',
        detail: 'DATABASE_URL could not be parsed',
      };
    }

    const host = parsedUrl.hostname;
    const port = parsedUrl.port ? Number(parsedUrl.port) : 5432;

    if (!host || Number.isNaN(port)) {
      return {
        connected: false,
        status: 'down',
        detail: 'DATABASE_URL is missing a valid host or port',
      };
    }

    const reachable = await this.probeTcpConnection(host, port, 1500);
    return reachable
      ? {
          connected: true,
          status: 'up',
          detail: 'PostgreSQL endpoint reachable',
        }
      : {
          connected: false,
          status: 'down',
          detail: `PostgreSQL endpoint unreachable at ${host}:${port}`,
        };
  }

  private probeTcpConnection(host: string, port: number, timeoutMs: number): Promise<boolean> {
    return new Promise((resolve) => {
      const socket = net.createConnection({ host, port });
      let settled = false;

      const finalize = (result: boolean): void => {
        if (!settled) {
          settled = true;
          socket.destroy();
          resolve(result);
        }
      };

      socket.setTimeout(timeoutMs);
      socket.once('connect', () => finalize(true));
      socket.once('timeout', () => finalize(false));
      socket.once('error', () => finalize(false));
    });
  }
}
