import { Injectable, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Prisma, PrismaClient } from '@prisma/client';
import { PortalRole } from '../auth/portal-role.enum';

export interface DatabaseIdentityContext {
  userId?: string | null;
  portalRole: PortalRole;
  organisationId?: string | null;
  dojoId?: string | null;
}

@Injectable()
export class PrismaService extends PrismaClient implements OnModuleInit, OnModuleDestroy {
  private readonly databaseUrl?: string;

  constructor(configService: ConfigService) {
    const databaseUrl = configService.get<string>('DATABASE_URL');
    super(
      databaseUrl
        ? {
            datasources: {
              db: { url: databaseUrl },
            },
          }
        : undefined,
    );
    this.databaseUrl = databaseUrl;
  }

  isConfigured(): boolean {
    return Boolean(this.databaseUrl);
  }

  async onModuleInit(): Promise<void> {
    if (this.databaseUrl) {
      await this.$connect();
    }
  }

  async onModuleDestroy(): Promise<void> {
    if (this.databaseUrl) {
      await this.$disconnect();
    }
  }

  /**
   * Executes database work inside a transaction with transaction-local identity variables
   * (is_local = true via set_config), preventing cross-request leakage under pooled connections.
   */
  async withIdentityContext<T>(
    context: DatabaseIdentityContext,
    fn: (tx: Prisma.TransactionClient) => Promise<T>,
  ): Promise<T> {
    return this.$transaction(async (tx) => {
      await tx.$executeRaw`
        SELECT
          set_config('koms.user_id', ${context.userId ?? ''}, true),
          set_config('koms.portal_role', ${context.portalRole}, true),
          set_config('koms.organisation_id', ${context.organisationId ?? ''}, true),
          set_config('koms.dojo_id', ${context.dojoId ?? ''}, true)
      `;
      return fn(tx);
    });
  }
}
