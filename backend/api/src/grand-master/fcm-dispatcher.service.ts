import { Injectable, Logger } from '@nestjs/common';
import { createSign } from 'node:crypto';
import { PortalRole } from '../auth/portal-role.enum';
import { PrismaService } from '../database/prisma.service';

interface ServiceAccountCreds {
  project_id?: string;
  client_email?: string;
  private_key?: string;
  token_uri?: string;
}

@Injectable()
export class FcmDispatcherService {
  private readonly logger = new Logger(FcmDispatcherService.name);
  private cachedAccessToken: { token: string; expiresAtMs: number } | null = null;

  constructor(private readonly prismaService: PrismaService) {}

  private loadCredentials(): { projectId: string; clientEmail: string; privateKey: string; tokenUri: string } | null {
    const b64 = process.env.FIREBASE_SERVICE_ACCOUNT_JSON_BASE64?.trim();
    const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON?.trim();
    let parsed: ServiceAccountCreds | null = null;

    try {
      if (b64) {
        parsed = JSON.parse(Buffer.from(b64, 'base64').toString('utf8')) as ServiceAccountCreds;
      } else if (raw) {
        parsed = JSON.parse(raw) as ServiceAccountCreds;
      }
    } catch {
      return null;
    }

    const projectId = process.env.FIREBASE_PROJECT_ID?.trim() || parsed?.project_id;
    if (!projectId || !parsed?.client_email || !parsed?.private_key) {
      return null;
    }
    return {
      projectId,
      clientEmail: parsed.client_email,
      privateKey: parsed.private_key,
      tokenUri: parsed.token_uri || 'https://oauth2.googleapis.com/token',
    };
  }

  isConfigured(): boolean {
    return Boolean(this.loadCredentials());
  }

  private async getOAuthAccessToken(
    creds: { clientEmail: string; privateKey: string; tokenUri: string },
  ): Promise<string> {
    if (this.cachedAccessToken && Date.now() < this.cachedAccessToken.expiresAtMs - 60_000) {
      return this.cachedAccessToken.token;
    }

    const nowSec = Math.floor(Date.now() / 1000);
    const header = Buffer.from(JSON.stringify({ alg: 'RS256', typ: 'JWT' })).toString('base64url');
    const claim = Buffer.from(
      JSON.stringify({
        iss: creds.clientEmail,
        scope: 'https://www.googleapis.com/auth/firebase.messaging',
        aud: creds.tokenUri,
        iat: nowSec,
        exp: nowSec + 3600,
      }),
    ).toString('base64url');
    const signingInput = `${header}.${claim}`;
    const signer = createSign('RSA-SHA256');
    signer.update(signingInput);
    const signature = signer.sign(creds.privateKey, 'base64url');
    const assertion = `${signingInput}.${signature}`;

    const res = await fetch(creds.tokenUri, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
        assertion,
      }).toString(),
    });
    if (!res.ok) {
      const errText = await res.text();
      throw new Error(`Google OAuth token exchange failed (${res.status}): ${errText}`);
    }
    const data = (await res.json()) as { access_token: string; expires_in?: number };
    this.cachedAccessToken = {
      token: data.access_token,
      expiresAtMs: Date.now() + (data.expires_in ?? 3600) * 1000,
    };
    return data.access_token;
  }

  /**
   * Processes pending notification_outbox rows for an organisation idempotently.
   * Marks rows SENT or FAILED and records per-token NotificationDelivery rows.
   */
  async dispatchPendingOutbox(organisationId: string, actorUserId: string) {
    const creds = this.loadCredentials();
    if (!creds || !this.prismaService.isConfigured()) {
      return {
        configured: false,
        processed: 0,
        sent: 0,
        failed: 0,
        status: 'OUTBOX_QUEUED_FCM_NOT_CONFIGURED',
      };
    }

    let accessToken: string;
    try {
      accessToken = await this.getOAuthAccessToken(creds);
    } catch (err) {
      this.logger.warn(`FCM OAuth token error: ${err instanceof Error ? err.message : String(err)}`);
      return {
        configured: true,
        processed: 0,
        sent: 0,
        failed: 0,
        status: 'FCM_AUTH_FAILED',
      };
    }

    return this.prismaService.withIdentityContext(
      {
        userId: actorUserId,
        portalRole: PortalRole.GRAND_MASTER,
        organisationId,
        dojoId: null,
      },
      async (tx) => {
        const outboxItems = await tx.notificationOutbox.findMany({
          where: {
            organisationId,
            status: 'PENDING',
            nextAttemptAt: { lte: new Date() },
          },
          include: {
            notification: {
              select: {
                id: true,
                recipientUserId: true,
                title: true,
                body: true,
                notificationType: true,
                referenceType: true,
                referenceId: true,
              },
            },
          },
          take: 50,
          orderBy: { createdAt: 'asc' },
        });

        let sent = 0;
        let failed = 0;

        for (const item of outboxItems) {
          const tokens = await tx.deviceToken.findMany({
            where: { userId: item.notification.recipientUserId, isActive: true },
            select: { id: true, fcmToken: true },
          });

          if (tokens.length === 0) {
            await tx.notificationOutbox.update({
              where: { id: item.id },
              data: { status: 'SENT', processedAt: new Date() },
            });
            continue;
          }

          let anySuccess = false;
          for (const dt of tokens) {
            try {
              const fcmRes = await fetch(
                `https://fcm.googleapis.com/v1/projects/${creds.projectId}/messages:send`,
                {
                  method: 'POST',
                  headers: {
                    Authorization: `Bearer ${accessToken}`,
                    'Content-Type': 'application/json',
                  },
                  body: JSON.stringify({
                    message: {
                      token: dt.fcmToken,
                      notification: {
                        title: item.notification.title,
                        body: item.notification.body,
                      },
                      data: {
                        notificationType: item.notification.notificationType,
                        referenceType: item.notification.referenceType ?? '',
                        referenceId: item.notification.referenceId ?? '',
                      },
                    },
                  }),
                },
              );

              if (fcmRes.ok) {
                const body = (await fcmRes.json()) as { name?: string };
                await tx.notificationDelivery.create({
                  data: {
                    notificationId: item.notification.id,
                    deviceTokenId: dt.id,
                    channel: 'FCM',
                    deliveryStatus: 'SENT',
                    providerMessageId: body.name ?? null,
                    deliveredAt: new Date(),
                  },
                });
                anySuccess = true;
              } else {
                const errText = await fcmRes.text();
                await tx.notificationDelivery.create({
                  data: {
                    notificationId: item.notification.id,
                    deviceTokenId: dt.id,
                    channel: 'FCM',
                    deliveryStatus: 'FAILED',
                    errorMessage: errText.slice(0, 500),
                  },
                });
              }
            } catch (e) {
              await tx.notificationDelivery.create({
                data: {
                  notificationId: item.notification.id,
                  deviceTokenId: dt.id,
                  channel: 'FCM',
                  deliveryStatus: 'FAILED',
                  errorMessage: e instanceof Error ? e.message.slice(0, 500) : 'Send error',
                },
              });
            }
          }

          if (anySuccess) {
            sent += 1;
            await tx.notificationOutbox.update({
              where: { id: item.id },
              data: { status: 'SENT', processedAt: new Date() },
            });
          } else {
            failed += 1;
            await tx.notificationOutbox.update({
              where: { id: item.id },
              data: {
                status: 'FAILED',
                retryCount: item.retryCount + 1,
                nextAttemptAt: new Date(Date.now() + 5 * 60_000),
              },
            });
          }
        }

        return {
          configured: true,
          processed: outboxItems.length,
          sent,
          failed,
          status: sent > 0 ? 'FCM_DELIVERED' : outboxItems.length === 0 ? 'NO_PENDING_JOBS' : 'FCM_FAILED',
        };
      },
    );
  }

  /**
   * Broadcasts a topic push message to KOMS Community devices subscribed to "koms_public_content"
   * whenever public CMS pages, announcements, events, categories/styles, or public dojos change.
   * Returns honest delivery status without failing caller transactions if FCM is unconfigured.
   */
  async dispatchPublicContentUpdate(payload: {
    contentType: 'CMS_PAGE' | 'ANNOUNCEMENT' | 'EVENT' | 'CATALOG';
    action: 'PUBLISHED' | 'UPDATED' | 'UNPUBLISHED' | 'DELETED';
    pageKey?: string;
    entityId?: string;
    title?: string;
    body?: string;
  }) {
    const creds = this.loadCredentials();
    if (!creds) {
      return { configured: false, sent: false, status: 'FCM_NOT_CONFIGURED' };
    }

    let accessToken: string;
    try {
      accessToken = await this.getOAuthAccessToken(creds);
    } catch (err) {
      this.logger.warn(`FCM topic token error: ${err instanceof Error ? err.message : String(err)}`);
      return { configured: true, sent: false, status: 'FCM_AUTH_FAILED' };
    }

    try {
      const includeBanner =
        (payload.action === 'PUBLISHED' || payload.action === 'UPDATED') &&
        Boolean(payload.title && payload.body);

      const message: Record<string, unknown> = {
        topic: 'koms_public_content',
        data: {
          type: 'PUBLIC_CONTENT_UPDATED',
          contentType: payload.contentType,
          action: payload.action,
          pageKey: payload.pageKey ?? '',
          entityId: payload.entityId ?? '',
          title: payload.title ?? '',
          body: payload.body ?? '',
        },
        android: {
          priority: 'HIGH',
        },
      };

      if (includeBanner) {
        message.notification = {
          title: payload.title,
          body: payload.body,
        };
      }

      const fcmRes = await fetch(
        `https://fcm.googleapis.com/v1/projects/${creds.projectId}/messages:send`,
        {
          method: 'POST',
          headers: {
            Authorization: `Bearer ${accessToken}`,
            'Content-Type': 'application/json',
          },
          body: JSON.stringify({ message }),
        },
      );

      if (fcmRes.ok) {
        const resJson = (await fcmRes.json().catch(() => ({}))) as { name?: string };
        return {
          configured: true,
          sent: true,
          status: 'FCM_TOPIC_SENT',
          messageId: resJson.name ?? null,
        };
      }

      const errText = await fcmRes.text().catch(() => '');
      this.logger.warn(`FCM topic send failed (${fcmRes.status}): ${errText.slice(0, 300)}`);
      return { configured: true, sent: false, status: 'FCM_FAILED' };
    } catch (err) {
      this.logger.warn(`FCM topic exception: ${err instanceof Error ? err.message : String(err)}`);
      return { configured: true, sent: false, status: 'FCM_FAILED' };
    }
  }
}
